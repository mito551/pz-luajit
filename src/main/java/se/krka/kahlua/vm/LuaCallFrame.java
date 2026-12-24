package se.krka.kahlua.vm;

import pzluajit.ffi.LuaJit;
import pzluajit.vm.LuaState;
import pzluajit.vm.Marshal;
import se.krka.kahlua.j2se.J2SEPlatform;
import se.krka.kahlua.j2se.KahluaTableImpl;

import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.util.Arrays;

/**
 * Shadow of the stock Kahlua call frame, backed by the native {@code PzCallFrame}
 * staging buffer when dispatched via {@code pz_c_dispatch}: {@code get(i)} reads
 * inline staged args with zero FFM downcalls, and {@code push} stages primitive/ref
 * returns with zero FFM downcalls (falling back to the Lua stack transparently).
 */
public class LuaCallFrame {
    public static final String PZLUAJIT = "1";

    public LuaClosure closure;
    public JavaFunction javaFunction;
    public Coroutine coroutine;
    public int localBase;
    public int pc;
    public KahluaTable environment;

    private static final Object UNSET = new Object();

    private final LuaState state;
    private MemorySegment l;
    private MemorySegment cf; // native PzCallFrame staging buffer, or null
    private int argBase;
    private int resultBase;
    public int nArguments; // public like stock
    private final Platform platform;

    // Inline return staging (0..2 primitive/nil/ref values staged in cf->ret[] with zero FFM calls)
    private int stagedCount;
    private boolean directStack;

    // Cache unmarshaled incoming arguments that require string decoding or slow stack wrapping
    // (MultiLuaJavaInvoker probes get(i) repeatedly; inline primitives/objects decode directly without storing)
    private Object arg0 = UNSET;
    private Object arg1 = UNSET;
    private Object arg2 = UNSET;
    private Object[] extraArgs;
    private boolean hasCachedArgs;

    public LuaCallFrame(LuaState state, MemorySegment l, int argBase, int nArguments, Platform platform) {
        this(state, l, null, argBase, nArguments, platform);
    }

    public LuaCallFrame(LuaState state, MemorySegment l, MemorySegment cf, int argBase, int nArguments, Platform platform) {
        this.state = state;
        this.l = l;
        this.cf = cf;
        this.argBase = argBase;
        this.resultBase = argBase + nArguments;
        this.localBase = argBase;
        this.nArguments = nArguments;
        this.platform = platform;
        this.directStack = (cf == null);
        this.coroutine = state != null ? state.currentCoroutine() : null;
    }

    /** Re-initializes a depth-pooled frame for an incoming {@code pz_c_dispatch} upcall without allocating. */
    public void resetPooled(MemorySegment l, MemorySegment cf, int nArguments, KahluaTable environment, Coroutine coroutine) {
        this.l = l;
        this.cf = cf;
        this.argBase = 1;
        this.resultBase = 1 + nArguments;
        this.localBase = 1;
        this.nArguments = nArguments;
        this.environment = environment;
        this.coroutine = coroutine;
        this.stagedCount = 0;
        this.directStack = (cf == null);
        if (hasCachedArgs) {
            this.arg0 = UNSET;
            this.arg1 = UNSET;
            this.arg2 = UNSET;
            this.extraArgs = null;
            this.hasCachedArgs = false;
        }
    }

    /** Minimal reset for main-thread pooled frames whose {@code cf}/{@code argBase}/{@code localBase} are fixed. */
    public void resetPooledMain(MemorySegment l, int nArguments, KahluaTable environment, Coroutine coroutine) {
        if (this.l != l) this.l = l;
        if (this.environment != environment) this.environment = environment;
        if (this.coroutine != coroutine) this.coroutine = coroutine;
        this.nArguments = nArguments;
        this.resultBase = 1 + nArguments;
        this.stagedCount = 0;
        this.directStack = false;
    }

    /** Clears only transient argument caches on main-thread pooled frames (0 stores on primitive calls). */
    public void clearPooledArgs() {
        if (hasCachedArgs) {
            this.arg0 = UNSET;
            this.arg1 = UNSET;
            this.arg2 = UNSET;
            this.extraArgs = null;
            this.hasCachedArgs = false;
        }
    }

    /** Drops references held by a pooled frame when the upcall finishes so GC can reclaim arguments. */
    public void clearPooled() {
        clearPooledArgs();
        this.environment = null;
        this.coroutine = null;
        this.l = null;
    }

    private String[] localNames;
    private Object[] localValues;

    /** Snapshot frame for Lua stack traces: no argument window, locals from debug.getlocal. */
    public LuaCallFrame(LuaState state, LuaClosure closure, int pc, String[] localNames, Object[] localValues) {
        this.state = state;
        this.l = null;
        this.cf = null;
        this.argBase = 0;
        this.resultBase = 0;
        this.localBase = 0;
        this.nArguments = 0;
        this.platform = null;
        this.directStack = true;
        this.closure = closure;
        this.pc = pc;
        this.localNames = localNames;
        this.localValues = localValues;
        this.coroutine = state != null ? state.currentCoroutine() : null;
    }

    /** Snapshot frame for Java/C call frames (e.g. pcall, debugstacktrace, exposed Java methods). */
    public LuaCallFrame(LuaState state, JavaFunction javaFunction) {
        this.state = state;
        this.l = null;
        this.cf = null;
        this.argBase = 0;
        this.resultBase = 0;
        this.localBase = 0;
        this.nArguments = 0;
        this.platform = null;
        this.directStack = true;
        this.javaFunction = javaFunction;
        this.coroutine = state != null ? state.currentCoroutine() : null;
    }

    private Object readArg(int index) {
        if (cf != null && index < LuaJit.PZ_MAX_INLINE_ARGS) {
            Object v = Marshal.decodePzVal(state, cf, LuaJit.PZ_CF_ARGS_OFF + (long) index * LuaJit.PZ_VAL_SIZE);
            if (v != Marshal.NEEDS_SLOW_POP) {
                return v;
            }
        }
        return Marshal.pop(l, state, argBase + index);
    }

    public Object get(int index) {
        if (index < 0 || index >= nArguments) {
            return null;
        }
        if (cf != null && index < LuaJit.PZ_MAX_INLINE_ARGS) {
            long off = LuaJit.PZ_CF_ARGS_OFF + (long) index * LuaJit.PZ_VAL_SIZE;
            int tag = cf.get(ValueLayout.JAVA_BYTE, off + LuaJit.PZ_VAL_TAG_OFF) & 0xFF;
            if (tag == LuaJit.PZ_TAG_NUM) {
                return Marshal.boxDouble(cf.get(ValueLayout.JAVA_DOUBLE, off + LuaJit.PZ_VAL_DATA_OFF));
            }
            return getNonNum(index, off, tag);
        }
        return getCached(index);
    }

    private Object getNonNum(int index, long off, int tag) {
        switch (tag) {
            case LuaJit.PZ_TAG_NIL:
                return null;
            case LuaJit.PZ_TAG_BOOL:
                return cf.get(ValueLayout.JAVA_LONG, off + LuaJit.PZ_VAL_DATA_OFF) != 0L
                        ? Boolean.TRUE : Boolean.FALSE;
            case LuaJit.PZ_TAG_USERDATA:
            case LuaJit.PZ_TAG_FUNC_JAVA:
            case LuaJit.PZ_TAG_FOREIGN_TAB: {
                int id = (int) cf.get(ValueLayout.JAVA_LONG, off + LuaJit.PZ_VAL_DATA_OFF);
                Object o = state.getHandleById(id);
                if (o == null) {
                    throw new IllegalStateException("pz-luajit: handle " + id + " is released");
                }
                return o;
            }
            case LuaJit.PZ_TAG_TABLE_PROXY:
            case LuaJit.PZ_TAG_FUNC_PROXY:
            case LuaJit.PZ_TAG_THREAD_PROXY: {
                int proxyId = (int) cf.get(ValueLayout.JAVA_LONG, off + LuaJit.PZ_VAL_DATA_OFF);
                Object proxy = state.getProxyById(proxyId);
                if (proxy != null) {
                    return proxy;
                }
                break;
            }
            default:
                break;
        }
        return getCached(index);
    }

    private Object getCached(int index) {
        if (index == 0) {
            Object v = arg0;
            if (v == UNSET) {
                arg0 = v = readArg(0);
                hasCachedArgs = true;
            }
            return v;
        }
        if (index == 1) {
            Object v = arg1;
            if (v == UNSET) {
                arg1 = v = readArg(1);
                hasCachedArgs = true;
            }
            return v;
        }
        if (index == 2) {
            Object v = arg2;
            if (v == UNSET) {
                arg2 = v = readArg(2);
                hasCachedArgs = true;
            }
            return v;
        }
        int ei = index - 3;
        Object[] cache = extraArgs;
        if (cache == null) {
            cache = new Object[nArguments - 3];
            Arrays.fill(cache, UNSET);
            extraArgs = cache;
            hasCachedArgs = true;
        }
        Object v = cache[ei];
        if (v == UNSET) {
            cache[ei] = v = readArg(index);
            hasCachedArgs = true;
        }
        return v;
    }

    // ---- Unboxed fast accessors for Priority 2 bytecode-generated invokers ----

    public int getArgTag(int index) {
        if (cf != null && index >= 0 && index < nArguments && index < LuaJit.PZ_MAX_INLINE_ARGS) {
            return cf.get(ValueLayout.JAVA_BYTE, LuaJit.PZ_CF_ARGS_OFF + (long) index * LuaJit.PZ_VAL_SIZE + LuaJit.PZ_VAL_TAG_OFF) & 0xFF;
        }
        return LuaJit.PZ_TAG_SLOW;
    }

    public double getArgDouble(int index) {
        return cf.get(ValueLayout.JAVA_DOUBLE, LuaJit.PZ_CF_ARGS_OFF + (long) index * LuaJit.PZ_VAL_SIZE + LuaJit.PZ_VAL_DATA_OFF);
    }

    public boolean getArgBoolean(int index) {
        return cf.get(ValueLayout.JAVA_LONG, LuaJit.PZ_CF_ARGS_OFF + (long) index * LuaJit.PZ_VAL_SIZE + LuaJit.PZ_VAL_DATA_OFF) != 0L;
    }

    public int pushDouble(double d) {
        if (!directStack && stagedCount < 2) {
            long off = LuaJit.PZ_CF_RET_OFF + (long) stagedCount * LuaJit.PZ_VAL_SIZE;
            cf.set(ValueLayout.JAVA_BYTE, off + LuaJit.PZ_VAL_TAG_OFF, (byte) LuaJit.PZ_TAG_NUM);
            cf.set(ValueLayout.JAVA_DOUBLE, off + LuaJit.PZ_VAL_DATA_OFF, d);
            stagedCount++;
            return 1;
        }
        flushToStack();
        LuaJit.pushNumber(l, d);
        return 1;
    }

    public int pushBoolean(boolean b) {
        if (!directStack && stagedCount < 2) {
            long off = LuaJit.PZ_CF_RET_OFF + (long) stagedCount * LuaJit.PZ_VAL_SIZE;
            cf.set(ValueLayout.JAVA_BYTE, off + LuaJit.PZ_VAL_TAG_OFF, (byte) LuaJit.PZ_TAG_BOOL);
            cf.set(ValueLayout.JAVA_LONG, off + LuaJit.PZ_VAL_DATA_OFF, b ? 1L : 0L);
            stagedCount++;
            return 1;
        }
        flushToStack();
        LuaJit.pushBoolean(l, b);
        return 1;
    }

    public int push(Object a) {
        if (!directStack && stagedCount < 2) {
            long off = LuaJit.PZ_CF_RET_OFF + (long) stagedCount * LuaJit.PZ_VAL_SIZE;
            if (a instanceof Double d) {
                cf.set(ValueLayout.JAVA_BYTE, off + LuaJit.PZ_VAL_TAG_OFF, (byte) LuaJit.PZ_TAG_NUM);
                cf.set(ValueLayout.JAVA_DOUBLE, off + LuaJit.PZ_VAL_DATA_OFF, d);
                stagedCount++;
                return 1;
            }
            if (a instanceof Boolean b) {
                cf.set(ValueLayout.JAVA_BYTE, off + LuaJit.PZ_VAL_TAG_OFF, (byte) LuaJit.PZ_TAG_BOOL);
                cf.set(ValueLayout.JAVA_LONG, off + LuaJit.PZ_VAL_DATA_OFF, b ? 1L : 0L);
                stagedCount++;
                return 1;
            }
            if (a == null) {
                cf.set(ValueLayout.JAVA_BYTE, off + LuaJit.PZ_VAL_TAG_OFF, (byte) LuaJit.PZ_TAG_NIL);
                stagedCount++;
                return 1;
            }
        }
        return pushSlow(a);
    }

    private int pushSlow(Object a) {
        if (!directStack && stagedCount < 2) {
            long off = LuaJit.PZ_CF_RET_OFF + (long) stagedCount * LuaJit.PZ_VAL_SIZE;
            if (a instanceof KahluaTableImpl t && t.state == state) {
                cf.set(ValueLayout.JAVA_BYTE, off + LuaJit.PZ_VAL_TAG_OFF, (byte) LuaJit.PZ_TAG_REF);
                cf.set(ValueLayout.JAVA_LONG, off + LuaJit.PZ_VAL_DATA_OFF, t.ref);
                stagedCount++;
                return 1;
            }
            if (a instanceof LuaClosure c && c.state == state) {
                cf.set(ValueLayout.JAVA_BYTE, off + LuaJit.PZ_VAL_TAG_OFF, (byte) LuaJit.PZ_TAG_REF);
                cf.set(ValueLayout.JAVA_LONG, off + LuaJit.PZ_VAL_DATA_OFF, c.ref);
                stagedCount++;
                return 1;
            }
            if (a instanceof Coroutine co && co.state == state) {
                cf.set(ValueLayout.JAVA_BYTE, off + LuaJit.PZ_VAL_TAG_OFF, (byte) LuaJit.PZ_TAG_REF);
                cf.set(ValueLayout.JAVA_LONG, off + LuaJit.PZ_VAL_DATA_OFF, co.ref);
                stagedCount++;
                return 1;
            }
        }
        flushToStack();
        Marshal.push(l, state, a);
        return 1;
    }

    public int push(Object a, Object b) {
        push(a);
        push(b);
        return 2;
    }

    /** Flushes any inline staged return values onto the Lua stack and switches to direct-stack mode. */
    public void flushToStack() {
        if (directStack) {
            return;
        }
        directStack = true;
        for (int i = 0; i < stagedCount; i++) {
            long off = LuaJit.PZ_CF_RET_OFF + (long) i * LuaJit.PZ_VAL_SIZE;
            int tag = cf.get(ValueLayout.JAVA_BYTE, off + LuaJit.PZ_VAL_TAG_OFF) & 0xFF;
            switch (tag) {
                case LuaJit.PZ_TAG_NIL -> LuaJit.pushNil(l);
                case LuaJit.PZ_TAG_NUM -> LuaJit.pushNumber(l, cf.get(ValueLayout.JAVA_DOUBLE, off + LuaJit.PZ_VAL_DATA_OFF));
                case LuaJit.PZ_TAG_BOOL -> LuaJit.pushBoolean(l, cf.get(ValueLayout.JAVA_LONG, off + LuaJit.PZ_VAL_DATA_OFF) != 0L);
                case LuaJit.PZ_TAG_REF -> LuaJit.pushRegistryRef(l, (int) cf.get(ValueLayout.JAVA_LONG, off + LuaJit.PZ_VAL_DATA_OFF));
                default -> LuaJit.pushNil(l);
            }
        }
        stagedCount = 0;
    }

    /** Commits return count to {@code cf} before returning to {@code pz_c_dispatch}. */
    public int finishReturn(int rc) {
        if (cf == null) {
            return rc;
        }
        if (!directStack) {
            if (rc <= stagedCount) {
                // Kahlua returns the top rc pushed values: slide the last rc staged slots down to ret[0].
                int drop = stagedCount - Math.max(rc, 0);
                if (drop > 0 && rc > 0) {
                    MemorySegment.copy(cf, LuaJit.PZ_CF_RET_OFF + (long) drop * LuaJit.PZ_VAL_SIZE,
                            cf, LuaJit.PZ_CF_RET_OFF, (long) rc * LuaJit.PZ_VAL_SIZE);
                }
                cf.set(ValueLayout.JAVA_INT, LuaJit.PZ_CF_RET_COUNT_OFF, Math.max(rc, 0));
                return rc;
            }
            flushToStack();
        }
        cf.set(ValueLayout.JAVA_INT, LuaJit.PZ_CF_RET_COUNT_OFF, -1);
        cf.set(ValueLayout.JAVA_INT, LuaJit.PZ_CF_RET_AUX_OFF, rc);
        return rc;
    }

    /** Stock frames always carry the platform (Java functions build tables with it); the game has one. */
    public Platform getPlatform() {
        return platform != null ? platform : J2SEPlatform.getInstance();
    }

    public KahluaTable getEnvironment() {
        return environment;
    }

    // Debugger-mod surface (src/test/resources/consumed-kahlua-api.md)
    public int getLocalVarCount() {
        return localNames == null ? 0 : localNames.length;
    }

    public String getLocalVarName(int index) {
        if (localNames == null || index < 0 || index >= localNames.length) {
            return null;
        }
        return localNames[index];
    }

    public Object getLocalValue(int index) {
        if (localValues == null || index < 0 || index >= localValues.length) {
            return null;
        }
        return localValues[index];
    }

    public int getLocalVarStackIndex(int index) {
        return localBase + index;
    }

    public void clearFromIndex(int index) {
    }

    public void closeUpvalues(int index) {
    }

    public UpValue findUpvalue(int index) {
        return null;
    }

    public void pushVarargs(int from, int to) {
    }

    public void setPrototypeStacksize() {
    }

    public void stackClear(int from, int to) {
    }

    public void stackCopy(int from, int to, int len) {
    }

    public KahluaThread getThread() {
        return state == null ? null : state.currentKahluaThread;
    }

    public int getTop() {
        return nArguments;
    }

    public void init() {
    }

    public boolean isLua() {
        return closure != null;
    }

    public int pushNil() {
        return push(null);
    }

    public void set(int index, Object value) {
        if (l == null || index < 0) {
            return;
        }
        flushToStack();
        int slot = resultBase + index;
        if (LuaJit.getTop(l) < slot) {
            LuaJit.setTop(l, slot);
        }
        Marshal.push(l, state, value);
        LuaJit.replace(l, slot);
    }

    public void setTop(int top) {
        if (l == null || top < 0) {
            return;
        }
        flushToStack();
        LuaJit.setTop(l, resultBase + top - 1);
    }

    public java.lang.StackTraceElement toStackTraceElement() {
        return closure == null ? null : closure.toStackTraceElement(pc);
    }

    public String toString2() {
        if (closure != null) {
            return closure.toString2(pc);
        }
        if (javaFunction != null) {
            return "Callframe at: " + javaFunction;
        }
        return super.toString();
    }

    @Override
    public String toString() {
        if (closure != null) {
            return "Callframe at: " + closure;
        }
        if (javaFunction != null) {
            return "Callframe at: " + javaFunction;
        }
        return super.toString();
    }

    public String getFilename() {
        return closure == null || closure.prototype == null || closure.prototype.origin == null
                ? null : closure.prototype.origin.filename();
    }
}
