package pzluajit.vm;

import pzluajit.agent.AgentLog;
import pzluajit.ffi.LuaJit;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.ChunkOrigin;
import se.krka.kahlua.vm.Coroutine;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.KahluaThread;
import se.krka.kahlua.vm.LuaCallFrame;
import se.krka.kahlua.vm.LuaClosure;

import java.lang.foreign.MemorySegment;
import java.lang.ref.Cleaner;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Owner of one native {@code lua_State}: lifecycle, cross-state locking, stack-restoring
 * {@link LuaScope} entry, chunk loading/execution, and coroutine/trace coordination.
 * Table operations live in {@link #tables}; class metatables live in {@link #classMetatables};
 * chunk-origin attribution lives in {@link ChunkOrigins}.
 */
public final class LuaState implements AutoCloseable {
    private static final boolean THREADCHECK = Boolean.getBoolean("pzluajit.threadcheck");
    private static final long CROSS_STATE_WAIT_MS = 5_000;
    private static final int AUTO_DRAIN_PROXY_BUDGET = 64;
    private static final Cleaner CLEANER = Cleaner.create();
    private static final Map<Long, WeakReference<LuaState>> STATES = new ConcurrentHashMap<>();

    /** Consolidated per-thread VM context: replaces 4 separate ThreadLocal lookups on every hot crossing. */
    static final class ThreadState {
        LuaState current;
        LuaState entered;
        int lockDepth;
        final LuaJit.Scratch scratch = LuaJit.scratch();
    }

    private static final ThreadLocal<ThreadState> TLS = ThreadLocal.withInitial(ThreadState::new);
    private static LuaState FALLBACK;
    // ponytail: last environment wins; per-thread-group routing if two game environments ever run at once
    private static volatile LuaState PRIMARY;

    public final ReentrantLock lock = new ReentrantLock();
    public final LuaTables tables = new LuaTables(this);
    public final ClassMetatables classMetatables = new ClassMetatables(this);
    final CrossHeapRegistry registry = new CrossHeapRegistry(this);
    final LuaTraces traces = new LuaTraces(this);
    final LuaBridge bridge = new LuaBridge(this);
    private final ChunkOrigins origins = new ChunkOrigins();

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
    private final Set<String> loggedThreads = ConcurrentHashMap.newKeySet();
    Throwable lastJavaThrowable;

    /** The KahluaThread using this state; stock stdlib resolves the thread via frame.getThread(). */
    public KahluaThread currentKahluaThread;

    /** Static cleanup action holding no reference to {@link LuaState} so GC can reclaim unreachable states. */
    private static final class StateFinalizer implements Runnable {
        private final ReentrantLock lock;
        private final MemorySegment nativeState;
        private final AtomicBoolean closed;
        private final java.util.List<Integer> leafIds;

        StateFinalizer(ReentrantLock lock, MemorySegment nativeState, AtomicBoolean closed, java.util.List<Integer> leafIds) {
            this.lock = lock;
            this.nativeState = nativeState;
            this.closed = closed;
            this.leafIds = leafIds;
        }

        @Override
        public void run() {
            lock.lock();
            try {
                if (closed.compareAndSet(false, true)) {
                    STATES.remove(nativeState.address());
                    LeafRegistry.freeAll(leafIds);
                    LuaJit.close(nativeState);
                }
            } finally {
                lock.unlock();
            }
        }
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
            ts.entered = prevEntered;
            try {
                if (!closed.get()) {
                    LuaJit.popTo(l, base);
                }
            } finally {
                ts.lockDepth--;
                lock.unlock();
            }
        }
    }

    static ThreadState threadState() {
        return TLS.get();
    }

    /** Zero-allocation fast state entry for C helpers that do not touch the Lua stack. */
    LuaState enterFast(ThreadState ts) {
        if (THREADCHECK) {
            checkThreadAccess();
        }
        acquireLock(ts);
        LuaState prevEntered = ts.entered;
        ts.entered = this;
        try {
            if (closed.get()) {
                throw new IllegalStateException("pz-luajit: state closed");
            }
            if (lock.getHoldCount() == 1 && !draining && registry.hasPendingReleases()) {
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
        ts.entered = prevEntered;
        ts.lockDepth--;
        lock.unlock();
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
        if (THREADCHECK) {
            checkThreadAccess();
        }
        ThreadState ts = TLS.get();
        acquireLock(ts);
        LuaState prevEntered = ts.entered;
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
        STATES.put(s.L.address(), new WeakReference<>(s));
        s.cleanable = CLEANER.register(s, new StateFinalizer(s.lock, s.L, s.closed, s.leafIds));
        Stats.maybeStart();
        s.bridge.install();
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
            int status = LuaJit.pcall(s.l, args.length, LuaJit.LUA_MULTRET, s.base + 1);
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
        if (fn instanceof LuaClosure c && c.state == this) {
            ThreadState ts = TLS.get();
            LuaState prevEntered = enterFast(ts);
            try {
                MemorySegment l = activeOrMainL();
                lastJavaThrowable = null;
                int status = LuaJit.pzPcallVoid0(l, c.ref);
                if (status == LuaJit.LUA_OK) {
                    return null;
                }
                Object errObj = Marshal.pop(l, this, -1);
                LuaJit.pop(l, 2); // pop errObj + errcap
                LuaFailure failure = traces.captureError(errObj, lastJavaThrowable);
                return failure.message() != null ? failure.message() : "";
            } finally {
                exitFast(ts, prevEntered);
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
        if (fn instanceof LuaClosure c && c.state == this) {
            int argRef = refOfSameState(a1);
            if (argRef > 0) {
                ThreadState ts = TLS.get();
                LuaState prevEntered = enterFast(ts);
                try {
                    MemorySegment l = activeOrMainL();
                    lastJavaThrowable = null;
                    int status = LuaJit.pzPcallVoid1Ref(l, c.ref, argRef);
                    if (status == LuaJit.LUA_OK) {
                        return null;
                    }
                    Object errObj = Marshal.pop(l, this, -1);
                    LuaJit.pop(l, 2); // pop errObj + errcap
                    LuaFailure failure = traces.captureError(errObj, lastJavaThrowable);
                    return failure.message() != null ? failure.message() : "";
                } finally {
                    exitFast(ts, prevEntered);
                }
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
            dst.set(java.lang.foreign.ValueLayout.JAVA_BYTE, off + LuaJit.PZ_VAL_TAG_OFF, (byte) LuaJit.PZ_TAG_NIL);
            return true;
        }
        if (v instanceof Double d) {
            dst.set(java.lang.foreign.ValueLayout.JAVA_BYTE, off + LuaJit.PZ_VAL_TAG_OFF, (byte) LuaJit.PZ_TAG_NUM);
            dst.set(java.lang.foreign.ValueLayout.JAVA_DOUBLE, off + LuaJit.PZ_VAL_DATA_OFF, d);
            return true;
        }
        if (v instanceof Boolean b) {
            dst.set(java.lang.foreign.ValueLayout.JAVA_BYTE, off + LuaJit.PZ_VAL_TAG_OFF, (byte) LuaJit.PZ_TAG_BOOL);
            dst.set(java.lang.foreign.ValueLayout.JAVA_LONG, off + LuaJit.PZ_VAL_DATA_OFF, b ? 1L : 0L);
            return true;
        }
        if (v instanceof Number n) {
            dst.set(java.lang.foreign.ValueLayout.JAVA_BYTE, off + LuaJit.PZ_VAL_TAG_OFF, (byte) LuaJit.PZ_TAG_NUM);
            dst.set(java.lang.foreign.ValueLayout.JAVA_DOUBLE, off + LuaJit.PZ_VAL_DATA_OFF, n.doubleValue());
            return true;
        }
        int ref = refOfSameState(v);
        if (ref > 0) {
            dst.set(java.lang.foreign.ValueLayout.JAVA_BYTE, off + LuaJit.PZ_VAL_TAG_OFF, (byte) LuaJit.PZ_TAG_REF);
            dst.set(java.lang.foreign.ValueLayout.JAVA_LONG, off + LuaJit.PZ_VAL_DATA_OFF, ref);
            return true;
        }
        if (v instanceof String || v instanceof KahluaTable || v instanceof LuaClosure
                || v instanceof Coroutine || v instanceof se.krka.kahlua.vm.JavaFunction) {
            return false;
        }
        int id = bridge.ensureUserdataHandleId(l, v);
        dst.set(java.lang.foreign.ValueLayout.JAVA_BYTE, off + LuaJit.PZ_VAL_TAG_OFF, (byte) LuaJit.PZ_TAG_USERDATA);
        dst.set(java.lang.foreign.ValueLayout.JAVA_LONG, off + LuaJit.PZ_VAL_DATA_OFF, id);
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
     *   <li>{@code >= 1} when mid-dispatch {@code Add}/{@code Remove} mutation occurred; caller resumes
     *       remaining callbacks in Java starting at {@code returnVal - 1}</li>
     * </ul>
     */
    public int triggerBatch(java.util.List<LuaClosure> callbacks, Object[] params, MemorySegment genPtr) {
        int count = callbacks.size();
        if (count == 0 || count > 256) {
            return -1;
        }
        int nargs = params == null ? 0 : params.length;
        if (nargs > 8) {
            return -1;
        }
        LuaClosure[] snap = new LuaClosure[count];
        for (int i = 0; i < count; i++) {
            LuaClosure c = callbacks.get(i);
            if (c == null || c.state != this || c.ref <= 0) {
                return -1;
            }
            snap[i] = c;
        }
        ThreadState ts = TLS.get();
        LuaState prevEntered = enterFast(ts);
        try {
            MemorySegment l = activeOrMainL();
            LuaJit.Scratch sc = ts.scratch;
            // Pack args into local arrays/staging BEFORE writing fnBuf so ensureUserdataHandleId
            // (which may touch sc.buf during classMetatables) cannot clobber staged data.
            int[] fnRefs = new int[count];
            for (int i = 0; i < count; i++) {
                fnRefs[i] = snap[i].ref;
            }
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
                    fnBuf.setAtIndex(java.lang.foreign.ValueLayout.JAVA_INT, i, fnRefs[offset + i]);
                }
                int startGen = genPtr != null ? genPtr.get(java.lang.foreign.ValueLayout.JAVA_INT, 0L) : 0;
                lastJavaThrowable = null;
                int rc = LuaJit.pzTriggerBatch(l, fnBuf, rem, argBuf, nargs,
                        genPtr != null ? genPtr : MemorySegment.NULL, startGen);
                if (rc == 0) {
                    return 0;
                }
                if (rc < 0) {
                    // Mid-dispatch Add/Remove mutation right after callback (offset + (-rc - 1))
                    int ranIdx = offset + (-rc - 1);
                    int nextN = callbacks.contains(snap[ranIdx]) ? ranIdx + 1 : ranIdx;
                    return nextN + 1;
                }
                // rc > 0: Lua error at callback (offset + rc - 1); report error & check mutation
                int ranIdx = offset + rc - 1;
                Object errObj = Marshal.pop(l, this, -1);
                LuaJit.pop(l, 2); // pop errObj + errcap
                LuaFailure failure = traces.captureError(errObj, lastJavaThrowable);
                KahluaThread kt = currentKahluaThread;
                if (kt != null) {
                    kt.reportLuaError(failure.message());
                }
                if (genPtr != null && genPtr.get(java.lang.foreign.ValueLayout.JAVA_INT, 0L) != startGen) {
                    int nextN = callbacks.contains(snap[ranIdx]) ? ranIdx + 1 : ranIdx;
                    return nextN + 1;
                }
                offset = ranIdx + 1;
            }
            return 0;
        } finally {
            exitFast(ts, prevEntered);
        }
    }

    /** Backwards-compatible overload without external mutation counter (for direct unit tests). */
    public boolean triggerBatch(java.util.List<LuaClosure> callbacks, Object[] params) {
        return triggerBatch(callbacks, params, null) == 0;
    }

    /**
     * Priority 6 (LuaBackendClass): Fused rawget(typeTable, key) over metatable chain + void(selfTable) call.
     * Matches {@code KahluaTableImpl.rawget} semantics (walking direct metatables, NOT {@code __index}).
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
            int rc = LuaJit.pzCallRawMethodVoid(l, tt.ref, keyRef, st.ref);
            if (rc == 1) {
                return true;
            }
            if (rc == 2) {
                Object errObj = Marshal.pop(l, this, -1);
                LuaJit.pop(l, 2);
                LuaFailure failure = traces.captureError(errObj, lastJavaThrowable);
                KahluaThread kt = currentKahluaThread;
                if (kt != null) {
                    kt.reportLuaError(failure.message());
                }
                return true;
            }
            return false;
        } finally {
            exitFast(ts, prevEntered);
        }
    }

    /**
     * Priority 6: Fused table-method lookup + void(self) call in 1 FFM crossing.
     * Avoids double {@code tableget} and avoids wrapping the Lua closure into a Java proxy.
     * Returns {@code true} if handled, {@code false} to fall back to Java.
     */
    public boolean callTableMethodVoid(KahluaTable table, String key) {
        return callTableMethodVoid(table, key, table, true);
    }

    /**
     * Priority 6: Fused lookup of {@code lookupTable[key]} + void({@code selfTable}) call.
     * When {@code absentIsNoop} is {@code true} (UIElement {@code tableget}), an absent key
     * returns {@code true} immediately; when {@code false} (LuaBackendClass {@code rawget}),
     * an absent key returns {@code false} so non-{@code __index} metatables fall back safely.
     */
    public boolean callTableMethodVoid(KahluaTable lookupTable, String key, KahluaTable selfTable, boolean absentIsNoop) {
        if (!(lookupTable instanceof KahluaTableImpl lt) || !(selfTable instanceof KahluaTableImpl st)
                || lt.state != this || st.state != this || key == null) {
            return false;
        }
        ThreadState ts = TLS.get();
        LuaState prevEntered = enterFast(ts);
        try {
            MemorySegment l = activeOrMainL();
            int keyRef = tables.pinnedKeyRef(l, key);
            lastJavaThrowable = null;
            int rc = LuaJit.pzCallMethodVoid(l, lt.ref, keyRef, st.ref);
            if (rc == 0) {
                return absentIsNoop;
            }
            if (rc == 1) {
                return true;
            }
            if (rc == 2) {
                Object errObj = Marshal.pop(l, this, -1);
                LuaJit.pop(l, 2); // pop errObj + errcap
                LuaFailure failure = traces.captureError(errObj, lastJavaThrowable);
                KahluaThread kt = currentKahluaThread;
                if (kt != null) {
                    kt.reportLuaError(failure.message());
                }
                return true;
            }
            return false;
        } finally {
            exitFast(ts, prevEntered);
        }
    }

    public Object pcallVoid(Object fn, Object a1, Object a2) {
        if (fn instanceof LuaClosure c && c.state == this) {
            Object fast = tryFastPcallVoidArgs(c, a1, a2);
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
        if (fn instanceof LuaClosure c && c.state == this) {
            Object fast = tryFastPcallVoidArgs(c, a1, a2, a3);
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

    private Object tryFastPcallVoidArgs(LuaClosure c, Object a1, Object a2) {
        ThreadState ts = TLS.get();
        LuaState prev = enterFast(ts);
        try {
            MemorySegment l = activeOrMainL();
            MemorySegment buf = ts.scratch.callArgs;
            if (!packOutboundArg(l, buf, 0L, a1) || !packOutboundArg(l, buf, LuaJit.PZ_VAL_SIZE, a2)) {
                return FAST_PCALL_FALLBACK;
            }
            lastJavaThrowable = null;
            int status = LuaJit.pzPcallVoidArgs(l, c.ref, buf, 2);
            if (status == LuaJit.LUA_OK) return null;
            if (status < 0) return FAST_PCALL_FALLBACK;
            Object errObj = Marshal.pop(l, this, -1);
            LuaJit.pop(l, 2);
            LuaFailure failure = traces.captureError(errObj, lastJavaThrowable);
            return failure.message() != null ? failure.message() : "";
        } finally {
            exitFast(ts, prev);
        }
    }

    private Object tryFastPcallVoidArgs(LuaClosure c, Object a1, Object a2, Object a3) {
        ThreadState ts = TLS.get();
        LuaState prev = enterFast(ts);
        try {
            MemorySegment l = activeOrMainL();
            MemorySegment buf = ts.scratch.callArgs;
            if (!packOutboundArg(l, buf, 0L, a1)
                    || !packOutboundArg(l, buf, LuaJit.PZ_VAL_SIZE, a2)
                    || !packOutboundArg(l, buf, 2L * LuaJit.PZ_VAL_SIZE, a3)) {
                return FAST_PCALL_FALLBACK;
            }
            lastJavaThrowable = null;
            int status = LuaJit.pzPcallVoidArgs(l, c.ref, buf, 3);
            if (status == LuaJit.LUA_OK) return null;
            if (status < 0) return FAST_PCALL_FALLBACK;
            Object errObj = Marshal.pop(l, this, -1);
            LuaJit.pop(l, 2);
            LuaFailure failure = traces.captureError(errObj, lastJavaThrowable);
            return failure.message() != null ? failure.message() : "";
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
        int status = LuaJit.pcall(s.l, nargs, 0, s.base + 1);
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
        if (fn instanceof LuaClosure c && c.state == this) {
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
        if (fn instanceof LuaClosure c && c.state == this) {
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
        if (fn instanceof LuaClosure c && c.state == this) {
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
            if (!packOutboundArg(l, buf, 0L, a1)) return FAST_PCALL_FALLBACK;
            if (nargs >= 2 && !packOutboundArg(l, buf, LuaJit.PZ_VAL_SIZE, a2)) return FAST_PCALL_FALLBACK;
            if (nargs >= 3 && !packOutboundArg(l, buf, 2L * LuaJit.PZ_VAL_SIZE, a3)) return FAST_PCALL_FALLBACK;
            lastJavaThrowable = null;
            int rc = LuaJit.pzPcallBoolArgs(l, c.ref, buf, nargs);
            if (rc == 1) return Boolean.TRUE;
            if (rc == 0) return Boolean.FALSE;
            if (rc == 2) return null;
            if (rc == -2) {
                Object errObj = Marshal.pop(l, this, -1);
                LuaJit.pop(l, 2);
                traces.captureError(errObj, lastJavaThrowable);
                return PCALL_ERROR_MARKER;
            }
            return FAST_PCALL_FALLBACK;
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
        int status = LuaJit.pcall(s.l, nargs, 1, s.base + 1);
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
            status = LuaJit.pcall(s.l, 0, LuaJit.LUA_MULTRET, s.base + 1);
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
            byte[] current = src;
            for (int attempt = 0; attempt < 3; attempt++) {
                int r = LuaJit.loadBuffer(s.l, current, name);
                if (r == LuaJit.LUA_OK) {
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
        if (ts.lockDepth == 0 || lock.isHeldByCurrentThread()) {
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

    /** Logs the first entry of each distinct thread when {@code -Dpzluajit.threadcheck=true} is set. */
    private void checkThreadAccess() {
        if (THREADCHECK && loggedThreads.add(Thread.currentThread().getName())) {
            logThreadCheck();
        }
    }

    private void logThreadCheck() {
        StringBuilder sb = new StringBuilder("pz-luajit: thread takes Lua lock: ").append(Thread.currentThread());
        for (StackTraceElement e : Thread.currentThread().getStackTrace()) {
            sb.append("\n\tat ").append(e);
        }
        AgentLog.log(sb.toString());
    }

    private void checkOpen() {
        if (closed.get()) {
            throw new IllegalStateException("pz-luajit: state closed");
        }
    }
}
