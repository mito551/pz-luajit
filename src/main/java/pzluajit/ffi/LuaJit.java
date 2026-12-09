package pzluajit.ffi;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;

/** Downcall MethodHandles onto libluajit, named as in C. size_t maps to 64-bit long on both platforms. */
public final class LuaJit {
    public static final int LUA_MULTRET = -1;
    public static final int LUA_OK = 0;

    public static final int LUA_REGISTRYINDEX = -10000;
    public static final int LUA_GLOBALSINDEX = -10002;
    /** lua_upvalueindex(1): upvalues of the running C closure. */
    public static final int LUA_UPVALUEINDEX1 = -10003;

    public static final int LUA_TNONE = -1;
    public static final int LUA_TNIL = 0;
    public static final int LUA_TBOOLEAN = 1;
    public static final int LUA_TNUMBER = 3;
    public static final int LUA_TSTRING = 4;
    public static final int LUA_TTABLE = 5;
    public static final int LUA_TFUNCTION = 6;
    public static final int LUA_TUSERDATA = 7;
    public static final int LUA_TTHREAD = 8;

    private static final Linker LINKER = Linker.nativeLinker();
    private static final SymbolLookup LIB = SymbolLookup.libraryLookup(NativeLib.resolve(), Arena.global());

    public static final MethodHandle luaL_newstate = down("luaL_newstate", FunctionDescriptor.of(ValueLayout.ADDRESS));
    public static final MethodHandle luaL_openlibs = down("luaL_openlibs",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
    public static final MethodHandle luaL_loadbuffer = down("luaL_loadbuffer",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_LONG, ValueLayout.ADDRESS));
    public static final MethodHandle lua_pcall = down("lua_pcall",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
    public static final MethodHandle lua_gettop = down("lua_gettop",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    public static final MethodHandle lua_tolstring = down("lua_tolstring",
            FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    public static final MethodHandle lua_settop = down("lua_settop",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    public static final MethodHandle lua_close = down("lua_close", FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));

    public static final MethodHandle lua_type = down("lua_type",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    public static final MethodHandle lua_tonumber = down("lua_tonumber",
            FunctionDescriptor.of(ValueLayout.JAVA_DOUBLE, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    public static final MethodHandle lua_toboolean = down("lua_toboolean",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    public static final MethodHandle lua_touserdata = down("lua_touserdata",
            FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));

    public static final MethodHandle lua_pushnil = down("lua_pushnil",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
    public static final MethodHandle lua_pushnumber = down("lua_pushnumber",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    public static final MethodHandle lua_pushboolean = down("lua_pushboolean",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    public static final MethodHandle lua_pushlstring = down("lua_pushlstring",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_LONG));
    public static final MethodHandle lua_pushvalue = down("lua_pushvalue",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    public static final MethodHandle lua_pushcclosure = down("lua_pushcclosure",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));

    public static final MethodHandle lua_newuserdata = down("lua_newuserdata",
            FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_LONG));
    public static final MethodHandle lua_setmetatable = down("lua_setmetatable",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    public static final MethodHandle lua_getmetatable = down("lua_getmetatable",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));

    public static final MethodHandle lua_rawget = down("lua_rawget",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    public static final MethodHandle lua_rawgeti = down("lua_rawgeti",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
    public static final MethodHandle lua_rawset = down("lua_rawset",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    public static final MethodHandle lua_rawseti = down("lua_rawseti",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
    public static final MethodHandle lua_replace = down("lua_replace",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    public static final MethodHandle lua_setfield = down("lua_setfield",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    public static final MethodHandle lua_setfenv = down("lua_setfenv",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));

    public static final MethodHandle luaL_ref = down("luaL_ref",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    public static final MethodHandle luaL_unref = down("luaL_unref",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));

    public static final MethodHandle lua_createtable = down("lua_createtable",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
    public static final MethodHandle lua_next = down("lua_next",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    public static final MethodHandle lua_atpanic = down("lua_atpanic",
            FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));

    // Thin static wrappers, so call sites read like C and use a plain long for L.

    public static int lua_gettop_ptr(MemorySegment l) { return callInt(lua_gettop, l); }
    public static void lua_settop_ptr(MemorySegment l, int n) { callVoid(lua_settop, l, n); }
    public static void lua_pop(MemorySegment l, int n) { callVoid(lua_settop, l, -n - 1); }
    public static int lua_type_ptr(MemorySegment l, int idx) { return callInt(lua_type, l, idx); }
    public static double lua_tonumber_ptr(MemorySegment l, int idx) { return callDouble(lua_tonumber, l, idx); }
    public static int lua_toboolean_ptr(MemorySegment l, int idx) { return callInt(lua_toboolean, l, idx); }
    public static void lua_pushnil_ptr(MemorySegment l) { callVoid(lua_pushnil, l); }
    public static void lua_pushnumber_ptr(MemorySegment l, double v) { callVoid(lua_pushnumber, l, v); }
    public static void lua_pushvalue_ptr(MemorySegment l, int idx) { callVoid(lua_pushvalue, l, idx); }
    public static void lua_rawget_ptr(MemorySegment l, int idx) { callVoid(lua_rawget, l, idx); }
    public static void lua_rawgeti_ptr(MemorySegment l, int idx, int n) { callVoid(lua_rawgeti, l, idx, n); }
    public static void lua_rawset_ptr(MemorySegment l, int idx) { callVoid(lua_rawset, l, idx); }
    public static int lua_pcall_ptr(MemorySegment l, int nargs, int nresults, int errfunc) {
        return callInt(lua_pcall, l, nargs, nresults, errfunc);
    }
    public static int luaL_ref_ptr(MemorySegment l, int t) { return callInt(luaL_ref, l, t); }
    public static void luaL_unref_ptr(MemorySegment l, int t, int ref) { callVoid(luaL_unref, l, t, ref); }
    public static void lua_createtable_ptr(MemorySegment l, int narr, int nrec) { callVoid(lua_createtable, l, narr, nrec); }
    public static int lua_next_ptr(MemorySegment l, int idx) { return callInt(lua_next, l, idx); }

    private static MethodHandle down(String name, FunctionDescriptor descriptor) {
        MemorySegment symbol = LIB.find(name)
                .orElseThrow(() -> new NoSuchMethodError("pz-luajit: missing symbol " + name));
        return LINKER.downcallHandle(symbol, descriptor);
    }

    public static int callInt(MethodHandle h, Object... args) {
        try {
            return (int) h.invokeWithArguments(args);
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }

    public static double callDouble(MethodHandle h, Object... args) {
        try {
            return (double) h.invokeWithArguments(args);
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }

    public static MemorySegment callPtr(MethodHandle h, Object... args) {
        try {
            return (MemorySegment) h.invokeWithArguments(args);
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }

    public static void callVoid(MethodHandle h, Object... args) {
        try {
            h.invokeWithArguments(args);
        } catch (Throwable t) {
            throw new RuntimeException(t);
        }
    }
}
