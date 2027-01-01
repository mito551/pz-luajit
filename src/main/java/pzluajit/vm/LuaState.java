package pzluajit.vm;

import pzluajit.BuildKind;
import pzluajit.ffi.LuaJit;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.ChunkOrigin;
import se.krka.kahlua.vm.Coroutine;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.KahluaThread;
import se.krka.kahlua.vm.LuaCallFrame;
import se.krka.kahlua.vm.LuaClosure;

import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.lang.ref.Cleaner;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Owner of one native {@code lua_State}: lifecycle, cross-state locking, stack-restoring
 * {@link LuaScope} entry, chunk loading/execution, and coroutine/trace coordination.
 * Table operations live in {@link #tables}; class metatables live in {@link #classMetatables};
 * chunk-origin attribution lives in {@link ChunkOrigins}.
 */
public final class LuaState implements AutoCloseable {
    private static final long CROSS_STATE_WAIT_MS = 5_000;
    private static final int AUTO_DRAIN_PROXY_BUDGET = 64;
    private static final Cleaner CLEANER = Cleaner.create();
    private static final Map<Long, WeakReference<LuaState>> STATES = new ConcurrentHashMap<>();
    private static final int MAX_STATES = 4096;
    private static final AtomicReferenceArray<WeakReference<LuaState>> BY_ID = new AtomicReferenceArray<>(MAX_STATES);
    private static final Object STATE_ID_LOCK = new Object();
    private static int nextStateId = 1;
    private static int[] freeStateIds = new int[32];
    private static int freeStateIdTop;

    /** Consolidated per-thread VM context: replaces 4 separate ThreadLocal lookups on every hot crossing. */
    static final class ThreadState {
        LuaState current;
        LuaState entered;
        int lockDepth;
        /** Kernel thread id, only looked up while profiling. */
        int osTid;
        final LuaJit.Scratch scratch = LuaJit.scratch();
    }

    private static final ThreadLocal<ThreadState> TLS = ThreadLocal.withInitial(ThreadState::new);
    private static LuaState FALLBACK;
    // ponytail: last environment wins; per-thread-group routing if two game environments ever run at once
    private static volatile LuaState PRIMARY;

    public final ReentrantLock lock = new ReentrantLock();
    final int stateId = allocStateId();
    /** Monotonic generation bumped on every Java table/metatable mutation and Lua execution (invalidates table read caches). */
    int mutationGen;
    /** True while executing a Lua call on the main lua_State with activeL/activeCoroutine/ts.current pre-bound. */
    boolean inMainCall;
    /** While profiling: kernel id of the thread inside the main call, 0 outside. */
    volatile int profTid;
    /** While profiling: LuaProfiler's start, stop and report functions. */
    Object[] profile;
    private LuaState prevMainCur;
    private MemorySegment prevMainL;
    private Coroutine prevMainCo;
    public final LuaTables tables = new LuaTables(this);
    public final ClassMetatables classMetatables = new ClassMetatables(this);
    final CrossHeapRegistry registry = new CrossHeapRegistry(this);
    final LuaTraces traces = new LuaTraces(this);
    final LuaBridge bridge = new LuaBridge(this);
    private final ChunkOrigins origins = new ChunkOrigins();
    private BytecodeCache bytecodeCache = BytecodeCache.shared();

    void setBytecodeCache(BytecodeCache cache) {
        this.bytecodeCache = cache;
    }

    private MemorySegment L;
    /** Currently executing lua_State* during an upcall (may be a child coroutine); null outside upcalls. */
    MemorySegment activeL;
    /** Root coroutine proxy bound 1:1 to the main lua_State thread (lazily created). */
    private Coroutine rootCoroutine;
    /** Active coroutine proxy during an upcall (root or child); null outside upcalls. */
    Coroutine activeCoroutine;
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private final java.util.List<Integer> leafIds = new java.util.ArrayList<>();
    private final java.util.IdentityHashMap<se.krka.kahlua.vm.JavaFunction, LeafRegistry.RegisteredLeaf> leafByFunc =
            new java.util.IdentityHashMap<>();
    private Cleaner.Cleanable cleanable;
    private boolean draining;
    Throwable lastJavaThrowable;

    // GC-generation-validated direct-mapped cache for interned LuaJIT GCstr* -> Java String (locked by state.lock).
    private static final int STR_CACHE_SIZE = 512;
    private static final int STR_CACHE_MASK = STR_CACHE_SIZE - 1;
    private static final int STR_CACHE_MAX_LEN = 128;
    private MemorySegment gcGenSeg;
    private final long[] strCacheAddr = new long[STR_CACHE_SIZE];
    private final int[] strCacheGen = new int[STR_CACHE_SIZE];
    private final String[] strCacheVal = new String[STR_CACHE_SIZE];

    // Small re-entrant pool of callback snapshot arrays for triggerBatch (locked by state.lock).
    private static final int BATCH_POOL_DEPTH = 4;
    private final LuaClosure[][] batchSnapPool = new LuaClosure[BATCH_POOL_DEPTH][LuaJit.PZ_MAX_BATCH];
    private int batchDepth;

    /** The KahluaThread using this state; stock stdlib resolves the thread via frame.getThread(). */
    public KahluaThread currentKahluaThread;

    /** Static cleanup action holding no reference to {@link LuaState} so GC can reclaim unreachable states. */
    private static final class StateFinalizer implements Runnable {
        private final ReentrantLock lock;
        private final MemorySegment nativeState;
        private final AtomicBoolean closed;
        private final java.util.List<Integer> leafIds;
        private final int stateId;

        StateFinalizer(ReentrantLock lock, MemorySegment nativeState, AtomicBoolean closed,
                       java.util.List<Integer> leafIds, int stateId) {
            this.lock = lock;
            this.nativeState = nativeState;
            this.closed = closed;
            this.leafIds = leafIds;
            this.stateId = stateId;
        }

        @Override
        public void run() {
            lock.lock();
            try {
                if (closed.compareAndSet(false, true)) {
                    STATES.remove(nativeState.address());
                    freeStateId(stateId);
                    LeafRegistry.freeAll(leafIds);
                    LuaJit.close(nativeState);
                }
            } finally {
                lock.unlock();
            }
        }
    }

    private static int allocStateId() {
        synchronized (STATE_ID_LOCK) {
            if (freeStateIdTop > 0) {
                return freeStateIds[--freeStateIdTop];
            }
            if (nextStateId < MAX_STATES) {
                return nextStateId++;
            }
            return 0;
        }
    }

    private static void freeStateId(int id) {
        if (id <= 0 || id >= MAX_STATES) {
            return;
        }
        BY_ID.set(id, null);
        synchronized (STATE_ID_LOCK) {
            if (freeStateIdTop == freeStateIds.length) {
                freeStateIds = java.util.Arrays.copyOf(freeStateIds, freeStateIds.length * 2);
            }
            freeStateIds[freeStateIdTop++] = id;
        }
    }

    static LuaState byId(int id) {
        if (id > 0 && id < MAX_STATES) {
            WeakReference<LuaState> wr = BY_ID.get(id);
            return wr != null ? wr.get() : null;
        }
        return null;
    }

    void bumpMutationGen() {
        int g = ++mutationGen;
        if (g == -1) {
            mutationGen = 0;
        }
    }

    boolean beginMainCall(ThreadState ts, MemorySegment l) {
        if (inMainCall || l != L) {
            return false;
        }
        KahluaThread kt = currentKahluaThread;
        Coroutine mainCo = (kt != null && kt.currentCoroutine != null) ? kt.currentCoroutine : rootCoroutine;
        if (mainCo == null) {
            return false;
        }
        prevMainCur = ts.current;
        prevMainL = activeL;
        prevMainCo = activeCoroutine;
        ts.current = this;
        activeL = L;
        activeCoroutine = mainCo;
        inMainCall = true;
        if (BuildKind.DEV && LuaProfiler.on) {
            profTid = LuaProfiler.tid(ts);
        }
        return true;
    }

    void endMainCall(ThreadState ts) {
        inMainCall = false;
        if (BuildKind.DEV && LuaProfiler.on) {
            profTid = 0;
        }
        activeCoroutine = prevMainCo;
        activeL = prevMainL;
        ts.current = prevMainCur;
        prevMainCo = null;
        prevMainL = null;
        prevMainCur = null;
    }

    /** Direct handle lookup by id for {@link LuaCallFrame#get(int)} fast path (caller holds state.lock). */
    public Object getHandleById(int id) {
        return registry.getHandle(id);
    }

    /** Direct proxy lookup by id for {@link LuaCallFrame#get(int)} fast path (caller holds state.lock). */
    public Object getProxyById(int id) {
        return registry.getProxy(id);
    }

    LeafRegistry.RegisteredLeaf cachedLeaf(se.krka.kahlua.vm.JavaFunction fn) {
        return leafByFunc.get(fn);
    }

    void trackLeaf(se.krka.kahlua.vm.JavaFunction fn, LeafRegistry.RegisteredLeaf reg) {
        leafByFunc.put(fn, reg);
        leafIds.add(reg.leafId());
    }

    /** Scoped lock and Lua-stack guard: acquires {@link #lock} and always restores the Lua stack top. */
    final class LuaScope implements AutoCloseable {
        final MemorySegment l;
        final int base;
        final ThreadState ts;
        final LuaState prevEntered;

        LuaScope(MemorySegment l, int base, ThreadState ts, LuaState prevEntered) {
            this.l = l;
            this.base = base;
            this.ts = ts;
            this.prevEntered = prevEntered;
        }

        void push(Object v) {
            Marshal.push(l, LuaState.this, v);
        }

        Object pop(int idx) {
            return Marshal.pop(l, LuaState.this, idx);
        }

        @Override
        public void close() {
            try {
                if (!closed.get()) {
                    LuaJit.popTo(l, base);
                }
            } finally {
                if (prevEntered != LuaState.this) {
                    ts.entered = prevEntered;
                    ts.lockDepth--;
                    lock.unlock();
                }
            }
        }
    }

    static ThreadState threadState() {
        return TLS.get();
    }

    /** Zero-allocation fast state entry for C helpers that do not touch the Lua stack. */
    LuaState enterFast(ThreadState ts) {
        return enterFast(ts, true);
    }

    /** {@link #enterFast} for pure reads: pending releases wait for the next write or call. */
    LuaState enterRead(ThreadState ts) {
        return enterFast(ts, false);
    }

    private LuaState enterFast(ThreadState ts, boolean drain) {
        if (BuildKind.DEV && ThreadCheck.ON) {
            ThreadCheck.enter();
        }
        LuaState prevEntered = ts.entered;
        if (prevEntered == this) {
            if (closed.get()) {
                throw new IllegalStateException("pz-luajit: state closed");
            }
            return this;
        }
        acquireLock(ts);
        ts.entered = this;
        try {
            if (closed.get()) {
                throw new IllegalStateException("pz-luajit: state closed");
            }
            if (drain && lock.getHoldCount() == 1 && !draining && registry.hasPendingReleases()) {
                draining = true;
                try {
                    registry.drainReleases(L, AUTO_DRAIN_PROXY_BUDGET);
                } finally {
                    draining = false;
                }
            }
            return prevEntered;
        } catch (Throwable t) {
            ts.entered = prevEntered;
            ts.lockDepth--;
            lock.unlock();
            throw t;
        }
    }

    void exitFast(ThreadState ts, LuaState prevEntered) {
        if (prevEntered == this) {
            return;
        }
        ts.entered = prevEntered;
        ts.lockDepth--;
        lock.unlock();
    }

    /** What {@link #release} has to give back. */
    record Released(int holds, int lockDepth, boolean draining) {
    }

    /**
     * Gives up this thread's hold on the state in the middle of a Lua call, for a wait on another thread.
     * What other threads do in Lua until {@link #retake} looks to Lua like calls nested in the waiting one,
     * so it is allowed under the same rules: no pending releases are drained, as in any nested call.
     * ponytail: a thread inside two states keeps the outer one locked; give up both if that ever freezes.
     */
    Released release(ThreadState ts) {
        Released r = new Released(lock.getHoldCount(), ts.lockDepth, draining);
        draining = true;
        ts.entered = null;
        ts.lockDepth -= r.holds;
        for (int i = 0; i < r.holds; i++) {
            lock.unlock();
        }
        return r;
    }

    void retake(ThreadState ts, Released r) {
        for (int i = 0; i < r.holds; i++) {
            lock.lock();
        }
        ts.entered = this;
        ts.lockDepth = r.lockDepth;
        draining = r.draining;
    }

    MemorySegment activeOrMainL() {
        return activeL != null ? activeL : L;
    }

    KahluaTableImpl cachedGlobals() {
        return tables.cachedGlobals();
    }

    LuaScope enter() {
        return enter(true);
    }

    private LuaScope enter(boolean drain) {
        if (BuildKind.DEV && ThreadCheck.ON) {
            ThreadCheck.enter();
        }
        ThreadState ts = TLS.get();
        LuaState prevEntered = ts.entered;
        if (prevEntered == this) {
            checkOpen();
            MemorySegment cur = activeL != null ? activeL : L;
            return new LuaScope(cur, LuaJit.getTop(cur), ts, this);
        }
        acquireLock(ts);
        ts.entered = this;
        try {
            checkOpen();
            if (drain && lock.getHoldCount() == 1 && !draining && registry.hasPendingReleases()) {
                draining = true;
                try {
                    registry.drainReleases(L, AUTO_DRAIN_PROXY_BUDGET);
                } finally {
                    draining = false;
                }
            }
            MemorySegment cur = activeL != null ? activeL : L;
            return new LuaScope(cur, LuaJit.getTop(cur), ts, prevEntered);
        } catch (Throwable t) {
            ts.entered = prevEntered;
            ts.lockDepth--;
            lock.unlock();
            throw t;
        }
    }

    static LuaState stateForUpcall(MemorySegment l) {
        LuaState s = TLS.get().entered;
        if (s != null) {
            return s;
        }
        WeakReference<LuaState> wr = STATES.get(LuaJit.upvalueStateAddress(l));
        return wr != null ? wr.get() : null;
    }

    /** Best open state for the background stats daemon (never relies on ThreadLocal). */
    static LuaState activeStateForStats() {
        LuaState p = PRIMARY;
        if (p != null && !p.isClosed()) {
            return p;
        }
        for (WeakReference<LuaState> wr : STATES.values()) {
            LuaState s = wr.get();
            if (s != null && !s.isClosed()) {
                return s;
            }
        }
        return null;
    }

    /** Lazy pre-init state for callers (game statistics) that run before any newEnvironment(); no ThreadLocal side effect. */
    private static synchronized LuaState fallbackState() {
        if (FALLBACK == null || FALLBACK.isClosed()) {
            FALLBACK = create(false);
        }
        return FALLBACK;
    }

    static void bindCurrent(LuaState s) {
        TLS.get().current = s;
    }

    public static LuaState current() {
        return TLS.get().current;
    }

    /**
     * Current thread's LuaState, promoting to {@link #PRIMARY} once an environment exists
     * and falling back to the lazy pre-init state only before any environment is created.
     */
    public static LuaState currentOrFallback() {
        ThreadState ts = TLS.get();
        LuaState s = ts.current;
        if (s == null || (s == FALLBACK && PRIMARY != null && !PRIMARY.isClosed())) {
            LuaState p = PRIMARY;
            s = (p != null && !p.isClosed()) ? p : fallbackState();
            ts.current = s;
        }
        return s;
    }

    /** Marks the state of the most recent newEnvironment() as the one threads without their own use. */
    public static void setPrimary(LuaState s) {
        PRIMARY = s;
        if (BuildKind.DEV) {
            LuaProfiler.attach(s);
        }
    }

    public static LuaState create() {
        return create(true);
    }

    private static LuaState create(boolean bindToThread) {
        LuaState s = new LuaState();
        s.L = LuaJit.newState();
        if (s.L.address() == 0) {
            throw new OutOfMemoryError("pz-luajit: luaL_newstate returned null");
        }
        LuaJit.openLibs(s.L);
        WeakReference<LuaState> wr = new WeakReference<>(s);
        STATES.put(s.L.address(), wr);
        if (s.stateId > 0) {
            BY_ID.set(s.stateId, wr);
        }
        s.cleanable = CLEANER.register(s, new StateFinalizer(s.lock, s.L, s.closed, s.leafIds, s.stateId));
        s.bridge.install();
        if (BuildKind.DEV) {
            Stats.maybeStart();
            s.profile = LuaProfiler.load(s);
        }
        if (bindToThread) {
            TLS.get().current = s;
        }
        return s;
    }

    public boolean isClosed() {
        return closed.get();
    }

    public MemorySegment L() {
        checkOpen();
        return activeL != null ? activeL : L;
    }

    long mainLAddress() {
        return L.address();
    }

    MemorySegment mainL() {
        return L;
    }

    void initGcGen(MemorySegment seg) {
        this.gcGenSeg = seg;
        java.util.Arrays.fill(strCacheGen, -1);
    }

    /** Bumped once by every Lua garbage collection cycle, when the weak tables are cleared. */
    int gcGen() {
        MemorySegment seg = gcGenSeg;
        return seg == null ? 0 : seg.get(ValueLayout.JAVA_INT, 0L);
    }

    /**
     * Decodes a LuaJIT {@code GCstr*} data pointer into a Java {@link String} using a per-state
     * direct-mapped cache invalidated whenever {@code pz_gc_clearweak} bumps {@code gc_gen}
     * before {@code gc_sweepstr} can free/reuse any string address. Caller holds {@link #lock}.
     */
    String decodeLuaString(long addr, int len) {
        if (len <= 0) {
            return "";
        }
        MemorySegment genSeg = this.gcGenSeg;
        if (genSeg != null && len <= STR_CACHE_MAX_LEN) {
            int gen = genSeg.get(ValueLayout.JAVA_INT, 0L);
            int slot = ((int) (addr >>> 3) ^ (int) (addr >>> 15)) & STR_CACHE_MASK;
            if (strCacheAddr[slot] == addr && strCacheGen[slot] == gen) {
                return strCacheVal[slot];
            }
            String s = LuaJit.readUtf8FromPtr(addr, len);
            strCacheAddr[slot] = addr;
            strCacheGen[slot] = gen;
            strCacheVal[slot] = s;
            return s;
        }
        return LuaJit.readUtf8FromPtr(addr, len);
    }

    /** New empty Lua table wrapped as its proxy. */
    public KahluaTableImpl newTable() {
        return tables.newTable();
    }

    /** The state's global table wrapped as its proxy. */
    public KahluaTableImpl globals() {
        return tables.globals();
    }

    /** Root coroutine proxy bound 1:1 to this state's main LuaJIT thread. */
    public Coroutine rootCoroutine() {
        if (rootCoroutine != null) {
            return rootCoroutine;
        }
        try (LuaScope s = enter()) {
            if (rootCoroutine == null) {
                LuaJit.pushThread(L);
                rootCoroutine = (Coroutine) registry.wrapAt(L, -1);
                LuaJit.pop(L, 1);
            }
            return rootCoroutine;
        }
    }

    /** Currently executing coroutine (child coroutine during coroutine upcalls, otherwise root). */
    public Coroutine currentCoroutine() {
        if (activeCoroutine != null) {
            return activeCoroutine;
        }
        if (currentKahluaThread != null && currentKahluaThread.currentCoroutine != null) {
            return currentKahluaThread.currentCoroutine;
        }
        return rootCoroutine();
    }

    boolean isActiveCoroutine(Coroutine co) {
        if (co == null) {
            return true;
        }
        if (activeCoroutine != null) {
            return co == activeCoroutine || co.ref == activeCoroutine.ref;
        }
        return rootCoroutine != null && (co == rootCoroutine || co.ref == rootCoroutine.ref);
    }

    /** Wraps the Lua thread represented by {@code l} as its 1:1 Coroutine proxy. Caller holds lock. */
    Coroutine coroutineForThread(MemorySegment l) {
        if (l.address() == L.address()) {
            return rootCoroutine();
        }
        LuaJit.pushThread(l);
        try {
            return (Coroutine) registry.wrapAt(l, -1);
        } finally {
            LuaJit.pop(l, 1);
        }
    }

    public String coroutineStatus(Coroutine co) {
        checkOpen();
        if (co == null || co.state != this || co.ref < 0) {
            return "dead";
        }
        if (isActiveCoroutine(co)) {
            return "running";
        }
        for (Coroutine p = activeCoroutine != null ? activeCoroutine.getParent() : null; p != null; p = p.getParent()) {
            if (p == co || p.ref == co.ref) {
                return "normal";
            }
        }
        if (rootCoroutine != null && (co == rootCoroutine || co.ref == rootCoroutine.ref)) {
            return "running";
        }
        return bridge.coroutineStatus(co);
    }

    public int liveHandleCount() {
        lock.lock();
        try {
            return registry.liveHandleCount();
        } finally {
            lock.unlock();
        }
    }

    public int liveProxyCount() {
        lock.lock();
        try {
            return registry.liveProxyCount();
        } finally {
            lock.unlock();
        }
    }

    // ---- Execution & traces ----

    /** Protected call returning Kahlua's shape: {true, results...} or {false, message, luaTrace, cause}. */
    public Object[] pcall(Object fn, Object... args) {
        if (args == null) {
            args = new Object[0]; // stock LuaCaller passes null varargs for no-arg calls
        }
        try (LuaScope s = enter()) {
            lastJavaThrowable = null;
            bridge.pushErrcap(s.l);
            s.push(fn);
            for (Object a : args) {
                s.push(a);
            }
            int status;
            boolean mainScope = beginMainCall(s.ts, s.l);
            try {
                status = LuaJit.pcall(s.l, args.length, LuaJit.LUA_MULTRET, s.base + 1);
            } finally {
                bumpMutationGen();
                if (mainScope) endMainCall(s.ts);
            }
            if (status != LuaJit.LUA_OK) {
                Object errObj = s.pop(s.base + 2);
                LuaFailure failure = traces.captureError(errObj, lastJavaThrowable);
                return new Object[]{Boolean.FALSE, failure.message(), failure.trace(), failure.cause()};
            }
            int n = LuaJit.getTop(s.l) - (s.base + 1);
            Object[] out = new Object[n + 1];
            out[0] = Boolean.TRUE;
            for (int i = 0; i < n; i++) {
                out[i + 1] = s.pop(s.base + 2 + i);
            }
            return out;
        }
    }

    /** Zero-allocation protected call discarding results; returns null on success or the error object on failure. */
    public Object pcallVoid(Object fn) {
        LuaClosure c = fastClosure(fn);
        if (c != null) {
            Object fast = tryFastPcallVoidRef(c, 0);
            if (fast != FAST_PCALL_FALLBACK) {
                return fast;
            }
        }
        try (LuaScope s = enter()) {
            lastJavaThrowable = null;
            bridge.pushErrcap(s.l);
            s.push(fn);
            return finishPcallVoid(s, 0);
        }
    }

    public Object pcallVoid(Object fn, Object a1) {
        LuaClosure c = fastClosure(fn);
        if (c != null) {
            int argRef = refOfSameState(a1);
            Object fast = argRef > 0 ? tryFastPcallVoidRef(c, argRef) : tryFastPcallVoidArgs(c, 1, a1, null, null);
            if (fast != FAST_PCALL_FALLBACK) {
                return fast;
            }
        }
        try (LuaScope s = enter()) {
            lastJavaThrowable = null;
            bridge.pushErrcap(s.l);
            s.push(fn);
            s.push(a1);
            return finishPcallVoid(s, 1);
        }
    }

    /** Same-state closure with a live ref, eligible for the fused {@code pz_*} call paths; else null. */
    private LuaClosure fastClosure(Object fn) {
        return fn instanceof LuaClosure c && c.state == this && c.ref > 0 ? c : null;
    }

    /** Pops the error a fused {@code pz_*} call left on the stack (errcap + errObj) and records it. */
    private LuaFailure popFastError(MemorySegment l) {
        Object errObj = Marshal.pop(l, this, -1);
        LuaJit.pop(l, 2); // errObj + errcap
        return traces.captureError(errObj, lastJavaThrowable);
    }

    /** Like {@link #popFastError}, then reports it the way {@code KahluaThread.pcallvoid} does. */
    private void reportFastError(MemorySegment l) {
        LuaFailure failure = popFastError(l);
        KahluaThread kt = currentKahluaThread;
        if (kt != null) {
            kt.reportLuaError(failure.message());
        }
    }

    private static Object voidResult(LuaFailure failure) {
        return failure.message() != null ? failure.message() : "";
    }

    /** Fused pcallVoid with no argument ({@code argRef == 0}) or one same-state proxy argument. */
    private Object tryFastPcallVoidRef(LuaClosure c, int argRef) {
        ThreadState ts = TLS.get();
        LuaState prev = enterFast(ts);
        try {
            MemorySegment l = activeOrMainL();
            lastJavaThrowable = null;
            int status;
            boolean mainScope = beginMainCall(ts, l);
            try {
                status = argRef > 0 ? LuaJit.pzPcallVoid1Ref(l, c.ref, argRef) : LuaJit.pzPcallVoid0(l, c.ref);
            } finally {
                if (mainScope) endMainCall(ts);
            }
            if (status == LuaJit.LUA_OK) {
                bumpMutationGen();
                return null;
            }
            if (status == LuaJit.PZ_FALLBACK) {
                return FAST_PCALL_FALLBACK;
            }
            bumpMutationGen();
            return voidResult(popFastError(l));
        } finally {
            exitFast(ts, prev);
        }
    }

    private int refOfSameState(Object v) {
        if (v instanceof KahluaTableImpl t && t.state == this) return t.ref;
        if (v instanceof LuaClosure c && c.state == this) return c.ref;
        if (v instanceof Coroutine co && co.state == this) return co.ref;
        return 0;
    }

    /**
     * Packs an outbound Java argument into a 16-byte {@code PzVal} slot without touching the Lua stack
     * (except once per newly seen Java userdata object to populate Lua's weak userdata cache).
     * Returns {@code true} if packed, or {@code false} for Strings/Foreign tables/cross-state proxies.
     */
    private boolean packOutboundArg(MemorySegment l, MemorySegment dst, long off, Object v) {
        if (v == null) {
            dst.set(ValueLayout.JAVA_BYTE, off + LuaJit.PZ_VAL_TAG_OFF, (byte) LuaJit.PZ_TAG_NIL);
            return true;
        }
        if (v instanceof Double d) {
            dst.set(ValueLayout.JAVA_BYTE, off + LuaJit.PZ_VAL_TAG_OFF, (byte) LuaJit.PZ_TAG_NUM);
            dst.set(ValueLayout.JAVA_DOUBLE, off + LuaJit.PZ_VAL_DATA_OFF, d);
            return true;
        }
        if (v instanceof Boolean b) {
            dst.set(ValueLayout.JAVA_BYTE, off + LuaJit.PZ_VAL_TAG_OFF, (byte) LuaJit.PZ_TAG_BOOL);
            dst.set(ValueLayout.JAVA_LONG, off + LuaJit.PZ_VAL_DATA_OFF, b ? 1L : 0L);
            return true;
        }
        if (v instanceof Number n) {
            dst.set(ValueLayout.JAVA_BYTE, off + LuaJit.PZ_VAL_TAG_OFF, (byte) LuaJit.PZ_TAG_NUM);
            dst.set(ValueLayout.JAVA_DOUBLE, off + LuaJit.PZ_VAL_DATA_OFF, n.doubleValue());
            return true;
        }
        int ref = refOfSameState(v);
        if (ref > 0) {
            dst.set(ValueLayout.JAVA_BYTE, off + LuaJit.PZ_VAL_TAG_OFF, (byte) LuaJit.PZ_TAG_REF);
            dst.set(ValueLayout.JAVA_LONG, off + LuaJit.PZ_VAL_DATA_OFF, ref);
            return true;
        }
        if (v instanceof String || v instanceof KahluaTable || v instanceof LuaClosure
                || v instanceof Coroutine || v instanceof se.krka.kahlua.vm.JavaFunction) {
            return false;
        }
        int id = bridge.ensureUserdataHandleId(l, v);
        dst.set(ValueLayout.JAVA_BYTE, off + LuaJit.PZ_VAL_TAG_OFF, (byte) LuaJit.PZ_TAG_USERDATA);
        dst.set(ValueLayout.JAVA_LONG, off + LuaJit.PZ_VAL_DATA_OFF, id);
        return true;
    }

    /**
     * Priority 4: Batched native Event.trigger dispatch (re-entrancy safe + mid-dispatch mutation aware).
     * Supports 0..8 primitive, same-state proxy, or Java userdata args (covering {@code OnTick},
     * {@code OnPlayerUpdate}, {@code OnZombieUpdate}, {@code OnPreUIDraw}, etc.).
     * Returns:
     * <ul>
     *   <li>{@code 0} when all callbacks completed cleanly</li>
     *   <li>{@code -1} when unsupported (caller falls back to stock {@code Event.trigger})</li>
     *   <li>{@code >= 1} when the callback list was mutated mid-dispatch; caller resumes
     *       remaining callbacks in Java starting at {@code returnVal - 1}</li>
     * </ul>
     */
    public int triggerBatch(java.util.List<LuaClosure> callbacks, Object[] params, MemorySegment genPtr) {
        int count = callbacks.size();
        if (count == 0 || count > LuaJit.PZ_MAX_BATCH) {
            return -1;
        }
        int nargs = params == null ? 0 : params.length;
        if (nargs > LuaJit.PZ_MAX_CALL_ARGS) {
            return -1;
        }
        ThreadState ts = TLS.get();
        LuaState prevEntered = enterFast(ts);
        LuaClosure[] snap = null;
        boolean pooledSnap = false;
        try {
            if (batchDepth < BATCH_POOL_DEPTH) {
                snap = batchSnapPool[batchDepth++];
                pooledSnap = true;
            } else {
                snap = new LuaClosure[count];
            }
            for (int i = 0; i < count; i++) {
                LuaClosure c = callbacks.get(i);
                if (c == null || c.state != this || c.ref <= 0) {
                    return -1;
                }
                snap[i] = c;
            }
            MemorySegment l = activeOrMainL();
            LuaJit.Scratch sc = ts.scratch;
            int offset = 0;
            while (offset < count) {
                MemorySegment argBuf = sc.callArgs;
                for (int j = 0; j < nargs; j++) {
                    if (!packOutboundArg(l, argBuf, (long) j * LuaJit.PZ_VAL_SIZE, params[j])) {
                        return offset == 0 ? -1 : offset + 1;
                    }
                }
                MemorySegment fnBuf = sc.batchFns;
                int rem = count - offset;
                for (int i = 0; i < rem; i++) {
                    fnBuf.setAtIndex(ValueLayout.JAVA_INT, i, snap[offset + i].ref);
                }
                int startGen = genPtr != null ? genPtr.get(ValueLayout.JAVA_INT, 0L) : 0;
                lastJavaThrowable = null;
                int rc;
                boolean mainScope = beginMainCall(ts, l);
                try {
                    rc = LuaJit.pzTriggerBatch(l, fnBuf, rem, argBuf, nargs,
                            genPtr != null ? genPtr : MemorySegment.NULL, startGen);
                } finally {
                    bumpMutationGen();
                    if (mainScope) endMainCall(ts);
                }
                if (rc == 0) {
                    return 0;
                }
                if (rc < 0) {
                    // Mid-dispatch mutation right after callback (offset + (-rc - 1))
                    int ranIdx = offset + (-rc - 1);
                    int nextN = callbacks.contains(snap[ranIdx]) ? ranIdx + 1 : ranIdx;
                    return nextN + 1;
                }
                // rc > 0: Lua error at callback (offset + rc - 1); report error & check mutation
                int ranIdx = offset + rc - 1;
                reportFastError(l);
                if (genPtr != null && genPtr.get(ValueLayout.JAVA_INT, 0L) != startGen) {
                    int nextN = callbacks.contains(snap[ranIdx]) ? ranIdx + 1 : ranIdx;
                    return nextN + 1;
                }
                offset = ranIdx + 1;
            }
            return 0;
        } finally {
            if (pooledSnap) {
                java.util.Arrays.fill(snap, 0, count, null);
                batchDepth--;
            }
            exitFast(ts, prevEntered);
        }
    }

    /**
     * Priority 6 (LuaBackendClass): Fused rawget(typeTable, key) over metatable chain + void(selfTable) call.
     * Matches {@code KahluaTableImpl.rawget} semantics (walking direct metatables, NOT {@code __index}).
     * Returns {@code true} if handled, {@code false} to fall back to Java.
     */
    public boolean callRawMethodVoid(KahluaTable typeTable, String key, KahluaTable selfTable) {
        if (!(typeTable instanceof KahluaTableImpl tt) || !(selfTable instanceof KahluaTableImpl st)
                || tt.state != this || st.state != this || key == null) {
            return false;
        }
        ThreadState ts = TLS.get();
        LuaState prevEntered = enterFast(ts);
        try {
            MemorySegment l = activeOrMainL();
            int keyRef = tables.pinnedKeyRef(l, key);
            lastJavaThrowable = null;
            int rc;
            boolean mainScope = beginMainCall(ts, l);
            try {
                rc = LuaJit.pzCallRawMethodVoid(l, tt.ref, keyRef, st.ref);
            } finally {
                if (mainScope) endMainCall(ts);
            }
            return handledCallResult(l, rc, false);
        } finally {
            exitFast(ts, prevEntered);
        }
    }

    /**
     * Priority 6: Fused {@code table[key]} lookup over {@code __index} table chains + void(table) call
     * in 1 FFM crossing, without wrapping the Lua closure into a Java proxy. An absent method is a
     * handled no-op (UIElement {@code tableget(...) != null} guard). Returns {@code false} to fall back.
     */
    public boolean callTableMethodVoid(KahluaTable table, String key) {
        if (!(table instanceof KahluaTableImpl t) || t.state != this || key == null) {
            return false;
        }
        ThreadState ts = TLS.get();
        LuaState prevEntered = enterFast(ts);
        try {
            MemorySegment l = activeOrMainL();
            int keyRef = tables.pinnedKeyRef(l, key);
            lastJavaThrowable = null;
            int rc;
            boolean mainScope = beginMainCall(ts, l);
            try {
                rc = LuaJit.pzCallMethodVoid(l, t.ref, keyRef, t.ref);
            } finally {
                if (mainScope) endMainCall(ts);
            }
            return handledCallResult(l, rc, true);
        } finally {
            exitFast(ts, prevEntered);
        }
    }

    /** Maps a {@code pz_call_*method_void} result to "handled?", reporting a Lua error if one was left. */
    private boolean handledCallResult(MemorySegment l, int rc, boolean absentHandled) {
        switch (rc) {
            case LuaJit.PZ_CALL_OK:
                bumpMutationGen();
                return true;
            case LuaJit.PZ_CALL_SKIPPED:
                return true;
            case LuaJit.PZ_CALL_ERROR:
                bumpMutationGen();
                reportFastError(l);
                return true;
            case LuaJit.PZ_CALL_ABSENT:
                return absentHandled;
            default:
                return false;
        }
    }

    public Object pcallVoid(Object fn, Object a1, Object a2) {
        LuaClosure c = fastClosure(fn);
        if (c != null) {
            Object fast = tryFastPcallVoidArgs(c, 2, a1, a2, null);
            if (fast != FAST_PCALL_FALLBACK) {
                return fast;
            }
        }
        try (LuaScope s = enter()) {
            lastJavaThrowable = null;
            bridge.pushErrcap(s.l);
            s.push(fn);
            s.push(a1);
            s.push(a2);
            return finishPcallVoid(s, 2);
        }
    }

    public Object pcallVoid(Object fn, Object a1, Object a2, Object a3) {
        LuaClosure c = fastClosure(fn);
        if (c != null) {
            Object fast = tryFastPcallVoidArgs(c, 3, a1, a2, a3);
            if (fast != FAST_PCALL_FALLBACK) {
                return fast;
            }
        }
        try (LuaScope s = enter()) {
            lastJavaThrowable = null;
            bridge.pushErrcap(s.l);
            s.push(fn);
            s.push(a1);
            s.push(a2);
            s.push(a3);
            return finishPcallVoid(s, 3);
        }
    }

    private static final Object FAST_PCALL_FALLBACK = new Object();

    /** Packs up to 3 outbound args into {@code buf}; false if any arg needs the slow path. */
    private boolean packArgs(MemorySegment l, MemorySegment buf, int nargs, Object a1, Object a2, Object a3) {
        return (nargs < 1 || packOutboundArg(l, buf, 0L, a1))
                && (nargs < 2 || packOutboundArg(l, buf, LuaJit.PZ_VAL_SIZE, a2))
                && (nargs < 3 || packOutboundArg(l, buf, 2L * LuaJit.PZ_VAL_SIZE, a3));
    }

    private Object tryFastPcallVoidArgs(LuaClosure c, int nargs, Object a1, Object a2, Object a3) {
        ThreadState ts = TLS.get();
        LuaState prev = enterFast(ts);
        try {
            MemorySegment l = activeOrMainL();
            MemorySegment buf = ts.scratch.callArgs;
            if (!packArgs(l, buf, nargs, a1, a2, a3)) {
                return FAST_PCALL_FALLBACK;
            }
            lastJavaThrowable = null;
            int status;
            boolean mainScope = beginMainCall(ts, l);
            try {
                status = LuaJit.pzPcallVoidArgs(l, c.ref, buf, nargs);
            } finally {
                if (mainScope) endMainCall(ts);
            }
            if (status == LuaJit.LUA_OK) {
                bumpMutationGen();
                return null;
            }
            if (status == LuaJit.PZ_FALLBACK) {
                return FAST_PCALL_FALLBACK;
            }
            bumpMutationGen();
            return voidResult(popFastError(l));
        } finally {
            exitFast(ts, prev);
        }
    }

    public Object pcallVoid(Object fn, Object[] args) {
        try (LuaScope s = enter()) {
            lastJavaThrowable = null;
            bridge.pushErrcap(s.l);
            s.push(fn);
            int nargs = args == null ? 0 : args.length;
            for (int i = 0; i < nargs; i++) {
                s.push(args[i]);
            }
            return finishPcallVoid(s, nargs);
        }
    }

    private Object finishPcallVoid(LuaScope s, int nargs) {
        int status;
        boolean mainScope = beginMainCall(s.ts, s.l);
        try {
            status = LuaJit.pcall(s.l, nargs, 0, s.base + 1);
        } finally {
            bumpMutationGen();
            if (mainScope) endMainCall(s.ts);
        }
        if (status == LuaJit.LUA_OK) {
            return null;
        }
        Object errObj = s.pop(s.base + 2);
        LuaFailure failure = traces.captureError(errObj, lastJavaThrowable);
        return failure.message() != null ? failure.message() : "";
    }

    /** Sentinel returned by pcallBooleanRaw on error (caller logs via countError). */
    public static final Object PCALL_ERROR_MARKER = new Object();

    public Object pcallBooleanRaw(Object fn, Object a1) {
        LuaClosure c = fastClosure(fn);
        if (c != null) {
            Object fast = tryFastPcallBoolArgs(c, 1, a1, null, null);
            if (fast != FAST_PCALL_FALLBACK) {
                return fast;
            }
        }
        try (LuaScope s = enter()) {
            lastJavaThrowable = null;
            bridge.pushErrcap(s.l);
            s.push(fn);
            s.push(a1);
            return finishPcallBoolean(s, 1);
        }
    }

    public Object pcallBooleanRaw(Object fn, Object a1, Object a2) {
        LuaClosure c = fastClosure(fn);
        if (c != null) {
            Object fast = tryFastPcallBoolArgs(c, 2, a1, a2, null);
            if (fast != FAST_PCALL_FALLBACK) {
                return fast;
            }
        }
        try (LuaScope s = enter()) {
            lastJavaThrowable = null;
            bridge.pushErrcap(s.l);
            s.push(fn);
            s.push(a1);
            s.push(a2);
            return finishPcallBoolean(s, 2);
        }
    }

    public Object pcallBooleanRaw(Object fn, Object a1, Object a2, Object a3) {
        LuaClosure c = fastClosure(fn);
        if (c != null) {
            Object fast = tryFastPcallBoolArgs(c, 3, a1, a2, a3);
            if (fast != FAST_PCALL_FALLBACK) {
                return fast;
            }
        }
        try (LuaScope s = enter()) {
            lastJavaThrowable = null;
            bridge.pushErrcap(s.l);
            s.push(fn);
            s.push(a1);
            s.push(a2);
            s.push(a3);
            return finishPcallBoolean(s, 3);
        }
    }

    private Object tryFastPcallBoolArgs(LuaClosure c, int nargs, Object a1, Object a2, Object a3) {
        ThreadState ts = TLS.get();
        LuaState prev = enterFast(ts);
        try {
            MemorySegment l = activeOrMainL();
            MemorySegment buf = ts.scratch.callArgs;
            if (!packArgs(l, buf, nargs, a1, a2, a3)) {
                return FAST_PCALL_FALLBACK;
            }
            lastJavaThrowable = null;
            int rc;
            boolean mainScope = beginMainCall(ts, l);
            try {
                rc = LuaJit.pzPcallBoolArgs(l, c.ref, buf, nargs);
            } finally {
                if (mainScope) endMainCall(ts);
            }
            switch (rc) {
                case LuaJit.PZ_BOOL_TRUE:
                    bumpMutationGen();
                    return Boolean.TRUE;
                case LuaJit.PZ_BOOL_FALSE:
                    bumpMutationGen();
                    return Boolean.FALSE;
                case LuaJit.PZ_BOOL_OTHER:
                    bumpMutationGen();
                    return null;
                case LuaJit.PZ_BOOL_ERROR:
                    bumpMutationGen();
                    popFastError(l);
                    return PCALL_ERROR_MARKER;
                default:
                    return FAST_PCALL_FALLBACK;
            }
        } finally {
            exitFast(ts, prev);
        }
    }

    public Object pcallBooleanRaw(Object fn, Object[] args) {
        try (LuaScope s = enter()) {
            lastJavaThrowable = null;
            bridge.pushErrcap(s.l);
            s.push(fn);
            int nargs = args == null ? 0 : args.length;
            for (int i = 0; i < nargs; i++) {
                s.push(args[i]);
            }
            return finishPcallBoolean(s, nargs);
        }
    }

    private Object finishPcallBoolean(LuaScope s, int nargs) {
        int status;
        boolean mainScope = beginMainCall(s.ts, s.l);
        try {
            status = LuaJit.pcall(s.l, nargs, 1, s.base + 1);
        } finally {
            bumpMutationGen();
            if (mainScope) endMainCall(s.ts);
        }
        if (status != LuaJit.LUA_OK) {
            Object errObj = s.pop(s.base + 2);
            traces.captureError(errObj, lastJavaThrowable);
            return PCALL_ERROR_MARKER;
        }
        return LuaJit.type(s.l, s.base + 2) == LuaJit.LUA_TBOOLEAN
                ? LuaJit.toBoolean(s.l, s.base + 2) : null;
    }

    public LuaFailure lastFailure() {
        return traces.lastFailure();
    }

    public int callFrameCount() {
        return callFrameCount(null);
    }

    public int callFrameCount(Coroutine co) {
        checkOpen();
        return traces.frameCount(co);
    }

    public LuaCallFrame[] callFrames() {
        return callFrames(null);
    }

    public LuaCallFrame[] callFrames(Coroutine co) {
        checkOpen();
        return traces.allFrames(co);
    }

    public String currentStackTrace() {
        return currentStackTrace(null, 0, Integer.MAX_VALUE, 0);
    }

    public String currentStackTrace(Coroutine co, int level, int count, int maxDepth) {
        checkOpen();
        return traces.currentStackTrace(co, level, count, maxDepth);
    }

    public LuaCallFrame callFrameAt(int kahluaDepth) {
        return callFrameAt(null, kahluaDepth);
    }

    public LuaCallFrame callFrameAt(Coroutine co, int kahluaDepth) {
        checkOpen();
        return traces.frameAt(co, kahluaDepth);
    }

    public Object[] doString(String chunkName, byte[] src) throws LuaException {
        try (LuaScope s = enter()) {
            int n = runChunk(s, chunkName, src);
            Object[] out = new Object[n];
            for (int i = 0; i < n; i++) {
                out[i] = s.pop(s.base + 2 + i);
            }
            return out;
        }
    }

    public byte[][] doStringRaw(String chunkName, byte[] src) throws LuaException {
        try (LuaScope s = enter()) {
            int n = runChunk(s, chunkName, src);
            byte[][] results = new byte[n][];
            for (int i = 0; i < n; i++) {
                results[i] = LuaJit.toLStringBytes(s.l, s.base + 2 + i);
            }
            return results;
        }
    }

    /** Loads and runs src under errcap; returns the result count (results start at s.base + 2). */
    private int runChunk(LuaScope s, String chunkName, byte[] src) {
        lastJavaThrowable = null;
        bridge.pushErrcap(s.l);
        int status = LuaJit.loadBuffer(s.l, src, "@" + chunkName);
        if (status == LuaJit.LUA_OK) {
            boolean mainScope = beginMainCall(s.ts, s.l);
            try {
                status = LuaJit.pcall(s.l, 0, LuaJit.LUA_MULTRET, s.base + 1);
            } finally {
                bumpMutationGen();
                if (mainScope) endMainCall(s.ts);
            }
        }
        if (status != LuaJit.LUA_OK) {
            Object errObj = s.pop(s.base + 2);
            LuaFailure failure = traces.captureError(errObj, lastJavaThrowable);
            throw new LuaException(failure.message(), failure.trace());
        }
        return LuaJit.getTop(s.l) - (s.base + 1);
    }

    /** Origin registered for a chunk name, or null. */
    public ChunkOrigin originOf(String chunkName) {
        return origins.originOf(chunkName);
    }

    public LuaClosure loadAndWrap(byte[] src, String chunkName, KahluaTable env, ChunkOrigin origin) {
        return loadAndWrap(src, origins.register(chunkName, origin), env);
    }

    /** Loads a chunk with lua_setfenv onto env and returns the proxy closure. */
    public LuaClosure loadAndWrap(byte[] src, String chunkName, KahluaTable env) {
        if (src.length > 0 && src[0] == 0x1B) {
            throw new RuntimeException("bytecode not supported");
        }
        try (LuaScope s = enter()) {
            String name = "@" + chunkName;
            BytecodeCache cache = this.bytecodeCache;
            BytecodeCache.Key cacheKey = (cache != null && cache.isEnabled())
                    ? BytecodeCache.keyOf(src, name) : null;
            if (cacheKey != null) {
                byte[] cached = cache.get(cacheKey);
                if (cached != null) {
                    int rc = LuaJit.loadBufferX(s.l, cached, name, "b");
                    if (rc == LuaJit.LUA_OK) {
                        s.push(env);
                        LuaJit.setFenv(s.l, -2);
                        return (LuaClosure) registry.wrapAt(s.l, -1);
                    }
                    LuaJit.setTop(s.l, s.base);
                    cache.evict(cacheKey);
                }
            }
            byte[] current = src;
            for (int attempt = 0; attempt < 3; attempt++) {
                int r = LuaJit.loadBufferX(s.l, current, name, "t");
                if (r == LuaJit.LUA_OK) {
                    if (cacheKey != null) {
                        byte[] dumped = LuaJit.dumpTop(s.l);
                        if (dumped != null) {
                            cache.put(cacheKey, dumped);
                        }
                    }
                    s.push(env);
                    LuaJit.setFenv(s.l, -2);
                    return (LuaClosure) registry.wrapAt(s.l, -1);
                }
                String message = LuaJit.toUtf8String(s.l, -1);
                if (message == null) {
                    message = "pz-luajit: load error";
                }
                LuaJit.setTop(s.l, s.base);
                // D14/D15: stock Kahlua accepts Java-style float suffixes (0.0f) and
                // Lua 5.1 unknown string escapes (\., \T). Sanitize on demand and retry.
                String text = new String(current, StandardCharsets.UTF_8);
                String sanitized = LuaSourceSanitizer.sanitizeForError(text, message);
                if (sanitized.equals(text)) {
                    throw new LuaException(message);
                }
                current = sanitized.getBytes(StandardCharsets.UTF_8);
            }
            throw new LuaException("pz-luajit: load error");
        }
    }

    public void setGlobal(String name, Object v) {
        try (LuaScope s = enter()) {
            s.push(v);
            LuaJit.setField(s.l, LuaJit.LUA_GLOBALSINDEX, name);
            bumpMutationGen();
        }
    }

    /** Releases every handle whose userdata ran __gc and every dead proxy since the last drain. */
    public int drainReleases() {
        try (LuaScope ignored = enter(false)) {
            return registry.drainReleases(L);
        }
    }

    public void close() {
        if (cleanable != null) {
            cleanable.clean();
        }
    }

    /**
     * Locks this state. A thread already holding another state's lock (a table crossing between
     * states) waits at most CROSS_STATE_WAIT_MS and then throws: two threads crossing in opposite
     * directions get a Lua error instead of a frozen game.
     * ponytail: a fixed wait; a lock holder legitimately busier than that also gets the error.
     */
    private void acquireLock(ThreadState ts) {
        if (ts.lockDepth == 0 || ts.entered == this || lock.isHeldByCurrentThread()) {
            lock.lock();
            ts.lockDepth++;
            return;
        }
        try {
            if (lock.tryLock(CROSS_STATE_WAIT_MS, TimeUnit.MILLISECONDS)) {
                ts.lockDepth++;
                return;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        throw new IllegalStateException("pz-luajit: timed out reaching a table of another Lua state"
                + " (another thread holds that state and may be waiting on this one)");
    }

    private void checkOpen() {
        if (closed.get()) {
            throw new IllegalStateException("pz-luajit: state closed");
        }
    }
}
