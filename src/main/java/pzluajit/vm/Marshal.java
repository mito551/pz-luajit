package pzluajit.vm;

import pzluajit.ffi.LuaJit;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.Coroutine;
import se.krka.kahlua.vm.JavaFunction;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.LuaClosure;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.nio.charset.StandardCharsets;

/** Java value <-> Lua stack slot. Only Double crosses as a Lua number. */
public final class Marshal {
    private Marshal() {
    }

    public static void push(MemorySegment l, LuaState s, Object v) {
        if (v == null) {
            LuaJit.callVoid(LuaJit.lua_pushnil, l);
        } else if (v instanceof Double d) {
            LuaJit.callVoid(LuaJit.lua_pushnumber, l, d);
        } else if (v instanceof Boolean b) {
            LuaJit.callVoid(LuaJit.lua_pushboolean, l, b ? 1 : 0);
        } else if (v instanceof String str) {
            pushString(l, str);
        } else if (v instanceof JavaFunction fn) {
            pushJavaFunction(l, s, fn);
        } else if (v instanceof KahluaTableImpl t) {
            pushProxy(l, s, t.state, t.ref);
        } else if (v instanceof LuaClosure c) {
            pushProxy(l, s, c.state, c.ref);
        } else if (v instanceof Coroutine co) {
            pushProxy(l, s, co.state, co.ref);
        } else if (v instanceof KahluaTable) {
            pushForeign(l, s, v);
        } else {
            pushUserdata(l, s, v);
        }
    }

    /** Reads the value at idx without removing it. */
    public static Object pop(MemorySegment l, LuaState s, int idx) {
        int t = LuaJit.callInt(LuaJit.lua_type, l, idx);
        if (t == LuaJit.LUA_TNIL || t == LuaJit.LUA_TNONE) {
            return null;
        }
        if (t == LuaJit.LUA_TNUMBER) {
            double d = LuaJit.callDouble(LuaJit.lua_tonumber, l, idx);
            // stock BoxedStaticValues.toDouble caches integer |x|<10000, which normalizes -0.0 to +0.0
            if (d == 0.0 && Math.abs(d) < 10000.0) {
                d = 0.0;
            }
            return d;
        }
        if (t == LuaJit.LUA_TBOOLEAN) {
            return LuaJit.callInt(LuaJit.lua_toboolean, l, idx) != 0;
        }
        if (t == LuaJit.LUA_TSTRING) {
            try (Arena arena = Arena.ofConfined()) {
                byte[] bytes = tolstringBytes(l.address(), arena, idx);
                if (bytes == null) {
                    throw new IllegalStateException("pz-luajit: expected a string");
                }
                return new String(bytes, StandardCharsets.UTF_8);
            }
        }
        if (t == LuaJit.LUA_TUSERDATA) {
            MemorySegment ud = LuaJit.callPtr(LuaJit.lua_touserdata, l, idx);
            int id = readId(ud);
            Object o = s.handles().get(id);
            if (o == null) {
                throw new IllegalStateException("pz-luajit: handle " + id + " is released");
            }
            return o;
        }
        if (t == LuaJit.LUA_TTABLE) {
            Object foreign = foreignMarker(l, s, idx);
            if (foreign != null) {
                return foreign;
            }
            return Proxies.wrapAt(l, s, idx);
        }
        if (t == LuaJit.LUA_TTHREAD) {
            return Proxies.wrapAt(l, s, idx);
        }
        if (t == LuaJit.LUA_TFUNCTION) {
            Object fn = popJavaFunctionOrNull(l, s, idx);
            if (fn != null) {
                return fn;
            }
            return Proxies.wrapAt(l, s, idx);
        }
        throw new UnsupportedOperationException("pz-luajit: cannot unmarshal Lua type " + t);
    }

    private static void pushString(MemorySegment l, String str) {
        try (Arena arena = Arena.ofConfined()) {
            byte[] bytes = str.getBytes(StandardCharsets.UTF_8);
            LuaJit.callVoid(LuaJit.lua_pushlstring, l,
                    arena.allocateFrom(ValueLayout.JAVA_BYTE, bytes), (long) bytes.length);
        }
    }

    /** Pushes a Java KahluaTable that is not ours as a front table backed by dispatch (Task 11). */
    private static void pushForeign(MemorySegment l, LuaState s, Object v) {
        int id = s.handles().put(v);
        LuaJit.callVoid(LuaJit.lua_rawgeti, l, LuaJit.LUA_REGISTRYINDEX, s.fztdRef);
        LuaJit.callVoid(LuaJit.lua_rawgeti, l, -1, id);
        if (LuaJit.callInt(LuaJit.lua_type, l, -1) == LuaJit.LUA_TTABLE) {
            LuaJit.callVoid(LuaJit.lua_replace, l, -2);
            return;
        }
        LuaJit.callVoid(LuaJit.lua_settop, l, -2); // pop the nil
        LuaJit.callVoid(LuaJit.lua_rawgeti, l, LuaJit.LUA_REGISTRYINDEX, s.fznewRef);
        LuaJit.callVoid(LuaJit.lua_pushnumber, l, (double) id);
        int status = LuaJit.callInt(LuaJit.lua_pcall, l, 1, 1, 0);
        if (status != LuaJit.LUA_OK) {
            LuaJit.callVoid(LuaJit.lua_settop, l, -2);
            throw new IllegalStateException("pz-luajit: fznew failed");
        }
        LuaJit.callVoid(LuaJit.lua_replace, l, -2); // drop the ftd table
    }

    /** Returns the original Java object if the table at idx is a front table, else null. */
    private static Object foreignMarker(MemorySegment l, LuaState s, int idx) {
        if (LuaJit.callInt(LuaJit.lua_getmetatable, l, idx) == 0) {
            return null;
        }
        try (Arena arena = Arena.ofConfined()) {
            byte[] name = "__pzforeign".getBytes(StandardCharsets.UTF_8);
            MemorySegment p = arena.allocate(name.length + 1, 1);
            for (int i = 0; i < name.length; i++) {
                p.set(ValueLayout.JAVA_BYTE, i, name[i]);
            }
            p.set(ValueLayout.JAVA_BYTE, name.length, (byte) 0);
            LuaJit.callVoid(LuaJit.lua_pushlstring, l, p, name.length);
            LuaJit.callVoid(LuaJit.lua_rawget, l, -2);
            int t = LuaJit.callInt(LuaJit.lua_type, l, -1);
            Object result = null;
            if (t == LuaJit.LUA_TNUMBER) {
                int id = (int) LuaJit.callDouble(LuaJit.lua_tonumber, l, -1);
                result = s.handles().get(id);
            }
            LuaJit.callVoid(LuaJit.lua_settop, l, -3);
            return result;
        }
    }

    private static void pushProxy(MemorySegment l, LuaState s, LuaState proxyState, int ref) {
        if (proxyState != s) {
            throw new IllegalStateException("pz-luajit: value belongs to another Lua state");
        }
        LuaJit.callVoid(LuaJit.lua_rawgeti, l, LuaJit.LUA_REGISTRYINDEX, ref);
    }

    static void pushJavaFunction(MemorySegment l, LuaState s, JavaFunction fn) {
        int id = s.handles().put(fn);
        LuaJit.callVoid(LuaJit.lua_rawgeti, l, LuaJit.LUA_REGISTRYINDEX, s.wfRef);
        LuaJit.callVoid(LuaJit.lua_rawgeti, l, -1, id);
        if (LuaJit.callInt(LuaJit.lua_type, l, -1) == LuaJit.LUA_TNIL) {
            s.settop(-2); // pop the nil
            LuaJit.callVoid(LuaJit.lua_rawgeti, l, LuaJit.LUA_REGISTRYINDEX, s.wrapRef);
            LuaJit.callVoid(LuaJit.lua_pushnumber, l, (double) id);
            int status = LuaJit.callInt(LuaJit.lua_pcall, l, 1, 1, 0);
            if (status != LuaJit.LUA_OK) {
                s.settop(-2); // pop the error message
                throw new IllegalStateException("pz-luajit: bridge wrap call failed");
            }
        }
        // [.., wf, f] -> [.., f]  (caller frames below stay intact)
        LuaJit.callVoid(LuaJit.lua_replace, l, -2);
    }

    private static void pushUserdata(MemorySegment l, LuaState s, Object v) {
        int id = s.handles().put(v);
        LuaJit.callVoid(LuaJit.lua_rawgeti, l, LuaJit.LUA_REGISTRYINDEX, s.udwRef);
        LuaJit.callVoid(LuaJit.lua_rawgeti, l, -1, id);
        if (LuaJit.callInt(LuaJit.lua_type, l, -1) == LuaJit.LUA_TNIL) {
            s.settop(-2); // pop the nil
            MemorySegment ud = LuaJit.callPtr(LuaJit.lua_newuserdata, l, 4L);
            try (Arena arena = Arena.ofConfined()) {
                ud.reinterpret(4, arena, null).set(ValueLayout.JAVA_INT, 0, id);
            }
            se.krka.kahlua.vm.KahluaTable cmt = s.classMetatableFor(v);
            if (cmt != null) {
                push(l, s, cmt);
            } else {
                LuaJit.callVoid(LuaJit.lua_rawgeti, l, LuaJit.LUA_REGISTRYINDEX, s.mtRef);
            }
            LuaJit.callInt(LuaJit.lua_setmetatable, l, -2);
            LuaJit.callVoid(LuaJit.lua_pushvalue, l, -1);
            LuaJit.callVoid(LuaJit.lua_rawseti, l, -3, id); // udw[id] = ud
        }
        // [.., udw, ud] -> [.., ud]  (caller frames below stay intact)
        LuaJit.callVoid(LuaJit.lua_replace, l, -2);
    }

    private static int readId(MemorySegment ud) {
        try (Arena arena = Arena.ofConfined()) {
            return ud.reinterpret(4, arena, null).get(ValueLayout.JAVA_INT, 0);
        }
    }

    /** null if the function is not a JavaFunction wrapper (caller falls back to a proxy). */
    private static Object popJavaFunctionOrNull(MemorySegment l, LuaState s, int idx) {
        int base = LuaJit.callInt(LuaJit.lua_gettop, l);
        // resolve negative indices before the rawgeti push shifts the top
        int abs = idx < 0 ? base + 1 + idx : idx;
        try {
            LuaJit.callVoid(LuaJit.lua_rawgeti, l, LuaJit.LUA_REGISTRYINDEX, s.jfidsRef);
            LuaJit.callVoid(LuaJit.lua_pushvalue, l, abs);
            LuaJit.callVoid(LuaJit.lua_rawget, l, -2); // jfids[f] = id
            if (LuaJit.callInt(LuaJit.lua_type, l, -1) != LuaJit.LUA_TNUMBER) {
                return null;
            }
            int id = (int) LuaJit.callDouble(LuaJit.lua_tonumber, l, -1);
            Object fn = s.handles().get(id);
            if (fn == null) {
                throw new IllegalStateException("pz-luajit: handle " + id + " is released");
            }
            return fn;
        } finally {
            LuaJit.lua_settop_ptr(l, base);
        }
    }

    /** lua_tolstring on an arbitrary stack; converts numbers in place. */
    private static byte[] tolstringBytes(long l, Arena arena, int idx) {
        MemorySegment sizePtr = arena.allocate(ValueLayout.JAVA_LONG);
        MemorySegment p = LuaJit.callPtr(LuaJit.lua_tolstring, MemorySegment.ofAddress(l), idx, sizePtr);
        if (p.address() == 0) {
            return null;
        }
        long size = sizePtr.get(ValueLayout.JAVA_LONG, 0);
        return p.reinterpret(size, arena, null).toArray(ValueLayout.JAVA_BYTE);
    }
}
