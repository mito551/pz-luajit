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
