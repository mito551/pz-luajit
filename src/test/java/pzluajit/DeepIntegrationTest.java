package pzluajit;

import org.junit.jupiter.api.Test;
import pzluajit.ffi.LuaJit;
import pzluajit.vm.EventFastPath;
import pzluajit.vm.LuaState;
import pzluajit.vm.UiFastPath;
import se.krka.kahlua.converter.KahluaConverterManager;
import se.krka.kahlua.integration.LuaCaller;
import se.krka.kahlua.integration.expose.LuaJavaClassExposer;
import se.krka.kahlua.j2se.J2SEPlatform;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.luaj.compiler.LuaCompiler;
import se.krka.kahlua.vm.JavaFunction;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.KahluaThread;
import se.krka.kahlua.vm.LuaCallFrame;
import se.krka.kahlua.vm.LuaClosure;
import zombie.Lua.KahluaNumberConverter;

import java.lang.foreign.MemorySegment;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Regression tests for the deep-integration optimizations (Priorities 1-7):
 * P2 hidden-class invokers, P4 batched Event dispatch, P5 FFI-traceable leaf calls
 * (final, non-final subclasses, Lua-reentering overrides, boxed null deopts),
 * P6 fused UIElement / LuaBackendClass void calls, and P7 bulk native wire codec + C traces.
 */
public class DeepIntegrationTest {

    // ---- P2 test fixture (public so hidden-class bytecode can emit direct invokes) ----

    public static class P2Target {
        public float x, y, z;
        public double acc;
        public String lastTag;
        public boolean lastFlag;
        public Double lastOpt;

        public P2Target() {
        }

        public P2Target(int ix, float fy) {
            this.x = ix;
            this.y = fy;
        }

        public void setPos(float x, float y, float z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        public void draw9(Object tex, double x, double y, double w, double h,
                          double a, double r, double g, double b) {
            this.acc += (tex != null ? 1.0 : 0.0) + x + y + w + h + a + r + g + b;
        }

        public String fmt(String tag, boolean flag, Double opt) {
            this.lastTag = tag;
            this.lastFlag = flag;
            this.lastOpt = opt;
            return (tag == null ? "nil" : tag) + ":" + flag + ":" + (opt == null ? "nil" : opt.intValue());
        }

        public int ov(int a, int b) {
            return a + b;
        }

        public String ov(String a, String b) {
            return a + b;
        }

        public static double staticMul(int a, float b) {
            return a * (double) b;
        }

        public double boom() {
            throw new IllegalStateException("expected P2 swallowed exception");
        }

        public String tier(float v) {
            return "float:" + v;
        }

        public String tier(Double v) {
            return "Double:" + v;
        }
    }

    // ---- P5 test fixtures ----

    public static final class P5Final {
        public double x = 10.5;
        public boolean alive = true;
        public int sideEffects = 0;

        public double getX() { return x; }
        public double add1(double a) { return x + a; }
        public double add2(int a, float b) { return x + a + b; }
        public double sum4(double a, double b, double c, double d) { return a + b + c + d; }
        public boolean isAlive() { return alive; }

        /** Mutating method returning NaN: MUST NOT be leaf-certified (would double-execute on deopt). */
        public double mutateAndNan() {
            sideEffects++;
            return Double.NaN;
        }

        public static double staticClamp(double v, double lo, double hi) {
            return v < lo ? lo : (v > hi ? hi : v);
        }
    }

    public static class P5Base {
        protected float x = 42.5f;
        protected Double width = 128.0;
        protected Boolean visible = Boolean.TRUE;

        public float getX() { return x; }
        public Double getWidth() { return width; }
        public Boolean isVisible() { return visible; }
    }

    public static class P5SubInherited extends P5Base {
    }

    public static class P5SubLeafOverride extends P5Base {
        @Override
        public float getX() { return x * 2.0f; }
    }

    public static class P5SubReenterOverride extends P5Base {
        private final KahluaThread thread;
        private final LuaClosure cb;

        public P5SubReenterOverride(KahluaThread thread, LuaClosure cb) {
            this.thread = thread;
            this.cb = cb;
        }

        @Override
        public float getX() {
            Object[] r = thread.pcall(cb);
            return ((Double) r[1]).floatValue();
        }
    }

    private static LuaJavaClassExposer exposerFor(J2SEPlatform platform, KahluaTable env, Class<?>... classes) {
        KahluaConverterManager cm = new KahluaConverterManager();
        KahluaNumberConverter.install(cm);
        var set = java.util.Set.of(classes);
        LuaJavaClassExposer ex = new LuaJavaClassExposer(cm, platform, env, env) {
            @Override
            public boolean shouldExpose(Class<?> clazz) {
                return set.contains(clazz);
            }
        };
        for (Class<?> c : classes) {
            ex.exposeLikeJava(c);
        }
        return ex;
    }

    @Test
    void p2HiddenClassInvokersCoverGeneralShapesAndOverloads() throws Exception {
        J2SEPlatform platform = new J2SEPlatform();
        KahluaTable env = platform.newEnvironment();
        KahluaThread thread = new KahluaThread(platform, env);
        zombie.ui.UIManager.defaultthread = thread;
        exposerFor(platform, env, P2Target.class);

        P2Target t = new P2Target();
        env.rawset("t", t);
        env.rawset("tex", new Object());

        Object[] r = thread.pcall(LuaCompiler.loadstring(
                "for i = 1, 200 do t:setPos(1.5, 2.5, 3.5) end\n"
                + "t:draw9(tex, 1, 2, 3, 4, 0.5, 1, 1, 1)\n"
                + "t:draw9(nil, 1, 2, 3, 4, 0.5, 1, 1, 1)\n"
                + "local f1 = t:fmt('ok', true, 7.0)\n"
                + "local f2 = t:fmt(nil, false, nil)\n"
                + "local o1 = t:ov(10, 20)\n"
                + "local o2 = t:ov('ab', 'cd')\n"
                + "local sm = P2Target.staticMul(3, 2.5)\n"
                + "local c = P2Target.new(9, 4.5)\n"
                + "local b = t:boom()\n"
                + "return f1, f2, o1, o2, sm, c.x, c.y, b == nil",
                "p2.lua", env));

        assertEquals(Boolean.TRUE, r[0], "Lua error: " + (r.length > 1 ? r[1] : ""));
        assertEquals(1.5f, t.x);
        assertEquals(2.5f, t.y);
        assertEquals(3.5f, t.z);
        assertEquals(28.0, t.acc, 1e-9);
        assertEquals("ok:true:7", r[1]);
        assertEquals("nil:false:nil", r[2]);
        assertEquals(30.0, (Double) r[3], 1e-9);
        assertEquals("abcd", r[4]);
        assertEquals(7.5, (Double) r[5], 1e-9);
        assertEquals(Boolean.TRUE, r[8]);
    }

    @Test
    void p4TriggerBatchDispatchesAllAndContinuesPastError() throws Exception {
        J2SEPlatform platform = new J2SEPlatform();
        KahluaTable env = platform.newEnvironment();
        KahluaThread thread = new KahluaThread(platform, env);
        LuaState st = LuaState.current();

        Object[] res = thread.pcall(LuaCompiler.loadstring(
                "local log = {}\n"
                + "local c1 = function(arg) log[#log+1] = 'c1:' .. arg.name end\n"
                + "local c2 = function(arg) error('boom_c2') end\n"
                + "local c3 = function(arg) log[#log+1] = 'c3:' .. arg.name end\n"
                + "return log, c1, c2, c3, { name = 'evt' }",
                "p4.lua", env));
        assertEquals(Boolean.TRUE, res[0]);
        KahluaTable log = (KahluaTable) res[1];
        LuaClosure c1 = (LuaClosure) res[2];
        LuaClosure c2 = (LuaClosure) res[3];
        LuaClosure c3 = (LuaClosure) res[4];
        KahluaTable payload = (KahluaTable) res[5];

        boolean handled = st.triggerBatch(List.of(c1, c2, c3), new Object[]{payload}, null) == 0;
        assertTrue(handled);
        assertEquals("c1:evt", log.rawget(1));
        assertEquals("c3:evt", log.rawget(2));
        assertNull(log.rawget(3));
    }

    @Test
    void p5LeafFfiCoversFinalNonFinalSubclassesBoxedAndSafeDeopt() throws Exception {
        J2SEPlatform platform = new J2SEPlatform();
        KahluaTable env = platform.newEnvironment();
        KahluaThread thread = new KahluaThread(platform, env);
        exposerFor(platform, env,
                P5Final.class, P5Base.class, P5SubInherited.class,
                P5SubLeafOverride.class, P5SubReenterOverride.class);

        LuaClosure cb = LuaCompiler.loadstring("return 777.0", "p5cb.lua", env);
        P5Final fin = new P5Final();
        P5SubInherited inh = new P5SubInherited();
        P5SubLeafOverride leafOv = new P5SubLeafOverride();
        P5SubReenterOverride reenterOv = new P5SubReenterOverride(thread, cb);
        P5Base nullBox = new P5Base();
        nullBox.width = null;
        nullBox.visible = null;

        env.rawset("fin", fin);
        env.rawset("inh", inh);
        env.rawset("leafOv", leafOv);
        env.rawset("reenterOv", reenterOv);
        env.rawset("nullBox", nullBox);

        // Run hot loops (500 iters) so LuaJIT compiles traces straight across FFI leaf calls.
        Object[] r = thread.pcall(LuaCompiler.loadstring(
                "local s = 0\n"
                + "for i = 1, 500 do s = s + fin:getX() + fin:add1(1) + fin:add2(2, 0.5) + fin:sum4(1,2,3,4) end\n"
                + "local aliveCount = 0\n"
                + "for i = 1, 500 do if fin:isAlive() then aliveCount = aliveCount + 1 end end\n"
                + "local inhSum, leafSum, boxSum, visCount = 0, 0, 0, 0\n"
                + "for i = 1, 500 do\n"
                + "  inhSum = inhSum + inh:getX()\n"
                + "  leafSum = leafSum + leafOv:getX()\n"
                + "  boxSum = boxSum + inh:getWidth()\n"
                + "  if inh:isVisible() then visCount = visCount + 1 end\n"
                + "end\n"
                + "local reenterVal = reenterOv:getX()\n"
                + "local nw = nullBox:getWidth() == nil\n"
                + "local nv = nullBox:isVisible() == nil\n"
                + "local badSelfOk = pcall(function() return fin.getX('not-udata') end)\n"
                + "return s, aliveCount, inhSum, leafSum, boxSum, visCount, reenterVal, nw, nv, badSelfOk",
                "p5.lua", env));

        assertEquals(Boolean.TRUE, r[0], "Lua error: " + (r.length > 1 ? r[1] : ""));
        assertEquals(500.0 * (10.5 + 11.5 + 13.0 + 10.0), (Double) r[1], 1e-6);
        assertEquals(500.0, (Double) r[2], 1e-9);
        assertEquals(500.0 * 42.5, (Double) r[3], 1e-6);
        assertEquals(500.0 * 85.0, (Double) r[4], 1e-6);
        assertEquals(500.0 * 128.0, (Double) r[5], 1e-6);
        assertEquals(500.0, (Double) r[6], 1e-9);
        assertEquals(777.0, (Double) r[7], 1e-9);
        assertEquals(Boolean.TRUE, r[8]);
        assertEquals(Boolean.TRUE, r[9]);
        assertEquals(Boolean.FALSE, r[10]);
    }

    @Test
    void p6UiAndBackendFastPathDispatchAndFallback() throws Exception {
        J2SEPlatform platform = new J2SEPlatform();
        KahluaTable env = platform.newEnvironment();
        KahluaThread thread = new KahluaThread(platform, env);

        Object[] res = thread.pcall(LuaCompiler.loadstring(
                "local Base = {}; Base.__index = Base\n"
                + "function Base:render() self.renders = (self.renders or 0) + 1 end\n"
                + "function Base:fail() error('ui_fail') end\n"
                + "local Panel = setmetatable({}, Base); Panel.__index = Panel\n"
                + "local panel = setmetatable({ renders = 0 }, Panel)\n"
                + "local typeTbl = { tick = function(self) self.ticks = (self.ticks or 0) + 1 end }\n"
                + "local selfTbl = { ticks = 0 }\n"
                + "return panel, typeTbl, selfTbl",
                "p6.lua", env));
        assertEquals(Boolean.TRUE, res[0]);
        KahluaTable panel = (KahluaTable) res[1];
        KahluaTable typeTbl = (KahluaTable) res[2];
        KahluaTable selfTbl = (KahluaTable) res[3];

        assertTrue(UiFastPath.tryCallUiMethod(panel, "render"));
        assertTrue(UiFastPath.tryCallUiMethod(panel, "render"));
        assertEquals(2.0, panel.rawget("renders"));
        assertTrue(UiFastPath.tryCallUiMethod(panel, "absentCallback"));
        // Error inside Lua callback is caught and logged cleanly without throwing out of render().
        assertTrue(UiFastPath.tryCallUiMethod(panel, "fail"));

        assertTrue(UiFastPath.tryCallBackendVoid(typeTbl, "tick", selfTbl));
        assertEquals(1.0, selfTbl.rawget("ticks"));
        // Missing backend method returns false so caller falls back to stock typeTable.rawget().
        assertFalse(UiFastPath.tryCallBackendVoid(typeTbl, "missing", selfTbl));
    }

    @Test
    void p7BulkNativeWireCodecRoundTripsNestedTablesAndByteOrders() throws Exception {
        J2SEPlatform platform = new J2SEPlatform();
        platform.newEnvironment();

        KahluaTableImpl src = (KahluaTableImpl) platform.newTable();
        src.rawset("str", "hello_pz");
        src.rawset("num", 123.456);
        src.rawset("negzero", -0.0);
        src.rawset("flagT", Boolean.TRUE);
        src.rawset("flagF", Boolean.FALSE);
        src.rawset(1, (Object) 99.0);
        KahluaTableImpl child = (KahluaTableImpl) platform.newTable();
        child.rawset("k", "v");
        KahluaTableImpl grand = (KahluaTableImpl) platform.newTable();
        grand.rawset("deep", 42.0);
        child.rawset("grand", grand);
        src.rawset("child", child);

        for (boolean direct : new boolean[]{true, false}) {
            for (ByteOrder order : new ByteOrder[]{ByteOrder.BIG_ENDIAN, ByteOrder.LITTLE_ENDIAN}) {
                ByteBuffer bb = (direct ? ByteBuffer.allocateDirect(4096) : ByteBuffer.allocate(4096)).order(order);
                src.save(bb);
                int len = bb.position();
                bb.position(0).limit(len);

                KahluaTableImpl dst = (KahluaTableImpl) platform.newTable();
                dst.rawset("stale", "should_be_wiped");
                dst.load(bb, 25);

                assertEquals(len, bb.position());
                assertNull(dst.rawget("stale"));
                assertEquals("hello_pz", dst.rawget("str"));
                assertEquals(123.456, (Double) dst.rawget("num"), 1e-12);
                assertEquals(Double.doubleToRawLongBits(0.0), Double.doubleToRawLongBits((Double) dst.rawget("negzero")));
                assertEquals(Boolean.TRUE, dst.rawget("flagT"));
                assertEquals(Boolean.FALSE, dst.rawget("flagF"));
                assertEquals(99.0, (Double) dst.rawget(1), 1e-12);
                KahluaTable dstChild = (KahluaTable) dst.rawget("child");
                assertNotNull(dstChild);
                assertEquals("v", dstChild.rawget("k"));
                KahluaTable dstGrand = (KahluaTable) dstChild.rawget("grand");
                assertNotNull(dstGrand);
                assertEquals(42.0, (Double) dstGrand.rawget("deep"), 1e-12);
            }
        }
    }

    @Test
    void p7NativeTracesReportAccurateFrameDepthAndStack() throws Exception {
        J2SEPlatform platform = new J2SEPlatform();
        KahluaTable env = platform.newEnvironment();
        KahluaThread thread = new KahluaThread(platform, env);

        int[] observedTop = {-1};
        LuaCallFrame[][] observedStack = {null};
        JavaFunction probe = (LuaCallFrame frame, int nargs) -> {
            observedTop[0] = thread.getCurrentCoroutine().getCallframeTop();
            observedStack[0] = thread.getCurrentCoroutine().getCallframeStack();
            return 0;
        };
        env.rawset("probe", probe);

        Object[] r = thread.pcall(LuaCompiler.loadstring(
                "local function inner() probe() end\n"
                + "local function outer() inner() end\n"
                + "outer()",
                "p7trace.lua", env));
        assertEquals(Boolean.TRUE, r[0]);
        assertTrue(observedTop[0] >= 4, "expected chunk + outer + inner + probe, got " + observedTop[0]);
        assertNotNull(observedStack[0]);
        assertEquals(observedTop[0], observedStack[0].length);
        assertEquals(probe, observedStack[0][observedTop[0] - 1].javaFunction);
    }

    @Test
    void reviewRegressionsReentrancyPurityOverloadD7AndRawMethod() throws Exception {
        J2SEPlatform platform = new J2SEPlatform();
        KahluaTable env = platform.newEnvironment();
        KahluaThread thread = new KahluaThread(platform, env);
        LuaState st = LuaState.current();
        exposerFor(platform, env, P2Target.class, P5Final.class);

        // 1. P2 3-tier overload priority: Double (Pass 1) beats float (Pass 2)
        P2Target p2 = new P2Target();
        env.rawset("p2", p2);
        Object[] ovRes = thread.pcall(LuaCompiler.loadstring("return p2:tier(1.5)", "tier.lua", env));
        assertEquals(Boolean.TRUE, ovRes[0]);
        assertEquals("Double:1.5", ovRes[1]);

        // 2. P5 mutating PUTFIELD method returning NaN executes ONCE (not double-executed) + static leaf + explicit nil arity error
        P5Final fin = new P5Final();
        env.rawset("fin", fin);
        Object[] p5Res = thread.pcall(LuaCompiler.loadstring(
                "local nanv = fin:mutateAndNan()\n"
                + "local sc = 0\n"
                + "for i = 1, 300 do sc = sc + P5Final.staticClamp(i, 10, 20) end\n"
                + "local explicitNilOk = pcall(function() return fin:getX(nil) end)\n"
                + "return nanv ~= nanv, sc, explicitNilOk",
                "p5reg.lua", env));
        assertEquals(Boolean.TRUE, p5Res[0], "Lua error: " + (p5Res.length > 1 ? p5Res[1] : ""));
        assertEquals(1, fin.sideEffects, "mutating method must never double-execute on NaN");
        assertEquals(Boolean.TRUE, p5Res[1]);
        assertEquals(9.0 * 10.0 + 165.0 + 280.0 * 20.0, (Double) p5Res[2], 1e-6);
        assertEquals(Boolean.FALSE, p5Res[3], "explicit nil extra arg must still fail Kahlua arity check");

        // 3. P4 re-entrant triggerBatch with primitive Double + Java userdata args (must not corrupt ThreadLocal scratch!)
        Object[] evtSetup = thread.pcall(LuaCompiler.loadstring(
                "local out = {}\n"
                + "local inner = function(x) out[#out+1] = 'in:' .. tostring(x) end\n"
                + "local c1 = function(num, ud) out[#out+1] = 'c1:' .. num .. ':' .. ud:getX(); triggerInner() end\n"
                + "local c2 = function(num, ud) out[#out+1] = 'c2:' .. num .. ':' .. ud:getX() end\n"
                + "return out, c1, c2, inner",
                "p4reent.lua", env));
        assertEquals(Boolean.TRUE, evtSetup[0]);
        KahluaTable outTbl = (KahluaTable) evtSetup[1];
        LuaClosure c1 = (LuaClosure) evtSetup[2];
        LuaClosure c2 = (LuaClosure) evtSetup[3];
        LuaClosure inner = (LuaClosure) evtSetup[4];
        env.rawset("triggerInner", (JavaFunction) (f, n) -> {
            st.triggerBatch(List.of(inner), new Object[]{99.0}, null);
            return 0;
        });
        assertEquals(0, st.triggerBatch(List.of(c1, c2), new Object[]{7.0, fin}, null));
        assertEquals("c1:7:10.5", outTbl.rawget(1));
        assertEquals("in:99", outTbl.rawget(2));
        assertEquals("c2:7:10.5", outTbl.rawget(3));

        // 4. P6 LuaBackendClass rawget metatable walk (WITHOUT __index!)
        Object[] rawSetup = thread.pcall(LuaCompiler.loadstring(
                "local mt = { rawOnly = function(self) self.hit = (self.hit or 0) + 1 end }\n"
                + "local typeTbl = setmetatable({}, mt)\n"
                + "local selfTbl = { hit = 0 }\n"
                + "return typeTbl, selfTbl",
                "p6raw.lua", env));
        assertEquals(Boolean.TRUE, rawSetup[0]);
        KahluaTable typeTbl = (KahluaTable) rawSetup[1];
        KahluaTable selfTbl = (KahluaTable) rawSetup[2];
        assertTrue(UiFastPath.tryCallBackendVoid(typeTbl, "rawOnly", selfTbl));
        assertEquals(1.0, selfTbl.rawget("hit"));

        // 5. P7 D7 short_src formatting on long chunk names (matches LuaJIT ar.short_src truncation)
        String[] capturedTrace = {null};
        env.rawset("grabTrace", (JavaFunction) (f, n) -> {
            capturedTrace[0] = thread.getCurrentCoroutine().getCurrentStackTrace(0, 10, 0);
            return 0;
        });
        String longChunk = "very_long_prefix_dir/".repeat(4) + "leaf.lua";
        Object[] d7 = thread.pcall(LuaCompiler.loadstring("grabTrace()", longChunk, env));
        assertEquals(Boolean.TRUE, d7[0], "Lua error: " + (d7.length > 1 ? d7[1] : ""));
        assertNotNull(capturedTrace[0]);
        assertTrue(capturedTrace[0].contains("...") && capturedTrace[0].contains("leaf.lua:1"),
                "D7 short_src must truncate >59-char paths with '...': " + capturedTrace[0]);
    }

    // ---- Review-fix regressions ----

    public static class OverloadPick {
        public String pick(double a, String b) { return "double,String"; }
        public String pick(Object a, Object b) { return "Object,Object"; }
    }

    @Test
    void p2MultiOverloadWithNilArgKeepsStockChoiceAfterWarmup() throws Exception {
        J2SEPlatform platform = new J2SEPlatform();
        KahluaTable env = platform.newEnvironment();
        KahluaThread thread = new KahluaThread(platform, env);
        zombie.ui.UIManager.defaultthread = thread;
        exposerFor(platform, env, OverloadPick.class);
        env.rawset("o", new OverloadPick());
        // Early calls run stock (FastInvoker warmup); later ones the compiled path under AGENT=1.
        Object[] r = thread.pcall(LuaCompiler.loadstring(
                "local first = o:pick(1, nil)\n"
                + "for i = 1, 40 do local v = o:pick(1, nil); if v ~= first then return first, v end end\n"
                + "return first, first",
                "p2nil.lua", env));
        assertEquals(Boolean.TRUE, r[0], "Lua error: " + (r.length > 1 ? r[1] : ""));
        assertEquals(r[1], r[2], "fast path picked a different overload than stock");
    }

    @Test
    void p1StagedReturnsKeepTopOfStackOrder() throws Exception {
        J2SEPlatform platform = new J2SEPlatform();
        KahluaTable env = platform.newEnvironment();
        KahluaThread thread = new KahluaThread(platform, env);
        env.rawset("two", (JavaFunction) (frame, n) -> {
            frame.pushDouble(1);
            frame.pushDouble(2);
            return 1;
        });
        Object[] r = thread.pcall(LuaCompiler.loadstring("return two()", "p1ret.lua", env));
        assertEquals(Boolean.TRUE, r[0], "Lua error: " + (r.length > 1 ? r[1] : ""));
        assertEquals(2.0, (Double) r[1], 1e-12);
    }

    @Test
    void p4BatchSeesJavaSideCallbackMutation() throws Exception {
        J2SEPlatform platform = new J2SEPlatform();
        KahluaTable env = platform.newEnvironment();
        KahluaThread thread = new KahluaThread(platform, env);
        zombie.Lua.Event event = new zombie.Lua.Event("OnPzReviewTest", 0);
        if (!(event.callbacks instanceof EventFastPath.TrackedCallbacks)) {
            // Without the agent, install what the Tier-B Event.<init> hook would.
            java.lang.reflect.Field f = zombie.Lua.Event.class.getField("callbacks");
            f.setAccessible(true);
            f.set(event, EventFastPath.trackCallbacks(new java.util.ArrayList<>()));
        }
        env.rawset("clearAll", (JavaFunction) (frame, n) -> {
            event.callbacks.clear(); // like LuaEventManager / a Java mod, not Event$Remove
            return 0;
        });
        Object[] res = thread.pcall(LuaCompiler.loadstring(
                "local log = {}\n"
                + "return log, function() log[#log+1] = 'c1'; clearAll() end, function() log[#log+1] = 'c2' end",
                "p4mut.lua", env));
        assertEquals(Boolean.TRUE, res[0], "Lua error: " + (res.length > 1 ? res[1] : ""));
        KahluaTable log = (KahluaTable) res[1];
        event.callbacks.add((LuaClosure) res[2]);
        event.callbacks.add((LuaClosure) res[3]);

        assertTrue(EventFastPath.tryTrigger(event, env, new LuaCaller(new KahluaConverterManager()), new Object[0]));
        assertEquals("c1", log.rawget(1));
        assertNull(log.rawget(2), "c2 ran from a stale snapshot after callbacks.clear()");
    }

    @Test
    void p34LuaCallerBypassMatchesStockConverters() throws Exception {
        J2SEPlatform platform = new J2SEPlatform();
        KahluaTable env = platform.newEnvironment();
        KahluaThread thread = new KahluaThread(platform, env);
        Object[] res = thread.pcall(LuaCompiler.loadstring(
                "return function(x) return type(x) == 'number' and x == 5 end", "p34.lua", env));
        assertEquals(Boolean.TRUE, res[0]);
        Object fn = res[1];
        assertEquals(Boolean.TRUE, EventFastPath.tryProtectedCallBoolean1(thread, fn, 5));
        assertEquals(Boolean.TRUE, EventFastPath.tryProtectedCallBoolean1(thread, fn, (short) 5));
        assertEquals(Boolean.TRUE, EventFastPath.tryProtectedCallBoolean1(thread, fn, (char) 5));
        assertSame(EventFastPath.FALLBACK, EventFastPath.tryProtectedCallBoolean1(thread, fn, new int[]{5}));
    }

    @Test
    void p7HeapBufferWireCodecGrowsPastScratchWindow() throws Exception {
        J2SEPlatform platform = new J2SEPlatform();
        platform.newEnvironment();
        KahluaTableImpl src = (KahluaTableImpl) platform.newTable();
        for (int i = 0; i < 6000; i++) {
            src.rawset("key_" + i, "value_" + i);
        }
        ByteBuffer bb = ByteBuffer.allocate(4 << 20);
        src.save(bb);
        int len = bb.position();
        assertTrue(len > 65536, "table must exceed the 64KB scratch window, was " + len);

        bb.position(0); // remaining stays ~4MB: load must not need it all
        KahluaTableImpl dst = (KahluaTableImpl) platform.newTable();
        dst.load(bb, 25);
        assertEquals(len, bb.position());
        assertEquals("value_0", dst.rawget("key_0"));
        assertEquals("value_5999", dst.rawget("key_5999"));
    }

    @Test
    void upcallDispatchZeroAllocAndDirectFastInvoker() throws Exception {
        J2SEPlatform platform = new J2SEPlatform();
        KahluaTable env = platform.newEnvironment();
        KahluaThread thread = new KahluaThread(platform, env);
        zombie.ui.UIManager.defaultthread = thread;
        exposerFor(platform, env, P2Target.class);

        P2Target t = new P2Target();
        env.rawset("t", t);
        LuaClosure loop = LuaCompiler.loadstring(
                "local n = ...; local o = t; for i = 1, n do o:setPos(1, 2, 3) end",
                "upcall_alloc.lua", env);
        assertEquals(Boolean.TRUE, thread.pcall(loop, new Object[]{20_000.0})[0]);

        var tmx = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
        int iters = 50_000;
        long before = tmx.getCurrentThreadAllocatedBytes();
        Object[] res = thread.pcall(loop, new Object[]{(double) iters});
        long bytes = tmx.getCurrentThreadAllocatedBytes() - before;
        assertEquals(Boolean.TRUE, res[0]);
        assertEquals(1.0f, t.x);
        assertEquals(2.0f, t.y);
        assertEquals(3.0f, t.z);
        double bytesPerCall = (double) bytes / iters;
        assertTrue(bytesPerCall < 16.0,
                "Expected near-zero allocation per exposed Lua->Java upcall (direct FastInvoker + zero-alloc frame/stub), got "
                        + bytesPerCall + " B/call");
    }

    @Test
    void reentrantUpcallsWithPooledFramesPreserveOuterArgsAndReturns() throws Exception {
        J2SEPlatform platform = new J2SEPlatform();
        KahluaTable env = platform.newEnvironment();
        KahluaThread thread = new KahluaThread(platform, env);
        LuaClosure innerLua = LuaCompiler.loadstring(
                "local x, y, z, w = ...; return innerJava(x + 1, y + 2, z + 3, w + 4)",
                "reent_inner.lua", env);
        env.rawset("innerJava", (JavaFunction) (frame, n) -> {
            double a = (Double) frame.get(0);
            double b = (Double) frame.get(1);
            double c = (Double) frame.get(2);
            double d = (Double) frame.get(3);
            frame.push(a + b + c + d);
            return 1;
        });
        env.rawset("outerJava", (JavaFunction) (frame, n) -> {
            double a = (Double) frame.get(0);
            double b = (Double) frame.get(1);
            double c = (Double) frame.get(2);
            double d = (Double) frame.get(3);
            Object[] r = thread.pcall(innerLua, new Object[]{a * 10, b * 10, c * 10, d * 10});
            assertEquals(Boolean.TRUE, r[0]);
            // Outer frame's cached args must remain intact after re-entrant inner upcall
            assertEquals(a, (Double) frame.get(0));
            assertEquals(b, (Double) frame.get(1));
            assertEquals(c, (Double) frame.get(2));
            assertEquals(d, (Double) frame.get(3));
            frame.push((Double) r[1] + a + b + c + d);
            return 1;
        });
        Object[] res = thread.pcall(LuaCompiler.loadstring(
                "local s = 0; for i = 1, 50 do s = s + outerJava(1, 2, 3, 4) end; return s",
                "reent_driver.lua", env));
        assertEquals(Boolean.TRUE, res[0]);
        // inner = (10+1)+(20+2)+(30+3)+(40+4) = 110; outer = 110 + (1+2+3+4) = 120; 50 * 120 = 6000
        assertEquals(6000.0, (Double) res[1], 1e-9);
    }

    @Test
    void lazyWeakCacheSurvivesGcAndReleasesDeadUserdata() throws Exception {
        J2SEPlatform platform = new J2SEPlatform();
        KahluaTable env = platform.newEnvironment();
        KahluaThread thread = new KahluaThread(platform, env);
        exposerFor(platform, env, P2Target.class);

        P2Target keeper = new P2Target();
        env.rawset("keeper", keeper);
        env.rawset("makeTemp", (JavaFunction) (f, n) -> {
            f.push(new P2Target());
            return 1;
        });
        env.rawset("getKeeper", (JavaFunction) (f, n) -> {
            f.push(keeper);
            return 1;
        });
        Object[] res = thread.pcall(LuaCompiler.loadstring(
                "for i = 1, 2000 do local tmp = makeTemp() end\n"
                + "collectgarbage('collect')\n"
                + "collectgarbage('collect')\n"
                + "local same = (keeper == getKeeper())\n"
                + "local fresh = makeTemp()\n"
                + "fresh:setPos(7, 8, 9)\n"
                + "return same, fresh:fmt('ok', true, 7.0)",
                "weak_gc.lua", env));
        assertEquals(Boolean.TRUE, res[0], "Lua error: " + (res.length > 1 ? res[1] : ""));
        assertEquals(Boolean.TRUE, res[1], "surviving userdata must keep 1:1 identity across GC");
        assertEquals("ok:true:7", res[2]);
    }

    @Test
    void uiFastPathSkipsEmptyUpdateAndRunsNonEmpty() throws Exception {
        J2SEPlatform platform = new J2SEPlatform();
        KahluaTable env = platform.newEnvironment();
        KahluaThread thread = new KahluaThread(platform, env);
        Object[] res = thread.pcall(LuaCompiler.loadstring(
                "local hits = { n = 0 }\n"
                + "local Base = { update = function(self) end }; Base.__index = Base\n"
                + "local Empty = setmetatable({}, Base)\n"
                + "local Active = setmetatable({ update = function(self) hits.n = hits.n + 1 end }, Base)\n"
                + "return Empty, Active, hits, Base.update, function() hits.n = hits.n + 1 end",
                "ui_empty.lua", env));
        assertEquals(Boolean.TRUE, res[0]);
        KahluaTable empty = (KahluaTable) res[1];
        KahluaTable active = (KahluaTable) res[2];
        KahluaTable hits = (KahluaTable) res[3];
        for (int i = 0; i < 100; i++) {
            assertTrue(UiFastPath.tryCallUiMethod(empty, "update"));
            assertTrue(UiFastPath.tryCallUiMethod(active, "update"));
        }
        assertEquals(100.0, (Double) hits.rawget("n"), 1e-9);

        // Running an empty method has no effect either, so only the native status proves the skip.
        LuaState st = LuaState.current();
        int emptyRef = ((KahluaTableImpl) empty).ref;
        int activeRef = ((KahluaTableImpl) active).ref;
        st.lock.lock();
        try {
            MemorySegment l = st.L();
            int key = LuaJit.pzInternStrRef(l, "update");
            assertEquals(LuaJit.PZ_CALL_SKIPPED, LuaJit.pzCallMethodVoid(l, emptyRef, key, emptyRef));
            assertEquals(LuaJit.PZ_CALL_OK, LuaJit.pzCallMethodVoid(l, activeRef, key, activeRef));
        } finally {
            st.lock.unlock();
        }

        // A skipped callback must not end the batch or drop its neighbours (101 calls so far + 2 ticks).
        LuaClosure noop = (LuaClosure) res[4];
        LuaClosure tick = (LuaClosure) res[5];
        assertEquals(0, st.triggerBatch(List.of(noop, tick, noop, tick, noop), new Object[0], null));
        assertEquals(103.0, (Double) hits.rawget("n"), 1e-9);
    }

    public static class LeafSetterBase {
        public float x, y, z;
        public boolean visible;
        public int divCount;

        public void setX(float v) { this.x = v; }
        public void setXY(double a, double b) { this.x = (float) a; this.y = (float) b; }
        public void setPos(float a, float b, float c) { this.x = a; this.y = b; this.z = c; }
        public void setVisible(boolean v) { this.visible = v; }
        public void divZero(int d) {
            this.divCount++;
            this.x = (float) (100 / d);
        }
    }

    public static class LeafSetterOverride extends LeafSetterBase {
        public static int staticHits;
        public int overrideCalls;

        @Override
        public void setX(float v) {
            staticHits++; // PUTSTATIC makes this override non-leaf -> must deopt before executing!
            this.overrideCalls++;
            this.x = v * 2.0f;
        }
    }

    @Test
    void leafVoidSettersHandleJitLoopsOverridesAndExceptions() throws Exception {
        J2SEPlatform platform = new J2SEPlatform();
        KahluaTable env = platform.newEnvironment();
        KahluaThread thread = new KahluaThread(platform, env);
        exposerFor(platform, env, LeafSetterBase.class, LeafSetterOverride.class);

        LeafSetterBase base = new LeafSetterBase();
        LeafSetterOverride sub = new LeafSetterOverride();
        LeafSetterOverride.staticHits = 0;
        env.rawset("base", base);
        env.rawset("sub", sub);

        Object[] res = thread.pcall(LuaCompiler.loadstring(
                "for i = 1, 5000 do\n"
                + "  base:setX(i)\n"
                + "  base:setXY(i, i + 1)\n"
                + "  base:setPos(i, i + 1, i + 2)\n"
                + "  base:setVisible((i % 2) == 0)\n"
                + "end\n"
                + "for i = 1, 100 do\n"
                + "  sub:setX(21)\n"
                + "end\n"
                + "for i = 1, 5 do\n"
                + "  base:divZero(0)\n"
                + "end\n"
                + "return true",
                "leaf_void_setters.lua", env));
        assertEquals(Boolean.TRUE, res[0], "Lua error: " + (res.length > 1 ? res[1] : ""));
        assertEquals(5000.0f, base.x, 1e-3f);
        assertEquals(5001.0f, base.y, 1e-3f);
        assertEquals(5002.0f, base.z, 1e-3f);
        assertTrue(base.visible);
        assertEquals(42.0f, sub.x, 1e-3f);
        assertEquals(100, sub.overrideCalls, "non-leaf subclass override must execute exactly once per call (zero double-exec)");
        assertEquals(100, LeafSetterOverride.staticHits);
        assertEquals(5, base.divCount, "throwing void leaf setter must execute exactly once (no fallback re-execution)");
    }
}
