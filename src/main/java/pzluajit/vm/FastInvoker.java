package pzluajit.vm;

import pzluajit.ffi.LuaJit;
import se.krka.kahlua.converter.KahluaConverterManager;
import se.krka.kahlua.integration.expose.LuaJavaInvoker;
import se.krka.kahlua.integration.expose.MultiLuaJavaInvoker;
import se.krka.kahlua.integration.expose.caller.ConstructorCaller;
import se.krka.kahlua.integration.expose.caller.MethodCaller;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.LuaCallFrame;

import java.lang.classfile.ClassFile;
import java.lang.classfile.CodeBuilder;
import java.lang.classfile.Label;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDescs;
import java.lang.constant.MethodTypeDesc;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static java.lang.classfile.ClassFile.*;

/**
 * Priority 2 general bytecode-generated dispatcher for {@link LuaJavaInvoker} and
 * {@link MultiLuaJavaInvoker} using JDK 25 {@code java.lang.classfile} hidden classes.
 *
 * <p>Compiles each hot {@link MethodCaller} (instance, static, or bound-owner) and
 * {@link ConstructorCaller} (up to 16 arguments, arbitrary primitive / boxed / String /
 * reference / void signatures) into a tiny nestmate hidden class that emits direct
 * {@code invokevirtual}/{@code invokestatic}/{@code invokeinterface}/{@code invokespecial}
 * bytecode, reads unboxed primitives straight from {@link LuaCallFrame}'s native
 * {@code PzCallFrame} staging buffer, and honors {@link KahluaConverterManager},
 * {@code MethodCaller} exception swallowing, and 0-arg extra-argument tolerance.
 *
 * <p>Returns {@code >= 0} (Lua result count) when handled, or {@code -1} to fall back
 * cleanly to stock {@link LuaJavaInvoker#call(LuaCallFrame, int)}.
 */
public final class FastInvoker {
    private static final int SENTINEL_FALLBACK = -1;
    private static final FastCall UNSUPPORTED = (frame, nargs) -> SENTINEL_FALLBACK;

    private static final Map<LuaJavaInvoker, FastCall> CACHE = new ConcurrentHashMap<>();
    private static final Map<MultiLuaJavaInvoker, MultiEntry> MULTI_CACHE = new ConcurrentHashMap<>();

    private static final Field CALLER_FIELD;
    private static final Field MANAGER_FIELD;
    private static final Field MC_METHOD_FIELD;
    private static final Field MC_OWNER_FIELD;
    private static final Field MC_HAS_SELF_FIELD;
    private static final Field CC_CTOR_FIELD;
    private static final Field MULTI_INVOKERS_FIELD;

    private static final MethodHandles.Lookup LOOKUP = MethodHandles.lookup();
    private static final ClassLoader SELF_LOADER = FastInvoker.class.getClassLoader();

    // Bytecode descriptor constants for hidden-class generation
    private static final ClassDesc CD_GEN = ClassDesc.of("pzluajit.vm.FastInvokerGen");
    private static final ClassDesc CD_FAST_CALL = ClassDesc.of("pzluajit.vm.FastInvoker$FastCall");
    private static final ClassDesc CD_FAST_INVOKER = ClassDesc.of("pzluajit.vm.FastInvoker");
    private static final ClassDesc CD_FRAME = ClassDesc.of("se.krka.kahlua.vm.LuaCallFrame");
    private static final ClassDesc CD_MANAGER = ClassDesc.of("se.krka.kahlua.converter.KahluaConverterManager");
    private static final ClassDesc CD_NUMBER = ClassDesc.of("java.lang.Number");
    private static final ClassDesc CD_BOOLEAN = ClassDesc.of("java.lang.Boolean");
    private static final ClassDesc CD_THROWABLE = ClassDesc.of("java.lang.Throwable");
    private static final ClassDesc CD_RUNTIME_EX = ClassDesc.of("java.lang.RuntimeException");

    private static final MethodTypeDesc MTD_CTOR = MethodTypeDesc.of(
            ConstantDescs.CD_void, CD_MANAGER, ConstantDescs.CD_Object);
    private static final MethodTypeDesc MTD_CALL = MethodTypeDesc.of(
            ConstantDescs.CD_int, CD_FRAME, ConstantDescs.CD_int);
    private static final MethodTypeDesc MTD_FRAME_GET = MethodTypeDesc.of(
            ConstantDescs.CD_Object, ConstantDescs.CD_int);
    private static final MethodTypeDesc MTD_FRAME_TAG = MethodTypeDesc.of(
            ConstantDescs.CD_int, ConstantDescs.CD_int);
    private static final MethodTypeDesc MTD_FRAME_DOUBLE = MethodTypeDesc.of(
            ConstantDescs.CD_double, ConstantDescs.CD_int);
    private static final MethodTypeDesc MTD_FRAME_BOOL = MethodTypeDesc.of(
            ConstantDescs.CD_boolean, ConstantDescs.CD_int);
    private static final MethodTypeDesc MTD_PUSH_DOUBLE = MethodTypeDesc.of(
            ConstantDescs.CD_int, ConstantDescs.CD_double);
    private static final MethodTypeDesc MTD_PUSH_BOOL = MethodTypeDesc.of(
            ConstantDescs.CD_int, ConstantDescs.CD_boolean);
    private static final MethodTypeDesc MTD_PUSH_OBJ = MethodTypeDesc.of(
            ConstantDescs.CD_int, ConstantDescs.CD_Object);
    private static final MethodTypeDesc MTD_PUSH_BOXED_NUM = MethodTypeDesc.of(
            ConstantDescs.CD_int, CD_FRAME, CD_NUMBER);
    private static final MethodTypeDesc MTD_PUSH_BOXED_BOOL = MethodTypeDesc.of(
            ConstantDescs.CD_int, CD_FRAME, CD_BOOLEAN);
    private static final MethodTypeDesc MTD_PUSH_CONVERTED = MethodTypeDesc.of(
            ConstantDescs.CD_int, CD_FRAME, CD_MANAGER, ConstantDescs.CD_Object);
    private static final MethodTypeDesc MTD_LOG_SWALLOWED = MethodTypeDesc.of(
            ConstantDescs.CD_void, CD_THROWABLE);
    private static final MethodTypeDesc MTD_RETHROW_CTOR = MethodTypeDesc.of(
            CD_RUNTIME_EX, CD_THROWABLE);

    static {
        Field callerF = null, managerF = null, methodF = null, ownerF = null, hasSelfF = null, ctorF = null, multiF = null;
        try {
            callerF = LuaJavaInvoker.class.getDeclaredField("caller");
            callerF.setAccessible(true);
            managerF = LuaJavaInvoker.class.getDeclaredField("manager");
            managerF.setAccessible(true);
            methodF = MethodCaller.class.getDeclaredField("method");
            methodF.setAccessible(true);
            ownerF = MethodCaller.class.getDeclaredField("owner");
            ownerF.setAccessible(true);
            hasSelfF = MethodCaller.class.getDeclaredField("hasSelf");
            hasSelfF.setAccessible(true);
            ctorF = ConstructorCaller.class.getDeclaredField("constructor");
            ctorF.setAccessible(true);
            multiF = MultiLuaJavaInvoker.class.getDeclaredField("invokers");
            multiF.setAccessible(true);
        } catch (Throwable ignored) {
            // Leave null: tryCall always falls back cleanly.
        }
        CALLER_FIELD = callerF;
        MANAGER_FIELD = managerF;
        MC_METHOD_FIELD = methodF;
        MC_OWNER_FIELD = ownerF;
        MC_HAS_SELF_FIELD = hasSelfF;
        CC_CTOR_FIELD = ctorF;
        MULTI_INVOKERS_FIELD = multiF;
    }

    private record MultiEntry(int size, FastCall[] calls) {
    }

    /** Public nestmate contract implemented by every generated hidden invoker class. */
    @FunctionalInterface
    public interface FastCall {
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
    public static int tryCallMulti(MultiLuaJavaInvoker multi, LuaCallFrame frame, int nargs) {
        if (CALLER_FIELD == null || MULTI_INVOKERS_FIELD == null) {
            return SENTINEL_FALLBACK;
        }
        try {
            List<LuaJavaInvoker> list = (List<LuaJavaInvoker>) MULTI_INVOKERS_FIELD.get(multi);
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
                if (fc == UNSUPPORTED) {
                    // Never skip an earlier unsupported overload: preserve exact vanilla resolution order.
                    return SENTINEL_FALLBACK;
                }
                int rc = fc.call(frame, nargs);
                if (rc >= 0) {
                    return rc;
                }
            }
        } catch (Throwable ignored) {
            // Fall through to stock MultiLuaJavaInvoker.call.
        }
        return SENTINEL_FALLBACK;
    }

    /** Diagnostic/test helper: returns whether {@code invoker} compiled to a bytecode fast path. */
    static boolean isCompiled(LuaJavaInvoker invoker) {
        FastCall fc = CACHE.get(invoker);
        if (fc == null) {
            fc = compile(invoker);
            CACHE.put(invoker, fc);
        }
        return fc != UNSUPPORTED;
    }

    private static FastCall compile(LuaJavaInvoker invoker) {
        try {
            Object caller = CALLER_FIELD.get(invoker);
            KahluaConverterManager manager = (KahluaConverterManager) MANAGER_FIELD.get(invoker);
            if (manager == null) {
                return UNSUPPORTED;
            }
            if (caller instanceof MethodCaller mc) {
                if (mc.needsMultipleReturnValues()) {
                    return UNSUPPORTED;
                }
                Method method = (Method) MC_METHOD_FIELD.get(mc);
                if (method.isVarArgs()) {
                    return UNSUPPORTED;
                }
                Class<?> declCls = method.getDeclaringClass();
                if (!Modifier.isPublic(declCls.getModifiers()) || !Modifier.isPublic(method.getModifiers())) {
                    return UNSUPPORTED;
                }
                Class<?>[] params = method.getParameterTypes();
                Class<?> ret = method.getReturnType();
                boolean hasSelf = MC_HAS_SELF_FIELD.getBoolean(mc);
                boolean isStatic = Modifier.isStatic(method.getModifiers());
                Object boundOwner = (!hasSelf && !isStatic) ? MC_OWNER_FIELD.get(mc) : null;
                if (!hasSelf && !isStatic && !declCls.isInstance(boundOwner)) {
                    return UNSUPPORTED;
                }
                if (!canGenerate(declCls, params, ret, hasSelf, manager)) {
                    return UNSUPPORTED;
                }
                return generateHiddenInvoker(declCls, method.getName(), params, ret,
                        hasSelf, isStatic, false, manager, boundOwner);
            }
            if (caller instanceof ConstructorCaller cc) {
                Constructor<?> ctor = (Constructor<?>) CC_CTOR_FIELD.get(cc);
                if (ctor.isVarArgs()) {
                    return UNSUPPORTED;
                }
                Class<?> declCls = ctor.getDeclaringClass();
                if (!Modifier.isPublic(declCls.getModifiers()) || !Modifier.isPublic(ctor.getModifiers())
                        || Modifier.isAbstract(declCls.getModifiers())) {
                    return UNSUPPORTED;
                }
                Class<?>[] params = ctor.getParameterTypes();
                if (!canGenerate(declCls, params, declCls, false, manager)) {
                    return UNSUPPORTED;
                }
                return generateHiddenInvoker(declCls, "<init>", params, declCls,
                        false, false, true, manager, null);
            }
            return UNSUPPORTED;
        } catch (Throwable ignored) {
            return UNSUPPORTED;
        }
    }

    private static boolean canGenerate(Class<?> declCls, Class<?>[] params, Class<?> ret,
                                       boolean hasSelf, KahluaConverterManager manager) {
        int totalArgs = (hasSelf ? 1 : 0) + params.length;
        if (totalArgs > LuaJit.PZ_MAX_INLINE_ARGS) {
            return false;
        }
        if (!isVisibleClass(declCls) || !isVisibleClass(ret)) {
            return false;
        }
        if (ret == char.class || ret == Character.class) {
            return false;
        }
        boolean needsNumConv = isNonDoubleNumeric(ret);
        for (Class<?> p : params) {
            if (p == char.class || p == Character.class) {
                return false; // Kahlua char conversion is rare; defer to stock.
            }
            if (!isVisibleClass(p)) {
                return false;
            }
            if (isNonDoubleNumeric(p)) {
                needsNumConv = true;
            }
        }
        if (needsNumConv && !(manager.fromLuaToJava(1.0d, int.class) instanceof Integer)) {
            // Standalone unit test without KahluaNumberConverter installed.
            return false;
        }
        return true;
    }

    private static boolean isNonDoubleNumeric(Class<?> c) {
        return c == int.class || c == float.class || c == long.class || c == short.class || c == byte.class
                || c == Integer.class || c == Float.class || c == Long.class || c == Short.class || c == Byte.class;
    }

    private static boolean isVisibleClass(Class<?> c) {
        if (c.isPrimitive()) {
            return true;
        }
        if (c.isArray()) {
            return isVisibleClass(c.getComponentType());
        }
        if (!Modifier.isPublic(c.getModifiers())) {
            return false;
        }
        try {
            return Class.forName(c.getName(), false, SELF_LOADER) == c;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static ClassDesc descOf(Class<?> c) {
        return ClassDesc.ofDescriptor(c.descriptorString());
    }

    private static FastCall generateHiddenInvoker(
            Class<?> declCls,
            String memberName,
            Class<?>[] params,
            Class<?> ret,
            boolean hasSelf,
            boolean isStatic,
            boolean isCtor,
            KahluaConverterManager manager,
            Object boundOwner) throws Throwable {
        ClassDesc declDesc = descOf(declCls);
        ClassDesc[] paramDescs = new ClassDesc[params.length];
        for (int i = 0; i < params.length; i++) {
            paramDescs[i] = descOf(params[i]);
        }
        MethodTypeDesc targetMtd = MethodTypeDesc.of(
                isCtor ? ConstantDescs.CD_void : descOf(ret), paramDescs);

        byte[] bytes = ClassFile.of().build(CD_GEN, clb -> {
            clb.withFlags(ACC_PUBLIC | ACC_FINAL | ACC_SUPER);
            clb.withInterfaceSymbols(CD_FAST_CALL);
            clb.withField("manager", CD_MANAGER, ACC_PRIVATE | ACC_FINAL);
            clb.withField("owner", ConstantDescs.CD_Object, ACC_PRIVATE | ACC_FINAL);

            // Constructor: (KahluaConverterManager, Object) -> void
            clb.withMethodBody(ConstantDescs.INIT_NAME, MTD_CTOR, ACC_PUBLIC, cb -> {
                cb.aload(0);
                cb.invokespecial(ConstantDescs.CD_Object, ConstantDescs.INIT_NAME, ConstantDescs.MTD_void);
                cb.aload(0);
                cb.aload(1);
                cb.putfield(CD_GEN, "manager", CD_MANAGER);
                cb.aload(0);
                cb.aload(2);
                cb.putfield(CD_GEN, "owner", ConstantDescs.CD_Object);
                cb.return_();
            });

            // public int call(LuaCallFrame frame, int nargs)
            clb.withMethodBody("call", MTD_CALL, ACC_PUBLIC, cb -> {
                emitCallBody(cb, declCls, declDesc, memberName, targetMtd, params, ret, hasSelf, isStatic, isCtor);
            });
        });

        MethodHandles.Lookup hidden = LOOKUP.defineHiddenClass(bytes, true, MethodHandles.Lookup.ClassOption.NESTMATE);
        MethodHandle ctorMh = hidden.findConstructor(hidden.lookupClass(),
                MethodType.methodType(void.class, KahluaConverterManager.class, Object.class));
        return (FastCall) ctorMh.invoke(manager, boundOwner);
    }

    private static void emitCallBody(
            CodeBuilder cb,
            Class<?> declCls,
            ClassDesc declDesc,
            String memberName,
            MethodTypeDesc targetMtd,
            Class<?>[] params,
            Class<?> ret,
            boolean hasSelf,
            boolean isStatic,
            boolean isCtor) {
        int nextSlot = 3; // 0=this, 1=frame, 2=nargs
        int selfSlot = -1;
        if (hasSelf) {
            selfSlot = nextSlot++;
        }
        int[] argSlots = new int[params.length];
        for (int i = 0; i < params.length; i++) {
            argSlots[i] = nextSlot;
            nextSlot += (params[i] == double.class || params[i] == long.class) ? 2 : 1;
        }
        int retSlot = (ret != void.class) ? nextSlot : -1;

        // 1. Arity check
        int expectedNargs = (hasSelf ? 1 : 0) + params.length;
        Label arityOk = cb.newLabel();
        if (!hasSelf && params.length == 0) {
            // Vanilla Kahlua tolerates 0 or 1 arg on 0-arg non-self calls.
            cb.iload(2);
            cb.ifeq(arityOk);
            cb.iload(2);
            cb.iconst_1();
            cb.if_icmpeq(arityOk);
            cb.iconst_m1();
            cb.ireturn();
        } else {
            cb.iload(2);
            emitIntConst(cb, expectedNargs);
            cb.if_icmpeq(arityOk);
            cb.iconst_m1();
            cb.ireturn();
        }
        cb.labelBinding(arityOk);

        // 2. Receiver check (hasSelf)
        if (hasSelf) {
            Label selfOk = cb.newLabel();
            cb.aload(1);
            cb.iconst_0();
            cb.invokevirtual(CD_FRAME, "get", MTD_FRAME_GET);
            cb.dup();
            cb.instanceOf(declDesc);
            cb.ifne(selfOk);
            cb.pop();
            cb.iconst_m1();
            cb.ireturn();
            cb.labelBinding(selfOk);
            cb.checkcast(declDesc);
            cb.astore(selfSlot);
        }

        // 3. Decode arguments
        int argOffset = hasSelf ? 1 : 0;
        for (int i = 0; i < params.length; i++) {
            emitDecodeArg(cb, params[i], argOffset + i, argSlots[i]);
        }

        // 4. Invoke target inside try/catch matching MethodCaller (swallow) or ConstructorCaller (rethrow)
        int finalSelfSlot = selfSlot;
        int finalRetSlot = retSlot;
        cb.trying(tryB -> {
            if (isCtor) {
                tryB.new_(declDesc);
                tryB.dup();
            } else if (hasSelf) {
                tryB.aload(finalSelfSlot);
            } else if (!isStatic) {
                tryB.aload(0);
                tryB.getfield(CD_GEN, "owner", ConstantDescs.CD_Object);
                tryB.checkcast(declDesc);
            }
            for (int i = 0; i < params.length; i++) {
                emitLoadLocal(tryB, params[i], argSlots[i]);
            }
            if (isCtor) {
                tryB.invokespecial(declDesc, ConstantDescs.INIT_NAME, targetMtd);
            } else if (isStatic) {
                tryB.invokestatic(declDesc, memberName, targetMtd, declCls.isInterface());
            } else if (declCls.isInterface()) {
                tryB.invokeinterface(declDesc, memberName, targetMtd);
            } else {
                tryB.invokevirtual(declDesc, memberName, targetMtd);
            }
            if (ret != void.class) {
                emitStoreLocal(tryB, ret, finalRetSlot);
            }
        }, catchB -> catchB.catching(CD_THROWABLE, handlerB -> {
            if (isCtor) {
                handlerB.invokestatic(CD_FAST_INVOKER, "rethrowCtor", MTD_RETHROW_CTOR);
                handlerB.athrow();
            } else {
                handlerB.invokestatic(CD_FAST_INVOKER, "logSwallowed", MTD_LOG_SWALLOWED);
                handlerB.iconst_0();
                handlerB.ireturn();
            }
        }));

        // 5. Push return value onto LuaCallFrame
        emitPushReturn(cb, ret, retSlot);
    }

    private static void emitDecodeArg(CodeBuilder cb, Class<?> p, int luaIdx, int slot) {
        if (p == double.class || p == float.class || p == int.class || p == long.class || p == short.class || p == byte.class) {
            Label ok = cb.newLabel();
            cb.aload(1);
            emitIntConst(cb, luaIdx);
            cb.invokevirtual(CD_FRAME, "getArgTag", MTD_FRAME_TAG);
            emitIntConst(cb, LuaJit.PZ_TAG_NUM);
            cb.if_icmpeq(ok);
            cb.iconst_m1();
            cb.ireturn();
            cb.labelBinding(ok);
            cb.aload(1);
            emitIntConst(cb, luaIdx);
            cb.invokevirtual(CD_FRAME, "getArgDouble", MTD_FRAME_DOUBLE);
            if (p == double.class) {
                cb.dstore(slot);
            } else if (p == float.class) {
                cb.d2f();
                cb.fstore(slot);
            } else if (p == int.class) {
                cb.d2i();
                cb.istore(slot);
            } else if (p == long.class) {
                cb.d2l();
                cb.lstore(slot);
            } else if (p == short.class) {
                cb.d2i();
                cb.i2s();
                cb.istore(slot);
            } else {
                cb.d2i();
                cb.i2b();
                cb.istore(slot);
            }
            return;
        }
        if (p == boolean.class) {
            Label ok = cb.newLabel();
            cb.aload(1);
            emitIntConst(cb, luaIdx);
            cb.invokevirtual(CD_FRAME, "getArgTag", MTD_FRAME_TAG);
            emitIntConst(cb, LuaJit.PZ_TAG_BOOL);
            cb.if_icmpeq(ok);
            cb.iconst_m1();
            cb.ireturn();
            cb.labelBinding(ok);
            cb.aload(1);
            emitIntConst(cb, luaIdx);
            cb.invokevirtual(CD_FRAME, "getArgBoolean", MTD_FRAME_BOOL);
            cb.istore(slot);
            return;
        }
        if (p == Double.class || p == Float.class || p == Integer.class || p == Long.class || p == Short.class || p == Byte.class) {
            Label notNil = cb.newLabel();
            Label isNum = cb.newLabel();
            Label done = cb.newLabel();
            cb.aload(1);
            emitIntConst(cb, luaIdx);
            cb.invokevirtual(CD_FRAME, "getArgTag", MTD_FRAME_TAG);
            cb.dup();
            cb.ifne(notNil); // PZ_TAG_NIL == 0
            cb.pop();
            cb.aconst_null();
            cb.goto_(done);
            cb.labelBinding(notNil);
            emitIntConst(cb, LuaJit.PZ_TAG_NUM);
            cb.if_icmpeq(isNum);
            cb.iconst_m1();
            cb.ireturn();
            cb.labelBinding(isNum);
            cb.aload(1);
            emitIntConst(cb, luaIdx);
            cb.invokevirtual(CD_FRAME, "getArgDouble", MTD_FRAME_DOUBLE);
            ClassDesc boxDesc = descOf(p);
            if (p == Double.class) {
                cb.invokestatic(boxDesc, "valueOf", MethodTypeDesc.of(boxDesc, ConstantDescs.CD_double));
            } else if (p == Float.class) {
                cb.d2f();
                cb.invokestatic(boxDesc, "valueOf", MethodTypeDesc.of(boxDesc, ConstantDescs.CD_float));
            } else if (p == Integer.class) {
                cb.d2i();
                cb.invokestatic(boxDesc, "valueOf", MethodTypeDesc.of(boxDesc, ConstantDescs.CD_int));
            } else if (p == Long.class) {
                cb.d2l();
                cb.invokestatic(boxDesc, "valueOf", MethodTypeDesc.of(boxDesc, ConstantDescs.CD_long));
            } else if (p == Short.class) {
                cb.d2i();
                cb.i2s();
                cb.invokestatic(boxDesc, "valueOf", MethodTypeDesc.of(boxDesc, ConstantDescs.CD_short));
            } else {
                cb.d2i();
                cb.i2b();
                cb.invokestatic(boxDesc, "valueOf", MethodTypeDesc.of(boxDesc, ConstantDescs.CD_byte));
            }
            cb.labelBinding(done);
            cb.astore(slot);
            return;
        }
        if (p == Boolean.class) {
            Label notNil = cb.newLabel();
            Label isBool = cb.newLabel();
            Label done = cb.newLabel();
            cb.aload(1);
            emitIntConst(cb, luaIdx);
            cb.invokevirtual(CD_FRAME, "getArgTag", MTD_FRAME_TAG);
            cb.dup();
            cb.ifne(notNil);
            cb.pop();
            cb.aconst_null();
            cb.goto_(done);
            cb.labelBinding(notNil);
            emitIntConst(cb, LuaJit.PZ_TAG_BOOL);
            cb.if_icmpeq(isBool);
            cb.iconst_m1();
            cb.ireturn();
            cb.labelBinding(isBool);
            cb.aload(1);
            emitIntConst(cb, luaIdx);
            cb.invokevirtual(CD_FRAME, "getArgBoolean", MTD_FRAME_BOOL);
            cb.invokestatic(CD_BOOLEAN, "valueOf", MethodTypeDesc.of(CD_BOOLEAN, ConstantDescs.CD_boolean));
            cb.labelBinding(done);
            cb.astore(slot);
            return;
        }
        // Arbitrary reference type (String, KahluaTable, Object, PZ game classes, interfaces, arrays)
        cb.aload(1);
        emitIntConst(cb, luaIdx);
        cb.invokevirtual(CD_FRAME, "get", MTD_FRAME_GET);
        if (p != Object.class) {
            ClassDesc pDesc = descOf(p);
            Label ok = cb.newLabel();
            cb.dup();
            cb.ifnull(ok);
            cb.dup();
            cb.instanceOf(pDesc);
            cb.ifne(ok);
            cb.pop();
            cb.iconst_m1();
            cb.ireturn();
            cb.labelBinding(ok);
            cb.checkcast(pDesc);
        }
        cb.astore(slot);
    }

    private static void emitPushReturn(CodeBuilder cb, Class<?> ret, int retSlot) {
        if (ret == void.class) {
            cb.iconst_0();
            cb.ireturn();
            return;
        }
        if (ret == double.class) {
            cb.aload(1);
            cb.dload(retSlot);
            cb.invokevirtual(CD_FRAME, "pushDouble", MTD_PUSH_DOUBLE);
            cb.ireturn();
            return;
        }
        if (ret == float.class) {
            cb.aload(1);
            cb.fload(retSlot);
            cb.f2d();
            cb.invokevirtual(CD_FRAME, "pushDouble", MTD_PUSH_DOUBLE);
            cb.ireturn();
            return;
        }
        if (ret == int.class || ret == short.class || ret == byte.class) {
            cb.aload(1);
            cb.iload(retSlot);
            cb.i2d();
            cb.invokevirtual(CD_FRAME, "pushDouble", MTD_PUSH_DOUBLE);
            cb.ireturn();
            return;
        }
        if (ret == long.class) {
            cb.aload(1);
            cb.lload(retSlot);
            cb.l2d();
            cb.invokevirtual(CD_FRAME, "pushDouble", MTD_PUSH_DOUBLE);
            cb.ireturn();
            return;
        }
        if (ret == boolean.class) {
            cb.aload(1);
            cb.iload(retSlot);
            cb.invokevirtual(CD_FRAME, "pushBoolean", MTD_PUSH_BOOL);
            cb.ireturn();
            return;
        }
        if (ret == Double.class || ret == Float.class || ret == Integer.class
                || ret == Long.class || ret == Short.class || ret == Byte.class) {
            cb.aload(1);
            cb.aload(retSlot);
            cb.invokestatic(CD_FAST_INVOKER, "pushBoxedNumber", MTD_PUSH_BOXED_NUM);
            cb.ireturn();
            return;
        }
        if (ret == Boolean.class) {
            cb.aload(1);
            cb.aload(retSlot);
            cb.invokestatic(CD_FAST_INVOKER, "pushBoxedBoolean", MTD_PUSH_BOXED_BOOL);
            cb.ireturn();
            return;
        }
        if (ret == String.class || KahluaTable.class.isAssignableFrom(ret)) {
            cb.aload(1);
            cb.aload(retSlot);
            cb.invokevirtual(CD_FRAME, "push", MTD_PUSH_OBJ);
            cb.ireturn();
            return;
        }
        cb.aload(1);
        cb.aload(0);
        cb.getfield(CD_GEN, "manager", CD_MANAGER);
        cb.aload(retSlot);
        cb.invokestatic(CD_FAST_INVOKER, "pushConverted", MTD_PUSH_CONVERTED);
        cb.ireturn();
    }

    private static void emitLoadLocal(CodeBuilder cb, Class<?> t, int slot) {
        if (t == double.class) cb.dload(slot);
        else if (t == float.class) cb.fload(slot);
        else if (t == long.class) cb.lload(slot);
        else if (t.isPrimitive()) cb.iload(slot);
        else cb.aload(slot);
    }

    private static void emitStoreLocal(CodeBuilder cb, Class<?> t, int slot) {
        if (t == double.class) cb.dstore(slot);
        else if (t == float.class) cb.fstore(slot);
        else if (t == long.class) cb.lstore(slot);
        else if (t.isPrimitive()) cb.istore(slot);
        else cb.astore(slot);
    }

    private static void emitIntConst(CodeBuilder cb, int v) {
        if (v >= -1 && v <= 5) {
            cb.loadConstant(v);
        } else if (v >= Byte.MIN_VALUE && v <= Byte.MAX_VALUE) {
            cb.bipush(v);
        } else {
            cb.ldc(v);
        }
    }

    // ---- Static helpers invoked from generated hidden classes ----

    public static int pushBoxedNumber(LuaCallFrame frame, Number n) {
        return n == null ? frame.pushNil() : frame.pushDouble(n.doubleValue());
    }

    public static int pushBoxedBoolean(LuaCallFrame frame, Boolean b) {
        return b == null ? frame.pushNil() : frame.pushBoolean(b);
    }

    public static int pushConverted(LuaCallFrame frame, KahluaConverterManager manager, Object v) {
        if (v == null) {
            return frame.pushNil();
        }
        if (v instanceof Double d) {
            return frame.pushDouble(d);
        }
        if (v instanceof Boolean b) {
            return frame.pushBoolean(b);
        }
        if (v instanceof String || v instanceof KahluaTable) {
            return frame.push(v);
        }
        return frame.push(manager.fromJavaToLua(v));
    }

    public static RuntimeException rethrowCtor(Throwable t) {
        return new RuntimeException(t);
    }

    /** Matches vanilla MethodCaller.logException exact behavior. */
    public static void logSwallowed(Throwable t) {
        try {
            zombie.ui.UIManager.defaultthread.doStacktraceProper();
            zombie.ui.UIManager.defaultthread.debugException(t);
            zombie.core.logger.ExceptionLogger.logException(t);
        } catch (Throwable ignored) {
            // Headless unit test without UIManager initialized.
        }
    }
}
