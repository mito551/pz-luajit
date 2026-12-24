package pzluajit.ffi;

import java.io.ByteArrayOutputStream;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Typed FFM seam onto libluajit + lj_pzbridge using {@code invokeExact} downcalls.
 * Uses {@link Linker.Option#critical(boolean)} strictly on pure, non-allocating,
 * non-throwing C functions. Owns all {@link FunctionDescriptor}, {@link Arena},
 * {@link ValueLayout}, {@code PzVal}/{@code PzCallFrame} struct offsets, and upcall stubs.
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

    // ---- lj_pzbridge.h shared value tags & binary struct layouts ----
    public static final int PZ_TAG_NIL = 0;
    public static final int PZ_TAG_BOOL = 1;
    public static final int PZ_TAG_NUM = 2;
    public static final int PZ_TAG_STR = 3;
    public static final int PZ_TAG_USERDATA = 4;
    public static final int PZ_TAG_TABLE_PROXY = 5;
    public static final int PZ_TAG_TABLE_NEW = 6;
    public static final int PZ_TAG_FUNC_PROXY = 7;
    public static final int PZ_TAG_FUNC_JAVA = 8;
    public static final int PZ_TAG_FUNC_NEW = 9;
    public static final int PZ_TAG_THREAD_PROXY = 10;
    public static final int PZ_TAG_THREAD_NEW = 11;
    public static final int PZ_TAG_FOREIGN_TAB = 12;
    public static final int PZ_TAG_REF = 13;
    public static final int PZ_TAG_SLOW = 14;

    public static final int PZ_MAX_INLINE_ARGS = 16;
    public static final int PZ_MAX_CALL_DEPTH = 128;
    public static final int PZ_VAL_SIZE = 16;
    public static final long PZ_VAL_TAG_OFF = 0L;
    public static final long PZ_VAL_AUX_OFF = 4L;
    public static final long PZ_VAL_DATA_OFF = 8L;

    public static final long PZ_CF_NARGS_OFF = 0L;
    public static final long PZ_CF_RET_COUNT_OFF = 4L;
    public static final long PZ_CF_RET_AUX_OFF = 8L;
    public static final long PZ_CF_ARGS_OFF = 16L;
    public static final long PZ_CF_RET_OFF = 16L + (long) PZ_MAX_INLINE_ARGS * PZ_VAL_SIZE;
    public static final long PZ_CF_SIZE = PZ_CF_RET_OFF + 2L * PZ_VAL_SIZE;

    // ---- Priority 7: PzFrameInfo & bulk wire constants ----
    public static final int PZ_FRAME_LUA = 0;
    public static final int PZ_FRAME_JAVA = 1;
    public static final int PZ_FRAME_C = 2;
    public static final int PZ_FRAME_SIZE = 32;
    public static final long PZ_FRAME_KIND_OFF = 0L;
    public static final long PZ_FRAME_LINE_OFF = 4L;
    public static final long PZ_FRAME_SRC_LEN_OFF = 8L;
    public static final long PZ_FRAME_NAME_LEN_OFF = 12L;
    public static final long PZ_FRAME_SRC_PTR_OFF = 16L;
    public static final long PZ_FRAME_NAME_PTR_OFF = 24L;
    public static final int PZ_FRAME_BUF_CAP = 128;

    public static final int PZ_WIRE_FALLBACK = -1;
    public static final int PZ_WIRE_NESTING = -2;
    public static final int PZ_WIRE_OVERFLOW = -3;
    public static final int PZ_WIRE_SCRATCH_CAP = 65536;

    // ---- Fused-call result codes (mirror lj_pzbridge.h) ----
    /** Invalid ref/arg shape: nothing ran, nothing was pushed; take the slow path. */
    public static final int PZ_FALLBACK = -1;
    public static final int PZ_CALL_ABSENT = 0;
    public static final int PZ_CALL_OK = 1;
    public static final int PZ_CALL_ERROR = 2;
    public static final int PZ_CALL_SKIPPED = 3;
    public static final int PZ_BOOL_FALSE = 0;
    public static final int PZ_BOOL_TRUE = 1;
    public static final int PZ_BOOL_OTHER = 2;
    public static final int PZ_BOOL_ERROR = -2;
    public static final int PZ_MAX_CALL_ARGS = 8;
    public static final int PZ_MAX_BATCH = 256;

    private static final Linker LINKER = Linker.nativeLinker();
    private static final Linker.Option CRITICAL = Linker.Option.critical(false);
    private static final SymbolLookup LIB = SymbolLookup.libraryLookup(NativeLib.resolve(), Arena.global());
    private static final FunctionDescriptor CFUNCTION_DESC =
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS);
    private static final FunctionDescriptor PZ_DISPATCH_DESC =
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_LONG);
    private static final FunctionDescriptor LUA_WRITER_DESC =
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_LONG, ValueLayout.ADDRESS);

    // ---- Stock Lua C API downcalls ----
    private static final MethodHandle LUA_L_NEWSTATE = down("luaL_newstate",
            FunctionDescriptor.of(ValueLayout.ADDRESS));
    private static final MethodHandle LUA_L_OPENLIBS = down("luaL_openlibs",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
    private static final MethodHandle LUA_L_LOADBUFFER = down("luaL_loadbuffer",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_LONG, ValueLayout.ADDRESS));
    private static final MethodHandle LUA_L_LOADBUFFERX = down("luaL_loadbufferx",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_LONG, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    private static final MethodHandle LUA_DUMP = down("lua_dump",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    private static final MethodHandle LUA_PCALL = down("lua_pcall",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_GETTOP = downCrit("lua_gettop",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    private static final MethodHandle LUA_TOLSTRING = down("lua_tolstring",
            FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    private static final MethodHandle LUA_SETTOP = down("lua_settop",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_CLOSE = down("lua_close",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));

    private static final MethodHandle LUA_TYPE = downCrit("lua_type",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_TONUMBER = downCrit("lua_tonumber",
            FunctionDescriptor.of(ValueLayout.JAVA_DOUBLE, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_TOBOOLEAN = downCrit("lua_toboolean",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_TOUSERDATA = downCrit("lua_touserdata",
            FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));

    private static final MethodHandle LUA_PUSHNIL = downCrit("lua_pushnil",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
    private static final MethodHandle LUA_PUSHNUMBER = downCrit("lua_pushnumber",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_DOUBLE));
    private static final MethodHandle LUA_PUSHBOOLEAN = downCrit("lua_pushboolean",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_PUSHLSTRING = down("lua_pushlstring",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_LONG));
    private static final MethodHandle LUA_PUSHVALUE = downCrit("lua_pushvalue",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_PUSHTHREAD = downCrit("lua_pushthread",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    private static final MethodHandle LUA_PUSHCCLOSURE = down("lua_pushcclosure",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_PUSHLIGHTUSERDATA = down("lua_pushlightuserdata",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.ADDRESS));

    private static final MethodHandle LUA_NEWUSERDATA = down("lua_newuserdata",
            FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_LONG));
    private static final MethodHandle LUA_SETMETATABLE = down("lua_setmetatable",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_GETMETATABLE = downCrit("lua_getmetatable",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));

    private static final MethodHandle LUA_RAWGET = downCrit("lua_rawget",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_RAWGETI = downCrit("lua_rawgeti",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_RAWSET = down("lua_rawset",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_RAWSETI = down("lua_rawseti",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
    private static final MethodHandle LUA_REPLACE = downCrit("lua_replace",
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

    // ---- lj_pzbridge.c native bridge downcalls ----
    private static final MethodHandle PZ_INIT = down("pz_init",
            FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_FRAMES_BASE = downCrit("pz_frames_base",
            FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    private static final MethodHandle PZ_GC_GEN_PTR = downCrit("pz_gc_gen_ptr",
            FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    private static final MethodHandle PZ_PUSH_JFID_HELPER = down("pz_push_jfid_helper",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
    private static final MethodHandle PZ_SET_ERRCAP = downCrit("pz_set_errcap",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_SET_GCFN = downCrit("pz_set_gcfn",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));

    private static final MethodHandle PZ_REF_POP = down("pz_ref_pop",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    private static final MethodHandle PZ_PUSH_REF = down("pz_push_ref",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_UNREF = downCrit("pz_unref",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_UNREF_PROXY = downCrit("pz_unref_proxy",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_POP_TO = downCrit("pz_pop_to",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));

    private static final MethodHandle PZ_GET_PROXY_AT = downCrit("pz_get_proxy_at",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_MARK_FOREIGN_TABLE = downCrit("pz_mark_foreign_table",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_WRAP_AT = down("pz_wrap_at",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_NEW_TABLE_PROXY = down("pz_new_table_proxy",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));

    private static final MethodHandle PZ_PUSH_CACHED_JAVAFUNC = down("pz_push_cached_javafunc",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_PUSH_JAVAFUNC = down("pz_push_javafunc",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_SET_LEAF_STUBS = down("pz_set_leaf_stubs",
            FunctionDescriptor.ofVoid(
                    ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS,
                    ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    private static final MethodHandle PZ_SET_LEAF_VOID_STUBS = down("pz_set_leaf_void_stubs",
            FunctionDescriptor.ofVoid(
                    ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
    private static final MethodHandle PZ_PUSH_LEAF_PTRS = down("pz_push_leaf_ptrs",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
    private static final MethodHandle PZ_CACHE_JAVAFUNC_AT = down("pz_cache_javafunc_at",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_PUSH_RAW_CDISPATCH = down("pz_push_raw_cdispatch",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_PUSH_CACHED_USERDATA = down("pz_push_cached_userdata",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_NEW_USERDATA_CACHED = down("pz_new_userdata_cached",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));

    private static final MethodHandle PZ_GET_METATABLE = downCrit("pz_get_metatable",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    private static final MethodHandle PZ_RAWGET_STR_DIRECT = downCrit("pz_rawget_str_direct",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    private static final MethodHandle PZ_RAWGET_STR_MT = downCrit("pz_rawget_str_mt",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    private static final MethodHandle PZ_RAWGET_INT_MT = downCrit("pz_rawget_int_mt",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    private static final MethodHandle PZ_TABLE_GET_STR = downCrit("pz_table_get_str",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    private static final MethodHandle PZ_INTERN_STR_REF = down("pz_intern_str_ref",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_RAWGET_STRREF = downCrit("pz_rawget_strref",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    private static final MethodHandle PZ_RAWGET_STRREF_MT = downCrit("pz_rawget_strref_mt",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    private static final MethodHandle PZ_TABLE_GET_STRREF = downCrit("pz_table_get_strref",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
    private static final MethodHandle PZ_TABLE_ISEMPTY = downCrit("pz_table_isempty",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_TABLE_SIZE = downCrit("pz_table_size",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));

    private static final MethodHandle PZ_RAWSET_STR_NUM = down("pz_rawset_str_num",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_DOUBLE));
    private static final MethodHandle PZ_RAWSET_STR_BOOL = down("pz_rawset_str_bool",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_RAWSET_STR_NIL = down("pz_rawset_str_nil",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_RAWSET_STR_STR = down("pz_rawset_str_str",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_RAWSET_STR_REF = down("pz_rawset_str_ref",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_RAWSET_STR_JFUNC = down("pz_rawset_str_jfunc",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_RAWSET_INT_NUM = down("pz_rawset_int_num",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_DOUBLE));
    private static final MethodHandle PZ_RAWSET_INT_NIL = down("pz_rawset_int_nil",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));

    private static final MethodHandle PZ_PCALL_VOID_0 = down("pz_pcall_void_0",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_PCALL_VOID_1_REF = down("pz_pcall_void_1_ref",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_PCALL_VOID_ARGS = down("pz_pcall_void_args",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_PCALL_BOOL_ARGS = down("pz_pcall_bool_args",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_TRIGGER_BATCH = down("pz_trigger_batch",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_CALL_METHOD_VOID = down("pz_call_method_void",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_CALL_RAW_METHOD_VOID = down("pz_call_raw_method_void",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_TABLE_SAVE_BB = down("pz_table_save_bb",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_TABLE_LOAD_BB = down("pz_table_load_bb",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_REGISTER_INTERNAL_CFN = downCrit("pz_register_internal_cfn",
            FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_FRAME_COUNT = down("pz_frame_count",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
    private static final MethodHandle PZ_SNAPSHOT_FRAMES = down("pz_snapshot_frames",
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));

    private static final int SCRATCH_CAP = 4096;

    /** Byte layout of a Java Handle userdata payload: two 32-bit ints {@code (id, gen)}. */
    private static final long USERDATA_ID_OFFSET = 0L;
    private static final long USERDATA_GEN_OFFSET = ValueLayout.JAVA_INT.byteSize();
    private static final long USERDATA_HANDLE_BYTES = ValueLayout.JAVA_INT.byteSize() * 2L;

    /** Value carrier for the {@code (id, gen)} pair stored inside a Lua userdata handle. */
    public record UserdataHandle(int id, int gen) {
        public UserdataHandle {
            if (id < 0) {
                throw new IllegalArgumentException("pz-luajit: negative handle id " + id);
            }
        }
    }

    /** Per-thread reusable native scratch memory (GC-managed via Arena.ofAuto) to avoid per-call Arena/malloc. */
    public static final class Scratch {
        final Arena arena = Arena.ofAuto();
        final MemorySegment sizePtr = arena.allocate(ValueLayout.JAVA_LONG);
        public final MemorySegment buf = arena.allocate(SCRATCH_CAP, 8);
        public final MemorySegment buf2 = arena.allocate(SCRATCH_CAP, 8);
        public final MemorySegment pzVal = arena.allocate(PZ_VAL_SIZE, 8);
        public final MemorySegment callArgs = arena.allocate(8L * PZ_VAL_SIZE, 8);
        public final MemorySegment batchFns = arena.allocate(256L * 4L, 8);
        public final MemorySegment frameBuf = arena.allocate((long) PZ_FRAME_BUF_CAP * PZ_FRAME_SIZE, 8);
        public final MemorySegment wireBuf = arena.allocate(PZ_WIRE_SCRATCH_CAP, 8);
        final byte[] strBuf = new byte[SCRATCH_CAP];
        final ByteArrayOutputStream dumpBuf = new ByteArrayOutputStream(2048);
    }

    private static final ThreadLocal<Scratch> SCRATCH = ThreadLocal.withInitial(Scratch::new);
    private static final MemorySegment DUMP_WRITER_STUB = createDumpWriterStub();

    private static MemorySegment createDumpWriterStub() {
        try {
            MethodHandle mh = MethodHandles.lookup().findStatic(
                    LuaJit.class,
                    "dumpWriter",
                    MethodType.methodType(int.class, MemorySegment.class, MemorySegment.class, long.class, MemorySegment.class));
            return LINKER.upcallStub(mh, LUA_WRITER_DESC, Arena.global());
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    @SuppressWarnings("unused")
    private static int dumpWriter(MemorySegment l, MemorySegment p, long sz, MemorySegment ud) {
        if (sz <= 0) {
            return 0;
        }
        try {
            Scratch sc = SCRATCH.get();
            MemorySegment view = p.reinterpret(sz);
            if (sz <= SCRATCH_CAP) {
                int len = (int) sz;
                MemorySegment.copy(view, ValueLayout.JAVA_BYTE, 0, sc.strBuf, 0, len);
                sc.dumpBuf.write(sc.strBuf, 0, len);
            } else {
                sc.dumpBuf.write(view.toArray(ValueLayout.JAVA_BYTE));
            }
            return 0;
        } catch (Throwable t) {
            return 1;
        }
    }

    public static Scratch scratch() {
        return SCRATCH.get();
    }

    private LuaJit() {
    }

    private static MethodHandle down(String name, FunctionDescriptor descriptor) {
        MemorySegment symbol = LIB.find(name)
                .orElseThrow(() -> new NoSuchMethodError("pz-luajit: missing symbol " + name));
        return LINKER.downcallHandle(symbol, descriptor);
    }

    private static MethodHandle downCrit(String name, FunctionDescriptor descriptor) {
        MemorySegment symbol = LIB.find(name)
                .orElseThrow(() -> new NoSuchMethodError("pz-luajit: missing symbol " + name));
        return LINKER.downcallHandle(symbol, descriptor, CRITICAL);
    }

    /** Allocates a permanent C-function upcall stub (call once statically per handler). */
    public static MemorySegment createUpcallStub(MethodHandle target) {
        return LINKER.upcallStub(target, CFUNCTION_DESC, Arena.global());
    }

    /** Allocates a permanent typed upcall stub (call once statically per handler). */
    public static MemorySegment createUpcallStub(MethodHandle target, FunctionDescriptor descriptor) {
        return LINKER.upcallStub(target, descriptor, Arena.global());
    }

    /** Allocates the permanent native C-trampoline dispatch upcall stub. */
    public static MemorySegment createDispatchUpcallStub(MethodHandle target) {
        return LINKER.upcallStub(target, PZ_DISPATCH_DESC, Arena.global());
    }

    // ---- Native bridge lifecycle ----

    public static MemorySegment pzInit(MemorySegment l, MemorySegment dispatchStub, int stateId) {
        try {
            return (MemorySegment) PZ_INIT.invokeExact(l, dispatchStub, stateId);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static MemorySegment pzFramesBase(MemorySegment l) {
        try {
            return (MemorySegment) PZ_FRAMES_BASE.invokeExact(l);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static MemorySegment pzGcGenPtr(MemorySegment l) {
        try {
            return (MemorySegment) PZ_GC_GEN_PTR.invokeExact(l);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pzPushJfidHelper(MemorySegment l) {
        try {
            PZ_PUSH_JFID_HELPER.invokeExact(l);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pzSetErrcap(MemorySegment l, int errcapRef) {
        try {
            PZ_SET_ERRCAP.invokeExact(l, errcapRef);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pzSetGcfn(MemorySegment l, int gcfnRef) {
        try {
            PZ_SET_GCFN.invokeExact(l, gcfnRef);
        } catch (Throwable t) {
            throw wrap(t);
        }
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

    /** Critical-safe fast stack shrink to {@code base} (never grows stack). */
    public static void popTo(MemorySegment l, int base) {
        try {
            PZ_POP_TO.invokeExact(l, base);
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

    /** Pushes the thread represented by {@code l} onto its stack; returns true if {@code l} is the main thread. */
    public static boolean pushThread(MemorySegment l) {
        try {
            return (int) LUA_PUSHTHREAD.invokeExact(l) != 0;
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

    /** Reads UTF-8 string directly from a native GCstr data pointer (zero FFM downcalls). */
    public static String readUtf8FromPtr(long addr, int len) {
        if (len <= 0) {
            return "";
        }
        MemorySegment view = MemorySegment.ofAddress(addr).reinterpret(len);
        if (len <= SCRATCH_CAP) {
            byte[] dst = SCRATCH.get().strBuf;
            MemorySegment.copy(view, ValueLayout.JAVA_BYTE, 0, dst, 0, len);
            return new String(dst, 0, len, StandardCharsets.UTF_8);
        }
        return new String(view.toArray(ValueLayout.JAVA_BYTE), StandardCharsets.UTF_8);
    }

    /** Reads the value at idx as raw Lua string bytes; null if not a string or number. Converts numbers in place. */
    public static byte[] toLStringBytes(MemorySegment l, int idx) {
        try {
            MemorySegment sizePtr = SCRATCH.get().sizePtr;
            MemorySegment p = (MemorySegment) LUA_TOLSTRING.invokeExact(l, idx, sizePtr);
            if (p.address() == 0) {
                return null;
            }
            long size = sizePtr.get(ValueLayout.JAVA_LONG, 0);
            if (size == 0) {
                return new byte[0];
            }
            return p.reinterpret(size).toArray(ValueLayout.JAVA_BYTE);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    /** Reads the value at idx as UTF-8 String; null if not a string or number. */
    public static String toUtf8String(MemorySegment l, int idx) {
        try {
            Scratch sc = SCRATCH.get();
            MemorySegment p = (MemorySegment) LUA_TOLSTRING.invokeExact(l, idx, sc.sizePtr);
            if (p.address() == 0) {
                return null;
            }
            long size = sc.sizePtr.get(ValueLayout.JAVA_LONG, 0);
            if (size == 0) {
                return "";
            }
            MemorySegment view = p.reinterpret(size);
            if (size <= SCRATCH_CAP) {
                int len = (int) size;
                MemorySegment.copy(view, ValueLayout.JAVA_BYTE, 0, sc.strBuf, 0, len);
                return new String(sc.strBuf, 0, len, StandardCharsets.UTF_8);
            }
            return new String(view.toArray(ValueLayout.JAVA_BYTE), StandardCharsets.UTF_8);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    /** Reads the owning lua_State pointer stored as lightuserdata in upvalue 1 of a bridge C closure. */
    public static long upvalueStateAddress(MemorySegment l) {
        return toUserdata(l, LUA_UPVALUEINDEX1).address();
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
        try {
            int len = bytes.length;
            if (len <= SCRATCH_CAP) {
                MemorySegment seg = SCRATCH.get().buf;
                if (len > 0) {
                    MemorySegment.copy(bytes, 0, seg, ValueLayout.JAVA_BYTE, 0, len);
                }
                LUA_PUSHLSTRING.invokeExact(l, seg, (long) len);
                return;
            }
            try (Arena arena = Arena.ofConfined()) {
                MemorySegment seg = arena.allocateFrom(ValueLayout.JAVA_BYTE, bytes);
                LUA_PUSHLSTRING.invokeExact(l, seg, (long) len);
            }
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pushString(MemorySegment l, String s) {
        MemorySegment ascii = copyAsciiToScratch(SCRATCH.get().buf, s, false);
        if (ascii != null) {
            try {
                LUA_PUSHLSTRING.invokeExact(l, ascii, (long) s.length());
                return;
            } catch (Throwable t) {
                throw wrap(t);
            }
        }
        pushBytes(l, s.getBytes(StandardCharsets.UTF_8));
    }

    public static void pushLightUserdata(MemorySegment l, MemorySegment ptr) {
        try {
            LUA_PUSHLIGHTUSERDATA.invokeExact(l, ptr);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pushCClosure(MemorySegment l, MemorySegment fn, int nupvalues) {
        try {
            LUA_PUSHCCLOSURE.invokeExact(l, fn, nupvalues);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    /** Allocates a userdata on the Lua stack storing {@code handle}'s {@code (id, gen)} pair. */
    public static MemorySegment newUserdataHandle(MemorySegment l, UserdataHandle handle) {
        try {
            MemorySegment ud = (MemorySegment) LUA_NEWUSERDATA.invokeExact(l, USERDATA_HANDLE_BYTES);
            MemorySegment view = ud.reinterpret(USERDATA_HANDLE_BYTES);
            view.set(ValueLayout.JAVA_INT, USERDATA_ID_OFFSET, handle.id());
            view.set(ValueLayout.JAVA_INT, USERDATA_GEN_OFFSET, handle.gen());
            return ud;
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    /** Reads the handle id from userdata at stack slot {@code idx}, or -1 if null. Zero-allocation hot path. */
    public static int readUserdataIntAt(MemorySegment l, int idx) {
        MemorySegment ud = toUserdata(l, idx);
        return ud.address() == 0 ? -1 : ud.reinterpret(USERDATA_HANDLE_BYTES).get(ValueLayout.JAVA_INT, USERDATA_ID_OFFSET);
    }

    /** Reads the {@code (id, gen)} handle from userdata at stack slot {@code idx}, or null if missing/invalid. */
    public static UserdataHandle readUserdataHandleAt(MemorySegment l, int idx) {
        MemorySegment ud = toUserdata(l, idx);
        if (ud.address() == 0) {
            return null;
        }
        MemorySegment view = ud.reinterpret(USERDATA_HANDLE_BYTES);
        int id = view.get(ValueLayout.JAVA_INT, USERDATA_ID_OFFSET);
        if (id < 0) {
            return null;
        }
        int gen = view.get(ValueLayout.JAVA_INT, USERDATA_GEN_OFFSET);
        return new UserdataHandle(id, gen);
    }

    // ---- Native bridge proxy / ref / handle helpers ----

    public static int pzGetProxyAt(MemorySegment l, int idx) {
        try {
            return (int) PZ_GET_PROXY_AT.invokeExact(l, idx);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pzMarkForeignTable(MemorySegment l, int idx, int foreignHandleId) {
        try {
            PZ_MARK_FOREIGN_TABLE.invokeExact(l, idx, foreignHandleId);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int pzWrapAt(MemorySegment l, int idx, int newProxyId, boolean overwriteDead) {
        try {
            return (int) PZ_WRAP_AT.invokeExact(l, idx, newProxyId, overwriteDead ? 1 : 0);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int pzNewTableProxy(MemorySegment l, int newProxyId) {
        try {
            return (int) PZ_NEW_TABLE_PROXY.invokeExact(l, newProxyId);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pzUnrefProxy(MemorySegment l, int ref, int expectedProxyId) {
        try {
            PZ_UNREF_PROXY.invokeExact(l, ref, expectedProxyId);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static boolean pzPushCachedJavaFunc(MemorySegment l, int handleId) {
        try {
            return (int) PZ_PUSH_CACHED_JAVAFUNC.invokeExact(l, handleId) != 0;
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pzPushJavaFunc(MemorySegment l, int handleId) {
        try {
            PZ_PUSH_JAVAFUNC.invokeExact(l, handleId);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pzSetLeafStubs(MemorySegment s0d, MemorySegment s1d, MemorySegment s2d,
                                      MemorySegment s4d, MemorySegment s0b,
                                      MemorySegment ss1d, MemorySegment ss2d, MemorySegment ss3d) {
        try {
            PZ_SET_LEAF_STUBS.invokeExact(s0d, s1d, s2d, s4d, s0b, ss1d, ss2d, ss3d);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pzSetLeafVoidStubs(MemorySegment sv1d, MemorySegment sv2d,
                                          MemorySegment sv3d, MemorySegment sv1b) {
        try {
            PZ_SET_LEAF_VOID_STUBS.invokeExact(sv1d, sv2d, sv3d, sv1b);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pzPushLeafPtrs(MemorySegment l) {
        try {
            PZ_PUSH_LEAF_PTRS.invokeExact(l);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pzCacheJavaFuncAt(MemorySegment l, int idx, int handleId) {
        try {
            PZ_CACHE_JAVAFUNC_AT.invokeExact(l, idx, handleId);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pzPushRawCDispatch(MemorySegment l, int handleId) {
        try {
            PZ_PUSH_RAW_CDISPATCH.invokeExact(l, handleId);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static boolean pzPushCachedUserdata(MemorySegment l, int handleId) {
        try {
            return (int) PZ_PUSH_CACHED_USERDATA.invokeExact(l, handleId) != 0;
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pzNewUserdataCached(MemorySegment l, int handleId, int gen, int mtRef, boolean ensureGc) {
        try {
            PZ_NEW_USERDATA_CACHED.invokeExact(l, handleId, gen, mtRef, ensureGc ? 1 : 0);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    // ---- Native table read/write fast paths ----

    public static int pzInternStrRef(MemorySegment l, String key) {
        Scratch sc = SCRATCH.get();
        MemorySegment seg = copyAsciiToScratch(sc.buf, key, false);
        try {
            if (seg != null) {
                return (int) PZ_INTERN_STR_REF.invokeExact(l, seg, key.length());
            }
            byte[] bytes = key.getBytes(StandardCharsets.UTF_8);
            if (bytes.length <= SCRATCH_CAP) {
                MemorySegment.copy(bytes, 0, sc.buf, ValueLayout.JAVA_BYTE, 0, bytes.length);
                return (int) PZ_INTERN_STR_REF.invokeExact(l, sc.buf, bytes.length);
            }
            try (Arena arena = Arena.ofConfined()) {
                MemorySegment alloc = arena.allocateFrom(ValueLayout.JAVA_BYTE, bytes);
                return (int) PZ_INTERN_STR_REF.invokeExact(l, alloc, bytes.length);
            }
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int pzGetMetatable(MemorySegment l, int tableRef, MemorySegment outVal) {
        try {
            return (int) PZ_GET_METATABLE.invokeExact(l, tableRef, outVal);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int pzRawgetStrDirect(MemorySegment l, int tableRef, String key, MemorySegment outVal) {
        Scratch sc = SCRATCH.get();
        MemorySegment seg = copyAsciiToScratch(sc.buf, key, false);
        try {
            if (seg != null) {
                return (int) PZ_RAWGET_STR_DIRECT.invokeExact(l, tableRef, seg, key.length(), outVal);
            }
            byte[] bytes = key.getBytes(StandardCharsets.UTF_8);
            if (bytes.length <= SCRATCH_CAP) {
                MemorySegment.copy(bytes, 0, sc.buf, ValueLayout.JAVA_BYTE, 0, bytes.length);
                return (int) PZ_RAWGET_STR_DIRECT.invokeExact(l, tableRef, sc.buf, bytes.length, outVal);
            }
            try (Arena arena = Arena.ofConfined()) {
                MemorySegment alloc = arena.allocateFrom(ValueLayout.JAVA_BYTE, bytes);
                return (int) PZ_RAWGET_STR_DIRECT.invokeExact(l, tableRef, alloc, bytes.length, outVal);
            }
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int pzRawgetStrMt(MemorySegment l, int tableRef, String key, MemorySegment outVal) {
        Scratch sc = SCRATCH.get();
        MemorySegment seg = copyAsciiToScratch(sc.buf, key, false);
        try {
            if (seg != null) {
                return (int) PZ_RAWGET_STR_MT.invokeExact(l, tableRef, seg, key.length(), outVal);
            }
            byte[] bytes = key.getBytes(StandardCharsets.UTF_8);
            if (bytes.length <= SCRATCH_CAP) {
                MemorySegment.copy(bytes, 0, sc.buf, ValueLayout.JAVA_BYTE, 0, bytes.length);
                return (int) PZ_RAWGET_STR_MT.invokeExact(l, tableRef, sc.buf, bytes.length, outVal);
            }
            try (Arena arena = Arena.ofConfined()) {
                MemorySegment alloc = arena.allocateFrom(ValueLayout.JAVA_BYTE, bytes);
                return (int) PZ_RAWGET_STR_MT.invokeExact(l, tableRef, alloc, bytes.length, outVal);
            }
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int pzRawgetStrRefMt(MemorySegment l, int tableRef, int keyRef, MemorySegment outVal) {
        try {
            return (int) PZ_RAWGET_STRREF_MT.invokeExact(l, tableRef, keyRef, outVal);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int pzRawgetStrRef(MemorySegment l, int tableRef, int keyRef, MemorySegment outVal) {
        try {
            return (int) PZ_RAWGET_STRREF.invokeExact(l, tableRef, keyRef, outVal);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int pzTableGetStrRef(MemorySegment l, int tableRef, int keyRef, MemorySegment outVal) {
        try {
            return (int) PZ_TABLE_GET_STRREF.invokeExact(l, tableRef, keyRef, outVal);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int pzRawgetIntMt(MemorySegment l, int tableRef, int key, MemorySegment outVal) {
        try {
            return (int) PZ_RAWGET_INT_MT.invokeExact(l, tableRef, key, outVal);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int pzTableGetStr(MemorySegment l, int tableRef, String key, MemorySegment outVal) {
        Scratch sc = SCRATCH.get();
        MemorySegment seg = copyAsciiToScratch(sc.buf, key, false);
        try {
            if (seg != null) {
                return (int) PZ_TABLE_GET_STR.invokeExact(l, tableRef, seg, key.length(), outVal);
            }
            byte[] bytes = key.getBytes(StandardCharsets.UTF_8);
            if (bytes.length <= SCRATCH_CAP) {
                MemorySegment.copy(bytes, 0, sc.buf, ValueLayout.JAVA_BYTE, 0, bytes.length);
                return (int) PZ_TABLE_GET_STR.invokeExact(l, tableRef, sc.buf, bytes.length, outVal);
            }
            try (Arena arena = Arena.ofConfined()) {
                MemorySegment alloc = arena.allocateFrom(ValueLayout.JAVA_BYTE, bytes);
                return (int) PZ_TABLE_GET_STR.invokeExact(l, tableRef, alloc, bytes.length, outVal);
            }
        } catch (Throwable t) {
            throw wrap(t);
        }
    }


    public static boolean pzTableIsEmpty(MemorySegment l, int tableRef) {
        try {
            return (int) PZ_TABLE_ISEMPTY.invokeExact(l, tableRef) != 0;
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int pzTableSize(MemorySegment l, int tableRef) {
        try {
            return (int) PZ_TABLE_SIZE.invokeExact(l, tableRef);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pzRawsetStrNum(MemorySegment l, int tableRef, String key, double val) {
        Scratch sc = SCRATCH.get();
        MemorySegment seg = copyAsciiToScratch(sc.buf, key, false);
        try {
            if (seg != null) {
                PZ_RAWSET_STR_NUM.invokeExact(l, tableRef, seg, key.length(), val);
                return;
            }
            byte[] bytes = key.getBytes(StandardCharsets.UTF_8);
            if (bytes.length <= SCRATCH_CAP) {
                MemorySegment.copy(bytes, 0, sc.buf, ValueLayout.JAVA_BYTE, 0, bytes.length);
                PZ_RAWSET_STR_NUM.invokeExact(l, tableRef, sc.buf, bytes.length, val);
                return;
            }
            try (Arena arena = Arena.ofConfined()) {
                PZ_RAWSET_STR_NUM.invokeExact(l, tableRef, arena.allocateFrom(ValueLayout.JAVA_BYTE, bytes), bytes.length, val);
            }
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pzRawsetStrBool(MemorySegment l, int tableRef, String key, boolean val) {
        Scratch sc = SCRATCH.get();
        MemorySegment seg = copyAsciiToScratch(sc.buf, key, false);
        int b = val ? 1 : 0;
        try {
            if (seg != null) {
                PZ_RAWSET_STR_BOOL.invokeExact(l, tableRef, seg, key.length(), b);
                return;
            }
            byte[] bytes = key.getBytes(StandardCharsets.UTF_8);
            if (bytes.length <= SCRATCH_CAP) {
                MemorySegment.copy(bytes, 0, sc.buf, ValueLayout.JAVA_BYTE, 0, bytes.length);
                PZ_RAWSET_STR_BOOL.invokeExact(l, tableRef, sc.buf, bytes.length, b);
                return;
            }
            try (Arena arena = Arena.ofConfined()) {
                PZ_RAWSET_STR_BOOL.invokeExact(l, tableRef, arena.allocateFrom(ValueLayout.JAVA_BYTE, bytes), bytes.length, b);
            }
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pzRawsetStrNil(MemorySegment l, int tableRef, String key) {
        Scratch sc = SCRATCH.get();
        MemorySegment seg = copyAsciiToScratch(sc.buf, key, false);
        try {
            if (seg != null) {
                PZ_RAWSET_STR_NIL.invokeExact(l, tableRef, seg, key.length());
                return;
            }
            byte[] bytes = key.getBytes(StandardCharsets.UTF_8);
            if (bytes.length <= SCRATCH_CAP) {
                MemorySegment.copy(bytes, 0, sc.buf, ValueLayout.JAVA_BYTE, 0, bytes.length);
                PZ_RAWSET_STR_NIL.invokeExact(l, tableRef, sc.buf, bytes.length);
                return;
            }
            try (Arena arena = Arena.ofConfined()) {
                PZ_RAWSET_STR_NIL.invokeExact(l, tableRef, arena.allocateFrom(ValueLayout.JAVA_BYTE, bytes), bytes.length);
            }
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pzRawsetStrStr(MemorySegment l, int tableRef, String key, String val) {
        Scratch sc = SCRATCH.get();
        MemorySegment kseg = copyAsciiToScratch(sc.buf, key, false);
        MemorySegment vseg = copyAsciiToScratch(sc.buf2, val, false);
        try {
            if (kseg != null && vseg != null) {
                PZ_RAWSET_STR_STR.invokeExact(l, tableRef, kseg, key.length(), vseg, val.length());
                return;
            }
            byte[] kb = key.getBytes(StandardCharsets.UTF_8);
            byte[] vb = val.getBytes(StandardCharsets.UTF_8);
            if (kb.length <= SCRATCH_CAP && vb.length <= SCRATCH_CAP) {
                if (kb.length > 0) MemorySegment.copy(kb, 0, sc.buf, ValueLayout.JAVA_BYTE, 0, kb.length);
                if (vb.length > 0) MemorySegment.copy(vb, 0, sc.buf2, ValueLayout.JAVA_BYTE, 0, vb.length);
                PZ_RAWSET_STR_STR.invokeExact(l, tableRef, sc.buf, kb.length, sc.buf2, vb.length);
                return;
            }
            try (Arena arena = Arena.ofConfined()) {
                MemorySegment ka = arena.allocateFrom(ValueLayout.JAVA_BYTE, kb);
                MemorySegment va = arena.allocateFrom(ValueLayout.JAVA_BYTE, vb);
                PZ_RAWSET_STR_STR.invokeExact(l, tableRef, ka, kb.length, va, vb.length);
            }
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pzRawsetStrRef(MemorySegment l, int tableRef, String key, int valRef) {
        Scratch sc = SCRATCH.get();
        MemorySegment seg = copyAsciiToScratch(sc.buf, key, false);
        try {
            if (seg != null) {
                PZ_RAWSET_STR_REF.invokeExact(l, tableRef, seg, key.length(), valRef);
                return;
            }
            byte[] bytes = key.getBytes(StandardCharsets.UTF_8);
            if (bytes.length <= SCRATCH_CAP) {
                MemorySegment.copy(bytes, 0, sc.buf, ValueLayout.JAVA_BYTE, 0, bytes.length);
                PZ_RAWSET_STR_REF.invokeExact(l, tableRef, sc.buf, bytes.length, valRef);
                return;
            }
            try (Arena arena = Arena.ofConfined()) {
                PZ_RAWSET_STR_REF.invokeExact(l, tableRef, arena.allocateFrom(ValueLayout.JAVA_BYTE, bytes), bytes.length, valRef);
            }
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pzRawsetStrJfunc(MemorySegment l, int tableRef, String key, int handleId) {
        Scratch sc = SCRATCH.get();
        MemorySegment seg = copyAsciiToScratch(sc.buf, key, false);
        try {
            if (seg != null) {
                PZ_RAWSET_STR_JFUNC.invokeExact(l, tableRef, seg, key.length(), handleId);
                return;
            }
            byte[] bytes = key.getBytes(StandardCharsets.UTF_8);
            if (bytes.length <= SCRATCH_CAP) {
                MemorySegment.copy(bytes, 0, sc.buf, ValueLayout.JAVA_BYTE, 0, bytes.length);
                PZ_RAWSET_STR_JFUNC.invokeExact(l, tableRef, sc.buf, bytes.length, handleId);
                return;
            }
            try (Arena arena = Arena.ofConfined()) {
                PZ_RAWSET_STR_JFUNC.invokeExact(l, tableRef, arena.allocateFrom(ValueLayout.JAVA_BYTE, bytes), bytes.length, handleId);
            }
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pzRawsetIntNum(MemorySegment l, int tableRef, int key, double val) {
        try {
            PZ_RAWSET_INT_NUM.invokeExact(l, tableRef, key, val);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pzRawsetIntNil(MemorySegment l, int tableRef, int key) {
        try {
            PZ_RAWSET_INT_NIL.invokeExact(l, tableRef, key);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int pzPcallVoid0(MemorySegment l, int fnRef) {
        try {
            return (int) PZ_PCALL_VOID_0.invokeExact(l, fnRef);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int pzPcallVoid1Ref(MemorySegment l, int fnRef, int arg0Ref) {
        try {
            return (int) PZ_PCALL_VOID_1_REF.invokeExact(l, fnRef, arg0Ref);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int pzPcallVoidArgs(MemorySegment l, int fnRef, MemorySegment args, int nargs) {
        try {
            return (int) PZ_PCALL_VOID_ARGS.invokeExact(l, fnRef, args, nargs);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int pzPcallBoolArgs(MemorySegment l, int fnRef, MemorySegment args, int nargs) {
        try {
            return (int) PZ_PCALL_BOOL_ARGS.invokeExact(l, fnRef, args, nargs);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int pzTriggerBatch(MemorySegment l, MemorySegment fnRefs, int count,
                                     MemorySegment args, int nargs,
                                     MemorySegment genPtr, int startGen) {
        try {
            return (int) PZ_TRIGGER_BATCH.invokeExact(l, fnRefs, count, args, nargs, genPtr, startGen);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int pzCallMethodVoid(MemorySegment l, int tableRef, int keyRef, int selfRef) {
        try {
            return (int) PZ_CALL_METHOD_VOID.invokeExact(l, tableRef, keyRef, selfRef);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int pzCallRawMethodVoid(MemorySegment l, int tableRef, int keyRef, int selfRef) {
        try {
            return (int) PZ_CALL_RAW_METHOD_VOID.invokeExact(l, tableRef, keyRef, selfRef);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int pzTableSaveBb(MemorySegment l, int tableRef, MemorySegment dst, int cap, boolean bigEndian) {
        try {
            return (int) PZ_TABLE_SAVE_BB.invokeExact(l, tableRef, dst, cap, bigEndian ? 1 : 0);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int pzTableLoadBb(MemorySegment l, int tableRef, MemorySegment src, int len,
                                    int version, int nesting, boolean bigEndian) {
        try {
            return (int) PZ_TABLE_LOAD_BB.invokeExact(l, tableRef, src, len, version, nesting, bigEndian ? 1 : 0);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void pzRegisterInternalCfn(MemorySegment l, int idx) {
        try {
            PZ_REGISTER_INTERNAL_CFN.invokeExact(l, idx);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int pzFrameCount(MemorySegment l, int coRef) {
        try {
            return (int) PZ_FRAME_COUNT.invokeExact(l, coRef);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static int pzSnapshotFrames(MemorySegment l, int coRef, MemorySegment out, int maxFrames) {
        try {
            return (int) PZ_SNAPSHOT_FRAMES.invokeExact(l, coRef, out, maxFrames);
        } catch (Throwable t) {
            throw wrap(t);
        }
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

    /** Pushes the Lua value stored at flat ref {@code ref}. */
    public static void pushRegistryRef(MemorySegment l, int ref) {
        try {
            PZ_PUSH_REF.invokeExact(l, ref);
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
        try {
            MemorySegment ascii = copyAsciiToScratch(SCRATCH.get().buf, name, true);
            if (ascii != null) {
                LUA_SETFIELD.invokeExact(l, tableIdx, ascii);
                return;
            }
            try (Arena arena = Arena.ofConfined()) {
                MemorySegment cname = cstr(arena, name.getBytes(StandardCharsets.UTF_8));
                LUA_SETFIELD.invokeExact(l, tableIdx, cname);
            }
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
            if (tableIdx == LUA_REGISTRYINDEX) {
                return (int) PZ_REF_POP.invokeExact(l);
            }
            return (int) LUA_L_REF.invokeExact(l, tableIdx);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    public static void unref(MemorySegment l, int tableIdx, int ref) {
        try {
            if (tableIdx == LUA_REGISTRYINDEX) {
                PZ_UNREF.invokeExact(l, ref);
                return;
            }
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

    /** Loads a buffer with explicit LuaJIT mode ({@code "t"}, {@code "b"}, or {@code "bt"}). */
    public static int loadBufferX(MemorySegment l, byte[] data, String chunkName, String mode) {
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment name = cstr(arena, chunkName.getBytes(StandardCharsets.UTF_8));
            MemorySegment buf = data.length == 0
                    ? arena.allocate(1)
                    : arena.allocateFrom(ValueLayout.JAVA_BYTE, data);
            MemorySegment modeSeg = mode == null
                    ? MemorySegment.NULL
                    : cstr(arena, mode.getBytes(StandardCharsets.UTF_8));
            return (int) LUA_L_LOADBUFFERX.invokeExact(l, buf, (long) data.length, name, modeSeg);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    /** Dumps the Lua function at the top of the stack to LuaJIT bytecode (with debug info preserved). */
    public static byte[] dumpTop(MemorySegment l) {
        Scratch sc = SCRATCH.get();
        sc.dumpBuf.reset();
        try {
            int rc = (int) LUA_DUMP.invokeExact(l, DUMP_WRITER_STUB, MemorySegment.NULL);
            if (rc != 0 || sc.dumpBuf.size() == 0) {
                return null;
            }
            return sc.dumpBuf.toByteArray();
        } catch (Throwable t) {
            return null;
        } finally {
            sc.dumpBuf.reset();
        }
    }

    public static int pcall(MemorySegment l, int nargs, int nresults, int errfunc) {
        try {
            return (int) LUA_PCALL.invokeExact(l, nargs, nresults, errfunc);
        } catch (Throwable t) {
            throw wrap(t);
        }
    }

    /** Copies an ASCII string into the given scratch buffer if it fits, or returns null. */
    private static MemorySegment copyAsciiToScratch(MemorySegment seg, String s, boolean nullTerminate) {
        int len = s.length();
        int limit = nullTerminate ? SCRATCH_CAP - 1 : SCRATCH_CAP;
        if (len > limit) {
            return null;
        }
        for (int i = 0; i < len; i++) {
            char c = s.charAt(i);
            if (c >= 0x80) {
                return null;
            }
            seg.set(ValueLayout.JAVA_BYTE, i, (byte) c);
        }
        if (nullTerminate) {
            seg.set(ValueLayout.JAVA_BYTE, len, (byte) 0);
        }
        return seg;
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
