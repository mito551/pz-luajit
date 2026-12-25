package pzluajit.vm;

import pzluajit.ffi.LuaJit;
import se.krka.kahlua.converter.KahluaConverterManager;
import se.krka.kahlua.integration.expose.LuaJavaInvoker;
import se.krka.kahlua.integration.expose.MultiLuaJavaInvoker;
import se.krka.kahlua.integration.expose.caller.ConstructorCaller;
import se.krka.kahlua.integration.expose.caller.MethodCaller;
import se.krka.kahlua.vm.JavaFunction;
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
import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

import static java.lang.classfile.ClassFile.*;

/**
 * Priority 2 general bytecode-generated dispatcher for {@link LuaJavaInvoker} and
 * {@link MultiLuaJavaInvoker} using JDK 25 {@code java.lang.classfile} hidden classes.
 *
 * <p>Uses weak-key identity caches (preventing JVM-lifetime retention of invokers,
 * converter managers, and bound owners), tracks {@link KahluaConverterManager} mutations
 * via a version counter, and preserves exact {@link MultiLuaJavaInvoker} 3-tier overload
 * priority by selecting the overload with stock's own Pass 1 ({@code matchesArgumentTypes}) and
 * Pass 2 ({@code matchesArgumentTypesOrPrimitives}) matchers; Pass 3 (converters) stays stock.
 * Invokers compile only after {@link #WARMUP_CALLS} calls, so one-shot methods never get a hidden class.
 */
public final class FastInvoker {
    private static final int SENTINEL_FALLBACK = -1;
    /** {@link #callCompiled} has nothing compiled for the handle, or only for an older set of converters. */
    static final int NOT_COMPILED = -2;
    private static final FastCall UNSUPPORTED = (frame, nargs) -> SENTINEL_FALLBACK;

    /** Calls before an invoker is compiled (spec §3.1). */
    static final int WARMUP_CALLS = 8;

    /** Values are {@link Warmup} until warm, then {@link CompiledInvoker}. */
    private static final WeakIdentityCache<LuaJavaInvoker, Object> CACHE = new WeakIdentityCache<>();
    /** Values are {@link Warmup} until warm, then {@link MultiEntry}. */
    private static final WeakIdentityCache<MultiLuaJavaInvoker, Object> MULTI_CACHE = new WeakIdentityCache<>();

    private static volatile int converterVersion;
    private static volatile boolean customLuaConverters;
    private static volatile boolean customBaseJavaConverters;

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

    private record CompiledInvoker(FastCall call, int version) {
    }

    /** Per-invoker call counter until {@link #WARMUP_CALLS}; replaced by the compiled entry. */
    private static final class Warmup {
        final int version;
        int calls;

        Warmup(int version) {
            this.version = version;
        }
    }

    /** Compiled overloads in the invoker list's (stock-sorted) order. */
    private record MultiEntry(List<LuaJavaInvoker> list, int size, int version, CompiledInvoker[] invokers) {
    }

    /** Public nestmate contract implemented by every generated hidden invoker class. */
    @FunctionalInterface
    public interface FastCall {
        int call(LuaCallFrame frame, int nargs);
    }

    /** Lock-free-read weak-key identity map preventing JVM-lifetime retention of invokers. */
    private static final class WeakIdentityCache<K, V> {
        private static final class Entry<K, V> extends WeakReference<K> {
            final int hash;
            final V value;
            Entry(K key, int hash, V value) {
                super(key);
                this.hash = hash;
                this.value = value;
            }
        }

        @SuppressWarnings("unchecked")
        private volatile Entry<K, V>[] table = new Entry[128];
        private int size;

        V get(K key) {
            Entry<K, V>[] tab = this.table;
            int mask = tab.length - 1;
            int h = mix(System.identityHashCode(key));
            for (int i = h & mask; ; i = (i + 1) & mask) {
                Entry<K, V> e = tab[i];
                if (e == null) {
                    return null;
                }
                if (e.hash == h && e.get() == key) {
                    return e.value;
                }
            }
        }

        synchronized void put(K key, V value) {
            Entry<K, V>[] tab = this.table;
            if ((size + 1) * 2 >= tab.length) {
                rehash();
                tab = this.table;
            }
            int mask = tab.length - 1;
            int h = mix(System.identityHashCode(key));
            int firstDead = -1;
            for (int i = h & mask; ; i = (i + 1) & mask) {
                Entry<K, V> e = tab[i];
                if (e == null) {
                    int target = firstDead >= 0 ? firstDead : i;
                    tab[target] = new Entry<>(key, h, value);
                    if (firstDead < 0) {
                        size++;
                    }
                    return;
                }
                K k = e.get();
                if (k == key) {
                    tab[i] = new Entry<>(key, h, value);
                    return;
                }
                if (k == null && firstDead < 0) {
                    firstDead = i;
                }
            }
        }

        @SuppressWarnings("unchecked")
        synchronized void clear() {
            this.table = new Entry[128];
            this.size = 0;
        }

        @SuppressWarnings("unchecked")
        private void rehash() {
            Entry<K, V>[] old = this.table;
            int live = 0;
            for (Entry<K, V> e : old) {
                if (e != null && e.get() != null) {
                    live++;
                }
            }
            int newCap = old.length;
            while (live * 3 >= newCap) {
                newCap <<= 1;
            }
            Entry<K, V>[] next = new Entry[newCap];
            int mask = newCap - 1;
            int count = 0;
            for (Entry<K, V> e : old) {
                if (e != null && e.get() != null) {
                    int i = e.hash & mask;
                    while (next[i] != null) {
                        i = (i + 1) & mask;
                    }
                    next[i] = e;
                    count++;
                }
            }
            this.table = next;
            this.size = count;
        }

        private static int mix(int h) {
            h ^= (h >>> 16);
            return h;
        }
    }

    private FastInvoker() {
    }

    // ---- Converter registry version hooks (Tier-B on KahluaConverterManager) ----

    public static void onLuaConverterAdded(Object converter) {
        if (converter != null && !isStockConverter(converter)) {
            customLuaConverters = true;
        }
        converterVersion++;
        CACHE.clear();
        MULTI_CACHE.clear();
    }

    public static void onJavaConverterAdded(Object converter) {
        if (converter != null && !isStockConverter(converter)) {
            customBaseJavaConverters = true;
        }
        converterVersion++;
        CACHE.clear();
        MULTI_CACHE.clear();
    }

    static boolean hasCustomBaseJavaConverters() {
        return customBaseJavaConverters;
    }

    private static boolean isStockConverter(Object converter) {
        String name = converter.getClass().getName();
        return name.startsWith("zombie.Lua.KahluaNumberConverter")
                || name.startsWith("zombie.Lua.KahluaArrayConverter")
                || name.startsWith("se.krka.kahlua.converter.");
    }

    /** Counts a call to a not-yet-compiled key; returns {@code true} once it reached {@link #WARMUP_CALLS}. */
    private static <K> boolean warmedUp(WeakIdentityCache<K, Object> cache, K key, Object cached, int ver) {
        if (cached instanceof Warmup w && w.version == ver) {
            return ++w.calls >= WARMUP_CALLS;
        }
        Warmup w = new Warmup(ver);
        w.calls = 1;
        cache.put(key, w);
        return false;
    }

    private static CompiledInvoker compiledFor(LuaJavaInvoker invoker, int ver) {
        if (CACHE.get(invoker) instanceof CompiledInvoker ci && ci.version == ver) {
            return ci;
        }
        CompiledInvoker ci = compile(invoker, ver);
        CACHE.put(invoker, ci);
        return ci;
    }

    /** Runs what {@link #keepCompiled} stored for the handle: a warm call from Lua needs no lookup by identity. */
    static int callCompiled(CrossHeapRegistry registry, int handleId, LuaCallFrame frame, int nargs) {
        Object compiled = registry.compiledCall(handleId);
        if (compiled instanceof CompiledInvoker ci && ci.version == converterVersion) {
            return ci.call.call(frame, nargs);
        }
        if (compiled instanceof MultiEntry m && m.version == converterVersion && m.size == m.list.size()) {
            return callOverload(m, frame, nargs);
        }
        return NOT_COMPILED;
    }

    static void keepCompiled(CrossHeapRegistry registry, int handleId, JavaFunction fn) {
        Object cached = fn instanceof LuaJavaInvoker one ? CACHE.get(one)
                : fn instanceof MultiLuaJavaInvoker multi ? MULTI_CACHE.get(multi) : null;
        if (cached != null && !(cached instanceof Warmup) && registry.getHandle(handleId) == fn) {
            registry.keepCompiledCall(handleId, cached);
        }
    }

    /** Hook invoked at the start of {@code LuaJavaInvoker.call(LuaCallFrame, int)}. */
    public static int tryCall(LuaJavaInvoker invoker, LuaCallFrame frame, int nargs) {
        if (CALLER_FIELD == null || customLuaConverters) {
            return SENTINEL_FALLBACK;
        }
        int ver = converterVersion;
        Object cached = CACHE.get(invoker);
        if (cached instanceof CompiledInvoker ci && ci.version == ver) {
            return ci.call.call(frame, nargs);
        }
        if (!warmedUp(CACHE, invoker, cached, ver)) {
            return SENTINEL_FALLBACK;
        }
        return compiledFor(invoker, ver).call.call(frame, nargs);
    }

    /**
     * Hook invoked at the start of {@code MultiLuaJavaInvoker.call(LuaCallFrame, int)}.
     * Picks the overload exactly as stock does (Pass 1 {@code matchesArgumentTypes}, then Pass 2
     * {@code matchesArgumentTypesOrPrimitives}, first match in list order) and runs only that one.
     * No Pass 1/2 match, or a compiled overload that cannot take these args, falls back to stock,
     * which re-selects the same overload or runs its Pass 3 converters.
     */
    @SuppressWarnings("unchecked")
    public static int tryCallMulti(MultiLuaJavaInvoker multi, LuaCallFrame frame, int nargs) {
        if (CALLER_FIELD == null || MULTI_INVOKERS_FIELD == null || customLuaConverters) {
            return SENTINEL_FALLBACK;
        }
        try {
            List<LuaJavaInvoker> list = (List<LuaJavaInvoker>) MULTI_INVOKERS_FIELD.get(multi);
            int size = list.size();
            int ver = converterVersion;
            Object cached = MULTI_CACHE.get(multi);
            MultiEntry entry;
            if (cached instanceof MultiEntry m && m.size == size && m.version == ver) {
                entry = m;
            } else {
                if (!warmedUp(MULTI_CACHE, multi, cached, ver)) {
                    return SENTINEL_FALLBACK;
                }
                entry = buildMultiEntry(list, size, ver);
                MULTI_CACHE.put(multi, entry);
            }
            return callOverload(entry, frame, nargs);
        } catch (Throwable ignored) {
            return SENTINEL_FALLBACK;
        }
    }

    private static int callOverload(MultiEntry entry, LuaCallFrame frame, int nargs) {
        try {
            List<LuaJavaInvoker> list = entry.list;
            int size = entry.size;
            int chosen = -1;
            for (int i = 0; i < size && chosen < 0; i++) {
                if (list.get(i).matchesArgumentTypes(frame, nargs)) {
                    chosen = i;
                }
            }
            for (int i = 0; i < size && chosen < 0; i++) {
                if (list.get(i).matchesArgumentTypesOrPrimitives(frame, nargs)) {
                    chosen = i;
                }
            }
            if (chosen < 0) {
                return SENTINEL_FALLBACK;
            }
            // Generated code returns < 0 only before invoking, so stock never runs the method twice.
            return entry.invokers[chosen].call.call(frame, nargs);
        } catch (Throwable ignored) {
            return SENTINEL_FALLBACK;
        }
    }

    private static MultiEntry buildMultiEntry(List<LuaJavaInvoker> list, int size, int ver) {
        CompiledInvoker[] invokers = new CompiledInvoker[size];
        for (int i = 0; i < size; i++) {
            invokers[i] = compiledFor(list.get(i), ver);
        }
        return new MultiEntry(list, size, ver, invokers);
    }

    private static CompiledInvoker compile(LuaJavaInvoker invoker, int ver) {
        try {
            Object caller = CALLER_FIELD.get(invoker);
            KahluaConverterManager manager = (KahluaConverterManager) MANAGER_FIELD.get(invoker);
            if (manager == null) {
                return unsupported(ver);
            }
            if (caller instanceof MethodCaller mc) {
                if (mc.needsMultipleReturnValues()) {
                    return unsupported(ver);
                }
                Method method = (Method) MC_METHOD_FIELD.get(mc);
                if (method.isVarArgs()) {
                    return unsupported(ver);
                }
                Class<?> declCls = method.getDeclaringClass();
                if (!Modifier.isPublic(declCls.getModifiers()) || !Modifier.isPublic(method.getModifiers())) {
                    return unsupported(ver);
                }
                Class<?>[] params = method.getParameterTypes();
                Class<?> ret = method.getReturnType();
                boolean hasSelf = MC_HAS_SELF_FIELD.getBoolean(mc);
                boolean isStatic = Modifier.isStatic(method.getModifiers());
                Object boundOwner = (!hasSelf && !isStatic) ? MC_OWNER_FIELD.get(mc) : null;
                if (!hasSelf && !isStatic && !declCls.isInstance(boundOwner)) {
                    return unsupported(ver);
                }
                if (!canGenerate(declCls, params, ret, hasSelf, manager)) {
                    return unsupported(ver);
                }
                FastCall fc = generateHiddenInvoker(declCls, method.getName(), params, ret,
                        hasSelf, isStatic, false, manager, boundOwner);
                return new CompiledInvoker(fc, ver);
            }
            if (caller instanceof ConstructorCaller cc) {
                Constructor<?> ctor = (Constructor<?>) CC_CTOR_FIELD.get(cc);
                if (ctor.isVarArgs()) {
                    return unsupported(ver);
                }
                Class<?> declCls = ctor.getDeclaringClass();
                if (!Modifier.isPublic(declCls.getModifiers()) || !Modifier.isPublic(ctor.getModifiers())
                        || Modifier.isAbstract(declCls.getModifiers())) {
                    return unsupported(ver);
                }
                Class<?>[] params = ctor.getParameterTypes();
                if (!canGenerate(declCls, params, declCls, false, manager)) {
                    return unsupported(ver);
                }
                FastCall fc = generateHiddenInvoker(declCls, "<init>", params, declCls,
                        false, false, true, manager, null);
                return new CompiledInvoker(fc, ver);
            }
            return unsupported(ver);
        } catch (Throwable ignored) {
            return unsupported(ver);
        }
    }

    private static CompiledInvoker unsupported(int ver) {
        return new CompiledInvoker(UNSUPPORTED, ver);
    }

    private static boolean canGenerate(Class<?> declCls, Class<?>[] params, Class<?> ret,
                                       boolean hasSelf, KahluaConverterManager manager) {
        int totalArgs = (hasSelf ? 1 : 0) + params.length;
        if (totalArgs > LuaJit.PZ_MAX_INLINE_ARGS) {
            return false;
        }
        if (ret == char.class || ret == Character.class) {
            return false;
        }
        if (!isVisibleClass(declCls) || !isVisibleClass(ret)) {
            return false;
        }
        boolean needsNumConv = isNonDoubleNumeric(ret);
        for (Class<?> p : params) {
            if (p == char.class || p == Character.class) {
                return false;
            }
            if (!isVisibleClass(p)) {
                return false;
            }
            if (isNonDoubleNumeric(p)) {
                needsNumConv = true;
            }
        }
        if (needsNumConv && !(manager.fromLuaToJava(1.0d, int.class) instanceof Integer)) {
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

            clb.withMethodBody("call", MTD_CALL, ACC_PUBLIC, cb ->
                    emitCallBody(cb, declCls, declDesc, memberName, targetMtd, params, ret, hasSelf, isStatic, isCtor));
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
        int selfSlot = hasSelf ? nextSlot++ : -1;
        int[] argSlots = new int[params.length];
        for (int i = 0; i < params.length; i++) {
            argSlots[i] = nextSlot;
            nextSlot += (params[i] == double.class || params[i] == long.class) ? 2 : 1;
        }
        int retSlot = (ret != void.class) ? nextSlot : -1;

        int expectedNargs = (hasSelf ? 1 : 0) + params.length;
        Label arityOk = cb.newLabel();
        if (!hasSelf && params.length == 0) {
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

        int argOffset = hasSelf ? 1 : 0;
        for (int i = 0; i < params.length; i++) {
            emitDecodeArg(cb, params[i], argOffset + i, argSlots[i]);
        }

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
            emitNarrowFromDouble(cb, p);
            emitStoreLocal(cb, p, slot);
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
        Class<?> unboxed = unboxedNumericOf(p);
        if (unboxed != null) {
            Label notNil = cb.newLabel();
            Label isNum = cb.newLabel();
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
            emitIntConst(cb, LuaJit.PZ_TAG_NUM);
            cb.if_icmpeq(isNum);
            cb.iconst_m1();
            cb.ireturn();
            cb.labelBinding(isNum);
            cb.aload(1);
            emitIntConst(cb, luaIdx);
            cb.invokevirtual(CD_FRAME, "getArgDouble", MTD_FRAME_DOUBLE);
            emitNarrowFromDouble(cb, unboxed);
            ClassDesc boxDesc = descOf(p);
            cb.invokestatic(boxDesc, "valueOf", MethodTypeDesc.of(boxDesc, descOf(unboxed)));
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

    private static Class<?> unboxedNumericOf(Class<?> p) {
        if (p == Double.class) return double.class;
        if (p == Float.class) return float.class;
        if (p == Integer.class) return int.class;
        if (p == Long.class) return long.class;
        if (p == Short.class) return short.class;
        if (p == Byte.class) return byte.class;
        return null;
    }

    private static void emitNarrowFromDouble(CodeBuilder cb, Class<?> prim) {
        if (prim == float.class) cb.d2f();
        else if (prim == int.class) cb.d2i();
        else if (prim == long.class) cb.d2l();
        else if (prim == short.class) { cb.d2i(); cb.i2s(); }
        else if (prim == byte.class) { cb.d2i(); cb.i2b(); }
    }

    private static void emitPushReturn(CodeBuilder cb, Class<?> ret, int retSlot) {
        if (ret == void.class) {
            cb.iconst_0();
            cb.ireturn();
            return;
        }
        if (ret == double.class || ret == float.class || ret == int.class
                || ret == short.class || ret == byte.class || ret == long.class) {
            cb.aload(1);
            emitLoadLocal(cb, ret, retSlot);
            if (ret == float.class) cb.f2d();
            else if (ret == long.class) cb.l2d();
            else if (ret != double.class) cb.i2d();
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
        if (unboxedNumericOf(ret) != null) {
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
        if (!customBaseJavaConverters) {
            if (v instanceof Double d) return frame.pushDouble(d);
            if (v instanceof Boolean b) return frame.pushBoolean(b);
            if (v instanceof String || v instanceof KahluaTable) return frame.push(v);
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
