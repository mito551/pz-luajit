package pzluajit.vm;

import pzluajit.ffi.LuaJit;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.Coroutine;
import se.krka.kahlua.vm.JavaFunction;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.LuaClosure;

import java.lang.foreign.MemorySegment;

/** Java value <-> Lua stack slot codec. Only Double crosses as a Lua number. */
public final class Marshal {
    private Marshal() {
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
            double d = LuaJit.toNumber(l, idx);
            // stock BoxedStaticValues.toDouble caches small integers, which normalizes -0.0 to +0.0
            if (d == 0.0) {
                d = 0.0;
            }
            return d;
        }
        if (t == LuaJit.LUA_TBOOLEAN) {
            return LuaJit.toBoolean(l, idx);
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
        if (t == LuaJit.LUA_TTABLE) {
            Object foreign = s.bridge.foreignObjectAt(l, idx);
            if (foreign != null) {
                return foreign;
            }
            return s.registry.wrapAt(l, idx);
        }
        if (t == LuaJit.LUA_TTHREAD) {
            return s.registry.wrapAt(l, idx);
        }
        if (t == LuaJit.LUA_TFUNCTION) {
            Object fn = s.bridge.popJavaFunctionOrNull(l, idx);
            if (fn != null) {
                return fn;
            }
            return s.registry.wrapAt(l, idx);
        }
        throw new UnsupportedOperationException("pz-luajit: cannot unmarshal Lua type " + t);
    }

    private static void pushProxy(MemorySegment l, LuaState s, LuaState proxyState, int ref) {
        if (proxyState != s) {
            throw new IllegalStateException("pz-luajit: a Lua function or coroutine cannot cross into another Lua state");
        }
        LuaJit.rawGetI(l, LuaJit.LUA_REGISTRYINDEX, ref);
    }
}
