package pzluajit.vm;

import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.JavaFunction;
import se.krka.kahlua.vm.KahluaTable;

import java.lang.foreign.MemorySegment;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Class-metatable BFS lookup, invalidation cache, and {@code __index}/{@code __newindex}
 * chain dispatch over a {@link LuaState}'s {@code __classmetatables} table.
 */
public final class ClassMetatables {
    private static final Object NO_MT = new Object();
    private static final ThreadLocal<Boolean> IN_CM_WALK = ThreadLocal.withInitial(() -> Boolean.FALSE);
    /** Lua's own limit on __index/__newindex chains (lvm.c MAXTAGLOOP). */
    private static final int MAXTAGLOOP = 100;

    private final LuaState state;
    private KahluaTableImpl classCmTable;
    private final Map<Class<?>, Object> classMtCache = new ConcurrentHashMap<>();
    private final Set<KahluaTable> gcEnsured = Collections.newSetFromMap(new IdentityHashMap<>());

    ClassMetatables(LuaState state) {
        this.state = state;
    }

    void reset(KahluaTableImpl cmTable) {
        classCmTable = cmTable;
        classMtCache.clear();
        gcEnsured.clear();
    }

    void invalidateIf(KahluaTableImpl table) {
        if (classCmTable == table) {
            classMtCache.clear();
            gcEnsured.clear();
        }
    }

    /** Returns true the first time a class metatable is attached to a userdata (caller ensures __gc once). */
    boolean claimEnsureGc(KahluaTable mt) {
        return gcEnsured.add(mt);
    }

    /** Stock Kahlua BFS over superclass then interfaces against __classmetatables, with invalidation. */
    public KahluaTable forClass(Class<?> cls) {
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

    int indexInto(MemorySegment l, Object o, Object k) {
        KahluaTable mt = o == null ? null : forClass(o.getClass());
        if (mt == null) {
            return LuaBridge.fail(l, state, "attempt to index a userdata value");
        }
        Object op = mt.rawget("__index");
        for (int hops = 0; op instanceof KahluaTableImpl t; op = nextHandler(t, "__index")) {
            if (++hops > MAXTAGLOOP) {
                return LuaBridge.fail(l, state, "loop in gettable");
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
                return LuaBridge.fail(l, state, r[1] == null ? "index metamethod failed" : r[1]);
            }
            op = r.length > 1 ? r[1] : null;
        }
        Marshal.push(l, state, Boolean.TRUE);
        Marshal.push(l, state, op);
        return 2;
    }

    int setInto(MemorySegment l, Object o, Object k, Object v) {
        KahluaTable mt = o == null ? null : forClass(o.getClass());
        if (mt == null) {
            return LuaBridge.fail(l, state, "attempted index of non-table");
        }
        Object op = mt.rawget("__newindex");
        for (int hops = 0; op instanceof KahluaTableImpl t; op = nextHandler(t, "__newindex")) {
            if (++hops > MAXTAGLOOP) {
                return LuaBridge.fail(l, state, "loop in settable");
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
                return LuaBridge.fail(l, state, r[1] == null ? "newindex metamethod failed" : r[1]);
            }
            Marshal.push(l, state, Boolean.TRUE);
            return 1;
        }
        return LuaBridge.fail(l, state, "attempted index of non-table");
    }

    /** Next hop of a handler chain, as Lua does it: the raw field of t's metatable, not of t. */
    private static Object nextHandler(KahluaTableImpl t, String event) {
        KahluaTable mt = t.getMetatable();
        return mt instanceof KahluaTableImpl m ? m.delegate.get(event) : null;
    }
}
