package pzluajit.vm;

import pzluajit.ffi.LuaJit;
import se.krka.kahlua.vm.JavaFunction;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.KahluaTableIterator;
import se.krka.kahlua.vm.LuaCallFrame;
import se.krka.kahlua.vm.LuaClosure;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.locks.ReentrantLock;

import se.krka.kahlua.j2se.KahluaTableImpl;

/** Owner of one native lua_State. Every entry takes {@link #lock}; one thread at a time. */
public final class LuaState implements AutoCloseable {
    private static final boolean THREADCHECK = Boolean.getBoolean("pzluajit.threadcheck");

    private static final Linker LINKER = Linker.nativeLinker();
    private static final Map<Long, LuaState> STATES = new ConcurrentHashMap<>();
    private static final MethodHandle DISPATCH_MH;
    private static final MethodHandle GC_MH;
    private static final MethodHandle CLASSIDX_MH;
    private static final MethodHandle CLASSSET_MH;
    private static final MethodHandle FZIDX_MH;
    private static final MethodHandle FZSET_MH;

    static {
        try {
            MethodHandles.Lookup lookup = MethodHandles.lookup();
            DISPATCH_MH = lookup.findStatic(LuaState.class, "upcallDispatch",
                    MethodType.methodType(int.class, MemorySegment.class));
            GC_MH = lookup.findStatic(LuaState.class, "upcallGc",
                    MethodType.methodType(int.class, MemorySegment.class));
            CLASSIDX_MH = lookup.findStatic(LuaState.class, "upcallClassIndex",
                    MethodType.methodType(int.class, MemorySegment.class));
            CLASSSET_MH = lookup.findStatic(LuaState.class, "upcallClassSet",
                    MethodType.methodType(int.class, MemorySegment.class));
            FZIDX_MH = lookup.findStatic(LuaState.class, "upcallFzIdx",
                    MethodType.methodType(int.class, MemorySegment.class));
            FZSET_MH = lookup.findStatic(LuaState.class, "upcallFzSet",
                    MethodType.methodType(int.class, MemorySegment.class));
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    public final ReentrantLock lock = new ReentrantLock();
    private final Handles handles = new Handles();
    private MemorySegment L;
    private boolean closed;

    public boolean isClosed() { return closed; }
    private final Set<String> loggedThreads = ConcurrentHashMap.newKeySet();
    Throwable lastJavaThrowable;
    int wrapRef;
    int wfRef;
    int jfidsRef;
    int udwRef;
    int mtRef;
    int fwdRef;
    int protofnRef;
    public int tablegetRef;
    public int tablesetRef;
    int rebuildRef;
    int slotRef;
    public int errcapRef;
    public int snapshotRef;
    public int tostrRef;
    public int fztdRef;
    public int fzRef;
    public int fznewRef;
    public int fznextRef;
    /** The KahluaThread using this state; stock stdlib resolves the thread via frame.getThread(). */
    public se.krka.kahlua.vm.KahluaThread currentKahluaThread;

    /** errcap frames of the most recent pcall failure (innermost first, index 1). */
    public KahluaTableImpl lastTraceFrames;
    /** Innermost Lua frame of the most recent pcall failure. */
    public se.krka.kahlua.vm.LuaCallFrame lastSnapshotFrame;

    /** The exposer's __classmetatables table (set by Libs.install) and per-class cache. */
    public KahluaTableImpl classCmTable;
    int classMtGen;
    final Map<Class<?>, Object[]> classMtCache = new ConcurrentHashMap<>();

    // Proxy registry. Everything under lock except proxyReleaseQueue (Cleaner thread).
    int proxyCounter;
    final ArrayList<Integer> proxyFreeIds = new ArrayList<>();
    final ArrayList<WeakReference<Object>> proxyById = new ArrayList<>();
    final Queue<int[]> proxyReleaseQueue = new ConcurrentLinkedQueue<>();

    // Thread-local: the verifier thread creates its own environment concurrently with
    // test/game init; a shared CURRENT would hand one thread's table to another state.
    private static final ThreadLocal<LuaState> CURRENT = ThreadLocal.withInitial(() -> null);

    /** The state of the most recent create(); stock load tag-2 nesting uses it. */
    private static LuaState FALLBACK;

    /** One shared state for early callers (game statistics) that run before any newEnvironment(). */
    public static synchronized LuaState sharedFallback() {
        if (FALLBACK == null) {
            FALLBACK = create();
        }
        CURRENT.set(FALLBACK);
        return FALLBACK;
    }

    public static LuaState current() {
        return CURRENT.get();
    }

    public static LuaState create() {
        LuaState s = new LuaState();
        s.L = LuaJit.callPtr(LuaJit.luaL_newstate);
        if (s.L.address() == 0) {
            throw new OutOfMemoryError("pz-luajit: luaL_newstate returned null");
        }
        LuaJit.callVoid(LuaJit.luaL_openlibs, s.L);
        STATES.put(s.L.address(), s);
        Stats.maybeStart();
        s.installBridge();
        CURRENT.set(s);
        return s;
    }

    /** Runs bridge.lua, passing the upcall stubs, and refs its tables into the registry. */
    private void installBridge() {
        byte[] src;
        try (var in = LuaState.class.getResourceAsStream("/pzluajit/bridge.lua")) {
            if (in == null) {
                throw new IllegalStateException("pz-luajit: bridge.lua not on classpath");
            }
            src = in.readAllBytes();
        } catch (Exception e) {
            if (e instanceof IllegalStateException ise) {
                throw ise;
            }
            throw new IllegalStateException("pz-luajit: cannot read bridge.lua", e);
        }
        // Global-arena stubs: two per state, and they must outlive lua_close's final __gc sweep.
        MemorySegment dispatchFn = LINKER.upcallStub(DISPATCH_MH,
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS), Arena.global());
        MemorySegment gcFn = LINKER.upcallStub(GC_MH,
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS), Arena.global());
        MemorySegment classIdxFn = LINKER.upcallStub(CLASSIDX_MH,
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS), Arena.global());
        MemorySegment classSetFn = LINKER.upcallStub(CLASSSET_MH,
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS), Arena.global());
        MemorySegment fzIdxFn = LINKER.upcallStub(FZIDX_MH,
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS), Arena.global());
        MemorySegment fzSetFn = LINKER.upcallStub(FZSET_MH,
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS), Arena.global());
        lock.lock();
        try (Arena arena = Arena.ofConfined()) {
            int base = gettop();
            MemorySegment name = cstr(arena, "@bridge.lua".getBytes(StandardCharsets.UTF_8));
            MemorySegment source = cstr(arena, src);
            int status = LuaJit.callInt(LuaJit.luaL_loadbuffer, L, source, (long) src.length, name);
            if (status != LuaJit.LUA_OK) {
                throw new IllegalStateException("pz-luajit: bridge.lua failed to load");
            }
            LuaJit.callVoid(LuaJit.lua_pushnumber, L, (double) L.address());
            LuaJit.callVoid(LuaJit.lua_pushcclosure, L, dispatchFn, 1);
            LuaJit.callVoid(LuaJit.lua_pushnumber, L, (double) L.address());
            LuaJit.callVoid(LuaJit.lua_pushcclosure, L, gcFn, 1);
            status = LuaJit.callInt(LuaJit.lua_pcall, L, 2, 1, 0);
            if (status != LuaJit.LUA_OK) {
                byte[] msg = tolstringBytes(arena, -1);
                throw new IllegalStateException("pz-luajit: bridge.lua failed: "
                        + (msg != null ? new String(msg, StandardCharsets.UTF_8) : "?"));
            }
            int bridgeRef = refTop(); // the returned table B
            LuaJit.callVoid(LuaJit.lua_rawgeti, L, LuaJit.LUA_REGISTRYINDEX, bridgeRef);
            int bIdx = base + 1;
            wrapRef = refMember(bIdx, "wrap");
            wfRef = refMember(bIdx, "wf");
            jfidsRef = refMember(bIdx, "jfids");
            udwRef = refMember(bIdx, "udw");
            mtRef = refMember(bIdx, "defaultMt");
            fwdRef = refMember(bIdx, "fwd");
            protofnRef = refMember(bIdx, "protofn");
            tablegetRef = refMember(bIdx, "tableget");
            tablesetRef = refMember(bIdx, "tableset");
            rebuildRef = refMember(bIdx, "rebuild");
            slotRef = refMember(bIdx, "slot");
            errcapRef = refMember(bIdx, "errcap");
            snapshotRef = refMember(bIdx, "snapshot");
            tostrRef = refMember(bIdx, "tostr");
            fztdRef = refMember(bIdx, "ftd");
            fzRef = refMember(bIdx, "fz");
            fznewRef = refMember(bIdx, "fznew");
            // Attach the Java-side class-metatable dispatchers to defaultMt; the Lua
            // __index/__newindex wrappers in bridge.lua call them through mt.classidx/mt.classset.
            LuaJit.callVoid(LuaJit.lua_rawgeti, L, LuaJit.LUA_REGISTRYINDEX, mtRef);
            LuaJit.callVoid(LuaJit.lua_pushnumber, L, (double) L.address());
            LuaJit.callVoid(LuaJit.lua_pushcclosure, L, classIdxFn, 1);
            try (Arena a2 = Arena.ofConfined()) {
                LuaJit.callVoid(LuaJit.lua_setfield, L, -2, cstr(a2, "classidx".getBytes(StandardCharsets.UTF_8)));
                LuaJit.callVoid(LuaJit.lua_pushnumber, L, (double) L.address());
                LuaJit.callVoid(LuaJit.lua_pushcclosure, L, classSetFn, 1);
                LuaJit.callVoid(LuaJit.lua_setfield, L, -2, cstr(a2, "classset".getBytes(StandardCharsets.UTF_8)));
            }
            // Attach the foreign-table dispatchers to the bridge's fz template.
            LuaJit.callVoid(LuaJit.lua_rawgeti, L, LuaJit.LUA_REGISTRYINDEX, fzRef);
            LuaJit.callVoid(LuaJit.lua_pushnumber, L, (double) L.address());
            LuaJit.callVoid(LuaJit.lua_pushcclosure, L, fzIdxFn, 1);
            try (Arena a3 = Arena.ofConfined()) {
                LuaJit.callVoid(LuaJit.lua_setfield, L, -2, cstr(a3, "fzidx".getBytes(StandardCharsets.UTF_8)));
                LuaJit.callVoid(LuaJit.lua_pushnumber, L, (double) L.address());
                LuaJit.callVoid(LuaJit.lua_pushcclosure, L, fzSetFn, 1);
                LuaJit.callVoid(LuaJit.lua_setfield, L, -2, cstr(a3, "fzset".getBytes(StandardCharsets.UTF_8)));
            }
            LuaJit.lua_settop_ptr(L, -2); // pop fz template
            // fznext: snapshots a foreign table's iterator keys into a Lua table for pairs().
            JavaFunction fznext = (frame, nargs) -> {
                Object t = frame.get(0);
                KahluaTableIterator it = ((KahluaTable) t).iterator();
                LuaJit.callVoid(LuaJit.lua_createtable, L, 0, 0);
                int i = 0;
                while (it != null && it.advance()) {
                    Marshal.push(L, this, it.getKey());
                    LuaJit.callVoid(LuaJit.lua_rawseti, L, -2, ++i);
                }
                return 1;
            };
            Marshal.pushJavaFunction(L, this, fznext);
            fznextRef = refTop();
            settop(base);
        } finally {
            lock.unlock();
        }
    }

    /** Refs the value on top of the stack and pops it. */
    private int refTop() {
        return LuaJit.callInt(LuaJit.luaL_ref, L, LuaJit.LUA_REGISTRYINDEX);
    }

    private int refMember(int tableIdx, String name) {
        try (Arena arena = Arena.ofConfined()) {
            byte[] bytes = name.getBytes(StandardCharsets.UTF_8);
            LuaJit.callVoid(LuaJit.lua_pushlstring, L,
                    arena.allocateFrom(ValueLayout.JAVA_BYTE, bytes), (long) bytes.length);
            LuaJit.callVoid(LuaJit.lua_rawget, L, tableIdx);
            return refTop();
        }
    }

    public MemorySegment L() {
        checkOpen();
        return L;
    }

    public Handles handles() {
        return handles;
    }

    /** New empty Lua table wrapped as its proxy. */
    public KahluaTableImpl newTable() {
        checkOpen();
        lock.lock();
        try {
            LuaJit.callVoid(LuaJit.lua_createtable, L, 0, 0);
            KahluaTableImpl t = (KahluaTableImpl) Proxies.wrapAt(L, this, -1);
            settop(gettop() - 1);
            return t;
        } finally {
            lock.unlock();
        }
    }

    /** The state's global table wrapped as its proxy. */
    public KahluaTableImpl globals() {
        checkOpen();
        lock.lock();
        try {
            LuaJit.callVoid(LuaJit.lua_pushvalue, L, LuaJit.LUA_GLOBALSINDEX);
            KahluaTableImpl t = (KahluaTableImpl) Proxies.wrapAt(L, this, -1);
            settop(gettop() - 1);
            return t;
        } finally {
            lock.unlock();
        }
    }

    /** Pushes a new empty Lua table. Caller holds the lock. */
    public void luaNewTable() {
        LuaJit.callVoid(LuaJit.lua_createtable, L, 0, 0);
    }

    // Proxy id management; callers hold the lock.
    public int proxyNewId() {
        if (!proxyFreeIds.isEmpty()) {
            return proxyFreeIds.remove(proxyFreeIds.size() - 1);
        }
        return proxyCounter++;
    }

    public WeakReference<Object> proxyByIdGet(int id) {
        padProxyList(id);
        return proxyById.get(id);
    }

    public void proxyByIdSet(int id, WeakReference<Object> wr) {
        padProxyList(id);
        proxyById.set(id, wr);
    }

    private void padProxyList(int id) {
        while (proxyById.size() <= id) {
            proxyById.add(null);
        }
    }

    /** Protected call returning Kahlua's shape: {true, results...} or {false, message, luaTrace, cause}. */
    public Object[] pcall(Object fn, Object... args) {
        if (args == null) {
            args = new Object[0]; // stock LuaCaller passes null varargs for no-arg calls
        }
        checkOpen();
        takeLock();
        lock.lock();
        try {
            lastJavaThrowable = null;
            int base = gettop();
            // errcap message handler sits below the function: [errcap, fn, args...]
            LuaJit.callVoid(LuaJit.lua_rawgeti, L, LuaJit.LUA_REGISTRYINDEX, errcapRef);
            Marshal.push(L, this, fn);
            for (Object a : args) {
                Marshal.push(L, this, a);
            }
            int status = LuaJit.callInt(LuaJit.lua_pcall, L, args.length, LuaJit.LUA_MULTRET, base + 1);
            if (status != LuaJit.LUA_OK) {
                Object errObj = Marshal.pop(L, this, base + 2);
                String message;
                String trace = null;
                if (errObj instanceof KahluaTableImpl frames) {
                    lastTraceFrames = frames;
                    lastSnapshotFrame = snapshotFrame(frames, 1);
                    trace = traceFrom(frames);
                    Object msgObj = frames.rawget("msg");
                    if (msgObj instanceof String s) {
                        message = s;
                    } else {
                        message = String.valueOf(bridgeCall(tostrRef, msgObj));
                    }
                } else {
                    message = errObj instanceof String s ? s : String.valueOf(errObj);
                }
                Throwable cause = lastJavaThrowable;
                settop(base);
                return new Object[]{Boolean.FALSE, message, trace, cause};
            }
            int n = gettop() - (base + 1);
            Object[] out = new Object[n + 1];
            out[0] = Boolean.TRUE;
            for (int i = 0; i < n; i++) {
                out[i + 1] = Marshal.pop(L, this, base + 2 + i);
            }
            settop(base);
            return out;
        } finally {
            lock.unlock();
        }
    }

    /** Kahlua line-format trace from errcap frames: "at <name>:<line>" per frame, innermost first. */
    public static String traceFrom(KahluaTableImpl frames) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= frames.size(); i++) {
            Object v = frames.rawget(i);
            if (!(v instanceof KahluaTableImpl t)) {
                break;
            }
            Object what = t.rawget("what");
            sb.append("at ");
            if ("C".equals(what)) {
                Object name = t.rawget("name");
                sb.append(name instanceof String s && !s.isEmpty() ? s : "C function");
            } else {
                Object name = t.rawget("name");
                Object shortSrc = t.rawget("short");
                String file = shortSrc instanceof String s
                        ? (s.startsWith("@") ? s.substring(1) : s)
                        : "?";
                Object line = t.rawget("line");
                if (name instanceof String s && !s.isEmpty()) {
                    sb.append(s).append(':').append(line instanceof Double d ? d.intValue() : 0);
                } else {
                    sb.append(file).append(':').append(line instanceof Double d ? d.intValue() : 0);
                }
            }
            sb.append('\n');
        }
        return sb.toString();
    }

    /** Builds the snapshot LuaCallFrame for errcap/snapshot frame table at index i (1 = innermost). */
    public se.krka.kahlua.vm.LuaCallFrame snapshotFrame(KahluaTableImpl frames, int i) {
        Object v = frames.rawget(i);
        if (!(v instanceof KahluaTableImpl t)) {
            return null;
        }
        Object what = t.rawget("what");
        if ("C".equals(what)) {
            return null;
        }
        Object func = t.rawget("func");
        se.krka.kahlua.vm.LuaClosure closure = func instanceof se.krka.kahlua.vm.LuaClosure c
                ? snapshotClosure(t, c)
                : null;
        String[] names = arrayOfStrings(t.rawget("lnames"));
        Object[] values = arrayOfValues(t.rawget("lvalues"));
        Object pcv = t.rawget("pc");
        int pc = pcv instanceof Double d ? (int) (double) d : 0;
        return new se.krka.kahlua.vm.LuaCallFrame(this, closure, pc, names, values);
    }

    /** Closure for a snapshot frame: stock-shape, synthetic prototype with the live line. */
    private se.krka.kahlua.vm.LuaClosure snapshotClosure(KahluaTableImpl t, se.krka.kahlua.vm.LuaClosure real) {
        se.krka.kahlua.vm.Prototype p = new se.krka.kahlua.vm.Prototype();
        Object src = t.rawget("src");
        String filename = src instanceof String s
                ? (s.startsWith("@") ? s.substring(1) : s)
                : null;
        p.filename = filename;
        // stack-trace prototypes keep the full path: toStackTraceElement uses file as fileName
        p.file = filename;
        Object name = t.rawget("name");
        p.name = name instanceof String s && !s.isEmpty() ? s : p.filename;
        p.lines = intArrayOf(t.rawget("lines"));
        p.numParams = 0;
        p.locvars = new String[0];
        p.prototypes = new se.krka.kahlua.vm.Prototype[0];
        return new se.krka.kahlua.vm.LuaClosure(p, null);
    }

    private static String[] arrayOfStrings(Object v) {
        if (!(v instanceof KahluaTableImpl t)) {
            return new String[0];
        }
        int n = t.size();
        String[] out = new String[n];
        for (int i = 0; i < n; i++) {
            Object e = t.rawget(i + 1);
            out[i] = e instanceof String s ? s : String.valueOf(e);
        }
        return out;
    }

    private static Object[] arrayOfValues(Object v) {
        if (!(v instanceof KahluaTableImpl t)) {
            return new Object[0];
        }
        int n = t.size();
        Object[] out = new Object[n];
        for (int i = 0; i < n; i++) {
            out[i] = t.rawget(i + 1);
        }
        return out;
    }

    private static int[] intArrayOf(Object v) {
        if (!(v instanceof KahluaTableImpl t)) {
            return new int[0];
        }
        int n = t.size();
        int[] out = new int[n];
        for (int i = 0; i < n; i++) {
            Object e = t.rawget(i + 1);
            out[i] = e instanceof Double d ? d.intValue() : 0;
        }
        return out;
    }

    /** Runs the bridge snapshot helper; returns the frames proxy (top field = count, i=1 innermost). */
    public KahluaTableImpl snapshot(int maxn, boolean keepLocals) {
        checkOpen();
        Object r = bridgeCall(snapshotRef, (double) maxn, keepLocals);
        return r instanceof KahluaTableImpl t ? t : null;
    }

    /** Number of real Lua frames in the current call stack. */
    public int snapshotTop() {
        KahluaTableImpl snap = snapshot(0, false);
        if (snap == null) {
            return 0;
        }
        Object top = snap.rawget("top");
        return top instanceof Double d ? d.intValue() : 0;
    }

    public Object[] doString(String chunkName, byte[] src) throws LuaException {
        checkOpen();
        takeLock();
        lock.lock();
        try {
            try (Arena arena = Arena.ofConfined()) {
                int base = gettop();
                // errcap message handler sits below the loaded chunk: [errcap, fn]
                LuaJit.callVoid(LuaJit.lua_rawgeti, L, LuaJit.LUA_REGISTRYINDEX, errcapRef);
                MemorySegment name = cstr(arena, ("@" + chunkName).getBytes(StandardCharsets.UTF_8));
                MemorySegment source = cstr(arena, src);
                int status = LuaJit.callInt(LuaJit.luaL_loadbuffer, L, source, (long) src.length, name);
                if (status == LuaJit.LUA_OK) {
                    status = LuaJit.callInt(LuaJit.lua_pcall, L, 0, LuaJit.LUA_MULTRET, base + 1);
                }
                if (status != LuaJit.LUA_OK) {
                    Object errObj = Marshal.pop(L, this, base + 2);
                    String message;
                    String trace = null;
                    if (errObj instanceof KahluaTableImpl frames) {
                        lastTraceFrames = frames;
                        lastSnapshotFrame = snapshotFrame(frames, 1);
                        trace = traceFrom(frames);
                        Object msgObj = frames.rawget("msg");
                        if (msgObj instanceof String s) {
                            message = s;
                        } else {
                            message = String.valueOf(bridgeCall(tostrRef, msgObj));
                        }
                    } else {
                        message = errObj instanceof String s ? s : String.valueOf(errObj);
                    }
                    settop(base);
                    throw new LuaException(message, trace);
                }
                int n = gettop() - (base + 1);
                Object[] out = new Object[n];
                for (int i = 0; i < n; i++) {
                    out[i] = Marshal.pop(L, this, base + 2 + i);
                }
                settop(base);
                return out;
            }
        } finally {
            lock.unlock();
        }
    }

    public byte[][] doStringRaw(String chunkName, byte[] src) throws LuaException {
        checkOpen();
        takeLock();
        lock.lock();
        try {
            try (Arena arena = Arena.ofConfined()) {
                int base = gettop();
                // errcap message handler sits below the loaded chunk: [errcap, fn]
                LuaJit.callVoid(LuaJit.lua_rawgeti, L, LuaJit.LUA_REGISTRYINDEX, errcapRef);
                MemorySegment name = cstr(arena, ("@" + chunkName).getBytes(StandardCharsets.UTF_8));
                MemorySegment source = cstr(arena, src);
                int status = LuaJit.callInt(LuaJit.luaL_loadbuffer, L, source, (long) src.length, name);
                if (status == LuaJit.LUA_OK) {
                    status = LuaJit.callInt(LuaJit.lua_pcall, L, 0, LuaJit.LUA_MULTRET, base + 1);
                }
                if (status != LuaJit.LUA_OK) {
                    Object errObj = Marshal.pop(L, this, base + 2);
                    String message;
                    String trace = null;
                    if (errObj instanceof KahluaTableImpl frames) {
                        trace = traceFrom(frames);
                        Object msgObj = frames.rawget("msg");
                        if (msgObj instanceof String s) {
                            message = s;
                        } else {
                            message = String.valueOf(bridgeCall(tostrRef, msgObj));
                        }
                    } else {
                        message = errObj instanceof String s ? s : String.valueOf(errObj);
                    }
                    settop(base);
                    throw new LuaException(message, trace);
                }
                int n = gettop() - (base + 1);
                byte[][] results = new byte[n][];
                for (int i = 0; i < n; i++) {
                    results[i] = tolstringBytes(arena, base + 2 + i);
                }
                settop(base);
                return results;
            }
        } finally {
            lock.unlock();
        }
    }

    /** Calls a bridge.lua helper by registry ref: args in, first return out; Lua error becomes RuntimeException. */
    public Object bridgeCall(int ref, Object... args) {
        checkOpen();
        lock.lock();
        try {
            int base = gettop();
            LuaJit.callVoid(LuaJit.lua_rawgeti, L, LuaJit.LUA_REGISTRYINDEX, ref);
            for (Object arg : args) {
                Marshal.push(L, this, arg);
            }
            int status = LuaJit.callInt(LuaJit.lua_pcall, L, args.length, 1, 0);
            if (status != LuaJit.LUA_OK) {
                byte[] msg;
                try (Arena arena = Arena.ofConfined()) {
                    msg = tolstringBytes(arena, base + 1);
                }
                settop(base);
                throw new RuntimeException(msg != null ? new String(msg, StandardCharsets.UTF_8) : "pz-luajit: error value is not a string");
            }
            Object result = Marshal.pop(L, this, base + 1);
            settop(base);
            return result;
        } finally {
            lock.unlock();
        }
    }

    /** Loads a chunk with lua_setfenv onto env and returns the proxy closure. */
    /** The Lua table stored at a registry ref (bridge-exported slots), as a proxy. */
    public KahluaTableImpl registryTable(int ref) {
        lock.lock();
        try {
            checkOpen();
            int base = gettop();
            LuaJit.lua_rawgeti_ptr(L, LuaJit.LUA_REGISTRYINDEX, ref);
            KahluaTableImpl t = (KahluaTableImpl) Proxies.wrapAt(L, this, -1);
            settop(base);
            return t;
        } finally {
            lock.unlock();
        }
    }

    public LuaClosure loadAndWrap(byte[] src, String chunkName, se.krka.kahlua.vm.KahluaTable env) {
        if (src.length > 0 && src[0] == 0x1B) {
            throw new RuntimeException("bytecode not supported");
        }
        checkOpen();
        lock.lock();
        try {
            int base = gettop();
            try (Arena arena = Arena.ofConfined()) {
                MemorySegment name = cstr(arena, ("@" + chunkName).getBytes(StandardCharsets.UTF_8));
                MemorySegment source = cstr(arena, src);
                int r = LuaJit.callInt(LuaJit.luaL_loadbuffer, L, source, (long) src.length, name);
                if (r != LuaJit.LUA_OK) {
                    byte[] msg = tolstringBytes(arena, -1);
                    String message = msg != null ? new String(msg, StandardCharsets.UTF_8) : "pz-luajit: load error";
                    settop(base);
                    // D14: stock Kahlua accepts Java-style float suffixes (0.0f); LuaJIT does not.
                    // Strip the suffix once and retry before giving up.
                    if (message.contains("malformed number")) {
                        String asText = new String(src, StandardCharsets.UTF_8);
                        String sanitized = asText.replaceAll("(?<=\\d)[fF]\\b", "");
                        if (!sanitized.equals(asText)) {
                            r = LuaJit.callInt(LuaJit.luaL_loadbuffer, L,
                                    cstr(arena, sanitized.getBytes(StandardCharsets.UTF_8)), (long) sanitized.length(), name);
                            if (r == LuaJit.LUA_OK) {
                                Marshal.push(L, this, env);
                                LuaJit.callInt(LuaJit.lua_setfenv, L, -2);
                                Object closure = Proxies.wrapAt(L, this, -1);
                                settop(base);
                                return (LuaClosure) closure;
                            }
                            byte[] msg2 = tolstringBytes(arena, -1);
                            settop(base);
                            throw new LuaException(msg2 != null ? new String(msg2, StandardCharsets.UTF_8) : "pz-luajit: load error", null);
                        }
                    }
                    throw new LuaException(message, null);
                }
                // lua_setfenv pops the TABLE from the top and applies it to the function at idx
                Marshal.push(L, this, env);
                LuaJit.callInt(LuaJit.lua_setfenv, L, -2);
                Object closure = Proxies.wrapAt(L, this, -1);
                settop(base);
                return (LuaClosure) closure;
            }
        } finally {
            lock.unlock();
        }
    }

    public void setGlobal(String name, Object v) {
        checkOpen();
        takeLock();
        lock.lock();
        try (Arena arena = Arena.ofConfined()) {
            Marshal.push(L, this, v);
            LuaJit.callVoid(LuaJit.lua_setfield, L, LuaJit.LUA_GLOBALSINDEX,
                    cstr(arena, name.getBytes(StandardCharsets.UTF_8)));
        } finally {
            lock.unlock();
        }
    }

    /** Releases every handle whose userdata ran __gc and every dead proxy since the last drain. */
    public int drainReleases() {
        checkOpen();
        takeLock();
        lock.lock();
        try {
            int n = handles.releasePending();
            int[] entry;
            while ((entry = proxyReleaseQueue.poll()) != null) {
                LuaJit.callVoid(LuaJit.luaL_unref, L, LuaJit.LUA_REGISTRYINDEX, entry[0]);
                proxyFreeIds.add(entry[1]);
                n++;
            }
            return n;
        } finally {
            lock.unlock();
        }
    }

    public void close() {
        lock.lock();
        try {
            if (!closed) {
                closed = true;
                STATES.remove(L.address());
                LuaJit.callVoid(LuaJit.lua_close, L);
            }
        } finally {
            lock.unlock();
        }
    }

    // The stubs are C closures whose upvalue 1 is the owning lua_State pointer
    // (fits in a double: 48-bit address < 2^53). They may run on a coroutine or
    // the finalizer thread, so the passed L must be used for every stack access.
    private static int upcallDispatch(MemorySegment l) {
        LuaState s = STATES.get((long) LuaJit.callDouble(LuaJit.lua_tonumber, l, LuaJit.LUA_UPVALUEINDEX1));
        if (s == null) {
            return 0;
        }
        s.lastJavaThrowable = null;
        try {
            int id = (int) LuaJit.callDouble(LuaJit.lua_tonumber, l, 1);
            int nargs = LuaJit.callInt(LuaJit.lua_gettop, l) - 1;
            Object fn = s.handles.get(id);
            if (!(fn instanceof JavaFunction jf)) {
                Marshal.push(l, s, Boolean.FALSE);
                Marshal.push(l, s, "pz-luajit: handle " + id + " is not a JavaFunction");
                return 2;
            }
            // bridge.lua's finish(ok, ...) expects a leading true/false before the results
            Marshal.push(l, s, Boolean.TRUE);
            LuaCallFrame frame = new LuaCallFrame(s, l, 2, nargs, null);
            frame.environment = s.globals();
            int rc = jf.call(frame, nargs);
            return rc + 1;
        } catch (Throwable t) {
            s.lastJavaThrowable = t;
            Marshal.push(l, s, Boolean.FALSE);
            Marshal.push(l, s, t.toString());
            return 2;
        }
    }

    private static int upcallGc(MemorySegment l) {
        LuaState s = STATES.get((long) LuaJit.callDouble(LuaJit.lua_tonumber, l, LuaJit.LUA_UPVALUEINDEX1));
        if (s == null) {
            return 0;
        }
        MemorySegment ud = LuaJit.callPtr(LuaJit.lua_touserdata, l, 1);
        if (ud.address() != 0) {
            try (Arena arena = Arena.ofConfined()) {
                int id = ud.reinterpret(4, arena, null).get(ValueLayout.JAVA_INT, 0);
                s.handles.markReleased(id);
            }
        }
        return 0;
    }

    private static int upcallClassIndex(MemorySegment l) {
        LuaState s = STATES.get((long) LuaJit.callDouble(LuaJit.lua_tonumber, l, LuaJit.LUA_UPVALUEINDEX1));
        if (s == null) {
            return 0;
        }
        MemorySegment ud = LuaJit.callPtr(LuaJit.lua_touserdata, l, 1);
        if (ud.address() == 0) {
            Marshal.push(l, s, Boolean.FALSE);
            Marshal.push(l, s, "attempt to index a non-userdata value");
            return 2;
        }
        int id;
        try (Arena arena = Arena.ofConfined()) {
            id = ud.reinterpret(4, arena, null).get(ValueLayout.JAVA_INT, 0);
        }
        Object o = s.handles.get(id);
        Object k = Marshal.pop(l, s, 2);
        return s.classIndexInto(l, o, k);
    }

    private static int upcallClassSet(MemorySegment l) {
        LuaState s = STATES.get((long) LuaJit.callDouble(LuaJit.lua_tonumber, l, LuaJit.LUA_UPVALUEINDEX1));
        if (s == null) {
            return 0;
        }
        MemorySegment ud = LuaJit.callPtr(LuaJit.lua_touserdata, l, 1);
        if (ud.address() == 0) {
            Marshal.push(l, s, Boolean.FALSE);
            Marshal.push(l, s, "attempted index of non-table");
            return 2;
        }
        int id;
        try (Arena arena = Arena.ofConfined()) {
            id = ud.reinterpret(4, arena, null).get(ValueLayout.JAVA_INT, 0);
        }
        Object o = s.handles.get(id);
        Object k = Marshal.pop(l, s, 2);
        Object v = Marshal.pop(l, s, 3);
        return s.classSetInto(l, o, k, v);
    }


    /** Foreign-table dispatcher: reads through the wrapped KahluaTable's rawget/rawset. */
    private static int frontTableMarker(MemorySegment l, LuaState s, int keep) {
        if (LuaJit.callInt(LuaJit.lua_getmetatable, l, 1) == 0) {
            return -1;
        }
        int id = -1;
        try (Arena arena = Arena.ofConfined()) {
            Marshal.push(l, s, "__pzforeign");
            LuaJit.callVoid(LuaJit.lua_rawget, l, -2);
            if (LuaJit.callInt(LuaJit.lua_type, l, -1) == LuaJit.LUA_TNUMBER) {
                id = (int) LuaJit.callDouble(LuaJit.lua_tonumber, l, -1);
            }
        }
        LuaJit.callVoid(LuaJit.lua_settop, l, keep); // drop metatable + marker, keep the arguments
        return id;
    }

    private static int upcallFzIdx(MemorySegment l) {
        LuaState s = STATES.get((long) LuaJit.callDouble(LuaJit.lua_tonumber, l, LuaJit.LUA_UPVALUEINDEX1));
        if (s == null) {
            return 0;
        }
        int id = frontTableMarker(l, s, 2);
        if (id < 0) {
            Marshal.push(l, s, Boolean.FALSE);
            Marshal.push(l, s, "pz-luajit: foreign table marker missing");
            return 2;
        }
        Object o = s.handles.get(id);
        Object k = Marshal.pop(l, s, 2);
        try {
            Object v = ((KahluaTable) o).rawget(k);
            Marshal.push(l, s, Boolean.TRUE);
            Marshal.push(l, s, v);
            return 2;
        } catch (Throwable t) {
            Marshal.push(l, s, Boolean.FALSE);
            Marshal.push(l, s, String.valueOf(t));
            return 2;
        }
    }

    private static int upcallFzSet(MemorySegment l) {
        LuaState s = STATES.get((long) LuaJit.callDouble(LuaJit.lua_tonumber, l, LuaJit.LUA_UPVALUEINDEX1));
        if (s == null) {
            return 0;
        }
        int id = frontTableMarker(l, s, 3);
        if (id < 0) {
            Marshal.push(l, s, Boolean.FALSE);
            Marshal.push(l, s, "pz-luajit: foreign table marker missing");
            return 2;
        }
        Object o = s.handles.get(id);
        Object k = Marshal.pop(l, s, 2);
        Object v = Marshal.pop(l, s, 3);
        try {
            ((KahluaTable) o).rawset(k, v);
            Marshal.push(l, s, Boolean.TRUE);
            return 1;
        } catch (Throwable t) {
            Marshal.push(l, s, Boolean.FALSE);
            Marshal.push(l, s, String.valueOf(t));
            return 2;
        }
    }

    /** Fetches the value stored at a registry ref (a Lua function proxy, for the bridge slot table). */
    public Object registryFunction(int ref) {
        checkOpen();
        takeLock();
        lock.lock();
        try {
            int base = gettop();
            LuaJit.callVoid(LuaJit.lua_rawgeti, L, LuaJit.LUA_REGISTRYINDEX, ref);
            Object fn = Marshal.pop(L, this, -1);
            settop(base);
            return fn;
        } finally {
            lock.unlock();
        }
    }

    /** Stock getClassMetatable: BFS over superclass + interfaces of the __classmetatables table. */
    public void bumpClassMtGen() {
        classMtGen++;
        classMtCache.clear();
    }

    private static final ThreadLocal<Boolean> IN_CM_WALK = ThreadLocal.withInitial(() -> Boolean.FALSE);

    KahluaTable classMetatableFor(Object o) {
        // rawget on the cm table pushes the Class key itself; that push must use the default mt
        if (classCmTable == null || IN_CM_WALK.get()) {
            return null;
        }
        KahluaTableImpl cm = classCmTable;
        if (cm == null) {
            return null;
        }
        Class<?> cls = o.getClass();
        Object[] e = classMtCache.get(cls);
        if (e != null) {
            return (KahluaTable) e[1];
        }
        KahluaTable mt;
        ArrayDeque<Class<?>> queue = new ArrayDeque<>();
        queue.add(cls);
        IN_CM_WALK.set(Boolean.TRUE);
        try {
            mt = null;
            while (!queue.isEmpty()) {
                Class<?> c = queue.poll();
                mt = (KahluaTable) cm.rawget(c);
                if (mt != null) {
                    break;
                }
                Class<?> sup = c.getSuperclass();
                if (sup != null) {
                    queue.add(sup);
                }
                for (Class<?> i : c.getInterfaces()) {
                    queue.add(i);
                }
            }
        } finally {
            IN_CM_WALK.set(Boolean.FALSE);
        }
        classMtCache.put(cls, new Object[]{classMtGen, mt});
        return mt;
    }

    /** __index through class metatables. Returns [true, v] or [false, msg] on l. */
    int classIndexInto(MemorySegment l, Object o, Object k) {
        KahluaTable mt = o == null ? null : classMetatableFor(o);
        if (mt == null) {
            Marshal.push(l, this, Boolean.FALSE);
            Marshal.push(l, this, "attempt to index a userdata value");
            return 2;
        }
        Object op = mt.rawget("__index");
        while (op instanceof KahluaTableImpl t) {
            Object v = t.rawget(k);
            if (v != null) {
                Marshal.push(l, this, Boolean.TRUE);
                Marshal.push(l, this, v);
                return 2;
            }
            op = t.rawget("__index");
        }
        if (op instanceof JavaFunction fn) {
            Object[] r = pcall(fn, o, k);
            if (r[0] == Boolean.FALSE) {
                Marshal.push(l, this, Boolean.FALSE);
                Marshal.push(l, this, r[1] == null ? "index metamethod failed" : r[1]);
                return 2;
            }
            Marshal.push(l, this, Boolean.TRUE);
            Marshal.push(l, this, r.length > 1 ? r[1] : null);
            return 2;
        }
        if (op != null) {
            Marshal.push(l, this, Boolean.TRUE);
            Marshal.push(l, this, op);
            return 2;
        }
        Marshal.push(l, this, Boolean.TRUE);
        Marshal.push(l, this, null);
        return 2;
    }

    /** __newindex through class metatables. Returns [true] or [false, msg] on l. */
    int classSetInto(MemorySegment l, Object o, Object k, Object v) {
        KahluaTable mt = o == null ? null : classMetatableFor(o);
        if (mt == null) {
            Marshal.push(l, this, Boolean.FALSE);
            Marshal.push(l, this, "attempted index of non-table");
            return 2;
        }
        Object op = mt.rawget("__newindex");
        while (op instanceof KahluaTableImpl t) {
            Object ex = t.rawget(k);
            if (ex != null) {
                t.rawset(k, v);
                Marshal.push(l, this, Boolean.TRUE);
                return 1;
            }
            op = t.rawget("__newindex");
        }
        if (op instanceof JavaFunction fn) {
            Object[] r = pcall(fn, o, k, v);
            if (r[0] == Boolean.FALSE) {
                Marshal.push(l, this, Boolean.FALSE);
                Marshal.push(l, this, r[1] == null ? "newindex metamethod failed" : r[1]);
                return 2;
            }
            Marshal.push(l, this, Boolean.TRUE);
            return 1;
        }
        Marshal.push(l, this, Boolean.FALSE);
        Marshal.push(l, this, "attempted index of non-table");
        return 2;
    }

    private void takeLock() {
        if (THREADCHECK && loggedThreads.add(Thread.currentThread().getName())) {
            logThreadCheck();
        }
    }

    private void logThreadCheck() {
        try {
            Path dir = Path.of(System.getProperty("user.home"), "Zomboid");
            Files.createDirectories(dir);
            StringBuilder sb = new StringBuilder("pz-luajit: thread takes Lua lock: ").append(Thread.currentThread()).append('\n');
            for (StackTraceElement e : Thread.currentThread().getStackTrace()) {
                sb.append("\tat ").append(e).append('\n');
            }
            Files.writeString(dir.resolve("pz-luajit.log"), sb.toString(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception e) {
            // logging must never break Lua calls
        }
    }

    private void checkOpen() {
        if (closed) {
            throw new IllegalStateException("pz-luajit: state closed");
        }
    }

    private LuaException errorFromStack(Arena arena, String luaTrace) {
        byte[] msg = tolstringBytes(arena, -1);
        String message = msg != null ? new String(msg, StandardCharsets.UTF_8) : "pz-luajit: error value is not a string";
        return new LuaException(message, luaTrace);
    }

    /** Reads the value at idx as Lua string bytes; null if it is not a string or number. Converts numbers in place. */
    byte[] tolstringBytes(Arena arena, int idx) {
        MemorySegment sizePtr = arena.allocate(ValueLayout.JAVA_LONG);
        MemorySegment p = LuaJit.callPtr(LuaJit.lua_tolstring, L, idx, sizePtr);
        if (p.address() == 0) {
            return null;
        }
        long size = sizePtr.get(ValueLayout.JAVA_LONG, 0);
        return p.reinterpret(size, arena, null).toArray(ValueLayout.JAVA_BYTE);
    }

    private int gettop() {
        return LuaJit.callInt(LuaJit.lua_gettop, L);
    }

    void settop(int n) {
        LuaJit.callVoid(LuaJit.lua_settop, L, n);
    }

    private void pushBoolean(boolean b) {
        LuaJit.callVoid(LuaJit.lua_pushboolean, L, b ? 1 : 0);
    }

    private void pushString(String str) {
        try (Arena arena = Arena.ofConfined()) {
            byte[] bytes = str.getBytes(StandardCharsets.UTF_8);
            LuaJit.callVoid(LuaJit.lua_pushlstring, L,
                    arena.allocateFrom(ValueLayout.JAVA_BYTE, bytes), (long) bytes.length);
        }
    }

    /** Copies bytes as a NUL-terminated C string. */
    private static MemorySegment cstr(Arena arena, byte[] bytes) {
        return arena.allocateFrom(ValueLayout.JAVA_BYTE, Arrays.copyOf(bytes, bytes.length + 1));
    }
}
