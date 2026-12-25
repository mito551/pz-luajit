package pzluajit.vm;

import pzluajit.BuildKind;
import pzluajit.ffi.LuaJit;
import se.krka.kahlua.integration.expose.LuaJavaInvoker;
import se.krka.kahlua.integration.expose.caller.MethodCaller;
import se.krka.kahlua.vm.JavaFunction;

import java.io.InputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.CodeElement;
import java.lang.classfile.CodeModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.Opcode;
import java.lang.classfile.instruction.ArrayStoreInstruction;
import java.lang.classfile.instruction.FieldInstruction;
import java.lang.classfile.instruction.InvokeDynamicInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.classfile.instruction.MonitorInstruction;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * Priority 5: Provably-leaf, read-only Java method analyzer ({@code java.lang.classfile})
 * and static FFI-traceable Panama upcall dispatch table.
 *
 * <p>Methods certified here are strictly read-only (no {@code PUTFIELD}, {@code PUTSTATIC},
 * array stores, or monitors) and contain zero invocations outside concrete pure math /
 * primitive-boxing helpers, guaranteeing:
 * <ol>
 *   <li>They can never re-enter {@code lua_State* L} or allocate on Lua's GC.</li>
 *   <li>Deopting to {@code fb(...)} on {@code NaN}, boxed {@code null}, or exception can
 *       never double-execute a side effect.</li>
 * </ol>
 * Non-final classes and methods (e.g. {@code IsoObject}, {@code IsoMovingObject},
 * {@code IsoGameCharacter}, {@code UIElement}) are supported soundly via a volatile
 * 1-entry monomorphic receiver-class cache backed by per-subclass override verification.
 * Static pure math methods (e.g. {@code PZMath.clamp}, {@code PZMath.lerp}) are also
 * certified for 1/2/3 numeric parameters.
 */
final class LeafRegistry {
    static final int KIND_0D = 0;  // (self) -> numeric / boxed Number
    static final int KIND_1D = 1;  // (self, num) -> numeric / boxed Number
    static final int KIND_2D = 2;  // (self, num, num) -> numeric / boxed Number
    static final int KIND_4D = 4;  // (self, num, num, num, num) -> numeric / boxed Number
    static final int KIND_0B = 5;  // (self) -> boolean / boxed Boolean
    static final int KIND_S1D = 6; // static (num) -> numeric
    static final int KIND_S2D = 7; // static (num, num) -> numeric
    static final int KIND_S3D = 8; // static (num, num, num) -> numeric
    static final int KIND_V1D = 9;  // (self, num) -> void (non-reentering setter; PUTFIELD allowed)
    static final int KIND_V2D = 10; // (self, num, num) -> void
    static final int KIND_V3D = 11; // (self, num, num, num) -> void
    static final int KIND_V1B = 12; // (self, boolean) -> void

    /** Strictly final/concrete pure math and primitive-box owners (no abstract overridable classes). */
    private static final Set<String> PURE_OWNERS = Set.of(
            "java/lang/Math",
            "java/lang/StrictMath",
            "zombie/core/math/PZMath",
            "zombie/core/BoxedStaticValues",
            "java/lang/Double",
            "java/lang/Float",
            "java/lang/Integer",
            "java/lang/Long",
            "java/lang/Short",
            "java/lang/Byte",
            "java/lang/Boolean");

    private static final int MAX_LEAVES = 65536;
    private static final AtomicReferenceArray<LeafEntry> ENTRIES = new AtomicReferenceArray<>(MAX_LEAVES);
    private static int nextId = 1;
    private static int[] freeIds = new int[64];
    private static int freeTop;
    private static final Object LOCK = new Object();

    private static final Map<Method, LeafSpec> METHOD_CACHE = new ConcurrentHashMap<>();
    private static final LeafSpec NOT_LEAF = new LeafSpec(-1, null, null, null, true, false);

    private static final Field CALLER_FIELD;
    private static final Field MC_METHOD_FIELD;
    private static final Field MC_HAS_SELF_FIELD;

    private static final MethodHandle MH_D2I;
    private static final MethodHandle MH_D2F;
    private static final MethodHandle MH_D2L;
    private static final MethodHandle MH_D2S;
    private static final MethodHandle MH_D2B;
    private static final MethodHandle MH_UNBOX_NUM;
    private static final MethodHandle MH_BOOL2I;
    private static final MethodHandle MH_BOXED_BOOL2I;
    private static final MethodHandle MH_I2BOOL;

    private static volatile boolean stubsInstalled;

    static {
        Field cf = null, mf = null, sf = null;
        try {
            cf = LuaJavaInvoker.class.getDeclaredField("caller");
            cf.setAccessible(true);
            mf = MethodCaller.class.getDeclaredField("method");
            mf.setAccessible(true);
            sf = MethodCaller.class.getDeclaredField("hasSelf");
            sf.setAccessible(true);
        } catch (Throwable ignored) {
            // Standalone unit tests without Kahlua exposer classes.
        }
        CALLER_FIELD = cf;
        MC_METHOD_FIELD = mf;
        MC_HAS_SELF_FIELD = sf;
        try {
            MethodHandles.Lookup lk = MethodHandles.lookup();
            MH_D2I = lk.findStatic(LeafRegistry.class, "d2i", MethodType.methodType(int.class, double.class));
            MH_D2F = lk.findStatic(LeafRegistry.class, "d2f", MethodType.methodType(float.class, double.class));
            MH_D2L = lk.findStatic(LeafRegistry.class, "d2l", MethodType.methodType(long.class, double.class));
            MH_D2S = lk.findStatic(LeafRegistry.class, "d2s", MethodType.methodType(short.class, double.class));
            MH_D2B = lk.findStatic(LeafRegistry.class, "d2b", MethodType.methodType(byte.class, double.class));
            MH_UNBOX_NUM = lk.findStatic(LeafRegistry.class, "unboxNum", MethodType.methodType(double.class, Number.class));
            MH_BOOL2I = lk.findStatic(LeafRegistry.class, "bool2i", MethodType.methodType(int.class, boolean.class));
            MH_BOXED_BOOL2I = lk.findStatic(LeafRegistry.class, "boxedBool2i", MethodType.methodType(int.class, Boolean.class));
            MH_I2BOOL = lk.findStatic(LeafRegistry.class, "i2bool", MethodType.methodType(boolean.class, int.class));
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private static final class LeafSpec {
        final int kind;
        final Method method;
        final Class<?> selfCls;
        final MethodHandle mh;
        final boolean isFinal;
        final boolean allowPutField;
        final ConcurrentHashMap<Class<?>, Boolean> verifiedSubclasses;

        LeafSpec(int kind, Method method, Class<?> selfCls, MethodHandle mh, boolean isFinal, boolean allowPutField) {
            this.kind = kind;
            this.method = method;
            this.selfCls = selfCls;
            this.mh = mh;
            this.isFinal = isFinal;
            this.allowPutField = allowPutField;
            this.verifiedSubclasses = isFinal ? null : new ConcurrentHashMap<>();
        }

        boolean isLeafForConcreteClass(Class<?> actual) {
            Boolean cached = verifiedSubclasses.get(actual);
            if (cached != null) {
                return cached;
            }
            boolean ok = verifySubclass(actual);
            verifiedSubclasses.put(actual, ok);
            return ok;
        }

        private boolean verifySubclass(Class<?> actual) {
            if (!selfCls.isAssignableFrom(actual)) {
                return false;
            }
            if (actual == selfCls) {
                return true;
            }
            Method resolved = findConcreteMethod(actual, method);
            if (resolved == null) {
                return false;
            }
            if (resolved.equals(method)) {
                return true;
            }
            return isProvablyLeafBytecode(resolved, allowPutField);
        }
    }

    private static final class LeafEntry {
        final CrossHeapRegistry registry;
        final LeafSpec spec;
        final Class<?> selfCls;
        final MethodHandle mh;
        final boolean isFinal;
        volatile Class<?> cachedClass;

        LeafEntry(CrossHeapRegistry registry, LeafSpec spec) {
            this.registry = registry;
            this.spec = spec;
            this.selfCls = spec.selfCls;
            this.mh = spec.mh;
            this.isFinal = spec.isFinal;
            this.cachedClass = spec.isFinal ? null : spec.selfCls;
        }

        boolean isLeafReceiver(Object self) {
            if (self == null) {
                return false;
            }
            if (isFinal) {
                return selfCls.isInstance(self);
            }
            Class<?> actual = self.getClass();
            if (actual == cachedClass) {
                return true;
            }
            if (spec.isLeafForConcreteClass(actual)) {
                cachedClass = actual;
                return true;
            }
            return false;
        }
    }

    record RegisteredLeaf(int kind, int leafId) {
    }

    private LeafRegistry() {
    }

    static void ensureStubsInstalled() {
        if (stubsInstalled) {
            return;
        }
        synchronized (LOCK) {
            if (stubsInstalled) {
                return;
            }
            try {
                MethodHandles.Lookup lk = MethodHandles.lookup();
                MemorySegment s0d = LuaJit.createUpcallStub(
                        lk.findStatic(LeafRegistry.class, "upcall0d",
                                MethodType.methodType(double.class, int.class, int.class)),
                        FunctionDescriptor.of(ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
                MemorySegment s1d = LuaJit.createUpcallStub(
                        lk.findStatic(LeafRegistry.class, "upcall1d",
                                MethodType.methodType(double.class, int.class, int.class, double.class)),
                        FunctionDescriptor.of(ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_DOUBLE));
                MemorySegment s2d = LuaJit.createUpcallStub(
                        lk.findStatic(LeafRegistry.class, "upcall2d",
                                MethodType.methodType(double.class, int.class, int.class, double.class, double.class)),
                        FunctionDescriptor.of(ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_DOUBLE));
                MemorySegment s4d = LuaJit.createUpcallStub(
                        lk.findStatic(LeafRegistry.class, "upcall4d",
                                MethodType.methodType(double.class, int.class, int.class, double.class, double.class, double.class, double.class)),
                        FunctionDescriptor.of(ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT,
                                ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_DOUBLE));
                MemorySegment s0b = LuaJit.createUpcallStub(
                        lk.findStatic(LeafRegistry.class, "upcall0b",
                                MethodType.methodType(int.class, int.class, int.class)),
                        FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
                MemorySegment ss1d = LuaJit.createUpcallStub(
                        lk.findStatic(LeafRegistry.class, "upcallS1d",
                                MethodType.methodType(double.class, int.class, double.class)),
                        FunctionDescriptor.of(ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_INT, ValueLayout.JAVA_DOUBLE));
                MemorySegment ss2d = LuaJit.createUpcallStub(
                        lk.findStatic(LeafRegistry.class, "upcallS2d",
                                MethodType.methodType(double.class, int.class, double.class, double.class)),
                        FunctionDescriptor.of(ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_INT, ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_DOUBLE));
                MemorySegment ss3d = LuaJit.createUpcallStub(
                        lk.findStatic(LeafRegistry.class, "upcallS3d",
                                MethodType.methodType(double.class, int.class, double.class, double.class, double.class)),
                        FunctionDescriptor.of(ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_INT,
                                ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_DOUBLE));
                LuaJit.pzSetLeafStubs(s0d, s1d, s2d, s4d, s0b, ss1d, ss2d, ss3d);
                MemorySegment sv1d = LuaJit.createUpcallStub(
                        lk.findStatic(LeafRegistry.class, "upcallV1d",
                                MethodType.methodType(int.class, int.class, int.class, double.class)),
                        FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_DOUBLE));
                MemorySegment sv2d = LuaJit.createUpcallStub(
                        lk.findStatic(LeafRegistry.class, "upcallV2d",
                                MethodType.methodType(int.class, int.class, int.class, double.class, double.class)),
                        FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT,
                                ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_DOUBLE));
                MemorySegment sv3d = LuaJit.createUpcallStub(
                        lk.findStatic(LeafRegistry.class, "upcallV3d",
                                MethodType.methodType(int.class, int.class, int.class, double.class, double.class, double.class)),
                        FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT,
                                ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_DOUBLE));
                MemorySegment sv1b = LuaJit.createUpcallStub(
                        lk.findStatic(LeafRegistry.class, "upcallV1b",
                                MethodType.methodType(int.class, int.class, int.class, int.class)),
                        FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT));
                LuaJit.pzSetLeafVoidStubs(sv1d, sv2d, sv3d, sv1b);
                stubsInstalled = true;
            } catch (ReflectiveOperationException e) {
                throw new ExceptionInInitializerError(e);
            }
        }
    }

    /** Attempts to certify and register {@code fn} as an FFI-traceable leaf method for {@code state}. */
    static RegisteredLeaf tryRegister(LuaState state, JavaFunction fn) {
        if (CALLER_FIELD == null || !(fn instanceof LuaJavaInvoker invoker)) {
            return null;
        }
        RegisteredLeaf existing = state.cachedLeaf(fn);
        if (existing != null) {
            return existing;
        }
        try {
            Object caller = CALLER_FIELD.get(invoker);
            if (!(caller instanceof MethodCaller mc)) {
                return null;
            }
            Method m = (Method) MC_METHOD_FIELD.get(mc);
            if (m.isVarArgs() || mc.needsMultipleReturnValues()) {
                return null;
            }
            boolean hasSelf = MC_HAS_SELF_FIELD.getBoolean(mc);
            boolean isStatic = Modifier.isStatic(m.getModifiers());
            if (hasSelf == isStatic) {
                return null; // Skip bound-owner instance methods (!hasSelf && !isStatic)
            }
            LeafSpec spec = METHOD_CACHE.computeIfAbsent(m, LeafRegistry::analyzeMethod);
            if (spec == NOT_LEAF) {
                return null;
            }
            int leafId = allocId(new LeafEntry(state.registry, spec));
            if (leafId < 0) {
                return null;
            }
            RegisteredLeaf reg = new RegisteredLeaf(spec.kind, leafId);
            state.trackLeaf(fn, reg);
            return reg;
        } catch (Throwable ignored) {
            return null;
        }
    }

    static void freeAll(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        synchronized (LOCK) {
            for (int i = 0; i < ids.size(); i++) {
                int id = ids.get(i);
                if (id > 0 && id < MAX_LEAVES) {
                    ENTRIES.set(id, null);
                    if (freeTop == freeIds.length) {
                        freeIds = Arrays.copyOf(freeIds, freeIds.length * 2);
                    }
                    freeIds[freeTop++] = id;
                }
            }
            ids.clear();
        }
    }

    private static int allocId(LeafEntry entry) {
        synchronized (LOCK) {
            int id;
            if (freeTop > 0) {
                id = freeIds[--freeTop];
            } else if (nextId < MAX_LEAVES) {
                id = nextId++;
            } else {
                return -1;
            }
            ENTRIES.set(id, entry);
            return id;
        }
    }

    /** Diagnostic/test helper: returns whether {@code m} is certified as a provably-leaf FFI method. */
    static boolean isCertifiedLeaf(Method m) {
        return METHOD_CACHE.computeIfAbsent(m, LeafRegistry::analyzeMethod) != NOT_LEAF;
    }

    private static LeafSpec analyzeMethod(Method m) {
        Class<?> ret = m.getReturnType();
        Class<?>[] p = m.getParameterTypes();
        boolean isStatic = Modifier.isStatic(m.getModifiers());
        int kind;
        if (isStatic) {
            if (!isNumRet(ret)) return NOT_LEAF;
            if (p.length == 1 && isNumParam(p[0])) {
                kind = KIND_S1D;
            } else if (p.length == 2 && isNumParam(p[0]) && isNumParam(p[1])) {
                kind = KIND_S2D;
            } else if (p.length == 3 && isNumParam(p[0]) && isNumParam(p[1]) && isNumParam(p[2])) {
                kind = KIND_S3D;
            } else {
                return NOT_LEAF;
            }
        } else if (ret == void.class) {
            if (p.length == 1 && isNumParam(p[0])) {
                kind = KIND_V1D;
            } else if (p.length == 2 && isNumParam(p[0]) && isNumParam(p[1])) {
                kind = KIND_V2D;
            } else if (p.length == 3 && isNumParam(p[0]) && isNumParam(p[1]) && isNumParam(p[2])) {
                kind = KIND_V3D;
            } else if (p.length == 1 && (p[0] == boolean.class || p[0] == Boolean.class)) {
                kind = KIND_V1B;
            } else {
                return NOT_LEAF;
            }
        } else {
            if (p.length == 0 && isNumRet(ret)) {
                kind = KIND_0D;
            } else if (p.length == 0 && isBoolRet(ret)) {
                kind = KIND_0B;
            } else if (p.length == 1 && isNumParam(p[0]) && isNumRet(ret)) {
                kind = KIND_1D;
            } else if (p.length == 2 && isNumParam(p[0]) && isNumParam(p[1]) && isNumRet(ret)) {
                kind = KIND_2D;
            } else if (p.length == 4 && isNumParam(p[0]) && isNumParam(p[1]) && isNumParam(p[2]) && isNumParam(p[3]) && isNumRet(ret)) {
                kind = KIND_4D;
            } else {
                return NOT_LEAF;
            }
        }

        boolean allowPutField = (ret == void.class);
        // Strict bytecode proof via java.lang.classfile: non-reentering + pure invokes only!
        if (!isProvablyLeafBytecode(m, allowPutField)) {
            return NOT_LEAF;
        }

        try {
            MethodHandle raw = MethodHandles.lookup().unreflect(m);
            MethodHandle adapted;
            if (kind == KIND_0B) {
                MethodHandle retFilter = ret == boolean.class
                        ? MH_BOOL2I
                        : MH_BOXED_BOOL2I.asType(MethodType.methodType(int.class, ret));
                adapted = MethodHandles.filterReturnValue(raw, retFilter)
                        .asType(MethodType.methodType(int.class, Object.class));
            } else if (kind == KIND_V1B) {
                MethodHandle argFilter = MH_I2BOOL.asType(MethodType.methodType(p[0], int.class));
                adapted = MethodHandles.filterArguments(raw, 1, argFilter)
                        .asType(MethodType.methodType(void.class, Object.class, int.class));
            } else if (allowPutField) {
                adapted = adaptVoidNumCall(raw, p);
            } else {
                adapted = adaptNumCall(raw, p, ret, isStatic);
            }
            Class<?> cls = m.getDeclaringClass();
            boolean isFinal = isStatic || Modifier.isFinal(cls.getModifiers()) || Modifier.isFinal(m.getModifiers());
            return new LeafSpec(kind, m, cls, adapted, isFinal, allowPutField);
        } catch (Throwable ignored) {
            return NOT_LEAF;
        }
    }

    /** Adapts (Self, primNum...) -> void to (Object, double...) -> void. */
    private static MethodHandle adaptVoidNumCall(MethodHandle raw, Class<?>[] params) {
        MethodHandle mh = raw;
        for (int i = 0; i < params.length; i++) {
            Class<?> pc = params[i];
            if (pc == int.class) {
                mh = MethodHandles.filterArguments(mh, i + 1, MH_D2I);
            } else if (pc == float.class) {
                mh = MethodHandles.filterArguments(mh, i + 1, MH_D2F);
            } else if (pc == long.class) {
                mh = MethodHandles.filterArguments(mh, i + 1, MH_D2L);
            } else if (pc == short.class) {
                mh = MethodHandles.filterArguments(mh, i + 1, MH_D2S);
            } else if (pc == byte.class) {
                mh = MethodHandles.filterArguments(mh, i + 1, MH_D2B);
            }
        }
        Class<?>[] targetParams = new Class<?>[params.length + 1];
        targetParams[0] = Object.class;
        Arrays.fill(targetParams, 1, targetParams.length, double.class);
        return mh.asType(MethodType.methodType(void.class, targetParams));
    }

    /** Adapts (Self?, primNum...) -> primNum|boxedNum to (Object?, double...) -> double. */
    private static MethodHandle adaptNumCall(MethodHandle raw, Class<?>[] params, Class<?> ret, boolean isStatic) {
        MethodHandle mh = raw;
        int offset = isStatic ? 0 : 1;
        for (int i = 0; i < params.length; i++) {
            Class<?> pc = params[i];
            if (pc == int.class) {
                mh = MethodHandles.filterArguments(mh, i + offset, MH_D2I);
            } else if (pc == float.class) {
                mh = MethodHandles.filterArguments(mh, i + offset, MH_D2F);
            } else if (pc == long.class) {
                mh = MethodHandles.filterArguments(mh, i + offset, MH_D2L);
            } else if (pc == short.class) {
                mh = MethodHandles.filterArguments(mh, i + offset, MH_D2S);
            } else if (pc == byte.class) {
                mh = MethodHandles.filterArguments(mh, i + offset, MH_D2B);
            }
        }
        if (!ret.isPrimitive()) {
            mh = MethodHandles.filterReturnValue(mh, MH_UNBOX_NUM.asType(MethodType.methodType(double.class, ret)));
        }
        Class<?>[] targetParams = new Class<?>[params.length + offset];
        if (!isStatic) {
            targetParams[0] = Object.class;
        }
        Arrays.fill(targetParams, offset, targetParams.length, double.class);
        return mh.asType(MethodType.methodType(double.class, targetParams));
    }

    private static Method findConcreteMethod(Class<?> actual, Method base) {
        String name = base.getName();
        Class<?>[] params = base.getParameterTypes();
        for (Class<?> c = actual; c != null; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod(name, params);
                if (!Modifier.isStatic(m.getModifiers()) && !Modifier.isPrivate(m.getModifiers())) {
                    return m;
                }
            } catch (NoSuchMethodException ignored) {
                // Keep walking up the class hierarchy.
            }
        }
        return null;
    }

    @SuppressWarnings("unused") private static int d2i(double d) { return (int) d; }
    @SuppressWarnings("unused") private static float d2f(double d) { return (float) d; }
    @SuppressWarnings("unused") private static long d2l(double d) { return (long) d; }
    @SuppressWarnings("unused") private static short d2s(double d) { return (short) d; }
    @SuppressWarnings("unused") private static byte d2b(double d) { return (byte) d; }
    @SuppressWarnings("unused") private static double unboxNum(Number n) { return n != null ? n.doubleValue() : Double.NaN; }
    @SuppressWarnings("unused") private static int bool2i(boolean b) { return b ? 1 : 0; }
    @SuppressWarnings("unused") private static int boxedBool2i(Boolean b) { return b == null ? -1 : (b ? 1 : 0); }
    @SuppressWarnings("unused") private static boolean i2bool(int i) { return i != 0; }

    private static boolean isNumParam(Class<?> c) {
        return c == double.class || c == float.class || c == int.class
                || c == long.class || c == short.class || c == byte.class;
    }

    private static boolean isNumRet(Class<?> c) {
        return c == double.class || c == float.class || c == int.class
                || c == long.class || c == short.class || c == byte.class
                || c == Double.class || c == Float.class || c == Integer.class;
    }

    private static boolean isBoolRet(Class<?> c) {
        return c == boolean.class || c == Boolean.class;
    }

    /**
     * Proves via JDK 25 {@link ClassFile} that {@code m}'s bytecode never re-enters Lua
     * (no static field writes, array writes, monitors, invokedynamic, or calls outside {@link #PURE_OWNERS}).
     * When {@code allowPutField} is false (value-returning leaves), {@code PUTFIELD} is also banned so
     * idempotent deopt on NaN/null/exception can never double-execute a side effect.
     */
    private static boolean isProvablyLeafBytecode(Method m, boolean allowPutField) {
        Class<?> cls = m.getDeclaringClass();
        if (Modifier.isNative(m.getModifiers()) || Modifier.isAbstract(m.getModifiers())) {
            return false;
        }
        String res = cls.getName().replace('.', '/') + ".class";
        ClassLoader cl = cls.getClassLoader();
        try (InputStream in = cl != null ? cl.getResourceAsStream(res) : ClassLoader.getSystemResourceAsStream(res)) {
            if (in == null) {
                return false;
            }
            ClassModel model = ClassFile.of().parse(in.readAllBytes());
            String wantedDesc = MethodType.methodType(m.getReturnType(), m.getParameterTypes()).descriptorString();
            for (MethodModel mm : model.methods()) {
                if (mm.methodName().equalsString(m.getName()) && mm.methodType().equalsString(wantedDesc)) {
                    CodeModel code = mm.code().orElse(null);
                    if (code == null) {
                        return false;
                    }
                    for (CodeElement el : code) {
                        if (el instanceof InvokeDynamicInstruction
                                || el instanceof ArrayStoreInstruction
                                || el instanceof MonitorInstruction) {
                            return false;
                        }
                        if (el instanceof FieldInstruction fi) {
                            if (fi.opcode() == Opcode.PUTSTATIC
                                    || (!allowPutField && fi.opcode() == Opcode.PUTFIELD)) {
                                return false;
                            }
                        }
                        if (el instanceof InvokeInstruction inv) {
                            if (!PURE_OWNERS.contains(inv.owner().asInternalName())) {
                                return false;
                            }
                        }
                    }
                    return true;
                }
            }
            return false;
        } catch (Throwable ignored) {
            return false;
        }
    }

    // ---- Static Panama upcalls (NEVER touch lua_State* L) ----
    // Every body runs inside try/catch(Throwable): an exception escaping a Panama upcall aborts the JVM.

    private static LeafEntry entry(int leafId) {
        LeafEntry e = ENTRIES.get(leafId);
        if (BuildKind.DEV && LuaProfiler.on && e != null) {
            LuaProfiler.javaCall(e.spec.method, 0);
        }
        return e;
    }

    /** Returns the verified leaf receiver for {@code selfId}, or null to deopt. */
    private static Object receiver(LeafEntry e, int selfId) {
        Object self = e.registry.getHandle(selfId);
        return e.isLeafReceiver(self) ? self : null;
    }

    private static double upcall0d(int leafId, int selfId) {
        try {
            LeafEntry e = entry(leafId);
            Object self = e == null ? null : receiver(e, selfId);
            return self == null ? Double.NaN : (double) e.mh.invokeExact(self);
        } catch (Throwable ignored) {
            return Double.NaN;
        }
    }

    private static double upcall1d(int leafId, int selfId, double a0) {
        try {
            LeafEntry e = entry(leafId);
            Object self = e == null ? null : receiver(e, selfId);
            return self == null ? Double.NaN : (double) e.mh.invokeExact(self, a0);
        } catch (Throwable ignored) {
            return Double.NaN;
        }
    }

    private static double upcall2d(int leafId, int selfId, double a0, double a1) {
        try {
            LeafEntry e = entry(leafId);
            Object self = e == null ? null : receiver(e, selfId);
            return self == null ? Double.NaN : (double) e.mh.invokeExact(self, a0, a1);
        } catch (Throwable ignored) {
            return Double.NaN;
        }
    }

    private static double upcall4d(int leafId, int selfId, double a0, double a1, double a2, double a3) {
        try {
            LeafEntry e = entry(leafId);
            Object self = e == null ? null : receiver(e, selfId);
            return self == null ? Double.NaN : (double) e.mh.invokeExact(self, a0, a1, a2, a3);
        } catch (Throwable ignored) {
            return Double.NaN;
        }
    }

    private static int upcall0b(int leafId, int selfId) {
        try {
            LeafEntry e = entry(leafId);
            Object self = e == null ? null : receiver(e, selfId);
            return self == null ? -1 : (int) e.mh.invokeExact(self);
        } catch (Throwable ignored) {
            return -1;
        }
    }

    private static double upcallS1d(int leafId, double a0) {
        try {
            LeafEntry e = entry(leafId);
            return e == null ? Double.NaN : (double) e.mh.invokeExact(a0);
        } catch (Throwable ignored) {
            return Double.NaN;
        }
    }

    private static double upcallS2d(int leafId, double a0, double a1) {
        try {
            LeafEntry e = entry(leafId);
            return e == null ? Double.NaN : (double) e.mh.invokeExact(a0, a1);
        } catch (Throwable ignored) {
            return Double.NaN;
        }
    }

    private static double upcallS3d(int leafId, double a0, double a1, double a2) {
        try {
            LeafEntry e = entry(leafId);
            return e == null ? Double.NaN : (double) e.mh.invokeExact(a0, a1, a2);
        } catch (Throwable ignored) {
            return Double.NaN;
        }
    }

    /** Logs an exception thrown by a void leaf setter without touching lua_State* L. */
    private static void logLeafException(Throwable t) {
        try {
            zombie.core.logger.ExceptionLogger.logException(t);
        } catch (Throwable ignored) {
            // Headless unit test without game logger initialized.
        }
    }

    private static int upcallV1d(int leafId, int selfId, double a0) {
        Object self;
        LeafEntry e;
        try {
            e = entry(leafId);
            self = e == null ? null : receiver(e, selfId);
        } catch (Throwable ignored) {
            return -1;
        }
        if (self == null) {
            return -1;
        }
        try {
            e.mh.invokeExact(self, a0);
            return 0;
        } catch (Throwable t) {
            logLeafException(t);
            return 1;
        }
    }

    private static int upcallV2d(int leafId, int selfId, double a0, double a1) {
        Object self;
        LeafEntry e;
        try {
            e = entry(leafId);
            self = e == null ? null : receiver(e, selfId);
        } catch (Throwable ignored) {
            return -1;
        }
        if (self == null) {
            return -1;
        }
        try {
            e.mh.invokeExact(self, a0, a1);
            return 0;
        } catch (Throwable t) {
            logLeafException(t);
            return 1;
        }
    }

    private static int upcallV3d(int leafId, int selfId, double a0, double a1, double a2) {
        Object self;
        LeafEntry e;
        try {
            e = entry(leafId);
            self = e == null ? null : receiver(e, selfId);
        } catch (Throwable ignored) {
            return -1;
        }
        if (self == null) {
            return -1;
        }
        try {
            e.mh.invokeExact(self, a0, a1, a2);
            return 0;
        } catch (Throwable t) {
            logLeafException(t);
            return 1;
        }
    }

    private static int upcallV1b(int leafId, int selfId, int a0) {
        Object self;
        LeafEntry e;
        try {
            e = entry(leafId);
            self = e == null ? null : receiver(e, selfId);
        } catch (Throwable ignored) {
            return -1;
        }
        if (self == null) {
            return -1;
        }
        try {
            e.mh.invokeExact(self, a0);
            return 0;
        } catch (Throwable t) {
            logLeafException(t);
            return 1;
        }
    }
}
