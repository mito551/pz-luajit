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
    private static final Double[] INTS = new Double[BOX_RANGE * 2 + 1];
    private static final Double[] HALFS = new Double[BOX_RANGE * 2];

    static {
        for (int i = -BOX_RANGE; i <= BOX_RANGE; i++) {
            INTS[i + BOX_RANGE] = (double) i;
        }
        for (int i = -BOX_RANGE; i < BOX_RANGE; i++) {
            HALFS[i + BOX_RANGE] = i + 0.5;
        }
    }

    private Marshal() {
    }

    /** Boxes {@code d} using the static cache (normalizing {@code -0.0} to {@code +0.0}). Kept <35 B for C2 inlining. */
    public static Double boxDouble(double d) {
        int iv = (int) d;
        int idx = iv + BOX_RANGE;
        if ((double) iv == d && idx >= 0 && idx < INTS.length) {
            return INTS[idx];
        }
        return boxDoubleSlow(d);
    }

    private static Double boxDoubleSlow(double d) {
        double shifted = d - 0.5;
        int hv = (int) shifted;
        int hidx = hv + BOX_RANGE;
        if ((double) hv == shifted && hidx >= 0 && hidx < HALFS.length) {
            return HALFS[hidx];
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
        return decodePzVal(s, tag, seg, offset);
    }

    /** Overload when {@code tag} was already returned in a register by C (avoids re-reading tag byte). */
    public static Object decodePzVal(LuaState s, int tag, MemorySegment seg, long offset) {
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
                return s.decodeLuaString(addr, len);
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
