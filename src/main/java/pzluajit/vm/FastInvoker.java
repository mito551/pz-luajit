package pzluajit.vm;

import pzluajit.ffi.LuaJit;
import se.krka.kahlua.integration.expose.LuaJavaInvoker;
import se.krka.kahlua.integration.expose.caller.MethodCaller;
import se.krka.kahlua.vm.LuaCallFrame;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Priority 2 fast-path dispatcher for {@link LuaJavaInvoker}.
 * Eliminates {@code Method.invoke}, {@code MethodArguments}/{@code ReturnValues} pooling,
 * {@code Double}->{@code Float}/{@code Int} re-boxing, and {@code KahluaConverterManager}
 * lookups on hot primitive/reference method calls while preserving exact vanilla Kahlua
 * semantics (including {@code MethodCaller} exception swallowing and 0-arg tolerance).
 *
 * Returns {@code >= 0} (Lua result count) when handled, or {@code -1} to fall back to
 * the stock {@link LuaJavaInvoker#call(LuaCallFrame, int)} path.
 */
public final class FastInvoker {
    private static final int SENTINEL_FALLBACK = -1;
    private static final FastCall UNSUPPORTED = (frame, nargs) -> SENTINEL_FALLBACK;

    private static final Map<LuaJavaInvoker, FastCall> CACHE = new ConcurrentHashMap<>();
    private static final Map<Object, MultiEntry> MULTI_CACHE = new ConcurrentHashMap<>();

    private static final Field CALLER_FIELD;
    private static final Field MC_METHOD_FIELD;
    private static final Field MC_OWNER_FIELD;
    private static final Field MC_HAS_SELF_FIELD;
    private static final Field MULTI_INVOKERS_FIELD;

    static {
        Field callerF = null;
        Field methodF = null;
        Field ownerF = null;
        Field hasSelfF = null;
        Field multiF = null;
        try {
            callerF = LuaJavaInvoker.class.getDeclaredField("caller");
            callerF.setAccessible(true);
            methodF = MethodCaller.class.getDeclaredField("method");
            methodF.setAccessible(true);
            ownerF = MethodCaller.class.getDeclaredField("owner");
            ownerF.setAccessible(true);
            hasSelfF = MethodCaller.class.getDeclaredField("hasSelf");
            hasSelfF.setAccessible(true);
            multiF = se.krka.kahlua.integration.expose.MultiLuaJavaInvoker.class.getDeclaredField("invokers");
            multiF.setAccessible(true);
        } catch (Throwable ignored) {
            // Leave null: tryCall always falls back cleanly.
        }
        CALLER_FIELD = callerF;
        MC_METHOD_FIELD = methodF;
        MC_OWNER_FIELD = ownerF;
        MC_HAS_SELF_FIELD = hasSelfF;
        MULTI_INVOKERS_FIELD = multiF;
    }

    private record MultiEntry(int size, FastCall[] calls) {
    }

    @FunctionalInterface
    private interface FastCall {
        int call(LuaCallFrame frame, int nargs);
    }

    private FastInvoker() {
    }

    /** Hook invoked at the start of {@code LuaJavaInvoker.call(LuaCallFrame, int)}. */
    public static int tryCall(LuaJavaInvoker invoker, LuaCallFrame frame, int nargs) {
        if (CALLER_FIELD == null) {
            return SENTINEL_FALLBACK;
        }
        FastCall fc = CACHE.get(invoker);
        if (fc == null) {
            fc = compile(invoker);
            CACHE.put(invoker, fc);
        }
        return fc.call(frame, nargs);
    }

    /** Hook invoked at the start of {@code MultiLuaJavaInvoker.call(LuaCallFrame, int)}. */
    @SuppressWarnings("unchecked")
    public static int tryCallMulti(se.krka.kahlua.integration.expose.MultiLuaJavaInvoker multi,
                                   LuaCallFrame frame, int nargs) {
        if (CALLER_FIELD == null || MULTI_INVOKERS_FIELD == null) {
            return SENTINEL_FALLBACK;
        }
        try {
            java.util.List<LuaJavaInvoker> list = (java.util.List<LuaJavaInvoker>) MULTI_INVOKERS_FIELD.get(multi);
            int size = list.size();
            MultiEntry entry = MULTI_CACHE.get(multi);
            if (entry == null || entry.size != size) {
                FastCall[] calls = new FastCall[size];
                for (int i = 0; i < size; i++) {
                    LuaJavaInvoker inv = list.get(i);
                    FastCall fc = CACHE.get(inv);
                    if (fc == null) {
                        fc = compile(inv);
                        CACHE.put(inv, fc);
                    }
                    calls[i] = fc;
                }
                entry = new MultiEntry(size, calls);
                MULTI_CACHE.put(multi, entry);
            }
            for (FastCall fc : entry.calls) {
                if (fc != UNSUPPORTED) {
                    int rc = fc.call(frame, nargs);
                    if (rc >= 0) {
                        return rc;
                    }
                }
            }
        } catch (Throwable ignored) {
            // Fall through to stock MultiLuaJavaInvoker.call.
        }
        return SENTINEL_FALLBACK;
    }

    private static FastCall compile(LuaJavaInvoker invoker) {
        try {
            Object caller = CALLER_FIELD.get(invoker);
            if (!(caller instanceof MethodCaller mc)) {
                return UNSUPPORTED;
            }
            Method method = (Method) MC_METHOD_FIELD.get(mc);
            if (method.isVarArgs() || mc.needsMultipleReturnValues()) {
                return UNSUPPORTED;
            }
            Class<?>[] params = method.getParameterTypes();
            if (params.length > 4) {
                return UNSUPPORTED;
            }
            boolean hasSelf = MC_HAS_SELF_FIELD.getBoolean(mc);
            Object owner = hasSelf ? null : MC_OWNER_FIELD.get(mc);
            Class<?> ret = method.getReturnType();
            if (!isSupportedParamSet(params) || !isSupportedReturn(ret)) {
                return UNSUPPORTED;
            }

            MethodHandle mh = MethodHandles.lookup().unreflect(method);
            if (!hasSelf && !java.lang.reflect.Modifier.isStatic(method.getModifiers())) {
                mh = mh.bindTo(owner);
            }
            // Specialize common zero-allocation shapes.
            if (hasSelf && params.length == 0) {
                return buildSelf0(mh, method.getDeclaringClass(), ret);
            }
            if (hasSelf && params.length == 1 && params[0] == double.class) {
                return buildSelfD1(mh, method.getDeclaringClass(), ret);
            }
            if (hasSelf && params.length == 2 && params[0] == int.class && params[1] == int.class) {
                return buildSelfI2(mh, method.getDeclaringClass(), ret);
            }
            if (hasSelf && params.length == 4 && allDouble(params)) {
                return buildSelfD4(mh, method.getDeclaringClass(), ret);
            }
            return UNSUPPORTED;
        } catch (Throwable t) {
            return UNSUPPORTED;
        }
    }

    private static boolean allDouble(Class<?>[] params) {
        for (Class<?> p : params) {
            if (p != double.class) return false;
        }
        return true;
    }

    private static boolean isSupportedParamSet(Class<?>[] params) {
        for (Class<?> p : params) {
            if (p != double.class && p != int.class && p != float.class && p != boolean.class) {
                return false;
            }
        }
        return true;
    }

    private static boolean isSupportedReturn(Class<?> ret) {
        return ret == void.class || ret == double.class || ret == float.class
                || ret == int.class || ret == boolean.class || ret == String.class;
    }

    private static FastCall buildSelf0(MethodHandle mh, Class<?> selfCls, Class<?> ret) {
        MethodHandle generic = mh.asType(mh.type().generic().changeReturnType(
                ret == void.class ? void.class : (ret.isPrimitive() ? double.class : Object.class)));
        return (frame, nargs) -> {
            if (nargs != 1) return SENTINEL_FALLBACK;
            Object self = frame.get(0);
            if (!selfCls.isInstance(self)) return SENTINEL_FALLBACK;
            try {
                if (ret == void.class) {
                    generic.invokeExact(self);
                    return 0;
                }
                if (ret == float.class || ret == double.class || ret == int.class) {
                    double r = (double) generic.invokeExact(self);
                    return frame.pushDouble(r);
                }
                if (ret == boolean.class) {
                    boolean r = (boolean) mh.invoke(self);
                    return frame.pushBoolean(r);
                }
                return frame.push(generic.invokeExact(self));
            } catch (Throwable t) {
                logSwallowed(t);
                return 0;
            }
        };
    }

    private static FastCall buildSelfD1(MethodHandle mh, Class<?> selfCls, Class<?> ret) {
        return (frame, nargs) -> {
            if (nargs != 2) return SENTINEL_FALLBACK;
            Object self = frame.get(0);
            if (!selfCls.isInstance(self)) return SENTINEL_FALLBACK;
            if (frame.getArgTag(1) != LuaJit.PZ_TAG_NUM) return SENTINEL_FALLBACK;
            double a0 = frame.getArgDouble(1);
            try {
                if (ret == void.class) {
                    mh.invoke(self, a0);
                    return 0;
                }
                if (ret == double.class) {
                    return frame.pushDouble((double) mh.invoke(self, a0));
                }
                return SENTINEL_FALLBACK;
            } catch (Throwable t) {
                logSwallowed(t);
                return 0;
            }
        };
    }

    private static FastCall buildSelfI2(MethodHandle mh, Class<?> selfCls, Class<?> ret) {
        return (frame, nargs) -> {
            if (nargs != 3) return SENTINEL_FALLBACK;
            Object self = frame.get(0);
            if (!selfCls.isInstance(self)) return SENTINEL_FALLBACK;
            if (frame.getArgTag(1) != LuaJit.PZ_TAG_NUM || frame.getArgTag(2) != LuaJit.PZ_TAG_NUM) {
                return SENTINEL_FALLBACK;
            }
            int a0 = (int) frame.getArgDouble(1);
            int a1 = (int) frame.getArgDouble(2);
            try {
                if (ret == int.class) {
                    return frame.pushDouble((int) mh.invoke(self, a0, a1));
                }
                if (ret == void.class) {
                    mh.invoke(self, a0, a1);
                    return 0;
                }
                return SENTINEL_FALLBACK;
            } catch (Throwable t) {
                logSwallowed(t);
                return 0;
            }
        };
    }

    private static FastCall buildSelfD4(MethodHandle mh, Class<?> selfCls, Class<?> ret) {
        return (frame, nargs) -> {
            if (nargs != 5) return SENTINEL_FALLBACK;
            Object self = frame.get(0);
            if (!selfCls.isInstance(self)) return SENTINEL_FALLBACK;
            if (frame.getArgTag(1) != LuaJit.PZ_TAG_NUM
                    || frame.getArgTag(2) != LuaJit.PZ_TAG_NUM
                    || frame.getArgTag(3) != LuaJit.PZ_TAG_NUM
                    || frame.getArgTag(4) != LuaJit.PZ_TAG_NUM) {
                return SENTINEL_FALLBACK;
            }
            double a0 = frame.getArgDouble(1);
            double a1 = frame.getArgDouble(2);
            double a2 = frame.getArgDouble(3);
            double a3 = frame.getArgDouble(4);
            try {
                if (ret == double.class) {
                    return frame.pushDouble((double) mh.invoke(self, a0, a1, a2, a3));
                }
                if (ret == void.class) {
                    mh.invoke(self, a0, a1, a2, a3);
                    return 0;
                }
                return SENTINEL_FALLBACK;
            } catch (Throwable t) {
                logSwallowed(t);
                return 0;
            }
        };
    }

    /** Matches vanilla MethodCaller.logException exact behavior. */
    private static void logSwallowed(Throwable t) {
        try {
            zombie.ui.UIManager.defaultthread.doStacktraceProper();
            zombie.ui.UIManager.defaultthread.debugException(t);
            zombie.core.logger.ExceptionLogger.logException(t);
        } catch (Throwable ignored) {
            // Headless unit test without UIManager initialized.
        }
    }
}
