package pzluajit.vm;

import pzluajit.ffi.LuaJit;
import se.krka.kahlua.j2se.KahluaTableImpl;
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
    private int wfRef;
    private int jfidsRef;
    private int udwRef;
    private int mtRef;
    private int fwdRef;
    private int protofnRef;
    private int tablegetRef;
    private int tablesetRef;
    private int rebuildRef;
    private int slotRef;
    private int errcapRef;
    private int snapshotRef;
    private int tostrRef;
    private int fztdRef;
    private int fzRef;
    private int fznewRef;
    private int fznextRef;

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
            wfRef = refMember(l, bIdx, "wf");
            jfidsRef = refMember(l, bIdx, "jfids");
            udwRef = refMember(l, bIdx, "udw");
            mtRef = refMember(l, bIdx, "defaultMt");
            fwdRef = refMember(l, bIdx, "fwd");
            protofnRef = refMember(l, bIdx, "protofn");
            tablegetRef = refMember(l, bIdx, "tableget");
            tablesetRef = refMember(l, bIdx, "tableset");
            rebuildRef = refMember(l, bIdx, "rebuild");
            slotRef = refMember(l, bIdx, "slot");
            errcapRef = refMember(l, bIdx, "errcap");
            snapshotRef = refMember(l, bIdx, "snapshot");
            tostrRef = refMember(l, bIdx, "tostr");
            fztdRef = refMember(l, bIdx, "ftd");
            fzRef = refMember(l, bIdx, "fz");
            fznewRef = refMember(l, bIdx, "fznew");

            // Attach Java-side class-metatable dispatchers to defaultMt.
            LuaJit.rawGetI(l, LUA_REGISTRYINDEX, mtRef);
            pushStateClosure(l, CLASSIDX_STUB);
            LuaJit.setField(l, -2, "classidx");
            pushStateClosure(l, CLASSSET_STUB);
            LuaJit.setField(l, -2, "classset");
            LuaJit.pop(l, 1);

            // Attach foreign-table dispatchers to fz.
            LuaJit.rawGetI(l, LUA_REGISTRYINDEX, fzRef);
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
            fznextRef = LuaJit.ref(l, LUA_REGISTRYINDEX);
        }
    }

    // ---- Semantic entry points for internal vm modules ----

    void pushForwardTable(MemorySegment l) {
        LuaJit.rawGetI(l, LUA_REGISTRYINDEX, fwdRef);
    }

    void pushErrcap(MemorySegment l) {
        LuaJit.rawGetI(l, LUA_REGISTRYINDEX, errcapRef);
    }

    void pushProtofn(MemorySegment l) {
        LuaJit.rawGetI(l, LUA_REGISTRYINDEX, protofnRef);
    }

    Object snapshot(int maxn, boolean keepLocals) {
        return call(snapshotRef, (double) maxn, keepLocals);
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

    /** Populates bridge.lua's slot from scratch, rebuilds globals, and binds __classmetatables. */
    void rebuildEnvironment(KahluaTableImpl scratch) {
        KahluaTableImpl slot = registryTable(slotRef);
        slot.rawset("scratch", scratch);
        slot.rawset("string", scratch.rawget("string"));
        slot.rawset("table", scratch.rawget("table"));
        slot.rawset("tostring", scratch.rawget("tostring"));
        slot.rawset("fznext", registryValue(fznextRef));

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
        LuaJit.rawGetI(l, LUA_REGISTRYINDEX, wfRef);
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
            LuaJit.rawGetI(l, LUA_REGISTRYINDEX, jfidsRef);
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
        LuaJit.rawGetI(l, LUA_REGISTRYINDEX, udwRef);
        LuaJit.rawGetI(l, -1, id);
        if (LuaJit.type(l, -1) == LuaJit.LUA_TNIL) {
            LuaJit.pop(l, 1);
            LuaJit.newUserdataInt(l, id);
            KahluaTable cmt = classMetatableFor(v.getClass());
            if (cmt != null) {
                Marshal.push(l, state, cmt);
            } else {
                LuaJit.rawGetI(l, LUA_REGISTRYINDEX, mtRef);
            }
            LuaJit.setMetatable(l, -2);
            LuaJit.pushValue(l, -1);
            LuaJit.rawSetI(l, -3, id);
        }
        LuaJit.replace(l, -2);
    }

    void pushForeignTable(MemorySegment l, Object v) {
        int id = state.registry.putHandle(v);
        LuaJit.rawGetI(l, LUA_REGISTRYINDEX, fztdRef);
        LuaJit.rawGetI(l, -1, id);
        if (LuaJit.type(l, -1) == LuaJit.LUA_TTABLE) {
            LuaJit.replace(l, -2);
            return;
        }
        LuaJit.pop(l, 1);
        LuaJit.rawGetI(l, LUA_REGISTRYINDEX, fznewRef);
        LuaJit.pushNumber(l, (double) id);
        int status = LuaJit.pcall(l, 1, 1, 0);
        if (status != LUA_OK) {
            LuaJit.pop(l, 2);
            throw new IllegalStateException("pz-luajit: fznew failed");
        }
        LuaJit.replace(l, -2);
    }

    /** Returns the original Java KahluaTable if stack slot idx is a front table, else null. */
    Object foreignObjectAt(MemorySegment l, int idx) {
        int id = foreignMarkerId(l, idx);
        return id >= 0 ? state.registry.getHandle(id) : null;
    }

    /** Single __pzforeign metatable probe; leaves stack height unchanged. */
    private static int foreignMarkerId(MemorySegment l, int idx) {
        if (!LuaJit.getMetatable(l, idx)) {
            return -1;
        }
        int id = -1;
        LuaJit.pushString(l, "__pzforeign");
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
            MemorySegment l = state.L();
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
        try (LuaState.LuaFrame ignored = state.enter()) {
            MemorySegment l = state.L();
            LuaJit.rawGetI(l, LUA_REGISTRYINDEX, ref);
            return (KahluaTableImpl) state.registry.wrapAt(l, -1);
        }
    }

    private Object registryValue(int ref) {
        try (LuaState.LuaFrame ignored = state.enter()) {
            MemorySegment l = state.L();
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
        LuaState s = LuaState.stateForUpcall(l);
        if (s == null) {
            return 0;
        }
        // Java code run from this state must build its tables here, whatever thread it is on.
        LuaState prev = LuaState.current();
        LuaState.bindCurrent(s);
        try {
            return upcallDispatchInner(l, s);
        } finally {
            LuaState.bindCurrent(prev);
        }
    }

    private static int upcallDispatchInner(MemorySegment l, LuaState s) {
        s.lastJavaThrowable = null;
        try {
            int id = (int) LuaJit.toNumber(l, 1);
            int nargs = LuaJit.getTop(l) - 1;
            Object fn = s.registry.getHandle(id);
            if (!(fn instanceof JavaFunction jf)) {
                Marshal.push(l, s, Boolean.FALSE);
                Marshal.push(l, s, "pz-luajit: handle " + id + " is not a JavaFunction");
                return 2;
            }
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
        LuaState s = LuaState.stateForUpcall(l);
        if (s == null) {
            return 0;
        }
        int id = LuaJit.readUserdataIntAt(l, 1);
        if (id >= 0) {
            s.registry.markHandleReleased(id);
        }
        return 0;
    }

    private static int upcallClassIndex(MemorySegment l) {
        LuaState s = LuaState.stateForUpcall(l);
        if (s == null) {
            return 0;
        }
        int id = LuaJit.readUserdataIntAt(l, 1);
        if (id < 0) {
            Marshal.push(l, s, Boolean.FALSE);
            Marshal.push(l, s, "attempt to index a non-userdata value");
            return 2;
        }
        Object o = s.registry.getHandle(id);
        Object k = Marshal.pop(l, s, 2);
        return s.bridge.classIndexInto(l, o, k);
    }

    private static int upcallClassSet(MemorySegment l) {
        LuaState s = LuaState.stateForUpcall(l);
        if (s == null) {
            return 0;
        }
        int id = LuaJit.readUserdataIntAt(l, 1);
        if (id < 0) {
            Marshal.push(l, s, Boolean.FALSE);
            Marshal.push(l, s, "attempted index of non-table");
            return 2;
        }
        Object o = s.registry.getHandle(id);
        Object k = Marshal.pop(l, s, 2);
        Object v = Marshal.pop(l, s, 3);
        return s.bridge.classSetInto(l, o, k, v);
    }

    private static int upcallFzIdx(MemorySegment l) {
        LuaState s = LuaState.stateForUpcall(l);
        if (s == null) {
            return 0;
        }
        int id = foreignMarkerId(l, 1);
        if (id < 0) {
            Marshal.push(l, s, Boolean.FALSE);
            Marshal.push(l, s, "pz-luajit: foreign table marker missing");
            return 2;
        }
        Object o = s.registry.getHandle(id);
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
        LuaState s = LuaState.stateForUpcall(l);
        if (s == null) {
            return 0;
        }
        int id = foreignMarkerId(l, 1);
        if (id < 0) {
            Marshal.push(l, s, Boolean.FALSE);
            Marshal.push(l, s, "pz-luajit: foreign table marker missing");
            return 2;
        }
        Object o = s.registry.getHandle(id);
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

    private int classIndexInto(MemorySegment l, Object o, Object k) {
        KahluaTable mt = o == null ? null : classMetatableFor(o.getClass());
        if (mt == null) {
            Marshal.push(l, state, Boolean.FALSE);
            Marshal.push(l, state, "attempt to index a userdata value");
            return 2;
        }
        Object op = mt.rawget("__index");
        while (op instanceof KahluaTableImpl t) {
            Object v = t.rawget(k);
            if (v != null) {
                Marshal.push(l, state, Boolean.TRUE);
                Marshal.push(l, state, v);
                return 2;
            }
            op = t.rawget("__index");
        }
        if (op instanceof JavaFunction fn) {
            Object[] r = state.pcall(fn, o, k);
            if (r[0] == Boolean.FALSE) {
                Marshal.push(l, state, Boolean.FALSE);
                Marshal.push(l, state, r[1] == null ? "index metamethod failed" : r[1]);
                return 2;
            }
            Marshal.push(l, state, Boolean.TRUE);
            Marshal.push(l, state, r.length > 1 ? r[1] : null);
            return 2;
        }
        if (op != null) {
            Marshal.push(l, state, Boolean.TRUE);
            Marshal.push(l, state, op);
            return 2;
        }
        Marshal.push(l, state, Boolean.TRUE);
        Marshal.push(l, state, null);
        return 2;
    }

    private int classSetInto(MemorySegment l, Object o, Object k, Object v) {
        KahluaTable mt = o == null ? null : classMetatableFor(o.getClass());
        if (mt == null) {
            Marshal.push(l, state, Boolean.FALSE);
            Marshal.push(l, state, "attempted index of non-table");
            return 2;
        }
        Object op = mt.rawget("__newindex");
        while (op instanceof KahluaTableImpl t) {
            Object ex = t.rawget(k);
            if (ex != null) {
                t.rawset(k, v);
                Marshal.push(l, state, Boolean.TRUE);
                return 1;
            }
            op = t.rawget("__newindex");
        }
        if (op instanceof JavaFunction fn) {
            Object[] r = state.pcall(fn, o, k, v);
            if (r[0] == Boolean.FALSE) {
                Marshal.push(l, state, Boolean.FALSE);
                Marshal.push(l, state, r[1] == null ? "newindex metamethod failed" : r[1]);
                return 2;
            }
            Marshal.push(l, state, Boolean.TRUE);
            return 1;
        }
        Marshal.push(l, state, Boolean.FALSE);
        Marshal.push(l, state, "attempted index of non-table");
        return 2;
    }
}
