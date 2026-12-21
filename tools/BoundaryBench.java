package pzluajit;

import se.krka.kahlua.converter.KahluaConverterManager;
import se.krka.kahlua.integration.expose.LuaJavaClassExposer;
import se.krka.kahlua.j2se.J2SEPlatform;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.luaj.compiler.LuaCompiler;
import se.krka.kahlua.vm.JavaFunction;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.KahluaTableIterator;
import se.krka.kahlua.vm.KahluaThread;
import se.krka.kahlua.vm.LuaCallFrame;
import se.krka.kahlua.vm.LuaClosure;
import zombie.Lua.KahluaNumberConverter;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Reusable LuaJIT <-> JVM boundary microbenchmark covering Priorities 1-7:
 * table rawget/rawset, KahluaThread.tableget, foreign-table tax, Lua->Java raw
 * JavaFunction & exposed method calls, and Java->Lua pcallVoid.
 */
public final class BoundaryBench {
    private static final int WARMUP_ITERS = 200_000;
    private static final int RUN_ITERS = 1_000_000;
    private static final int RUNS = 5;

    public static final class SampleEntity {
        public float x = 42.5f;
        public float y = 17.25f;

        public float getX() { return x; }
        public float getY() { return y; }
        public double add(double a, double b) { return a + b; }
        public double sum4(double a, double b, double c, double d) { return a + b + c + d; }
        public int overload(int a) { return a + 1; }
        public int overload(int a, int b) { return a + b; }
        public String overload(String s) { return s; }
    }

    private static final class DummyForeignTable implements KahluaTable {
        private final Map<Object, Object> m = new HashMap<>();
        @Override public void setMetatable(KahluaTable mt) {}
        @Override public KahluaTable getMetatable() { return null; }
        @Override public void rawset(Object k, Object v) { if (v == null) m.remove(k); else m.put(k, v); }
        @Override public Object rawget(Object k) { return m.get(k); }
        @Override public void rawset(int k, Object v) { rawset((double) k, v); }
        @Override public Object rawget(int k) { return rawget((double) k); }
        @Override public int len() { return m.size(); }
        @Override public int size() { return m.size(); }
        @Override public KahluaTableIterator iterator() { return null; }
        @Override public boolean isEmpty() { return m.isEmpty(); }
        @Override public void wipe() { m.clear(); }
        @Override public void save(ByteBuffer bb) {}
        @Override public void load(ByteBuffer bb, int v) {}
        @Override public void save(DataOutputStream dos) {}
        @Override public void load(DataInputStream dis, int v) {}
        @Override public String getString(String s) { return (String) m.get(s); }
    }

    private static volatile Object sink;

    private static void bench(String name, int iters, Runnable body) {
        for (int i = 0; i < WARMUP_ITERS / Math.max(1, RUN_ITERS / iters); i++) {
            body.run();
        }
        long[] times = new long[RUNS];
        for (int r = 0; r < RUNS; r++) {
            long t0 = System.nanoTime();
            for (int i = 0; i < iters; i++) {
                body.run();
            }
            times[r] = System.nanoTime() - t0;
        }
        Arrays.sort(times);
        double nsPerOp = (double) times[RUNS / 2] / iters;
        System.out.printf("%-42s %8.1f ns/op%n", name, nsPerOp);
    }

    private static void benchLuaLoop(String name, KahluaThread thread, KahluaTable env, String luaSrc, int iters) throws Exception {
        LuaClosure fn = LuaCompiler.loadstring(luaSrc, name + ".lua", env);
        // Warmup
        thread.pcall(fn, new Object[]{(double) (iters / 5)});
        long[] times = new long[RUNS];
        for (int r = 0; r < RUNS; r++) {
            long t0 = System.nanoTime();
            Object[] res = thread.pcall(fn, new Object[]{(double) iters});
            if (res[0] != Boolean.TRUE) {
                throw new RuntimeException(name + " failed: " + Arrays.toString(res));
            }
            times[r] = System.nanoTime() - t0;
        }
        Arrays.sort(times);
        double nsPerOp = (double) times[RUNS / 2] / iters;
        System.out.printf("%-42s %8.1f ns/op%n", name, nsPerOp);
    }

    public static void main(String[] args) throws Exception {
        J2SEPlatform platform = new J2SEPlatform();
        KahluaTable env = platform.newEnvironment();
        KahluaThread thread = new KahluaThread(platform, env);
        thread.debugOwnerThread = Thread.currentThread();

        KahluaConverterManager conv = new KahluaConverterManager();
        KahluaNumberConverter.install(conv);
        LuaJavaClassExposer exposer = new LuaJavaClassExposer(conv, platform, env) {
            @Override public boolean shouldExpose(Class<?> clazz) {
                return clazz == SampleEntity.class;
            }
        };
        exposer.exposeLikeJava(SampleEntity.class, env);

        // Setup tables for Priority 3 benchmarks
        KahluaTableImpl plain = (KahluaTableImpl) platform.newTable();
        plain.rawset("x", 123.0);
        plain.rawset("name", "IsoPlayer");
        plain.rawset(1, (Object) 99.0);
        KahluaTableImpl child = (KahluaTableImpl) platform.newTable();
        plain.rawset("sub", child);

        // 2-hop metatable chain (like ISPanel -> ISUIElement -> ISBaseObject)
        KahluaTableImpl base = (KahluaTableImpl) platform.newTable();
        LuaClosure renderFn = LuaCompiler.loadstring("local self = ...; return self", "render.lua", env);
        base.rawset("render", renderFn);
        base.rawset("__index", base);
        KahluaTableImpl mid = (KahluaTableImpl) platform.newTable();
        mid.rawset("__index", mid);
        mid.setMetatable(base);
        KahluaTableImpl panel = (KahluaTableImpl) platform.newTable();
        panel.setMetatable(mid);

        // Raw JavaFunctions for Priority 1 benchmarks
        JavaFunction jfAdd2 = (LuaCallFrame f, int n) -> {
            double a = (Double) f.get(0);
            double b = (Double) f.get(1);
            f.push(a + b);
            return 1;
        };
        JavaFunction jfVoid0 = (LuaCallFrame f, int n) -> 0;
        JavaFunction jfSum4 = (LuaCallFrame f, int n) -> {
            double a = (Double) f.get(0);
            double b = (Double) f.get(1);
            double c = (Double) f.get(2);
            double d = (Double) f.get(3);
            f.push(a + b + c + d);
            return 1;
        };
        env.rawset("jfVoid0", jfVoid0);
        env.rawset("jfAdd2", jfAdd2);
        env.rawset("jfSum4", jfSum4);
        env.rawset("entity", new SampleEntity());

        LuaClosure noop0 = LuaCompiler.loadstring("return", "noop0.lua", env);
        LuaClosure noop1 = LuaCompiler.loadstring("local a = ...; return", "noop1.lua", env);

        System.out.println("=== pz-luajit Boundary Benchmark (median of " + RUNS + " runs) ===");

        // Priority 3: Table access (before any Foreign Table enters the state)
        bench("P3 rawget(String) number hit", RUN_ITERS, () -> sink = plain.rawget("x"));
        bench("P3 rawget(String) string hit", RUN_ITERS, () -> sink = plain.rawget("name"));
        bench("P3 rawget(String) miss (no mt)", RUN_ITERS, () -> sink = plain.rawget("absent_key_xyz"));
        bench("P3 rawget(String) 2-hop mt hit", RUN_ITERS, () -> sink = panel.rawget("render"));
        bench("P3 rawget(int) array hit", RUN_ITERS, () -> sink = plain.rawget(1));
        bench("P3 rawget(String) table proxy (pre-ft)", RUN_ITERS, () -> sink = plain.rawget("sub"));
        bench("P3 thread.tableget 2-hop __index hit", RUN_ITERS / 2, () -> sink = thread.tableget(panel, "render"));
        bench("P3 thread.tableget 2-hop __index miss", RUN_ITERS / 2, () -> sink = thread.tableget(panel, "missing_cb"));

        // Introduce one Foreign Table (like PZNetKahluaTableImpl in multiplayer)
        DummyForeignTable ft = new DummyForeignTable();
        ft.rawset("k", 1.0);
        env.rawset("foreign_probe", ft);
        bench("P3 rawget(String) table proxy (post-ft)", RUN_ITERS, () -> sink = plain.rawget("sub"));

        // Priority 1: Lua -> Java crossings (raw JavaFunction & exposed methods)
        benchLuaLoop("P1 Lua->Java jfVoid0()", thread, env,
                "local n = ...; local f = jfVoid0; for i = 1, n do f() end", RUN_ITERS);
        benchLuaLoop("P1 Lua->Java jfAdd2(num, num)", thread, env,
                "local n = ...; local f = jfAdd2; local s = 0; for i = 1, n do s = f(s, 1) end; return s", RUN_ITERS);
        benchLuaLoop("P1 Lua->Java jfSum4(4 nums)", thread, env,
                "local n = ...; local f = jfSum4; local s = 0; for i = 1, n do s = f(s, 1, 2, 3) end; return s", RUN_ITERS);
        benchLuaLoop("P1+2 Lua->Java entity:getX()", thread, env,
                "local n = ...; local e = entity; local s = 0; for i = 1, n do s = s + e:getX() end; return s", RUN_ITERS / 2);
        benchLuaLoop("P1+2 Lua->Java entity:sum4(4 nums)", thread, env,
                "local n = ...; local e = entity; local s = 0; for i = 1, n do s = e:sum4(s, 1, 2, 3) end; return s", RUN_ITERS / 2);
        benchLuaLoop("P1+2 Lua->Java entity:overload(1, 2)", thread, env,
                "local n = ...; local e = entity; local s = 0; for i = 1, n do s = s + e:overload(1, 2) end; return s", RUN_ITERS / 2);

        // Priority 4 baseline: Java -> Lua pcallVoid
        Object[] emptyArgs = new Object[0];
        bench("P4 Java->Lua pcallvoid(noop0)", RUN_ITERS / 2, () -> thread.pcallvoid(noop0, emptyArgs));
        bench("P4 Java->Lua pcallvoid(noop1, table)", RUN_ITERS / 2, () -> thread.pcallvoid(noop1, panel));

        // rawset
        bench("P3 rawset(String, number)", RUN_ITERS, () -> plain.rawset("x", 456.0));
        bench("P3 rawset(int, number)", RUN_ITERS, () -> plain.rawset(1, (Object) 456.0));

        // Priority 7: TableWireCodec bulk save/load & call-stack introspection
        KahluaTableImpl wireTbl = (KahluaTableImpl) platform.newTable();
        for (int i = 0; i < 20; i++) {
            wireTbl.rawset("k" + i, (double) i);
            wireTbl.rawset("s" + i, "val_" + i);
        }
        KahluaTableImpl nested = (KahluaTableImpl) platform.newTable();
        for (int i = 0; i < 10; i++) {
            nested.rawset("n" + i, (double) (i * 3));
        }
        wireTbl.rawset("nested", nested);
        ByteBuffer wireBb = ByteBuffer.allocateDirect(16384);
        KahluaTableImpl wireDst = (KahluaTableImpl) platform.newTable();
        bench("P7 wire save (50-entry nested DirectBB)", 50_000, () -> {
            try {
                wireBb.clear();
                wireTbl.save(wireBb);
            } catch (Exception e) { throw new RuntimeException(e); }
        });
        wireBb.clear();
        wireTbl.save(wireBb);
        int wireLen = wireBb.position();
        bench("P7 wire load (50-entry nested DirectBB)", 50_000, () -> {
            try {
                wireBb.position(0).limit(wireLen);
                wireDst.load(wireBb, 25);
            } catch (Exception e) { throw new RuntimeException(e); }
        });

        JavaFunction jfFrameTop = (LuaCallFrame f, int n) ->
                f.push((double) thread.getCurrentCoroutine().getCallframeTop());
        JavaFunction jfFrameStack = (LuaCallFrame f, int n) -> {
            sink = thread.getCurrentCoroutine().getCallframeStack();
            return 0;
        };
        env.rawset("jfFrameTop", jfFrameTop);
        env.rawset("jfFrameStack", jfFrameStack);
        benchLuaLoop("P7 coroutine.getCallframeTop()", thread, env,
                "local n = ...; local function b() local r = jfFrameTop(); return r end; local function a() local r = b(); return r end; for i = 1, n do a() end",
                100_000);
        benchLuaLoop("P7 coroutine.getCallframeStack()", thread, env,
                "local n = ...; local function b() local r = jfFrameStack(); return r end; local function a() local r = b(); return r end; for i = 1, n do a() end",
                50_000);
    }
}
