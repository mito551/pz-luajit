package pzluajit.ffi;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Typed FFM seam onto libluajit using {@code invokeExact} downcalls.
 * Owns all {@link FunctionDescriptor}, {@link Arena}, {@link ValueLayout},
 * C-string codec, userdata int-id layout, and upcall stub mechanics.
 */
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
    private static final FunctionDescriptor CFUNCTION_DESC =
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS);

    private static final MethodHandle LUA_L_NEWSTATE = down("luaL_newstate",
            FunctionDescriptor.of(ValueLayout.ADDRESS));
    private static final MethodHandle LUA_L_OPENLIBS = down("luaL_openlibs",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
    private static final MethodHandle LUA_L_LOADBUFFER = down("luaL_loadbuffer",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_LONG, ValueLayout.ADDRESS));
    private static final MethodHandle LUA_PCALL = down("lua_pcall",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_GETTOP = down("lua_gettop",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    private static final MethodHandle LUA_TOLSTRING = down("lua_tolstring",
            FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    private static final MethodHandle LUA_SETTOP = down("lua_settop",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_CLOSE = down("lua_close",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));

    private static final MethodHandle LUA_TYPE = down("lua_type",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_TONUMBER = down("lua_tonumber",
            FunctionDescriptor.of(ValueLayout.JAVA_DOUBLE, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_TOBOOLEAN = down("lua_toboolean",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_TOUSERDATA = down("lua_touserdata",
            FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));

    private static final MethodHandle LUA_PUSHNIL = down("lua_pushnil",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
    private static final MethodHandle LUA_PUSHNUMBER = down("lua_pushnumber",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    private static final MethodHandle LUA_PUSHBOOLEAN = down("lua_pushboolean",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_PUSHLSTRING = down("lua_pushlstring",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_LONG));
    private static final MethodHandle LUA_PUSHVALUE = down("lua_pushvalue",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_PUSHCCLOSURE = down("lua_pushcclosure",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));

    private static final MethodHandle LUA_NEWUSERDATA = down("lua_newuserdata",
            FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_LONG));
    private static final MethodHandle LUA_SETMETATABLE = down("lua_setmetatable",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_GETMETATABLE = down("lua_getmetatable",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));

    private static final MethodHandle LUA_RAWGET = down("lua_rawget",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_RAWGETI = down("lua_rawgeti",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_RAWSET = down("lua_rawset",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_RAWSETI = down("lua_rawseti",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_REPLACE = down("lua_replace",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_SETFIELD = down("lua_setfield",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    private static final MethodHandle LUA_SETFENV = down("lua_setfenv",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));

    private static final MethodHandle LUA_L_REF = down("luaL_ref",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_L_UNREF = down("luaL_unref",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));

    private static final MethodHandle LUA_CREATETABLE = down("lua_createtable",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_NEXT = down("lua_next",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));

    private LuaJit() {
    }

    private static MethodHandle down(String name, FunctionDescriptor descriptor) {
        MemorySegment symbol = LIB.find(name)
                .orElseThrow(() -> new NoSuchMethodError("pz-luajit: missing symbol " + name));
        return LINKER.downcallHandle(symbol, descriptor);
    }

    /** Allocates a permanent C-function upcall stub (call once statically per handler). */
    public static MemorySegment createUpcallStub(MethodHandle target) {
        return LINKER.upcallStub(target, CFUNCTION_DESC, Arena.global());
    }

    // ---- Lifecycle ----

    public static MemorySegment newState() {
        try {
            return (MemorySegment) LUA_L_NEWSTATE.invokeExact();
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void openLibs(MemorySegment l) {
        try {
            LUA_L_OPENLIBS.invokeExact(l);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void close(MemorySegment l) {
        try {
            LUA_CLOSE.invokeExact(l);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    // ---- Stack ----

    public static int getTop(MemorySegment l) {
        try {
            return (int) LUA_GETTOP.invokeExact(l);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void setTop(MemorySegment l, int n) {
        try {
            LUA_SETTOP.invokeExact(l, n);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pop(MemorySegment l, int n) {
        setTop(l, -n - 1);
    }

    public static void pushValue(MemorySegment l, int idx) {
        try {
            LUA_PUSHVALUE.invokeExact(l, idx);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void replace(MemorySegment l, int idx) {
        try {
            LUA_REPLACE.invokeExact(l, idx);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    // ---- Types & readers ----

    public static int type(MemorySegment l, int idx) {
        try {
            return (int) LUA_TYPE.invokeExact(l, idx);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static double toNumber(MemorySegment l, int idx) {
        try {
            return (double) LUA_TONUMBER.invokeExact(l, idx);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static boolean toBoolean(MemorySegment l, int idx) {
        try {
            return (int) LUA_TOBOOLEAN.invokeExact(l, idx) != 0;
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static MemorySegment toUserdata(MemorySegment l, int idx) {
        try {
            return (MemorySegment) LUA_TOUSERDATA.invokeExact(l, idx);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    /** Reads the value at idx as raw Lua string bytes; null if not a string or number. Converts numbers in place. */
    public static byte[] toLStringBytes(MemorySegment l, int idx) {
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment sizePtr = arena.allocate(ValueLayout.JAVA_LONG);
            MemorySegment p = (MemorySegment) LUA_TOLSTRING.invokeExact(l, idx, sizePtr);
            if (p.address() == 0) {
                return null;
            }
            long size = sizePtr.get(ValueLayout.JAVA_LONG, 0);
            return p.reinterpret(size, arena, null).toArray(ValueLayout.JAVA_BYTE);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    /** Reads the value at idx as UTF-8 String; null if not a string or number. */
    public static String toUtf8String(MemorySegment l, int idx) {
        byte[] bytes = toLStringBytes(l, idx);
        return bytes != null ? new String(bytes, StandardCharsets.UTF_8) : null;
    }

    /** Reads the owning lua_State pointer stored in upvalue 1 of a bridge C closure. */
    public static long upvalueStateAddress(MemorySegment l) {
        return (long) toNumber(l, LUA_UPVALUEINDEX1);
    }

    // ---- Push & codecs ----

    public static void pushNil(MemorySegment l) {
        try {
            LUA_PUSHNIL.invokeExact(l);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pushNumber(MemorySegment l, double v) {
        try {
            LUA_PUSHNUMBER.invokeExact(l, v);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pushBoolean(MemorySegment l, boolean b) {
        try {
            LUA_PUSHBOOLEAN.invokeExact(l, b ? 1 : 0);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pushBytes(MemorySegment l, byte[] bytes) {
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment seg = bytes.length == 0
                    ? arena.allocate(1, 1)
                    : arena.allocateFrom(ValueLayout.JAVA_BYTE, bytes);
            LUA_PUSHLSTRING.invokeExact(l, seg, (long) bytes.length);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pushString(MemorySegment l, String s) {
        pushBytes(l, s.getBytes(StandardCharsets.UTF_8));
    }

    public static void pushCClosure(MemorySegment l, MemorySegment fn, int nupvalues) {
        try {
            LUA_PUSHCCLOSURE.invokeExact(l, fn, nupvalues);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    /** Allocates a 4-byte userdata on the Lua stack storing {@code id}. */
    public static MemorySegment newUserdataInt(MemorySegment l, int id) {
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment ud = (MemorySegment) LUA_NEWUSERDATA.invokeExact(l, 4L);
            ud.reinterpret(4, arena, null).set(ValueLayout.JAVA_INT, 0, id);
            return ud;
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    /** Reads the 4-byte handle id from a non-null userdata segment. */
    public static int readUserdataInt(MemorySegment ud) {
        try (Arena arena = Arena.ofConfined()) {
            return ud.reinterpret(4, arena, null).get(ValueLayout.JAVA_INT, 0);
        }
    }

    /** Reads the 4-byte handle id from userdata at stack slot {@code idx}, or -1 if null. */
    public static int readUserdataIntAt(MemorySegment l, int idx) {
        MemorySegment ud = toUserdata(l, idx);
        return ud.address() == 0 ? -1 : readUserdataInt(ud);
    }

    // ---- Tables, metatables, registry & chunks ----

    public static void createTable(MemorySegment l, int narr, int nrec) {
        try {
            LUA_CREATETABLE.invokeExact(l, narr, nrec);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void rawGet(MemorySegment l, int idx) {
        try {
            LUA_RAWGET.invokeExact(l, idx);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void rawGetI(MemorySegment l, int idx, int n) {
        try {
            LUA_RAWGETI.invokeExact(l, idx, n);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void rawSet(MemorySegment l, int idx) {
        try {
            LUA_RAWSET.invokeExact(l, idx);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void rawSetI(MemorySegment l, int idx, int n) {
        try {
            LUA_RAWSETI.invokeExact(l, idx, n);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void setField(MemorySegment l, int tableIdx, String name) {
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment cname = cstr(arena, name.getBytes(StandardCharsets.UTF_8));
            LUA_SETFIELD.invokeExact(l, tableIdx, cname);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int setMetatable(MemorySegment l, int idx) {
        try {
            return (int) LUA_SETMETATABLE.invokeExact(l, idx);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static boolean getMetatable(MemorySegment l, int idx) {
        try {
            return (int) LUA_GETMETATABLE.invokeExact(l, idx) != 0;
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int setFenv(MemorySegment l, int idx) {
        try {
            return (int) LUA_SETFENV.invokeExact(l, idx);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int ref(MemorySegment l, int tableIdx) {
        try {
            return (int) LUA_L_REF.invokeExact(l, tableIdx);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void unref(MemorySegment l, int tableIdx, int ref) {
        try {
            LUA_L_UNREF.invokeExact(l, tableIdx, ref);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static boolean next(MemorySegment l, int idx) {
        try {
            return (int) LUA_NEXT.invokeExact(l, idx) != 0;
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int loadBuffer(MemorySegment l, byte[] src, String chunkName) {
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment name = cstr(arena, chunkName.getBytes(StandardCharsets.UTF_8));
            MemorySegment source = cstr(arena, src);
            return (int) LUA_L_LOADBUFFER.invokeExact(l, source, (long) src.length, name);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int pcall(MemorySegment l, int nargs, int nresults, int errfunc) {
        try {
            return (int) LUA_PCALL.invokeExact(l, nargs, nresults, errfunc);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    private static MemorySegment cstr(Arena arena, byte[] bytes) {
        return arena.allocateFrom(ValueLayout.JAVA_BYTE, Arrays.copyOf(bytes, bytes.length + 1));
    }

    private static RuntimeException wrap(Throwable t) {
        if (t instanceof RuntimeException re) {
            return re;
        }
        if (t instanceof Error err) {
            throw err;
        }
        return new RuntimeException(t);
    }
}
