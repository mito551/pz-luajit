package pzluajit.vm;

import pzluajit.ffi.LuaJit;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.Coroutine;
import se.krka.kahlua.vm.JavaFunction;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.KahluaTableIterator;
import se.krka.kahlua.vm.LuaCallFrame;

import java.lang.foreign.MemorySegment;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static pzluajit.ffi.LuaJit.LUA_OK;
import static pzluajit.ffi.LuaJit.LUA_REGISTRYINDEX;

/**
 * Sole Java owner of the {@code bridge.lua} protocol: all 18 registry refs, the 6 static-once
 * C upcall stubs, foreign-table front-table wrapping/probing, environment rebuild, and the
 * single invalidated BFS class-metatable cache.
 */
final class LuaBridge {
    private static final Object NO_MT = new Object();
    private static final ThreadLocal<Boolean> IN_CM_WALK = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private static final MemorySegment DISPATCH_STUB;
    private static final MemorySegment GC_STUB;
    private static final MemorySegment CLASSIDX_STUB;
    private static final MemorySegment CLASSSET_STUB;
    private static final MemorySegment FZIDX_STUB;
    private static final MemorySegment FZSET_STUB;

    static {
        try {
            MethodHandles.Lookup lookup = MethodHandles.lookup();
            MethodType cfn = MethodType.methodType(int.class, MemorySegment.class);
            DISPATCH_STUB = LuaJit.createUpcallStub(lookup.findStatic(LuaBridge.class, "upcallDispatch", cfn));
            GC_STUB = LuaJit.createUpcallStub(lookup.findStatic(LuaBridge.class, "upcallGc", cfn));
            CLASSIDX_STUB = LuaJit.createUpcallStub(lookup.findStatic(LuaBridge.class, "upcallClassIndex", cfn));
            CLASSSET_STUB = LuaJit.createUpcallStub(lookup.findStatic(LuaBridge.class, "upcallClassSet", cfn));
            FZIDX_STUB = LuaJit.createUpcallStub(lookup.findStatic(LuaBridge.class, "upcallFzIdx", cfn));
            FZSET_STUB = LuaJit.createUpcallStub(lookup.findStatic(LuaBridge.class, "upcallFzSet", cfn));
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private final LuaState state;

    private int wrapRef;
    private int wrappedFuncsRef;
    private int javaFuncIdsRef;
    private int userdataByHandleRef;
    private int defaultMtRef;
    private int gcFnRef;
    private int forwardProxyIdsRef;
    private int protofnRef;
    private int tablegetRef;
    private int tablesetRef;
    private int tabclearRef;
    private int rebuildRef;
    private int slotRef;
    private int errcapRef;
    private int snapshotRef;
    private int costatusRef;
    private int tostrRef;
    private int foreignTablesRef;
    private int foreignDispatchRef;
    private int newForeignFrontRef;
    private int foreignNextRef;
    private int foreignKeyRef;
    private int gcKeyRef;
    private boolean hasForeignTables;

    private KahluaTableImpl classCmTable;
    private final Map<Class<?>, Object> classMtCache = new ConcurrentHashMap<>();

    LuaBridge(LuaState state) {
        this.state = state;
    }

    /** Executes bridge.lua, wires all upcalls, and captures all 18 registry refs. */
    void install() {
        byte[] src;
        try (var in = LuaBridge.class.getResourceAsStream("/pzluajit/bridge.lua")) {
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
        try (LuaState.LuaFrame f = state.enter()) {
            MemorySegment l = state.L();
            int status = LuaJit.loadBuffer(l, src, "@bridge.lua");
            if (status != LUA_OK) {
                throw new IllegalStateException("pz-luajit: bridge.lua failed to load");
            }
            pushStateClosure(l, DISPATCH_STUB);
            pushStateClosure(l, GC_STUB);
            status = LuaJit.pcall(l, 2, 1, 0);
            if (status != LUA_OK) {
                String msg = LuaJit.toUtf8String(l, -1);
                throw new IllegalStateException("pz-luajit: bridge.lua failed: " + (msg != null ? msg : "?"));
            }
            int bridgeRef = LuaJit.ref(l, LUA_REGISTRYINDEX);
            LuaJit.rawGetI(l, LUA_REGISTRYINDEX, bridgeRef);
            int bIdx = f.base + 1;
            wrapRef = refMember(l, bIdx, "wrap");
            wrappedFuncsRef = refMember(l, bIdx, "wrappedFuncs");
            javaFuncIdsRef = refMember(l, bIdx, "javaFuncIds");
            userdataByHandleRef = refMember(l, bIdx, "userdataByHandle");
            defaultMtRef = refMember(l, bIdx, "defaultMt");
            gcFnRef = refMember(l, bIdx, "gcfn");
            forwardProxyIdsRef = refMember(l, bIdx, "forwardProxyIds");
            protofnRef = refMember(l, bIdx, "protofn");
            tablegetRef = refMember(l, bIdx, "tableget");
            tablesetRef = refMember(l, bIdx, "tableset");
            tabclearRef = refMember(l, bIdx, "tabclear");
            rebuildRef = refMember(l, bIdx, "rebuild");
            slotRef = refMember(l, bIdx, "slot");
            errcapRef = refMember(l, bIdx, "errcap");
            snapshotRef = refMember(l, bIdx, "snapshot");
            costatusRef = refMember(l, bIdx, "costatus");
            tostrRef = refMember(l, bIdx, "tostr");
            foreignTablesRef = refMember(l, bIdx, "foreignTables");
            foreignDispatchRef = refMember(l, bIdx, "foreignDispatch");
            newForeignFrontRef = refMember(l, bIdx, "newForeignFront");

            LuaJit.pushString(l, "__pzforeign");
            foreignKeyRef = LuaJit.ref(l, LUA_REGISTRYINDEX);
            LuaJit.pushString(l, "__gc");
            gcKeyRef = LuaJit.ref(l, LUA_REGISTRYINDEX);

            // Attach Java-side class-metatable dispatchers to defaultMt.
            LuaJit.rawGetI(l, LUA_REGISTRYINDEX, defaultMtRef);
            pushStateClosure(l, CLASSIDX_STUB);
            LuaJit.setField(l, -2, "classidx");
            pushStateClosure(l, CLASSSET_STUB);
            LuaJit.setField(l, -2, "classset");
            LuaJit.pop(l, 1);

            // Attach foreign-table dispatchers to foreignDispatch.
            LuaJit.rawGetI(l, LUA_REGISTRYINDEX, foreignDispatchRef);
            pushStateClosure(l, FZIDX_STUB);
            LuaJit.setField(l, -2, "fzidx");
            pushStateClosure(l, FZSET_STUB);
            LuaJit.setField(l, -2, "fzset");
            // fzlen (D13): # of a foreign table is its own len() (KahluaUtil.len over rawget), as in Kahlua;
            // the patched VM honours __len only on metatables that carry __pzforeign.
            JavaFunction fzlen = (frame, nargs) -> {
                Marshal.push(state.L(), state, (double) ((KahluaTable) frame.get(0)).len());
                return 1;
            };
            pushJavaFunction(l, fzlen);
            LuaJit.setField(l, -2, "fzlen");
            LuaJit.pop(l, 1);

            // fznext: snapshots a foreign table's iterator keys into a Lua table for pairs().
            JavaFunction fznext = (frame, nargs) -> {
                Object t = frame.get(0);
                KahluaTableIterator it = ((KahluaTable) t).iterator();
                MemorySegment cur = state.L();
                LuaJit.createTable(cur, 0, 0);
                int i = 0;
                while (it != null && it.advance()) {
                    Marshal.push(cur, state, it.getKey());
                    LuaJit.rawSetI(cur, -2, ++i);
                }
                return 1;
            };
            pushJavaFunction(l, fznext);
            foreignNextRef = LuaJit.ref(l, LUA_REGISTRYINDEX);
        }
    }

    // ---- Semantic entry points for internal vm modules ----

    void pushForwardTable(MemorySegment l) {
        LuaJit.rawGetI(l, LUA_REGISTRYINDEX, forwardProxyIdsRef);
    }

    void pushErrcap(MemorySegment l) {
        LuaJit.rawGetI(l, LUA_REGISTRYINDEX, errcapRef);
    }

    void pushProtofn(MemorySegment l) {
        LuaJit.rawGetI(l, LUA_REGISTRYINDEX, protofnRef);
    }

    Object snapshot(Coroutine co, int maxn, boolean keepLocals) {
        // Pass nil for the currently executing thread so bridge.lua walks the live stack from k = 2;
        // pass the Coroutine proxy only for another thread (suspended or parent coroutine, from k = 0).
        Object target = state.isActiveCoroutine(co) ? null : co;
        return call(snapshotRef, target, (double) maxn, keepLocals);
    }

    String coroutineStatus(Coroutine co) {
        Object r = call(costatusRef, co);
        return r instanceof String s ? s : "dead";
    }

    String toLuaString(Object value) {
        return String.valueOf(call(tostrRef, value));
    }

    Object tableGet(Object table, Object key) {
        return call(tablegetRef, table, key);
    }

    void tableSet(Object table, Object key, Object value) {
        call(tablesetRef, table, key, value);
    }

    /** Clears a Lua table in-place via LuaJIT's table.clear (caller holds state.lock). */
    void tableClear(MemorySegment l, int tableRef) {
        LuaJit.rawGetI(l, LUA_REGISTRYINDEX, tabclearRef);
        LuaJit.rawGetI(l, LUA_REGISTRYINDEX, tableRef);
        int status = LuaJit.pcall(l, 1, 0, 0);
        if (status != LUA_OK) {
            String msg = LuaJit.toUtf8String(l, -1);
            throw new RuntimeException(msg != null ? msg : "pz-luajit: table.clear failed");
        }
    }

    /** Populates bridge.lua's slot from scratch, rebuilds globals, and binds __classmetatables. */
    void rebuildEnvironment(KahluaTableImpl scratch) {
        KahluaTableImpl slot = registryTable(slotRef);
        slot.rawset("scratch", scratch);
        slot.rawset("string", scratch.rawget("string"));
        slot.rawset("table", scratch.rawget("table"));
        slot.rawset("tostring", scratch.rawget("tostring"));
        slot.rawset("fznext", registryValue(foreignNextRef));

        KahluaTableImpl globals = state.globals();
        globals.wipe();
        call(rebuildRef);
        classCmTable = (KahluaTableImpl) globals.rawget("__classmetatables");
        classMtCache.clear();
        globals.rawset("_G", globals);
        globals.rawset("_VERSION",
                "Kahlua kahlua.major.kahlua.minor.kahlua.fix for Lua lua.version (J2SE)");
    }

    // ---- Marshal helpers (caller holds lock) ----

    void pushJavaFunction(MemorySegment l, JavaFunction fn) {
        int id = state.registry.putHandle(fn);
        LuaJit.rawGetI(l, LUA_REGISTRYINDEX, wrappedFuncsRef);
        LuaJit.rawGetI(l, -1, id);
        if (LuaJit.type(l, -1) == LuaJit.LUA_TNIL) {
            LuaJit.pop(l, 1);
            LuaJit.rawGetI(l, LUA_REGISTRYINDEX, wrapRef);
            LuaJit.pushNumber(l, (double) id);
            int status = LuaJit.pcall(l, 1, 1, 0);
            if (status != LUA_OK) {
                LuaJit.pop(l, 2);
                throw new IllegalStateException("pz-luajit: bridge wrap call failed");
            }
        }
        LuaJit.replace(l, -2);
    }

    Object popJavaFunctionOrNull(MemorySegment l, int idx) {
        int base = LuaJit.getTop(l);
        int abs = idx < 0 ? base + 1 + idx : idx;
        try {
            LuaJit.rawGetI(l, LUA_REGISTRYINDEX, javaFuncIdsRef);
            LuaJit.pushValue(l, abs);
            LuaJit.rawGet(l, -2);
            if (LuaJit.type(l, -1) != LuaJit.LUA_TNUMBER) {
                return null;
            }
            int id = (int) LuaJit.toNumber(l, -1);
            Object fn = state.registry.getHandle(id);
            if (fn == null) {
                throw new IllegalStateException("pz-luajit: handle " + id + " is released");
            }
            return fn;
        } finally {
            LuaJit.setTop(l, base);
        }
    }

    void pushUserdata(MemorySegment l, Object v) {
        int id = state.registry.putHandle(v);
        LuaJit.rawGetI(l, LUA_REGISTRYINDEX, userdataByHandleRef);
        LuaJit.rawGetI(l, -1, id);
        if (LuaJit.type(l, -1) == LuaJit.LUA_TNIL) {
            LuaJit.pop(l, 1);
            KahluaTable cmt = classMetatableFor(v.getClass());
            // Re-check in case classMetatableFor's BFS recursively pushed v (e.g. Class.class).
            LuaJit.rawGetI(l, -1, id);
            if (LuaJit.type(l, -1) == LuaJit.LUA_TNIL) {
                LuaJit.pop(l, 1);
                int gen = state.registry.nextUserdataGen(id);
                LuaJit.newUserdataHandle(l, id, gen);
                if (cmt != null) {
                    Marshal.push(l, state, cmt);
                    ensureGcMetamethod(l);
                } else {
                    LuaJit.rawGetI(l, LUA_REGISTRYINDEX, defaultMtRef);
                }
                LuaJit.setMetatable(l, -2);
                LuaJit.pushValue(l, -1);
                LuaJit.rawSetI(l, -3, id);
            }
        }
        LuaJit.replace(l, -2);
    }

    /** Ensures a class metatable at stack top carries __gc = gcfn so exposed userdata release their handle on GC. */
    private void ensureGcMetamethod(MemorySegment l) {
        LuaJit.rawGetI(l, LUA_REGISTRYINDEX, gcKeyRef);
        LuaJit.rawGet(l, -2);
        if (LuaJit.type(l, -1) == LuaJit.LUA_TNIL) {
            LuaJit.pop(l, 1);
            LuaJit.rawGetI(l, LUA_REGISTRYINDEX, gcKeyRef);
            LuaJit.rawGetI(l, LUA_REGISTRYINDEX, gcFnRef);
            LuaJit.rawSet(l, -3);
        } else {
            LuaJit.pop(l, 1);
        }
    }

    void pushForeignTable(MemorySegment l, Object v) {
        hasForeignTables = true;
        int id = state.registry.putHandle(v);
        LuaJit.rawGetI(l, LUA_REGISTRYINDEX, foreignTablesRef);
        LuaJit.rawGetI(l, -1, id);
        if (LuaJit.type(l, -1) == LuaJit.LUA_TTABLE) {
            LuaJit.replace(l, -2);
            return;
        }
        LuaJit.pop(l, 1);
        LuaJit.rawGetI(l, LUA_REGISTRYINDEX, newForeignFrontRef);
        LuaJit.pushNumber(l, (double) id);
        int status = LuaJit.pcall(l, 1, 1, 0);
        if (status != LUA_OK) {
            LuaJit.pop(l, 2);
            throw new IllegalStateException("pz-luajit: newForeignFront failed");
        }
        LuaJit.replace(l, -2);
    }

    /** Returns the original Java KahluaTable if stack slot idx is a front table, else null. */
    Object foreignObjectAt(MemorySegment l, int idx) {
        if (!hasForeignTables) {
            return null;
        }
        int id = foreignMarkerId(l, idx, foreignKeyRef);
        return id >= 0 ? state.registry.getHandle(id) : null;
    }

    /** Single __pzforeign metatable probe; leaves stack height unchanged. */
    private static int foreignMarkerId(MemorySegment l, int idx, int foreignKeyRef) {
        if (!LuaJit.getMetatable(l, idx)) {
            return -1;
        }
        int id = -1;
        LuaJit.rawGetI(l, LUA_REGISTRYINDEX, foreignKeyRef);
        LuaJit.rawGet(l, -2);
        if (LuaJit.type(l, -1) == LuaJit.LUA_TNUMBER) {
            id = (int) LuaJit.toNumber(l, -1);
        }
        LuaJit.pop(l, 2);
        return id;
    }

    // ---- Class-metatable BFS & cache invalidation ----

    void invalidateClassMetatablesIf(KahluaTableImpl table) {
        if (classCmTable == table) {
            classMtCache.clear();
        }
    }

    /** Stock Kahlua BFS over superclass then interfaces against __classmetatables, with invalidation. */
    KahluaTable classMetatableFor(Class<?> cls) {
        if (cls == null || IN_CM_WALK.get()) {
            return null;
        }
        KahluaTableImpl cm = classCmTable;
        if (cm == null) {
            Object raw = state.globals().rawget("__classmetatables");
            if (raw instanceof KahluaTableImpl found) {
                cm = classCmTable = found;
            } else {
                return null;
            }
        }
        Object cached = classMtCache.get(cls);
        if (cached != null) {
            return cached == NO_MT ? null : (KahluaTable) cached;
        }
        KahluaTable mt = null;
        ArrayDeque<Class<?>> queue = new ArrayDeque<>();
        queue.add(cls);
        IN_CM_WALK.set(Boolean.TRUE);
        try {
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
                for (Class<?> iface : c.getInterfaces()) {
                    queue.add(iface);
                }
            }
        } finally {
            IN_CM_WALK.set(Boolean.FALSE);
        }
        classMtCache.put(cls, mt != null ? mt : NO_MT);
        return mt;
    }

    // ---- Private helpers ----

    private Object call(int ref, Object... args) {
        try (LuaState.LuaFrame f = state.enter()) {
            MemorySegment l = f.l;
            LuaJit.rawGetI(l, LUA_REGISTRYINDEX, ref);
            for (Object arg : args) {
                Marshal.push(l, state, arg);
            }
            int status = LuaJit.pcall(l, args.length, 1, 0);
            if (status != LUA_OK) {
                String msg = LuaJit.toUtf8String(l, f.base + 1);
                throw new RuntimeException(msg != null ? msg : "pz-luajit: error value is not a string");
            }
            return Marshal.pop(l, state, f.base + 1);
        }
    }

    private KahluaTableImpl registryTable(int ref) {
        try (LuaState.LuaFrame f = state.enter()) {
            MemorySegment l = f.l;
            LuaJit.rawGetI(l, LUA_REGISTRYINDEX, ref);
            return (KahluaTableImpl) state.registry.wrapAt(l, -1);
        }
    }

    private Object registryValue(int ref) {
        try (LuaState.LuaFrame f = state.enter()) {
            MemorySegment l = f.l;
            LuaJit.rawGetI(l, LUA_REGISTRYINDEX, ref);
            return Marshal.pop(l, state, -1);
        }
    }

    private static void pushStateClosure(MemorySegment l, MemorySegment stub) {
        LuaJit.pushNumber(l, (double) l.address());
        LuaJit.pushCClosure(l, stub, 1);
    }

    private static int refMember(MemorySegment l, int tableIdx, String name) {
        LuaJit.pushString(l, name);
        LuaJit.rawGet(l, tableIdx);
        return LuaJit.ref(l, LUA_REGISTRYINDEX);
    }

    // ---- Upcall dispatchers (invoked from LuaJIT via static-once stubs) ----

    private static int upcallDispatch(MemorySegment l) {
        try {
            LuaState s = LuaState.stateForUpcall(l);
            if (s == null) {
                return 0;
            }
            // Java code run from this state must build its tables here, whatever thread it is on.
            LuaState prev = LuaState.current();
            MemorySegment prevL = s.activeL;
            Coroutine prevActiveCo = s.activeCoroutine;
            se.krka.kahlua.vm.KahluaThread kt = s.currentKahluaThread;
            Coroutine prevThreadCo = kt != null ? kt.currentCoroutine : null;
            Coroutine childCo = null;
            Coroutine prevParent = null;
            boolean linkedParent = false;
            LuaState.bindCurrent(s);
            s.activeL = l;
            try {
                if (l.address() != s.mainLAddress()) {
                    childCo = s.coroutineForThread(l);
                    s.activeCoroutine = childCo;
                    Coroutine parentCo = prevActiveCo != null ? prevActiveCo : prevThreadCo;
                    if (parentCo != null && parentCo != childCo) {
                        prevParent = childCo.parent;
                        childCo.parent = parentCo;
                        linkedParent = true;
                    }
                    if (kt != null) {
                        kt.currentCoroutine = childCo;
                    }
                } else {
                    s.activeCoroutine = prevThreadCo != null ? prevThreadCo : s.rootCoroutine();
                }
                return upcallDispatchInner(l, s);
            } finally {
                if (linkedParent && childCo != null) {
                    childCo.parent = prevParent;
                }
                if (kt != null) {
                    kt.currentCoroutine = prevThreadCo;
                }
                s.activeCoroutine = prevActiveCo;
                s.activeL = prevL;
                LuaState.bindCurrent(prev);
            }
        } catch (Throwable ignored) {
            return 0;
        }
    }

    /** Lua's own limit on __index/__newindex chains (lvm.c MAXTAGLOOP). */
    private static final int MAXTAGLOOP = 100;

    /** Next hop of a handler chain, as Lua does it: the raw field of t's metatable, not of t. */
    private static Object nextHandler(KahluaTableImpl t, String event) {
        KahluaTable mt = t.getMetatable();
        return mt instanceof KahluaTableImpl m ? m.delegate.get(event) : null;
    }

    /** Pushes (false, msg): the bridge.lua upcall error shape. */
    private static int fail(MemorySegment l, LuaState s, Object msg) {
        Marshal.push(l, s, Boolean.FALSE);
        Marshal.push(l, s, msg);
        return 2;
    }

    private static int upcallDispatchInner(MemorySegment l, LuaState s) {
        s.lastJavaThrowable = null;
        try {
            int id = (int) LuaJit.toNumber(l, 1);
            int nargs = LuaJit.getTop(l) - 1;
            Object fn = s.registry.getHandle(id);
            if (!(fn instanceof JavaFunction jf)) {
                return fail(l, s, "pz-luajit: handle " + id + " is not a JavaFunction");
            }
            Marshal.push(l, s, Boolean.TRUE);
            LuaCallFrame frame = new LuaCallFrame(s, l, 2, nargs, null);
            frame.environment = s.globals();
            int rc = jf.call(frame, nargs);
            return rc + 1;
        } catch (Throwable t) {
            s.lastJavaThrowable = t;
            return fail(l, s, t.toString());
        }
    }

    private static int upcallGc(MemorySegment l) {
        try {
            LuaState s = LuaState.stateForUpcall(l);
            if (s == null) {
                return 0;
            }
            int id = LuaJit.readUserdataIntAt(l, 1);
            int gen = LuaJit.readUserdataGenAt(l, 1);
            if (id >= 0) {
                s.registry.markHandleReleased(id, gen);
            }
        } catch (Throwable ignored) {
            // Never unwind a Java exception through a native LuaJIT frame.
        }
        return 0;
    }

    private static int upcallClassIndex(MemorySegment l) {
        LuaState s = null;
        try {
            s = LuaState.stateForUpcall(l);
            if (s == null) {
                return 0;
            }
            Object o;
            if (LuaJit.type(l, 1) == LuaJit.LUA_TNUMBER) { // boxed Java number: Double's class metatable
                o = Marshal.pop(l, s, 1);
            } else {
                int id = LuaJit.readUserdataIntAt(l, 1);
                if (id < 0) {
                    return fail(l, s, "attempt to index a non-userdata value");
                }
                o = s.registry.getHandle(id);
            }
            Object k = Marshal.pop(l, s, 2);
            return s.bridge.classIndexInto(l, o, k);
        } catch (Throwable t) {
            return safeFail(l, s, t);
        }
    }

    private static int upcallClassSet(MemorySegment l) {
        LuaState s = null;
        try {
            s = LuaState.stateForUpcall(l);
            if (s == null) {
                return 0;
            }
            int id = LuaJit.readUserdataIntAt(l, 1);
            if (id < 0) {
                return fail(l, s, "attempted index of non-table");
            }
            Object o = s.registry.getHandle(id);
            Object k = Marshal.pop(l, s, 2);
            Object v = Marshal.pop(l, s, 3);
            return s.bridge.classSetInto(l, o, k, v);
        } catch (Throwable t) {
            return safeFail(l, s, t);
        }
    }

    private static int upcallFzIdx(MemorySegment l) {
        LuaState s = null;
        try {
            s = LuaState.stateForUpcall(l);
            if (s == null) {
                return 0;
            }
            int id = foreignMarkerId(l, 1, s.bridge.foreignKeyRef);
            if (id < 0) {
                return fail(l, s, "pz-luajit: foreign table marker missing");
            }
            Object o = s.registry.getHandle(id);
            Object k = Marshal.pop(l, s, 2);
            Object v = ((KahluaTable) o).rawget(k);
            Marshal.push(l, s, Boolean.TRUE);
            Marshal.push(l, s, v);
            return 2;
        } catch (Throwable t) {
            return safeFail(l, s, t);
        }
    }

    private static int upcallFzSet(MemorySegment l) {
        LuaState s = null;
        try {
            s = LuaState.stateForUpcall(l);
            if (s == null) {
                return 0;
            }
            int id = foreignMarkerId(l, 1, s.bridge.foreignKeyRef);
            if (id < 0) {
                return fail(l, s, "pz-luajit: foreign table marker missing");
            }
            Object o = s.registry.getHandle(id);
            Object k = Marshal.pop(l, s, 2);
            Object v = Marshal.pop(l, s, 3);
            ((KahluaTable) o).rawset(k, v);
            Marshal.push(l, s, Boolean.TRUE);
            return 1;
        } catch (Throwable t) {
            return safeFail(l, s, t);
        }
    }

    private static int safeFail(MemorySegment l, LuaState s, Throwable t) {
        if (s == null) {
            return 0;
        }
        try {
            return fail(l, s, String.valueOf(t));
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private int classIndexInto(MemorySegment l, Object o, Object k) {
        KahluaTable mt = o == null ? null : classMetatableFor(o.getClass());
        if (mt == null) {
            return fail(l, state, "attempt to index a userdata value");
        }
        Object op = mt.rawget("__index");
        for (int hops = 0; op instanceof KahluaTableImpl t; op = nextHandler(t, "__index")) {
            if (++hops > MAXTAGLOOP) {
                return fail(l, state, "loop in gettable");
            }
            Object v = t.delegate.get(k);
            if (v != null) {
                Marshal.push(l, state, Boolean.TRUE);
                Marshal.push(l, state, v);
                return 2;
            }
        }
        if (op instanceof JavaFunction fn) {
            Object[] r = state.pcall(fn, o, k);
            if (r[0] == Boolean.FALSE) {
                return fail(l, state, r[1] == null ? "index metamethod failed" : r[1]);
            }
            op = r.length > 1 ? r[1] : null;
        }
        Marshal.push(l, state, Boolean.TRUE);
        Marshal.push(l, state, op);
        return 2;
    }

    private int classSetInto(MemorySegment l, Object o, Object k, Object v) {
        KahluaTable mt = o == null ? null : classMetatableFor(o.getClass());
        if (mt == null) {
            return fail(l, state, "attempted index of non-table");
        }
        Object op = mt.rawget("__newindex");
        for (int hops = 0; op instanceof KahluaTableImpl t; op = nextHandler(t, "__newindex")) {
            if (++hops > MAXTAGLOOP) {
                return fail(l, state, "loop in settable");
            }
            if (t.delegate.get(k) != null) {
                t.rawset(k, v);
                Marshal.push(l, state, Boolean.TRUE);
                return 1;
            }
        }
        if (op instanceof JavaFunction fn) {
            Object[] r = state.pcall(fn, o, k, v);
            if (r[0] == Boolean.FALSE) {
                return fail(l, state, r[1] == null ? "newindex metamethod failed" : r[1]);
            }
            Marshal.push(l, state, Boolean.TRUE);
            return 1;
        }
        return fail(l, state, "attempted index of non-table");
    }
}
