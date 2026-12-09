package pzluajit;

import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.Optional;
import java.util.Properties;

/** Agent entry. Logs to ~/Zomboid/pz-luajit.log only; never touches stdout/stderr.
 *  Must not reference pzluajit.vm or pzluajit.ffi (loaded later via the verifier thread). */
public final class PreMain {
    static final Path LOG = Paths.get(System.getProperty("user.home"), "Zomboid", "pz-luajit.log");
    static final String[] SHADOWS = {
            "se/krka/kahlua/vm/KahluaThread", "se/krka/kahlua/vm/Coroutine",
            "se/krka/kahlua/vm/LuaCallFrame", "se/krka/kahlua/vm/LuaClosure",
            "se/krka/kahlua/vm/Prototype", "se/krka/kahlua/j2se/KahluaTableImpl",
            "se/krka/kahlua/j2se/J2SEPlatform", "se/krka/kahlua/luaj/compiler/LuaCompiler",
            "se/krka/kahlua/vm/KahluaThread$Entry",
    };

    public static synchronized void log(String msg) {
        try {
            if (LOG.getParent() != null) Files.createDirectories(LOG.getParent());
            try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(LOG, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND), true)) {
                w.println(msg);
            }
        } catch (Exception ignored) {
            // file-only logging; never stdout/stderr
        }
    }

    public static void premain(String args, java.lang.instrument.Instrumentation inst) {
        try {
            install(inst);
        } catch (Throwable t) {
            log("FAILED, game runs stock: " + t);
        }
    }

    static void install(java.lang.instrument.Instrumentation inst) {
        try {
            installInner(inst);
        } catch (Throwable t) {
            log("FAILED, game runs stock: " + t);
        }
    }

    private static void installInner(java.lang.instrument.Instrumentation inst) throws Exception {
        // 1. kill switch
        Path props = Paths.get(System.getProperty("user.home"), "Zomboid", "pz-luajit.properties");
        if (Files.exists(props)) {
            Properties p = new Properties();
            try {
                p.load(Files.newInputStream(props));
            } catch (Exception e) {
                log("pz-luajit.properties unreadable: " + e);
            }
            if ("false".equalsIgnoreCase(String.valueOf(p.getProperty("enabled")).trim())) {
                log("disabled by pz-luajit.properties");
                return;
            }
        }
        // 2. AOT arguments conflict with agents
        Optional<String[]> jvmArgs = ProcessHandle.current().info().arguments();
        if (jvmArgs.isPresent()) {
            for (String a : jvmArgs.get()) {
                if (a != null && (a.startsWith("-XX:AOTCache=") || a.startsWith("-XX:AOTCacheOutput="))) {
                    log("AOT argument present (" + a + "), game runs stock");
                    return;
                }
            }
        }
        // 3. stock bytes must still match the recorded hashes
        java.util.Map<String, String> index = pzluajit.agent.ShadowIndex.read();
        for (java.util.Map.Entry<String, String> e : index.entrySet()) {
            byte[] stock = readSystemResource(e.getKey() + ".class");
            if (stock == null) {
                log("stock class missing: " + e.getKey() + ", game runs stock");
                return;
            }
            if (!pzluajit.agent.ShadowIndex.hash(stock).equals(e.getValue())) {
                log("stock class changed: " + e.getKey() + ", game runs stock");
                return;
            }
        }
        // 4. listed too late?
        java.util.List<String> early = new java.util.ArrayList<>();
        for (Class<?> c : inst.getAllLoadedClasses()) {
            String n = c.getName().replace('.', '/');
            for (String s : SHADOWS) {
                if (s.equals(n)) {
                    early.add(n);
                }
            }
        }
        if (!early.isEmpty()) {
            log("loaded too early: " + early + ", game runs stock");
            return;
        }
        // 5/6. swap at load time
        inst.addTransformer(new pzluajit.agent.ClassSwapper(index), false);
        log("registered: " + SHADOWS.length + " classes");
        // 7. verify once the VM core is really loaded
        Thread t = new Thread(() -> verifyLater(inst), "pz-luajit-verifier");
        t.setDaemon(true);
        t.start();
    }

    private static byte[] readSystemResource(String name) {
        try (java.io.InputStream in = ClassLoader.getSystemResourceAsStream(name)) {
            return in == null ? null : in.readAllBytes();
        } catch (Exception e) {
            return null;
        }
    }

    private static void verifyLater(java.lang.instrument.Instrumentation inst) {
        try {
            long deadline = System.currentTimeMillis() + 600_000L;
            boolean found = false;
            while (System.currentTimeMillis() < deadline) {
                for (Class<?> c : inst.getAllLoadedClasses()) {
                    if ("se.krka.kahlua.vm.KahluaThread".equals(c.getName())) {
                        found = true;
                        break;
                    }
                }
                if (found) break;
                Thread.sleep(500);
            }
            if (!found) {
                log("verifier: KahluaThread never loaded, swap never verified");
                return;
            }
            Class.forName("pzluajit.agent.Verifier")
                    .getMethod("run", java.lang.instrument.Instrumentation.class)
                    .invoke(null, inst);
        } catch (Throwable t) {
            log("verifier failed: " + t + (t.getCause() != null ? " caused by: " + t.getCause() : ""));
            Runtime.getRuntime().halt(70);
        }
    }

    private PreMain() {
    }
}
