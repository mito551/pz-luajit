package pzluajit.vm;

import pzluajit.ffi.LuaJit;
import se.krka.kahlua.vm.JavaFunction;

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
            return LuaJit.callDouble(LuaJit.lua_tonumber, l, idx);
        }
        if (t == LuaJit.LUA_TBOOLEAN) {
            return LuaJit.callInt(LuaJit.lua_toboolean, l, idx) != 0;
        }
        if (t == LuaJit.LUA_TSTRING) {
            try (Arena arena = Arena.ofConfined()) {
                byte[] bytes = s.tolstringBytes(arena, idx);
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
        if (t == LuaJit.LUA_TFUNCTION) {
            return popJavaFunction(l, s, idx);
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

    private static void pushJavaFunction(MemorySegment l, LuaState s, JavaFunction fn) {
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
        // [wf, f] -> [f]
        LuaJit.callVoid(LuaJit.lua_replace, l, 1);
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
            LuaJit.callVoid(LuaJit.lua_rawgeti, l, LuaJit.LUA_REGISTRYINDEX, s.mtRef);
            LuaJit.callInt(LuaJit.lua_setmetatable, l, -2);
            LuaJit.callVoid(LuaJit.lua_pushvalue, l, -1);
            LuaJit.callVoid(LuaJit.lua_rawseti, l, -3, id); // udw[id] = ud
        }
        // [udw, ud] -> [ud]
        LuaJit.callVoid(LuaJit.lua_replace, l, 1);
    }

    private static int readId(MemorySegment ud) {
        try (Arena arena = Arena.ofConfined()) {
            return ud.reinterpret(4, arena, null).get(ValueLayout.JAVA_INT, 0);
        }
    }

    private static Object popJavaFunction(MemorySegment l, LuaState s, int idx) {
        int base = LuaJit.callInt(LuaJit.lua_gettop, l);
        try {
            LuaJit.callVoid(LuaJit.lua_rawgeti, l, LuaJit.LUA_REGISTRYINDEX, s.jfidsRef);
            LuaJit.callVoid(LuaJit.lua_pushvalue, l, idx);
            LuaJit.callVoid(LuaJit.lua_rawget, l, -2); // jfids[f] = id
            if (LuaJit.callInt(LuaJit.lua_type, l, -1) != LuaJit.LUA_TNUMBER) {
                throw new UnsupportedOperationException("pz-luajit: cannot unmarshal Lua function (not a JavaFunction wrapper)");
            }
            int id = (int) LuaJit.callDouble(LuaJit.lua_tonumber, l, -1);
            Object fn = s.handles().get(id);
            if (fn == null) {
                throw new IllegalStateException("pz-luajit: handle " + id + " is released");
            }
            return fn;
        } finally {
            s.settop(base);
        }
    }
}
