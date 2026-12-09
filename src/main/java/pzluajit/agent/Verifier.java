package pzluajit.agent;

import java.lang.instrument.Instrumentation;

import pzluajit.PreMain;

/** Post-load verification: the 7 non-stock-shape shadows must carry PZLUAJIT and the
 *  swapped platform must build a swapped table. Runs on the verifier thread, after the swap. */
public final class Verifier {
    private static final String[] NON_STOCK_SHAPE = {
            "se.krka.kahlua.vm.KahluaThread", "se.krka.kahlua.vm.Coroutine",
            "se.krka.kahlua.vm.LuaCallFrame", "se.krka.kahlua.vm.LuaClosure",
            "se.krka.kahlua.vm.Prototype", "se.krka.kahlua.j2se.KahluaTableImpl",
            "se.krka.kahlua.luaj.compiler.LuaCompiler",
    };

    public static void run(Instrumentation inst) {
        try {
            for (String name : NON_STOCK_SHAPE) {
                Class<?> c = Class.forName(name);
                try {
                    c.getField("PZLUAJIT");
                } catch (NoSuchFieldException e) {
                    PreMain.log("verifier: " + name + " is not swapped (no PZLUAJIT)");
                    Runtime.getRuntime().halt(70);
                }
            }
            Class<?> platformClass = Class.forName("se.krka.kahlua.j2se.J2SEPlatform");
            Object platform = platformClass.getConstructor().newInstance();
            // newEnvironment() is self-contained: it creates the LuaState it needs.
            // newTable() depends on LuaState.current(), which may be null at verify time.
            Object table = platformClass.getMethod("newEnvironment").invoke(platform);
            if (table == null) {
                PreMain.log("verifier: newTable() returned null");
                Runtime.getRuntime().halt(70);
            }
            try {
                table.getClass().getField("PZLUAJIT");
            } catch (NoSuchFieldException e) {
                PreMain.log("verifier: newTable() did not produce a swapped KahluaTableImpl");
                Runtime.getRuntime().halt(70);
            }
            String version = readVersion();
            PreMain.log("active: 9 classes, LuaJIT " + version);
        } catch (Throwable t) {
            PreMain.log("verifier: " + t + (t.getCause() != null ? " caused by: " + t.getCause() : ""));
            Runtime.getRuntime().halt(70);
        }
    }

    private static String readVersion() {
        Class<?> s = null;
        java.lang.reflect.Method create = null;
        java.lang.reflect.Method raw = null;
        try {
            s = Class.forName("pzluajit.vm.LuaState");
            create = s.getMethod("create");
            Object state = create.invoke(null);
            try {
                raw = s.getMethod("doStringRaw", String.class, byte[].class);
                byte[][] r = (byte[][]) raw.invoke(state, "v", "return jit.version".getBytes("UTF-8"));
                return r.length > 0 && r[0] != null ? new String(r[0], "UTF-8") : "unknown";
            } finally {
                s.getMethod("close").invoke(state);
            }
        } catch (Throwable t) {
            PreMain.log("verifier: version read failed: " + t);
            return "unknown";
        }
    }

    private Verifier() {
    }
}
