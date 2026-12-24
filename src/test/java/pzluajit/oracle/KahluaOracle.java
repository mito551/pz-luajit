package pzluajit.oracle;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Stock Kahlua in a child-first loader over the stripped game classes, as a test oracle.
 * se.krka.* / org.luaj.* load from build/game-classes (stock bytes); everything else
 * parent-first, so zombie.* helpers (GameWindow) resolve normally.
 */
public final class KahluaOracle {
    private static final URLClassLoader LOADER = buildLoader();

    private KahluaOracle() {}

    private static URLClassLoader buildLoader() {
        try {
            // Anchor on this class's own location: test.sh runs with cwd = $PZ_GAME,
            // so a cwd-relative "build/game-classes" would silently miss and fall back
            // to the parent loader, which has the shadow classes.
            Path classesDir = Paths.get(KahluaOracle.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            URL dir = classesDir.getParent().resolve("game-classes").toUri().toURL();
            return new URLClassLoader(new URL[]{dir}, KahluaOracle.class.getClassLoader()) {
                @Override
                protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                    if (name.startsWith("se.krka.") || name.startsWith("org.luaj.")) {
                        synchronized (getClassLoadingLock(name)) {
                            Class<?> c = findLoadedClass(name);
                            if (c == null) {
                                try {
                                    c = findClass(name);
                                } catch (ClassNotFoundException e) {
                                    c = super.loadClass(name, false);
                                }
                            }
                            if (resolve) resolveClass(c);
                            return c;
                        }
                    }
                    return super.loadClass(name, resolve);
                }
            };
        } catch (Exception e) {
            throw new RuntimeException("pz-luajit: oracle loader failed", e);
        }
    }

    /** Reflective access to a stock class. */
    public static Class<?> stock(String className) throws Exception {
        return LOADER.loadClass(className);
    }

    /** Compile and pcall a chunk on stock Kahlua; returns the raw result array. */
    public static Object[] run(String lua) throws Exception {
        Class<?> platformClass = stock("se.krka.kahlua.j2se.J2SEPlatform");
        Object platform = platformClass.getConstructor().newInstance();
        Object env = platformClass.getMethod("newEnvironment").invoke(platform);
        Object closure = stock("se.krka.kahlua.luaj.compiler.LuaCompiler")
                .getMethod("loadstring", String.class, String.class, stock("se.krka.kahlua.vm.KahluaTable"))
                .invoke(null, lua, "chunk", env);
        Object thread = stock("se.krka.kahlua.vm.KahluaThread")
                .getConstructor(stock("se.krka.kahlua.vm.Platform"), stock("se.krka.kahlua.vm.KahluaTable"))
                .newInstance(platform, env);
        Field owner = thread.getClass().getField("debugOwnerThread");
        owner.set(thread, Thread.currentThread());
        Method pcall = thread.getClass().getMethod("pcall", Object.class, Object[].class);
        return (Object[]) pcall.invoke(thread, closure, new Object[0]);
    }

    /** Run a stock pcall of the chunk (null: of nil) and return the stock errorCount delta. */
    public static int pcallErrorCountDelta(String lua) throws Exception {
        Class<?> platformClass = stock("se.krka.kahlua.j2se.J2SEPlatform");
        Object platform = platformClass.getConstructor().newInstance();
        Object env = platformClass.getMethod("newEnvironment").invoke(platform);
        Object closure = lua == null ? null : stock("se.krka.kahlua.luaj.compiler.LuaCompiler")
                .getMethod("loadstring", String.class, String.class, stock("se.krka.kahlua.vm.KahluaTable"))
                .invoke(null, lua, "e.lua", env);
        Object thread = stock("se.krka.kahlua.vm.KahluaThread")
                .getConstructor(stock("se.krka.kahlua.vm.Platform"), stock("se.krka.kahlua.vm.KahluaTable"))
                .newInstance(platform, env);
        thread.getClass().getField("debugOwnerThread").set(thread, Thread.currentThread());
        Field ec = thread.getClass().getDeclaredField("errorCount");
        ec.setAccessible(true);
        int before = ec.getInt(null);
        Method pcall = thread.getClass().getMethod("pcall", Object.class, Object[].class);
        pcall.invoke(thread, closure, new Object[0]);
        return ec.getInt(null) - before;
    }

    /** Normalise: Double/Boolean/String/null as-is, anything else as "<kahluaType>". */
    public static Object[] normalised(Object[] raw) throws Exception {
        Method type = stock("se.krka.kahlua.vm.KahluaUtil").getMethod("type", Object.class);
        Object[] out = new Object[raw.length];
        for (int i = 0; i < raw.length; i++) {
            Object v = raw[i];
            out[i] = (v instanceof Double || v instanceof Boolean || v instanceof String || v == null) ? v
                    : "<" + type.invoke(null, v) + ">";
        }
        return out;
    }
}
