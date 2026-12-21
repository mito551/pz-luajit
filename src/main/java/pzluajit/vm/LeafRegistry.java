package pzluajit.vm;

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
import java.lang.classfile.instruction.InvokeDynamicInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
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
import java.util.concurrent.ConcurrentHashMap;

/**
 * Priority 5: Provably-leaf Java method analyzer ({@code java.lang.classfile}) and
 * static FFI-traceable Panama upcall dispatch table.
 *
 * <p>Methods certified here contain zero calls that can re-enter {@code lua_State* L}
 * (no invokes except pure {@code java.lang.Math} / {@code zombie.core.math.PZMath}),
 * allowing LuaJIT to JIT-compile surrounding Lua loops directly across Java calls
 * without aborting traces on NYI C functions.
 */
final class LeafRegistry {
    static final int KIND_0D = 0; // (self) -> double/float/int
    static final int KIND_1D = 1; // (self, num) -> double/float/int
    static final int KIND_2D = 2; // (self, num, num) -> double/float/int
    static final int KIND_4D = 4; // (self, num, num, num, num) -> double/float/int
    static final int KIND_0B = 5; // (self) -> boolean

    private static final int MAX_LEAVES = 65536;
    private static final LeafEntry[] ENTRIES = new LeafEntry[MAX_LEAVES];
    private static int nextId = 1;
    private static int[] freeIds = new int[64];
    private static int freeTop;
    private static final Object LOCK = new Object();

    private static final Map<Method, LeafSpec> METHOD_CACHE = new ConcurrentHashMap<>();
    private static final LeafSpec NOT_LEAF = new LeafSpec(-1, null, null, null, false, false, false, false);

    private static final Field CALLER_FIELD;
    private static final Field MC_METHOD_FIELD;
    private static final Field MC_HAS_SELF_FIELD;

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
    }

    private record LeafSpec(
            int kind,
            Class<?> selfCls,
            MethodHandle mh,
            Class<?> retType,
            boolean p0Int,
            boolean p1Int,
            boolean p2Int,
            boolean p3Int) {
    }

    private static final class LeafEntry {
        final CrossHeapRegistry registry;
        final Class<?> selfCls;
        final MethodHandle mh;
        final boolean p0Int, p1Int, p2Int, p3Int;

        LeafEntry(CrossHeapRegistry registry, LeafSpec spec) {
            this.registry = registry;
            this.selfCls = spec.selfCls;
            this.mh = spec.mh;
            this.p0Int = spec.p0Int;
            this.p1Int = spec.p1Int;
            this.p2Int = spec.p2Int;
            this.p3Int = spec.p3Int;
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
                LuaJit.pzSetLeafStubs(s0d, s1d, s2d, s4d, s0b);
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
        try {
            Object caller = CALLER_FIELD.get(invoker);
            if (!(caller instanceof MethodCaller mc) || !MC_HAS_SELF_FIELD.getBoolean(mc)) {
                return null;
            }
            Method m = (Method) MC_METHOD_FIELD.get(mc);
            if (m.isVarArgs() || mc.needsMultipleReturnValues() || Modifier.isStatic(m.getModifiers())) {
                return null;
            }
            LeafSpec spec = METHOD_CACHE.computeIfAbsent(m, LeafRegistry::analyzeMethod);
            if (spec == NOT_LEAF) {
                return null;
            }
            int leafId = allocId(new LeafEntry(state.registry, spec));
            if (leafId < 0) {
                return null;
            }
            state.trackLeafId(leafId);
            return new RegisteredLeaf(spec.kind, leafId);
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
                    ENTRIES[id] = null;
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
            ENTRIES[id] = entry;
            return id;
        }
    }

    private static LeafSpec analyzeMethod(Method m) {
        Class<?> ret = m.getReturnType();
        Class<?>[] p = m.getParameterTypes();
        int kind;
        if (p.length == 0 && (ret == double.class || ret == float.class || ret == int.class)) {
            kind = KIND_0D;
        } else if (p.length == 0 && ret == boolean.class) {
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

        // Strict bytecode proof via java.lang.classfile: no calls that can ever re-enter Lua!
        if (!isProvablyLeafBytecode(m)) {
            return NOT_LEAF;
        }

        try {
            MethodHandle raw = MethodHandles.lookup().unreflect(m);
            MethodHandle adapted;
            if (kind == KIND_0D) {
                adapted = raw.asType(MethodType.methodType(double.class, Object.class));
            } else if (kind == KIND_0B) {
                adapted = raw.asType(MethodType.methodType(boolean.class, Object.class));
            } else if (kind == KIND_1D) {
                adapted = adaptNumArgs(raw, p, 1);
            } else if (kind == KIND_2D) {
                adapted = adaptNumArgs(raw, p, 2);
            } else {
                adapted = adaptNumArgs(raw, p, 4);
            }
            return new LeafSpec(
                    kind,
                    m.getDeclaringClass(),
                    adapted,
                    ret,
                    p.length > 0 && p[0] == int.class,
                    p.length > 1 && p[1] == int.class,
                    p.length > 2 && p[2] == int.class,
                    p.length > 3 && p[3] == int.class);
        } catch (Throwable ignored) {
            return NOT_LEAF;
        }
    }

    /** Adapts (Self, int|float|double...) -> int|float|double to (Object, double...) -> double. */
    private static MethodHandle adaptNumArgs(MethodHandle raw, Class<?>[] params, int n) throws Throwable {
        MethodHandle mh = raw;
        MethodHandles.Lookup lk = MethodHandles.lookup();
        MethodHandle d2i = lk.findStatic(LeafRegistry.class, "d2i", MethodType.methodType(int.class, double.class));
        MethodHandle d2f = lk.findStatic(LeafRegistry.class, "d2f", MethodType.methodType(float.class, double.class));
        for (int i = 0; i < n; i++) {
            if (params[i] == int.class) {
                mh = MethodHandles.filterArguments(mh, i + 1, d2i);
            } else if (params[i] == float.class) {
                mh = MethodHandles.filterArguments(mh, i + 1, d2f);
            }
        }
        Class<?>[] targetParams = new Class<?>[n + 1];
        targetParams[0] = Object.class;
        Arrays.fill(targetParams, 1, n + 1, double.class);
        return mh.asType(MethodType.methodType(double.class, targetParams));
    }

    @SuppressWarnings("unused")
    private static int d2i(double d) {
        return (int) d;
    }

    @SuppressWarnings("unused")
    private static float d2f(double d) {
        return (float) d;
    }

    private static boolean isNumParam(Class<?> c) {
        return c == double.class || c == float.class || c == int.class;
    }

    private static boolean isNumRet(Class<?> c) {
        return c == double.class || c == float.class || c == int.class;
    }

    /**
     * Proves via JDK 25 {@link ClassFile} that {@code m}'s bytecode contains no invocations
     * (except pure {@code java.lang.Math} / {@code zombie.core.math.PZMath} static calls),
     * guaranteeing it can never re-enter {@code lua_State* L} or allocate on Lua's GC.
     */
    private static boolean isProvablyLeafBytecode(Method m) {
        Class<?> cls = m.getDeclaringClass();
        if (Modifier.isNative(m.getModifiers()) || Modifier.isAbstract(m.getModifiers())) {
            return false;
        }
        // Only certify final classes or final methods (non-overridable, so runtime target is exact).
        if (!Modifier.isFinal(cls.getModifiers()) && !Modifier.isFinal(m.getModifiers())) {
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
                        if (el instanceof InvokeDynamicInstruction) {
                            return false;
                        }
                        if (el instanceof InvokeInstruction inv) {
                            String owner = inv.owner().asInternalName();
                            if (!"java/lang/Math".equals(owner) && !"zombie/core/math/PZMath".equals(owner)) {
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

    private static double upcall0d(int leafId, int selfId) {
        LeafEntry e = ENTRIES[leafId];
        if (e == null) return Double.NaN;
        Object self = e.registry.getHandle(selfId);
        if (!e.selfCls.isInstance(self)) return Double.NaN;
        try {
            return (double) e.mh.invokeExact(self);
        } catch (Throwable ignored) {
            return Double.NaN;
        }
    }

    private static double upcall1d(int leafId, int selfId, double a0) {
        LeafEntry e = ENTRIES[leafId];
        if (e == null) return Double.NaN;
        Object self = e.registry.getHandle(selfId);
        if (!e.selfCls.isInstance(self)) return Double.NaN;
        try {
            return (double) e.mh.invokeExact(self, a0);
        } catch (Throwable ignored) {
            return Double.NaN;
        }
    }

    private static double upcall2d(int leafId, int selfId, double a0, double a1) {
        LeafEntry e = ENTRIES[leafId];
        if (e == null) return Double.NaN;
        Object self = e.registry.getHandle(selfId);
        if (!e.selfCls.isInstance(self)) return Double.NaN;
        try {
            return (double) e.mh.invokeExact(self, a0, a1);
        } catch (Throwable ignored) {
            return Double.NaN;
        }
    }

    private static double upcall4d(int leafId, int selfId, double a0, double a1, double a2, double a3) {
        LeafEntry e = ENTRIES[leafId];
        if (e == null) return Double.NaN;
        Object self = e.registry.getHandle(selfId);
        if (!e.selfCls.isInstance(self)) return Double.NaN;
        try {
            return (double) e.mh.invokeExact(self, a0, a1, a2, a3);
        } catch (Throwable ignored) {
            return Double.NaN;
        }
    }

    private static int upcall0b(int leafId, int selfId) {
        LeafEntry e = ENTRIES[leafId];
        if (e == null) return -1;
        Object self = e.registry.getHandle(selfId);
        if (!e.selfCls.isInstance(self)) return -1;
        try {
            return (boolean) e.mh.invokeExact(self) ? 1 : 0;
        } catch (Throwable ignored) {
            return -1;
        }
    }
}
