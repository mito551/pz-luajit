package pzluajit.vm;

import pzluajit.ffi.LuaJit;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.Coroutine;
import se.krka.kahlua.vm.JavaFunction;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.LuaClosure;

import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;

/** Java value <-> Lua stack slot & PzVal codec. Only Double crosses as a Lua number. */
public final class Marshal {
    /** Sentinel returned by {@link #decodePzVal} when an unproxied GCobj needs stack wrapping. */
    public static final Object NEEDS_SLOW_POP = new Object();

    // Zero-alloc Double cache matching zombie.core.BoxedStaticValues (-10000..10000 ints & .5s)
    // without coupling pzluajit.vm to zombie.* for standalone unit tests.
    private static final int BOX_RANGE = 10_000;
    private static final Double[] POS_INTS = new Double[BOX_RANGE];
    private static final Double[] NEG_INTS = new Double[BOX_RANGE];
    private static final Double[] POS_HALFS = new Double[BOX_RANGE];
    private static final Double[] NEG_HALFS = new Double[BOX_RANGE];

    static {
        for (int i = 0; i < BOX_RANGE; i++) {
            POS_INTS[i] = (double) i;
            NEG_INTS[i] = -(double) i;
            POS_HALFS[i] = i + 0.5;
            NEG_HALFS[i] = -(i + 0.5);
        }
        NEG_INTS[0] = POS_INTS[0]; // normalize -0.0 -> +0.0
    }

    private Marshal() {
    }

    /** Boxes {@code d} using the static cache (normalizing {@code -0.0} to {@code +0.0}). */
    public static Double boxDouble(double d) {
        if (d == 0.0) {
            return POS_INTS[0];
        }
        if (d > -BOX_RANGE && d < BOX_RANGE) {
            double abs = d < 0.0 ? -d : d;
            int iv = (int) abs;
            if ((double) iv == abs) {
                return d < 0.0 ? NEG_INTS[iv] : POS_INTS[iv];
            }
            if ((double) iv == abs - 0.5) {
                return d < 0.0 ? NEG_HALFS[iv] : POS_HALFS[iv];
            }
        }
        return d;
    }

    /**
     * Decodes a 16-byte native {@code PzVal} at {@code seg + offset} with zero FFM downcalls.
     * Returns {@link #NEEDS_SLOW_POP} when an unproxied table/function/thread or collected weak proxy
     * needs slow stack wrapping.
     */
    public static Object decodePzVal(LuaState s, MemorySegment seg, long offset) {
        int tag = seg.get(ValueLayout.JAVA_BYTE, offset + LuaJit.PZ_VAL_TAG_OFF) & 0xFF;
        switch (tag) {
            case LuaJit.PZ_TAG_NIL:
                return null;
            case LuaJit.PZ_TAG_NUM:
                return boxDouble(seg.get(ValueLayout.JAVA_DOUBLE, offset + LuaJit.PZ_VAL_DATA_OFF));
            case LuaJit.PZ_TAG_BOOL:
                return seg.get(ValueLayout.JAVA_LONG, offset + LuaJit.PZ_VAL_DATA_OFF) != 0L
                        ? Boolean.TRUE : Boolean.FALSE;
            case LuaJit.PZ_TAG_STR: {
                int len = seg.get(ValueLayout.JAVA_INT, offset + LuaJit.PZ_VAL_AUX_OFF);
                long addr = seg.get(ValueLayout.JAVA_LONG, offset + LuaJit.PZ_VAL_DATA_OFF);
                return LuaJit.readUtf8FromPtr(addr, len);
            }
            case LuaJit.PZ_TAG_USERDATA:
            case LuaJit.PZ_TAG_FUNC_JAVA:
            case LuaJit.PZ_TAG_FOREIGN_TAB: {
                int id = (int) seg.get(ValueLayout.JAVA_LONG, offset + LuaJit.PZ_VAL_DATA_OFF);
                Object o = s.registry.getHandle(id);
                if (o == null) {
                    throw new IllegalStateException("pz-luajit: handle " + id + " is released");
                }
                return o;
            }
            case LuaJit.PZ_TAG_TABLE_PROXY:
            case LuaJit.PZ_TAG_FUNC_PROXY:
            case LuaJit.PZ_TAG_THREAD_PROXY: {
                int proxyId = (int) seg.get(ValueLayout.JAVA_LONG, offset + LuaJit.PZ_VAL_DATA_OFF);
                Object proxy = s.registry.getProxy(proxyId);
                return proxy != null ? proxy : NEEDS_SLOW_POP;
            }
            default:
                return NEEDS_SLOW_POP;
        }
    }

    public static void push(MemorySegment l, LuaState s, Object v) {
        if (v == null) {
            LuaJit.pushNil(l);
        } else if (v instanceof Double d) {
            LuaJit.pushNumber(l, d);
        } else if (v instanceof Boolean b) {
            LuaJit.pushBoolean(l, b);
        } else if (v instanceof String str) {
            LuaJit.pushString(l, str);
        } else if (v instanceof JavaFunction fn) {
            s.bridge.pushJavaFunction(l, fn);
        } else if (v instanceof KahluaTableImpl t && t.state != s) {
            // Another state's table crosses as a foreign front: same Java object, live reads/writes
            // through its own state. The upcall takes that state's lock while holding this one;
            // LuaState.acquire() bounds that wait, so opposite crossings error instead of deadlocking.
            s.bridge.pushForeignTable(l, t);
        } else if (v instanceof KahluaTableImpl t) {
            pushProxy(l, s, t.state, t.ref);
        } else if (v instanceof LuaClosure c) {
            pushProxy(l, s, c.state, c.ref);
        } else if (v instanceof Coroutine co) {
            pushProxy(l, s, co.state, co.ref);
        } else if (v instanceof KahluaTable) {
            s.bridge.pushForeignTable(l, v);
        } else {
            s.bridge.pushUserdata(l, v);
        }
    }

    /** Reads the value at idx without removing it. */
    public static Object pop(MemorySegment l, LuaState s, int idx) {
        int t = LuaJit.type(l, idx);
        if (t == LuaJit.LUA_TNIL || t == LuaJit.LUA_TNONE) {
            return null;
        }
        if (t == LuaJit.LUA_TNUMBER) {
            return boxDouble(LuaJit.toNumber(l, idx));
        }
        if (t == LuaJit.LUA_TBOOLEAN) {
            return LuaJit.toBoolean(l, idx) ? Boolean.TRUE : Boolean.FALSE;
        }
        if (t == LuaJit.LUA_TSTRING) {
            String str = LuaJit.toUtf8String(l, idx);
            if (str == null) {
                throw new IllegalStateException("pz-luajit: expected a string");
            }
            return str;
        }
        if (t == LuaJit.LUA_TUSERDATA) {
            int id = LuaJit.readUserdataIntAt(l, idx);
            Object o = s.registry.getHandle(id);
            if (o == null) {
                throw new IllegalStateException("pz-luajit: handle " + id + " is released");
            }
            return o;
        }
        if (t == LuaJit.LUA_TTABLE || t == LuaJit.LUA_TFUNCTION || t == LuaJit.LUA_TTHREAD) {
            int px = LuaJit.pzGetProxyAt(l, idx);
            if (px < 0) {
                // Foreign Table front table or pz_c_dispatch JavaFunction C closure
                Object h = s.registry.getHandle(~px);
                if (h == null) {
                    throw new IllegalStateException("pz-luajit: handle " + (~px) + " is released");
                }
                return h;
            }
            if (px > 0) {
                Object proxy = s.registry.getProxy(px - 1);
                if (proxy != null) {
                    return proxy;
                }
            }
            return s.registry.wrapAt(l, idx);
        }
        throw new UnsupportedOperationException("pz-luajit: cannot unmarshal Lua type " + t);
    }

    private static void pushProxy(MemorySegment l, LuaState s, LuaState proxyState, int ref) {
        if (proxyState != s) {
            throw new IllegalStateException("pz-luajit: a Lua function or coroutine cannot cross into another Lua state");
        }
        LuaJit.pushRegistryRef(l, ref);
    }
}
