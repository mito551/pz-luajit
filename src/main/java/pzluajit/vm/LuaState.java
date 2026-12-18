package pzluajit.vm;

import pzluajit.agent.AgentLog;
import pzluajit.ffi.LuaJit;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.Coroutine;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.LuaCallFrame;
import se.krka.kahlua.vm.LuaClosure;

import java.lang.foreign.MemorySegment;
import java.lang.ref.Cleaner;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Owner of one native lua_State and single external seam for the Kahlua shadow adapters.
 * Every entry acquires {@link #lock} and restores the Lua stack top via {@link #enter()}.
 */
public final class LuaState implements AutoCloseable {
    private static final boolean THREADCHECK = Boolean.getBoolean("pzluajit.threadcheck");
    private static final long CROSS_STATE_WAIT_MS = 5_000;
    private static final int AUTO_DRAIN_PROXY_BUDGET = 64;
    private static final Cleaner CLEANER = Cleaner.create();
    private static final Map<Long, WeakReference<LuaState>> STATES = new ConcurrentHashMap<>();

    // Thread-local: the verifier thread creates its own environment concurrently with
    // test/game init; a shared CURRENT would hand one thread's table to another state.
    private static final ThreadLocal<LuaState> CURRENT = ThreadLocal.withInitial(() -> null);
    /** Active LuaState currently entered on this thread; fast-path for upcall dispatch without FFM/map lookup. */
    private static final ThreadLocal<LuaState> ENTERED_STATE = new ThreadLocal<>();
    /** Number of LuaState locks currently held by this thread; avoids STATES.values() scan in acquire(). */
    private static final ThreadLocal<int[]> HELD_LOCK_DEPTH = ThreadLocal.withInitial(() -> new int[1]);
    private static LuaState FALLBACK;
    // ponytail: last environment wins; per-thread-group routing if two game environments ever run at once
    private static volatile LuaState PRIMARY;

    public final ReentrantLock lock = new ReentrantLock();
    final CrossHeapRegistry registry = new CrossHeapRegistry(this);
    final LuaTraces traces = new LuaTraces(this);
    final LuaBridge bridge = new LuaBridge(this);

    private MemorySegment L;
    /** Currently executing lua_State* during an upcall (may be a child coroutine); null outside upcalls. */
    MemorySegment activeL;
    /** Root coroutine proxy bound 1:1 to the main lua_State thread (lazily created). */
    private Coroutine rootCoroutine;
    /** Active coroutine proxy during an upcall (root or child); null outside upcalls. */
    Coroutine activeCoroutine;
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private Cleaner.Cleanable cleanable;
    private boolean draining;
    /** Chunk name (without '@') to the ChunkOrigin it was loaded with (42.23 mod attribution). */
    private final ConcurrentHashMap<String, se.krka.kahlua.vm.ChunkOrigin> origins = new ConcurrentHashMap<>();
    private final Set<String> loggedThreads = ConcurrentHashMap.newKeySet();
    Throwable lastJavaThrowable;

    /** The KahluaThread using this state; stock stdlib resolves the thread via frame.getThread(). */
    public se.krka.kahlua.vm.KahluaThread currentKahluaThread;

    /** Static cleanup action holding no reference to {@link LuaState} so GC can reclaim unreachable states. */
    private static final class StateFinalizer implements Runnable {
        private final ReentrantLock lock;
        private final MemorySegment nativeState;
        private final AtomicBoolean closed;

        StateFinalizer(ReentrantLock lock, MemorySegment nativeState, AtomicBoolean closed) {
            this.lock = lock;
            this.nativeState = nativeState;
            this.closed = closed;
        }

        @Override
        public void run() {
            lock.lock();
            try {
                if (closed.compareAndSet(false, true)) {
                    STATES.remove(nativeState.address());
                    LuaJit.close(nativeState);
                }
            } finally {
                lock.unlock();
            }
        }
    }

    /** Scoped entry guard: checks open, logs threadcheck, acquires lock, and always restores Lua stack top. */
    final class LuaFrame implements AutoCloseable {
        final MemorySegment l;
        final int base;
        final LuaState prevEntered;
        final int[] depth;

        LuaFrame(MemorySegment l, int base, LuaState prevEntered, int[] depth) {
            this.l = l;
            this.base = base;
            this.prevEntered = prevEntered;
            this.depth = depth;
        }

        @Override
        public void close() {
            ENTERED_STATE.set(prevEntered);
            try {
                if (!closed.get()) {
                    LuaJit.setTop(l, base);
                }
            } finally {
                depth[0]--;
                lock.unlock();
            }
        }
    }

    LuaFrame enter() {
        return enter(true);
    }

    private LuaFrame enter(boolean drain) {
        checkOpen();
        takeLock();
        int[] depth = HELD_LOCK_DEPTH.get();
        acquire(depth);
        LuaState prevEntered = ENTERED_STATE.get();
        ENTERED_STATE.set(this);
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
            return new LuaFrame(cur, LuaJit.getTop(cur), prevEntered, depth);
        } catch (Throwable t) {
            ENTERED_STATE.set(prevEntered);
            depth[0]--;
            lock.unlock();
            throw t;
        }
    }

    static LuaState stateForUpcall(MemorySegment l) {
        LuaState s = ENTERED_STATE.get();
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

    /** One shared state for early callers (game statistics) that run before any newEnvironment(). */
    public static synchronized LuaState sharedFallback() {
        if (FALLBACK == null) {
            FALLBACK = create();
        }
        CURRENT.set(FALLBACK);
        return FALLBACK;
    }

    static void bindCurrent(LuaState s) {
        CURRENT.set(s);
    }

    public static LuaState current() {
        return CURRENT.get();
    }

    /** Current thread's LuaState, lazily falling back to {@link #sharedFallback()} when unset. */
    public static LuaState currentOrFallback() {
        LuaState s = CURRENT.get();
        if (s == null || (s == FALLBACK && PRIMARY != null && !PRIMARY.isClosed())) {
            // Other game threads (world load) must build tables in the game's environment state,
            // not a private fallback, or the table can't be handed back into Lua.
            s = PRIMARY;
            if (s != null && !s.isClosed()) {
                CURRENT.set(s);
                return s;
            }
            return sharedFallback();
        }
        return s;
    }

    /** Marks the state of the most recent newEnvironment() as the one threads without their own use. */
    public static void setPrimary(LuaState s) {
        PRIMARY = s;
    }

    public static LuaState create() {
        LuaState s = new LuaState();
        s.L = LuaJit.newState();
        if (s.L.address() == 0) {
            throw new OutOfMemoryError("pz-luajit: luaL_newstate returned null");
        }
        LuaJit.openLibs(s.L);
        STATES.put(s.L.address(), new WeakReference<>(s));
        s.cleanable = CLEANER.register(s, new StateFinalizer(s.lock, s.L, s.closed));
        Stats.maybeStart();
        s.bridge.install();
        CURRENT.set(s);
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

    /** Root coroutine proxy bound 1:1 to this state's main LuaJIT thread. */
    public Coroutine rootCoroutine() {
        if (rootCoroutine != null) {
            return rootCoroutine;
        }
        try (LuaFrame f = enter()) {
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

    // ---- Environment & bridge operations ----

    void rebuildEnvironment(KahluaTableImpl scratch) {
        bridge.rebuildEnvironment(scratch);
    }

    public Object tableGet(Object table, Object key) {
        return bridge.tableGet(table, key);
    }

    public void tableSet(Object table, Object key, Object value) {
        bridge.tableSet(table, key, value);
    }

    public KahluaTable classMetatableFor(Class<?> clazz) {
        return bridge.classMetatableFor(clazz);
    }

    // ---- Lua table operations ----

    /** New empty Lua table wrapped as its proxy. */
    public KahluaTableImpl newTable() {
        try (LuaFrame f = enter()) {
            LuaJit.createTable(f.l, 0, 0);
            return (KahluaTableImpl) registry.wrapAt(f.l, -1);
        }
    }

    /** The state's global table wrapped as its proxy. */
    public KahluaTableImpl globals() {
        try (LuaFrame f = enter()) {
            LuaJit.pushValue(f.l, LuaJit.LUA_GLOBALSINDEX);
            return (KahluaTableImpl) registry.wrapAt(f.l, -1);
        }
    }

    /** Allocates a Lua table for a Map-constructed KahluaTableImpl, registers 1:1 proxy identity, and copies entries. */
    public void initTableFromMap(KahluaTableImpl table, Map<Object, Object> m) {
        try (LuaFrame f = enter()) {
            registry.bindNewTable(f.l, table);
            if (m != null) {
                for (Map.Entry<Object, Object> e : m.entrySet()) {
                    tableRawSet(table, e.getKey(), e.getValue());
                }
            }
        }
    }

    public int tableSize(KahluaTableImpl table) {
        try (LuaFrame f = enter()) {
            LuaJit.rawGetI(f.l, LuaJit.LUA_REGISTRYINDEX, table.ref);
            int n = 0;
            LuaJit.pushNil(f.l);
            while (LuaJit.next(f.l, -2)) {
                n++;
                LuaJit.pop(f.l, 1);
            }
            return n;
        }
    }

    public boolean tableIsEmpty(KahluaTableImpl table) {
        try (LuaFrame f = enter()) {
            LuaJit.rawGetI(f.l, LuaJit.LUA_REGISTRYINDEX, table.ref);
            LuaJit.pushNil(f.l);
            return !LuaJit.next(f.l, -2);
        }
    }

    public void tableRawSet(KahluaTableImpl table, Object key, Object value) {
        if (key == null) throw new IllegalArgumentException("pz-luajit: nil key");
        if (key instanceof Double d && d.isNaN()) throw new IllegalArgumentException("pz-luajit: NaN key");
        try (LuaFrame f = enter()) {
            LuaJit.rawGetI(f.l, LuaJit.LUA_REGISTRYINDEX, table.ref);
            Marshal.push(f.l, this, key);
            Marshal.push(f.l, this, value);
            LuaJit.rawSet(f.l, -3);
            bridge.invalidateClassMetatablesIf(table);
        }
    }

    public void tableRawSetInt(KahluaTableImpl table, int key, Object value) {
        try (LuaFrame f = enter()) {
            LuaJit.rawGetI(f.l, LuaJit.LUA_REGISTRYINDEX, table.ref);
            Marshal.push(f.l, this, value);
            LuaJit.rawSetI(f.l, -2, key);
            bridge.invalidateClassMetatablesIf(table);
        }
    }

    public Object tableRawGet(KahluaTableImpl table, Object key) {
        try (LuaFrame f = enter()) {
            LuaJit.rawGetI(f.l, LuaJit.LUA_REGISTRYINDEX, table.ref);
            Marshal.push(f.l, this, key);
            LuaJit.rawGet(f.l, -2);
            return Marshal.pop(f.l, this, -1);
        }
    }

    /**
     * KahluaTableImpl.rawget with metatable-chain fallback in a single lock entry,
     * walking metatables on the Lua stack without wrapping intermediate metatables as proxies.
     */
    public Object tableRawGetWithMetatable(KahluaTableImpl table, Object key) {
        try (LuaFrame f = enter()) {
            MemorySegment l = f.l;
            LuaJit.rawGetI(l, LuaJit.LUA_REGISTRYINDEX, table.ref);   // [t]
            Marshal.push(l, this, key);                                // [t, k]
            LuaJit.rawGet(l, -2);                                      // [t, v]
            int vt = LuaJit.type(l, -1);
            if (vt != LuaJit.LUA_TNIL && vt != LuaJit.LUA_TNONE) {
                return Marshal.pop(l, this, -1);
            }
            LuaJit.pop(l, 1);                                          // [t]
            if (!LuaJit.getMetatable(l, -1)) {                         // [t, mt?]
                return null;
            }
            Object foreign = bridge.foreignObjectAt(l, -1);
            if (foreign instanceof KahluaTable fmt) {
                return fmt.rawget(key);
            }
            LuaJit.replace(l, -2);                                     // [mt]
            Marshal.push(l, this, key);                                // [mt, k]
            int keyIdx = f.base + 2;
            for (int hops = 0; hops < 100; hops++) {
                LuaJit.pushValue(l, keyIdx);                           // [cur, k, k]
                LuaJit.rawGet(l, -3);                                  // [cur, k, v]
                vt = LuaJit.type(l, -1);
                if (vt != LuaJit.LUA_TNIL && vt != LuaJit.LUA_TNONE) {
                    return Marshal.pop(l, this, -1);
                }
                LuaJit.pop(l, 1);                                      // [cur, k]
                if (!LuaJit.getMetatable(l, f.base + 1)) {             // [cur, k, nextMt?]
                    return null;
                }
                foreign = bridge.foreignObjectAt(l, -1);
                if (foreign instanceof KahluaTable fmt) {
                    return fmt.rawget(key);
                }
                LuaJit.replace(l, f.base + 1);                         // [nextMt, k]
            }
            return null;
        }
    }

    /** Integer-key rawget with metatable-chain fallback, avoiding Double boxing. */
    public Object tableRawGetIntWithMetatable(KahluaTableImpl table, int key) {
        try (LuaFrame f = enter()) {
            MemorySegment l = f.l;
            LuaJit.rawGetI(l, LuaJit.LUA_REGISTRYINDEX, table.ref);   // [t]
            LuaJit.rawGetI(l, -1, key);                                // [t, v]
            int vt = LuaJit.type(l, -1);
            if (vt != LuaJit.LUA_TNIL && vt != LuaJit.LUA_TNONE) {
                return Marshal.pop(l, this, -1);
            }
            LuaJit.pop(l, 1);                                          // [t]
            for (int hops = 0; hops < 100; hops++) {
                if (!LuaJit.getMetatable(l, -1)) {                     // [cur, mt?]
                    return null;
                }
                Object foreign = bridge.foreignObjectAt(l, -1);
                if (foreign instanceof KahluaTable fmt) {
                    return fmt.rawget(key);
                }
                LuaJit.replace(l, -2);                                 // [mt]
                LuaJit.rawGetI(l, -1, key);                            // [mt, v]
                vt = LuaJit.type(l, -1);
                if (vt != LuaJit.LUA_TNIL && vt != LuaJit.LUA_TNONE) {
                    return Marshal.pop(l, this, -1);
                }
                LuaJit.pop(l, 1);                                      // [mt]
            }
            return null;
        }
    }

    /** The table's real Lua metatable (Lua-side setmetatable included), or null. */
    public KahluaTable tableGetMetatable(KahluaTableImpl table) {
        try (LuaFrame f = enter()) {
            LuaJit.rawGetI(f.l, LuaJit.LUA_REGISTRYINDEX, table.ref);
            if (!LuaJit.getMetatable(f.l, -1)) return null;
            return (KahluaTable) Marshal.pop(f.l, this, -1);
        }
    }

    public void tableSetMetatable(KahluaTableImpl table, KahluaTable mt) {
        try (LuaFrame f = enter()) {
            LuaJit.rawGetI(f.l, LuaJit.LUA_REGISTRYINDEX, table.ref);
            if (mt == null) LuaJit.pushNil(f.l); else Marshal.push(f.l, this, mt);
            LuaJit.setMetatable(f.l, -2);
        }
    }

    public List<Object> tableKeySnapshot(KahluaTableImpl table) {
        try (LuaFrame f = enter()) {
            LuaJit.rawGetI(f.l, LuaJit.LUA_REGISTRYINDEX, table.ref);
            List<Object> keys = new ArrayList<>();
            LuaJit.pushNil(f.l);
            while (LuaJit.next(f.l, -2)) {
                keys.add(Marshal.pop(f.l, this, -2));
                LuaJit.pop(f.l, 1);
            }
            return keys;
        }
    }

    public void tableWipe(KahluaTableImpl table) {
        try (LuaFrame f = enter()) {
            bridge.tableClear(f.l, table.ref);
            bridge.invalidateClassMetatablesIf(table);
        }
    }

    // ---- Execution & traces ----

    /** Protected call returning Kahlua's shape: {true, results...} or {false, message, luaTrace, cause}. */
    public Object[] pcall(Object fn, Object... args) {
        if (args == null) {
            args = new Object[0]; // stock LuaCaller passes null varargs for no-arg calls
        }
        try (LuaFrame f = enter()) {
            lastJavaThrowable = null;
            bridge.pushErrcap(f.l);
            Marshal.push(f.l, this, fn);
            for (Object a : args) {
                Marshal.push(f.l, this, a);
            }
            int status = LuaJit.pcall(f.l, args.length, LuaJit.LUA_MULTRET, f.base + 1);
            if (status != LuaJit.LUA_OK) {
                Object errObj = Marshal.pop(f.l, this, f.base + 2);
                LuaFailure failure = traces.captureError(errObj, lastJavaThrowable);
                return new Object[]{Boolean.FALSE, failure.message(), failure.trace(), failure.cause()};
            }
            int n = LuaJit.getTop(f.l) - (f.base + 1);
            Object[] out = new Object[n + 1];
            out[0] = Boolean.TRUE;
            for (int i = 0; i < n; i++) {
                out[i + 1] = Marshal.pop(f.l, this, f.base + 2 + i);
            }
            return out;
        }
    }

    /** Zero-allocation protected call discarding results; returns null on success or the error object on failure. */
    public Object pcallVoid(Object fn) {
        try (LuaFrame f = enter()) {
            lastJavaThrowable = null;
            bridge.pushErrcap(f.l);
            Marshal.push(f.l, this, fn);
            return finishPcallVoid(f, 0);
        }
    }

    public Object pcallVoid(Object fn, Object a1) {
        try (LuaFrame f = enter()) {
            lastJavaThrowable = null;
            bridge.pushErrcap(f.l);
            Marshal.push(f.l, this, fn);
            Marshal.push(f.l, this, a1);
            return finishPcallVoid(f, 1);
        }
    }

    public Object pcallVoid(Object fn, Object a1, Object a2) {
        try (LuaFrame f = enter()) {
            lastJavaThrowable = null;
            bridge.pushErrcap(f.l);
            Marshal.push(f.l, this, fn);
            Marshal.push(f.l, this, a1);
            Marshal.push(f.l, this, a2);
            return finishPcallVoid(f, 2);
        }
    }

    public Object pcallVoid(Object fn, Object a1, Object a2, Object a3) {
        try (LuaFrame f = enter()) {
            lastJavaThrowable = null;
            bridge.pushErrcap(f.l);
            Marshal.push(f.l, this, fn);
            Marshal.push(f.l, this, a1);
            Marshal.push(f.l, this, a2);
            Marshal.push(f.l, this, a3);
            return finishPcallVoid(f, 3);
        }
    }

    public Object pcallVoid(Object fn, Object[] args) {
        try (LuaFrame f = enter()) {
            lastJavaThrowable = null;
            bridge.pushErrcap(f.l);
            Marshal.push(f.l, this, fn);
            int nargs = args == null ? 0 : args.length;
            for (int i = 0; i < nargs; i++) {
                Marshal.push(f.l, this, args[i]);
            }
            return finishPcallVoid(f, nargs);
        }
    }

    private Object finishPcallVoid(LuaFrame f, int nargs) {
        int status = LuaJit.pcall(f.l, nargs, 0, f.base + 1);
        if (status == LuaJit.LUA_OK) {
            return null;
        }
        Object errObj = Marshal.pop(f.l, this, f.base + 2);
        LuaFailure failure = traces.captureError(errObj, lastJavaThrowable);
        return failure.message() != null ? failure.message() : "";
    }

    /** Sentinel returned by pcallBooleanRaw on error (caller logs via countError). */
    public static final Object PCALL_ERROR_MARKER = new Object();

    public Object pcallBooleanRaw(Object fn, Object a1) {
        try (LuaFrame f = enter()) {
            lastJavaThrowable = null;
            bridge.pushErrcap(f.l);
            Marshal.push(f.l, this, fn);
            Marshal.push(f.l, this, a1);
            return finishPcallBoolean(f, 1);
        }
    }

    public Object pcallBooleanRaw(Object fn, Object a1, Object a2) {
        try (LuaFrame f = enter()) {
            lastJavaThrowable = null;
            bridge.pushErrcap(f.l);
            Marshal.push(f.l, this, fn);
            Marshal.push(f.l, this, a1);
            Marshal.push(f.l, this, a2);
            return finishPcallBoolean(f, 2);
        }
    }

    public Object pcallBooleanRaw(Object fn, Object a1, Object a2, Object a3) {
        try (LuaFrame f = enter()) {
            lastJavaThrowable = null;
            bridge.pushErrcap(f.l);
            Marshal.push(f.l, this, fn);
            Marshal.push(f.l, this, a1);
            Marshal.push(f.l, this, a2);
            Marshal.push(f.l, this, a3);
            return finishPcallBoolean(f, 3);
        }
    }

    public Object pcallBooleanRaw(Object fn, Object[] args) {
        try (LuaFrame f = enter()) {
            lastJavaThrowable = null;
            bridge.pushErrcap(f.l);
            Marshal.push(f.l, this, fn);
            int nargs = args == null ? 0 : args.length;
            for (int i = 0; i < nargs; i++) {
                Marshal.push(f.l, this, args[i]);
            }
            return finishPcallBoolean(f, nargs);
        }
    }

    private Object finishPcallBoolean(LuaFrame f, int nargs) {
        int status = LuaJit.pcall(f.l, nargs, 1, f.base + 1);
        if (status != LuaJit.LUA_OK) {
            Object errObj = Marshal.pop(f.l, this, f.base + 2);
            traces.captureError(errObj, lastJavaThrowable);
            return PCALL_ERROR_MARKER;
        }
        return LuaJit.type(f.l, f.base + 2) == LuaJit.LUA_TBOOLEAN
                ? LuaJit.toBoolean(f.l, f.base + 2) : null;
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
        try (LuaFrame f = enter()) {
            int n = runChunk(f, chunkName, src);
            Object[] out = new Object[n];
            for (int i = 0; i < n; i++) {
                out[i] = Marshal.pop(f.l, this, f.base + 2 + i);
            }
            return out;
        }
    }

    public byte[][] doStringRaw(String chunkName, byte[] src) throws LuaException {
        try (LuaFrame f = enter()) {
            int n = runChunk(f, chunkName, src);
            byte[][] results = new byte[n][];
            for (int i = 0; i < n; i++) {
                results[i] = LuaJit.toLStringBytes(f.l, f.base + 2 + i);
            }
            return results;
        }
    }

    /** Loads and runs src under errcap; returns the result count (results start at f.base + 2). */
    private int runChunk(LuaFrame f, String chunkName, byte[] src) {
        lastJavaThrowable = null;
        bridge.pushErrcap(f.l);
        int status = LuaJit.loadBuffer(f.l, src, "@" + chunkName);
        if (status == LuaJit.LUA_OK) {
            status = LuaJit.pcall(f.l, 0, LuaJit.LUA_MULTRET, f.base + 1);
        }
        if (status != LuaJit.LUA_OK) {
            Object errObj = Marshal.pop(f.l, this, f.base + 2);
            LuaFailure failure = traces.captureError(errObj, lastJavaThrowable);
            throw new LuaException(failure.message(), failure.trace());
        }
        return LuaJit.getTop(f.l) - (f.base + 1);
    }

    /** Origin registered for a chunk name, or null. */
    public se.krka.kahlua.vm.ChunkOrigin originOf(String chunkName) {
        return chunkName == null ? null : origins.get(chunkName);
    }

    /**
     * Registers origin under the chunk name and returns the name to load with. Short names
     * collide across mods, so a different origin on a taken name falls back to its full path
     * or a disambiguated key; omitted chunk names (e.g. Lua {@code loadstring(src)}) still
     * carry the caller's origin.
     */
    private String registerOrigin(String chunkName, se.krka.kahlua.vm.ChunkOrigin origin) {
        if (origin == null || origin.equals(se.krka.kahlua.vm.ChunkOrigin.NONE)) {
            return chunkName;
        }
        String key = chunkName;
        if (key == null) {
            key = origin.filename() != null ? origin.filename()
                    : (origin.file() != null ? origin.file() : "stdin");
        }
        se.krka.kahlua.vm.ChunkOrigin prev = origins.putIfAbsent(key, origin);
        if (prev == null || prev.equals(origin)) {
            return key;
        }
        String alt = origin.filename();
        if (alt != null && !alt.equals(key)) {
            se.krka.kahlua.vm.ChunkOrigin prevAlt = origins.putIfAbsent(alt, origin);
            if (prevAlt == null || prevAlt.equals(origin)) {
                return alt;
            }
        }
        String prefix = origin.modId() != null ? origin.modId() + ":" : "";
        for (int n = 1; ; n++) {
            String unique = prefix + key + "#" + n;
            se.krka.kahlua.vm.ChunkOrigin existing = origins.putIfAbsent(unique, origin);
            if (existing == null || existing.equals(origin)) {
                return unique;
            }
        }
    }

    public LuaClosure loadAndWrap(byte[] src, String chunkName, KahluaTable env,
            se.krka.kahlua.vm.ChunkOrigin origin) {
        return loadAndWrap(src, registerOrigin(chunkName, origin), env);
    }

    /** Loads a chunk with lua_setfenv onto env and returns the proxy closure. */
    public LuaClosure loadAndWrap(byte[] src, String chunkName, KahluaTable env) {
        if (src.length > 0 && src[0] == 0x1B) {
            throw new RuntimeException("bytecode not supported");
        }
        try (LuaFrame f = enter()) {
            String name = "@" + chunkName;
            byte[] current = src;
            for (int attempt = 0; attempt < 3; attempt++) {
                int r = LuaJit.loadBuffer(f.l, current, name);
                if (r == LuaJit.LUA_OK) {
                    Marshal.push(f.l, this, env);
                    LuaJit.setFenv(f.l, -2);
                    return (LuaClosure) registry.wrapAt(f.l, -1);
                }
                String message = LuaJit.toUtf8String(f.l, -1);
                if (message == null) {
                    message = "pz-luajit: load error";
                }
                LuaJit.setTop(f.l, f.base);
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
        try (LuaFrame f = enter()) {
            Marshal.push(f.l, this, v);
            LuaJit.setField(f.l, LuaJit.LUA_GLOBALSINDEX, name);
        }
    }

    /** Releases every handle whose userdata ran __gc and every dead proxy since the last drain. */
    public int drainReleases() {
        try (LuaFrame ignored = enter(false)) {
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
    private void acquire(int[] depth) {
        if (lock.isHeldByCurrentThread() || depth[0] == 0) {
            lock.lock();
            depth[0]++;
            return;
        }
        try {
            if (lock.tryLock(CROSS_STATE_WAIT_MS, TimeUnit.MILLISECONDS)) {
                depth[0]++;
                return;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        throw new IllegalStateException("pz-luajit: timed out reaching a table of another Lua state"
                + " (another thread holds that state and may be waiting on this one)");
    }

    private void takeLock() {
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
