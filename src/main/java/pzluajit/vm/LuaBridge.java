package pzluajit.vm;

import pzluajit.ffi.LuaJit;
import pzluajit.ffi.LuaJit.UserdataHandle;
import se.krka.kahlua.Version;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.Coroutine;
import se.krka.kahlua.vm.JavaFunction;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.KahluaTableIterator;
import se.krka.kahlua.vm.KahluaThread;
import se.krka.kahlua.vm.LuaCallFrame;

import java.lang.foreign.MemorySegment;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

import static pzluajit.ffi.LuaJit.LUA_OK;
import static pzluajit.ffi.LuaJit.LUA_REGISTRYINDEX;

/**
 * Sole Java owner of the {@code bridge.lua} + {@code lj_pzbridge.c} protocol: static-once
 * upcall stubs, native C-closure dispatch trampoline, userdata/JavaFunction marshaling,
 * foreign-table front-table wrapping, and environment rebuild.
 */
final class LuaBridge {
    private static final MemorySegment DISPATCH_STUB;
    private static final MemorySegment GC_STUB;
    private static final MemorySegment CLASSIDX_STUB;
    private static final MemorySegment CLASSSET_STUB;
    private static final MemorySegment FZIDX_STUB;
    private static final MemorySegment FZSET_STUB;

    static {
        try {
            MethodHandles.Lookup lookup = MethodHandles.lookup();
            MethodType cfn = MethodType.methodType(int.class, MemorySegment.class);
            MethodType pzDispatch = MethodType.methodType(int.class, int.class, int.class, int.class, long.class);
            DISPATCH_STUB = LuaJit.createDispatchUpcallStub(lookup.findStatic(LuaBridge.class, "upcallDispatch", pzDispatch));
            GC_STUB = LuaJit.createUpcallStub(lookup.findStatic(LuaBridge.class, "upcallGc", cfn));
            CLASSIDX_STUB = LuaJit.createUpcallStub(lookup.findStatic(LuaBridge.class, "upcallClassIndex", cfn));
            CLASSSET_STUB = LuaJit.createUpcallStub(lookup.findStatic(LuaBridge.class, "upcallClassSet", cfn));
            FZIDX_STUB = LuaJit.createUpcallStub(lookup.findStatic(LuaBridge.class, "upcallFzIdx", cfn));
            FZSET_STUB = LuaJit.createUpcallStub(lookup.findStatic(LuaBridge.class, "upcallFzSet", cfn));
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    @FunctionalInterface
    private interface UpcallBody {
        int run(MemorySegment l, LuaState s) throws Throwable;
    }

    private final LuaState state;
    private BridgeRefs refs;
    private MemorySegment[] frameSegs;
    private LuaCallFrame[] framePool;

    LuaBridge(LuaState state) {
        this.state = state;
    }

    /** Initializes native PzState, executes bridge.lua, wires upcalls, and captures refs. */
    void install() {
        byte[] src;
        try (var in = LuaBridge.class.getResourceAsStream("/pzluajit/bridge.lua")) {
            if (in == null) {
                throw new IllegalStateException("pz-luajit: bridge.lua not on classpath");
            }
            src = in.readAllBytes();
        } catch (Exception e) {
            if (e instanceof IllegalStateException ise) {
                throw ise;
            }
            throw new IllegalStateException("pz-luajit: cannot read bridge.lua", e);
        }
        try (LuaState.LuaScope scope = state.enter()) {
            MemorySegment l = scope.l;
            LeafRegistry.ensureStubsInstalled();
            LuaJit.pzInit(l, DISPATCH_STUB, state.stateId);
            MemorySegment framesBase = LuaJit.pzFramesBase(l).reinterpret((long) LuaJit.PZ_MAX_CALL_DEPTH * LuaJit.PZ_CF_SIZE);
            MemorySegment[] segs = new MemorySegment[LuaJit.PZ_MAX_CALL_DEPTH];
            LuaCallFrame[] pool = new LuaCallFrame[LuaJit.PZ_MAX_CALL_DEPTH];
            for (int i = 0; i < LuaJit.PZ_MAX_CALL_DEPTH; i++) {
                segs[i] = framesBase.asSlice((long) i * LuaJit.PZ_CF_SIZE, LuaJit.PZ_CF_SIZE);
                pool[i] = new LuaCallFrame(state, null, segs[i], 1, 0, null);
            }
            this.frameSegs = segs;
            this.framePool = pool;
            state.initGcGen(LuaJit.pzGcGenPtr(l).reinterpret(4L));
            int status = LuaJit.loadBuffer(l, src, "@bridge.lua");
            if (status != LUA_OK) {
                throw new IllegalStateException("pz-luajit: bridge.lua failed to load");
            }
            pushStateClosure(l, GC_STUB);
            LuaJit.pzRegisterInternalCfn(l, -1);
            LuaJit.pzPushJfidHelper(l);
            LuaJit.pzPushLeafPtrs(l);
            status = LuaJit.pcall(l, 3, 1, 0);
            if (status != LUA_OK) {
                String msg = LuaJit.toUtf8String(l, -1);
                throw new IllegalStateException("pz-luajit: bridge.lua failed: " + (msg != null ? msg : "?"));
            }
            int bridgeRef = LuaJit.ref(l, LUA_REGISTRYINDEX);
            LuaJit.pushRegistryRef(l, bridgeRef);
            refs = BridgeRefs.capture(l, scope.base + 1);
            LuaJit.pzSetErrcap(l, refs.errcap);
            LuaJit.pzSetGcfn(l, refs.gcFn);

            // Attach Java-side class-metatable dispatchers to defaultMt.
            refs.pushDefaultMt(l);
            pushStateClosure(l, CLASSIDX_STUB);
            LuaJit.pzRegisterInternalCfn(l, -1);
            LuaJit.setField(l, -2, "classidx");
            pushStateClosure(l, CLASSSET_STUB);
            LuaJit.pzRegisterInternalCfn(l, -1);
            LuaJit.setField(l, -2, "classset");
            LuaJit.pop(l, 1);

            // Attach foreign-table dispatchers to foreignDispatch.
            refs.pushForeignDispatch(l);
            pushStateClosure(l, FZIDX_STUB);
            LuaJit.pzRegisterInternalCfn(l, -1);
            LuaJit.setField(l, -2, "fzidx");
            pushStateClosure(l, FZSET_STUB);
            LuaJit.pzRegisterInternalCfn(l, -1);
            LuaJit.setField(l, -2, "fzset");
            // fzlen (D13): # of a foreign table is its own len() (KahluaUtil.len over rawget), as in Kahlua;
            // the patched VM honours __len only on metatables that carry __pzforeign.
            JavaFunction fzlen = (frame, nargs) -> {
                frame.push((double) ((KahluaTable) frame.get(0)).len());
                return 1;
            };
            pushJavaFunction(l, fzlen);
            LuaJit.setField(l, -2, "fzlen");
            LuaJit.pop(l, 1);

            // fznext: snapshots a foreign table's iterator keys into a Lua table for pairs().
            JavaFunction fznext = (frame, nargs) -> {
                Object t = frame.get(0);
                KahluaTableIterator it = ((KahluaTable) t).iterator();
                frame.flushToStack();
                MemorySegment cur = state.L();
                LuaJit.createTable(cur, 0, 0);
                int i = 0;
                while (it != null && it.advance()) {
                    Marshal.push(cur, state, it.getKey());
                    LuaJit.rawSetI(cur, -2, ++i);
                }
                return 1;
            };
            pushJavaFunction(l, fznext);
            refs.setForeignNext(LuaJit.ref(l, LUA_REGISTRYINDEX));
        }
    }

    // ---- Semantic entry points for internal vm modules ----

    void pushErrcap(MemorySegment l) {
        refs.pushErrcap(l);
    }

    void pushProtofn(MemorySegment l) {
        refs.pushProtofn(l);
    }

    Object snapshot(Coroutine co, int maxn, boolean keepLocals) {
        Object target = state.isActiveCoroutine(co) ? null : co;
        return call(refs.snapshot, target, (double) maxn, keepLocals);
    }

    String coroutineStatus(Coroutine co) {
        Object r = call(refs.costatus, co);
        return r instanceof String s ? s : "dead";
    }

    String toLuaString(Object value) {
        return String.valueOf(call(refs.tostr, value));
    }

    Object tableGet(Object table, Object key) {
        return call(refs.tableget, table, key);
    }

    void tableSet(Object table, Object key, Object value) {
        call(refs.tableset, table, key, value);
    }

    /** Clears a Lua table in-place via LuaJIT's table.clear (caller holds state.lock). */
    void tableClear(MemorySegment l, int tableRef) {
        refs.pushTabclear(l);
        LuaJit.pushRegistryRef(l, tableRef);
        int status = LuaJit.pcall(l, 1, 0, 0);
        if (status != LUA_OK) {
            String msg = LuaJit.toUtf8String(l, -1);
            throw new RuntimeException(msg != null ? msg : "pz-luajit: table.clear failed");
        }
    }

    /** Populates bridge.lua's slot from scratch, rebuilds globals, and binds __classmetatables. */
    void rebuildEnvironment(KahluaTableImpl scratch) {
        KahluaTableImpl slot = registryTable(refs.slot);
        slot.rawset("scratch", scratch);
        slot.rawset("string", scratch.rawget("string"));
        slot.rawset("table", scratch.rawget("table"));
        slot.rawset("tostring", scratch.rawget("tostring"));
        slot.rawset("fznext", registryValue(refs.foreignNext()));

        KahluaTableImpl globals = state.globals();
        globals.wipe();
        call(refs.rebuild);
        state.classMetatables.reset((KahluaTableImpl) globals.rawget("__classmetatables"));
        globals.rawset("_G", globals);
        globals.rawset("_VERSION", Version.VERSION + " (J2SE)");
    }

    // ---- Marshal helpers (caller holds lock) ----

    void pushJavaFunction(MemorySegment l, JavaFunction fn) {
        int id = state.registry.putHandle(fn);
        if (LuaJit.pzPushCachedJavaFunc(l, id)) {
            return;
        }
        if (refs != null) {
            LeafRegistry.RegisteredLeaf leaf = LeafRegistry.tryRegister(state, fn);
            if (leaf != null) {
                refs.pushMkleaf(l);
                LuaJit.pushNumber(l, (double) leaf.kind());
                LuaJit.pushNumber(l, (double) leaf.leafId());
                LuaJit.pzPushRawCDispatch(l, id);
                if (LuaJit.pcall(l, 3, 1, 0) == LUA_OK) {
                    LuaJit.pzCacheJavaFuncAt(l, -1, id);
                    return;
                }
                LuaJit.pop(l, 1);
            }
        }
        LuaJit.pzPushJavaFunc(l, id);
    }

    /** Ensures {@code v} has a live cached userdata in Lua's weak C cache and returns its handle id. Caller holds lock. */
    int ensureUserdataHandleId(MemorySegment l, Object v) {
        int id = state.registry.putHandle(v);
        if (LuaJit.pzPushCachedUserdata(l, id)) {
            LuaJit.pop(l, 1);
            return id;
        }
        pushUserdata(l, v);
        LuaJit.pop(l, 1);
        return id;
    }

    void pushUserdata(MemorySegment l, Object v) {
        int id = state.registry.putHandle(v);
        if (LuaJit.pzPushCachedUserdata(l, id)) {
            return;
        }
        KahluaTable cmt = state.classMetatables.forClass(v.getClass());
        // Re-check in case classMetatables.forClass's BFS recursively pushed v (e.g. Class.class).
        if (LuaJit.pzPushCachedUserdata(l, id)) {
            return;
        }
        UserdataHandle handle = state.registry.nextUserdataHandle(id);
        if (cmt == null) {
            LuaJit.pzNewUserdataCached(l, handle.id(), handle.gen(), refs.defaultMt, false);
        } else if (cmt instanceof KahluaTableImpl cmtImpl && cmtImpl.state == state) {
            boolean ensureGc = state.classMetatables.claimEnsureGc(cmtImpl);
            LuaJit.pzNewUserdataCached(l, handle.id(), handle.gen(), cmtImpl.ref, ensureGc);
        } else {
            // Foreign-table class metatable fallback
            LuaJit.pzNewUserdataCached(l, handle.id(), handle.gen(), 0, false);
            Marshal.push(l, state, cmt);
            LuaJit.pushString(l, "__gc");
            LuaJit.rawGet(l, -2);
            if (LuaJit.type(l, -1) == LuaJit.LUA_TNIL) {
                LuaJit.pop(l, 1);
                LuaJit.pushString(l, "__gc");
                LuaJit.pushRegistryRef(l, refs.gcFn);
                LuaJit.rawSet(l, -3);
                state.bumpMutationGen();
            } else {
                LuaJit.pop(l, 1);
            }
            LuaJit.setMetatable(l, -2);
        }
    }

    void pushForeignTable(MemorySegment l, Object v) {
        int id = state.registry.putHandle(v);
        refs.pushForeignTables(l);
        LuaJit.rawGetI(l, -1, id);
        if (LuaJit.type(l, -1) == LuaJit.LUA_TTABLE) {
            LuaJit.replace(l, -2);
            return;
        }
        LuaJit.pop(l, 1);
        refs.pushNewForeignFront(l);
        LuaJit.pushNumber(l, (double) id);
        int status = LuaJit.pcall(l, 1, 1, 0);
        if (status != LUA_OK) {
            LuaJit.pop(l, 2);
            throw new IllegalStateException("pz-luajit: newForeignFront failed");
        }
        LuaJit.pzMarkForeignTable(l, -1, id);
        LuaJit.replace(l, -2);
    }

    /** Returns the original Java KahluaTable if stack slot idx is a front table, else null. */
    Object foreignObjectAt(MemorySegment l, int idx) {
        int px = LuaJit.pzGetProxyAt(l, idx);
        return px < 0 ? state.registry.getHandle(~px) : null;
    }

    // ---- Private helpers ----

    private Object call(int ref, Object... args) {
        try (LuaState.LuaScope s = state.enter()) {
            refs.push(s.l, ref);
            for (Object arg : args) {
                s.push(arg);
            }
            int status;
            boolean mainScope = state.beginMainCall(s.ts, s.l);
            try {
                status = LuaJit.pcall(s.l, args.length, 1, 0);
            } finally {
                state.bumpMutationGen();
                if (mainScope) state.endMainCall(s.ts);
            }
            if (status != LUA_OK) {
                String msg = LuaJit.toUtf8String(s.l, s.base + 1);
                throw new RuntimeException(msg != null ? msg : "pz-luajit: error value is not a string");
            }
            return s.pop(s.base + 1);
        }
    }

    private KahluaTableImpl registryTable(int ref) {
        try (LuaState.LuaScope s = state.enter()) {
            refs.push(s.l, ref);
            return (KahluaTableImpl) state.registry.wrapAt(s.l, -1);
        }
    }

    private Object registryValue(int ref) {
        try (LuaState.LuaScope s = state.enter()) {
            refs.push(s.l, ref);
            return s.pop(-1);
        }
    }

    private static void pushStateClosure(MemorySegment l, MemorySegment stub) {
        LuaJit.pushLightUserdata(l, l);
        LuaJit.pushCClosure(l, stub, 1);
    }

    /** Pushes (false, msg): the bridge.lua upcall error shape (for classidx/classset/fzidx/fzset). */
    static int fail(MemorySegment l, LuaState s, Object msg) {
        Marshal.push(l, s, Boolean.FALSE);
        Marshal.push(l, s, msg);
        return 2;
    }

    // ---- Upcall dispatchers (invoked from LuaJIT via static-once stubs) ----

    /** Shared boundary for Lua-trampolined upcalls: resolves state and turns Throwable into (false, msg). */
    private static int runUpcall(MemorySegment l, UpcallBody body) {
        LuaState s = null;
        try {
            s = LuaState.stateForUpcall(l);
            if (s == null) {
                return 0;
            }
            s.bumpMutationGen();
            return body.run(l, s);
        } catch (Throwable t) {
            if (s != null) {
                s.lastJavaThrowable = t;
            }
            return safeFail(l, s, t);
        }
    }

    /**
     * Native C-trampoline dispatch upcall invoked directly by {@code pz_c_dispatch} in lj_pzbridge.c.
     * Name kept as {@code upcallDispatch} so {@code KahluaThread.isLuaMainloop} matches it.
     * Takes primitive {@code stateAndDepth} = {@code (stateId << 8) | (cfDepth + 1)} and {@code childL}
     * (0 on mainthread) so Panama's upcall stub allocates zero MemorySegments and main-thread upcalls
     * skip {@code ThreadLocal.get()} and scope save/restore completely.
     * Returns {@code >= 0} on success (with inline results in {@code cf}), or {@code -1} with error pushed on {@code l}.
     */
    private static int upcallDispatch(int stateAndDepth, int handleId, int nargs, long childL) {
        // Never let a Throwable escape a Panama upcall: the JVM aborts instead of raising a Lua error.
        try {
            int cfDepth = (stateAndDepth & 0xFF) - 1;
            LuaState s = LuaState.byId(stateAndDepth >>> 8);
            if (childL == 0L && s != null && s.inMainCall) {
                s.bumpMutationGen();
                return upcallDispatchMainFast(s, handleId, nargs, cfDepth);
            }
            return upcallDispatchScoped(s, handleId, nargs, cfDepth, childL);
        } catch (Throwable t) {
            try {
                LuaState s = LuaState.byId(stateAndDepth >>> 8);
                if (s == null) {
                    s = LuaState.threadState().entered;
                }
                if (s != null) {
                    s.lastJavaThrowable = t;
                }
                MemorySegment l = (childL == 0L && s != null) ? s.mainL()
                        : (childL != 0L ? MemorySegment.ofAddress(childL) : null);
                if (l != null) {
                    LuaJit.pushString(l, String.valueOf(t));
                }
            } catch (Throwable ignored) {
                return 0;
            }
            return -1;
        }
    }

    private static int upcallDispatchMainFast(LuaState s, int handleId, int nargs, int cfDepth) {
        s.lastJavaThrowable = null;
        LuaCallFrame pooled = null;
        try {
            Object fn = s.registry.getHandle(handleId);
            if (!(fn instanceof JavaFunction jf)) {
                return handleNotJavaFunction(s.mainL(), handleId);
            }
            LuaCallFrame frame;
            if (cfDepth >= 0 && s.bridge.framePool != null) {
                pooled = s.bridge.framePool[cfDepth];
                pooled.resetPooledMain(s.mainL(), nargs, s.cachedGlobals(), s.activeCoroutine);
                frame = pooled;
            } else {
                frame = fallbackNewFrame(s, s.mainL(), nargs);
            }
            int rc = invokeJavaFunction(jf, frame, nargs);
            return frame.finishReturn(rc);
        } catch (Throwable t) {
            return handleUpcallError(s, s.mainL(), t);
        } finally {
            if (pooled != null) {
                pooled.clearPooledArgs();
            }
        }
    }

    private static int invokeJavaFunction(JavaFunction jf, LuaCallFrame frame, int nargs) {
        if (jf instanceof se.krka.kahlua.integration.expose.LuaJavaInvoker lji) {
            // Direct FastInvoker dispatch ahead of LuaJavaInvoker.call so mods patching call() cannot shadow it.
            int rc = FastInvoker.tryCall(lji, frame, nargs);
            return rc >= 0 ? rc : lji.call(frame, nargs);
        }
        if (jf instanceof se.krka.kahlua.integration.expose.MultiLuaJavaInvoker mlji) {
            int rc = FastInvoker.tryCallMulti(mlji, frame, nargs);
            return rc >= 0 ? rc : mlji.call(frame, nargs);
        }
        return jf.call(frame, nargs);
    }

    private static LuaCallFrame fallbackNewFrame(LuaState s, MemorySegment l, int nargs) {
        LuaCallFrame frame = new LuaCallFrame(s, l, null, 1, nargs, null);
        frame.environment = s.cachedGlobals();
        return frame;
    }

    private static int handleNotJavaFunction(MemorySegment l, int handleId) {
        LuaJit.pushString(l, "pz-luajit: handle " + handleId + " is not a JavaFunction");
        return -1;
    }

    private static int handleUpcallError(LuaState s, MemorySegment l, Throwable t) {
        s.lastJavaThrowable = t;
        try {
            LuaJit.pushString(l, String.valueOf(t));
        } catch (Throwable ignored) {
            LuaJit.pushString(l, "pz-luajit: java error");
        }
        return -1;
    }

    private static int upcallDispatchScoped(LuaState s, int handleId, int nargs, int cfDepth, long childL) {
        LuaState.ThreadState ts = LuaState.threadState();
        if (s == null) {
            s = ts.entered;
        }
        MemorySegment l;
        boolean isMainL = (childL == 0L);
        if (isMainL && s != null) {
            l = s.mainL();
        } else {
            l = MemorySegment.ofAddress(childL);
            if (s == null) {
                s = LuaState.stateForUpcall(l);
                if (s == null) {
                    return 0;
                }
            }
            isMainL = (childL == s.mainLAddress());
        }
        s.bumpMutationGen();
        LuaState prev = ts.current;
        MemorySegment prevL = s.activeL;
        Coroutine prevActiveCo = s.activeCoroutine;
        boolean prevInMain = s.inMainCall;
        KahluaThread kt = s.currentKahluaThread;
        Coroutine prevThreadCo = kt != null ? kt.currentCoroutine : null;
        Coroutine childCo = null;
        Coroutine prevParent = null;
        boolean linkedParent = false;
        if (prev != s) {
            ts.current = s;
        }
        s.activeL = l;
        s.inMainCall = false;
        try {
            if (!isMainL) {
                childCo = s.coroutineForThread(l);
                s.activeCoroutine = childCo;
                Coroutine parentCo = prevActiveCo != null ? prevActiveCo : prevThreadCo;
                if (parentCo != null && parentCo != childCo) {
                    prevParent = childCo.parent;
                    childCo.parent = parentCo;
                    linkedParent = true;
                }
                if (kt != null) {
                    kt.currentCoroutine = childCo;
                }
            } else {
                s.activeCoroutine = prevThreadCo != null ? prevThreadCo : s.rootCoroutine();
            }
            return upcallDispatchInner(l, s, handleId, nargs, cfDepth);
        } finally {
            if (linkedParent && childCo != null) {
                childCo.parent = prevParent;
            }
            if (kt != null && childCo != null) {
                kt.currentCoroutine = prevThreadCo;
            }
            s.inMainCall = prevInMain;
            s.activeCoroutine = prevActiveCo;
            s.activeL = prevL;
            if (prev != s) {
                ts.current = prev;
            }
        }
    }

    private static int upcallDispatchInner(MemorySegment l, LuaState s, int handleId, int nargs, int cfDepth) {
        s.lastJavaThrowable = null;
        LuaCallFrame pooled = null;
        try {
            Object fn = s.registry.getHandle(handleId);
            if (!(fn instanceof JavaFunction jf)) {
                LuaJit.pushString(l, "pz-luajit: handle " + handleId + " is not a JavaFunction");
                return -1;
            }
            LuaCallFrame frame;
            if (cfDepth >= 0 && s.bridge.framePool != null) {
                pooled = s.bridge.framePool[cfDepth];
                pooled.resetPooled(l, s.bridge.frameSegs[cfDepth], nargs, s.cachedGlobals(), s.activeCoroutine);
                frame = pooled;
            } else {
                frame = new LuaCallFrame(s, l, null, 1, nargs, null);
                frame.environment = s.cachedGlobals();
            }
            int rc;
            if (jf instanceof se.krka.kahlua.integration.expose.LuaJavaInvoker lji) {
                // Direct FastInvoker dispatch ahead of LuaJavaInvoker.call so mods patching call() cannot shadow it.
                rc = FastInvoker.tryCall(lji, frame, nargs);
                if (rc < 0) {
                    rc = lji.call(frame, nargs);
                }
            } else if (jf instanceof se.krka.kahlua.integration.expose.MultiLuaJavaInvoker mlji) {
                rc = FastInvoker.tryCallMulti(mlji, frame, nargs);
                if (rc < 0) {
                    rc = mlji.call(frame, nargs);
                }
            } else {
                rc = jf.call(frame, nargs);
            }
            return frame.finishReturn(rc);
        } catch (Throwable t) {
            s.lastJavaThrowable = t;
            try {
                LuaJit.pushString(l, String.valueOf(t));
            } catch (Throwable ignored) {
                LuaJit.pushString(l, "pz-luajit: java error");
            }
            return -1;
        } finally {
            if (pooled != null) {
                pooled.clearPooled();
            }
        }
    }

    private static int upcallGc(MemorySegment l) {
        try {
            LuaState s = LuaState.stateForUpcall(l);
            if (s == null) {
                return 0;
            }
            UserdataHandle handle = LuaJit.readUserdataHandleAt(l, 1);
            if (handle != null) {
                s.registry.markHandleReleased(handle);
            }
        } catch (Throwable ignored) {
            // Never unwind a Java exception through a native LuaJIT frame.
        }
        return 0;
    }

    private static int upcallClassIndex(MemorySegment l) {
        return runUpcall(l, LuaBridge::doClassIndex);
    }

    private static int doClassIndex(MemorySegment l, LuaState s) {
        Object o;
        if (LuaJit.type(l, 1) == LuaJit.LUA_TNUMBER) {
            o = Marshal.pop(l, s, 1);
        } else {
            int id = LuaJit.readUserdataIntAt(l, 1);
            if (id < 0) {
                return fail(l, s, "attempt to index a non-userdata value");
            }
            o = s.registry.getHandle(id);
        }
        Object k = Marshal.pop(l, s, 2);
        return s.classMetatables.indexInto(l, o, k);
    }

    private static int upcallClassSet(MemorySegment l) {
        return runUpcall(l, LuaBridge::doClassSet);
    }

    private static int doClassSet(MemorySegment l, LuaState s) {
        int id = LuaJit.readUserdataIntAt(l, 1);
        if (id < 0) {
            return fail(l, s, "attempted index of non-table");
        }
        Object o = s.registry.getHandle(id);
        Object k = Marshal.pop(l, s, 2);
        Object v = Marshal.pop(l, s, 3);
        return s.classMetatables.setInto(l, o, k, v);
    }

    private static int upcallFzIdx(MemorySegment l) {
        return runUpcall(l, LuaBridge::doFzIdx);
    }

    private static int doFzIdx(MemorySegment l, LuaState s) {
        int px = LuaJit.pzGetProxyAt(l, 1);
        if (px >= 0) {
            return fail(l, s, "pz-luajit: foreign table marker missing");
        }
        Object o = s.registry.getHandle(~px);
        Object k = Marshal.pop(l, s, 2);
        Object v = ((KahluaTable) o).rawget(k);
        Marshal.push(l, s, Boolean.TRUE);
        Marshal.push(l, s, v);
        return 2;
    }

    private static int upcallFzSet(MemorySegment l) {
        return runUpcall(l, LuaBridge::doFzSet);
    }

    private static int doFzSet(MemorySegment l, LuaState s) {
        int px = LuaJit.pzGetProxyAt(l, 1);
        if (px >= 0) {
            return fail(l, s, "pz-luajit: foreign table marker missing");
        }
        Object o = s.registry.getHandle(~px);
        Object k = Marshal.pop(l, s, 2);
        Object v = Marshal.pop(l, s, 3);
        ((KahluaTable) o).rawset(k, v);
        Marshal.push(l, s, Boolean.TRUE);
        return 1;
    }

    private static int safeFail(MemorySegment l, LuaState s, Throwable t) {
        if (s == null) {
            return 0;
        }
        try {
            return fail(l, s, String.valueOf(t));
        } catch (Throwable ignored) {
            return 0;
        }
    }
}
