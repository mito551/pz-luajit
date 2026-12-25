package pzluajit;

import pzluajit.agent.AgentConfig;
import pzluajit.agent.AgentGates;
import pzluajit.agent.AgentLog;
import pzluajit.agent.ClassSwapper;
import pzluajit.agent.ShadowIndex;

import java.lang.instrument.Instrumentation;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Agent entry. Logs to ~/Zomboid/pz-luajit.log only; never touches stdout/stderr.
 *  Must not reference pzluajit.vm or pzluajit.ffi (loaded later via the verifier thread). */
public final class PreMain {

    public static void premain(String args, Instrumentation inst) {
        try {
            install(inst);
        } catch (Throwable t) {
            AgentLog.log("FAILED, game runs stock: " + t);
            mark(false, "FAILED: " + t);
        }
    }

    /** pzluajit.active=1 once the swap is registered, 0 plus pzluajit.reason when the game runs stock (read by PZ Butter). */
    static void mark(boolean active, String reason) {
        System.setProperty("pzluajit.active", active ? "1" : "0");
        if (reason != null) System.setProperty("pzluajit.reason", reason);
    }

    private static void install(Instrumentation inst) throws Exception {
        System.setProperty("pzluajit.bakedCapable", "1");
        AgentConfig config = AgentConfig.loadDefault();
        if (!BuildKind.DEV && (config.profile() || config.statsEnabled() || Boolean.getBoolean("pzluajit.profile"))) {
            AgentLog.log("profile and stats do nothing here: they need the developer build (scripts/build.sh --dev)");
        }
        List<String> jvmArgs = collectJvmArgs();
        Map<String, String> index = config.enabled() ? ShadowIndex.read() : Collections.emptyMap();
        Map<String, byte[]> shadowBytes = config.enabled() ? ShadowIndex.loadAll(index) : Collections.emptyMap();
        List<String> loaded = new ArrayList<>();
        for (Class<?> c : inst.getAllLoadedClasses()) {
            loaded.add(c.getName().replace('.', '/'));
        }
        AgentGates.Decision decision = AgentGates.evaluate(new AgentGates.Inputs(
                config.enabled(), jvmArgs, index, PreMain::readSystemResource, shadowBytes::get, loaded, ShadowIndex.stockJarLookup()));
        if (decision.mode() == AgentGates.Mode.STOCK) {
            AgentLog.log(decision.reason());
            mark(false, decision.reason());
            System.setProperty("pzluajit.mode", "stock");
            return;
        }
        if (decision.mode() == AgentGates.Mode.BAKED) {
            AgentLog.log("baked: " + index.size() + " classes served from classpath (AOT compatible)");
            System.setProperty("pzluajit.mode", "baked");
        } else {
            inst.addTransformer(new ClassSwapper(shadowBytes), false);
            AgentLog.log("registered: " + index.size() + " classes");
            System.setProperty("pzluajit.mode", "live");
        }
        mark(true, null);
        Thread t = new Thread(() -> verifyLater(inst), "pz-luajit-verifier");
        t.setDaemon(true);
        t.start();
    }

    /** Collects JVM input arguments (including launcher JSON vmArgs) plus OS argv. */
    static List<String> collectJvmArgs() {
        Set<String> all = new LinkedHashSet<>();
        try {
            all.addAll(ManagementFactory.getRuntimeMXBean().getInputArguments());
        } catch (Throwable ignored) {
            // fallback to ProcessHandle if java.management is unavailable
        }
        ProcessHandle.current().info().arguments().ifPresent(a -> all.addAll(Arrays.asList(a)));
        return new ArrayList<>(all);
    }

    private static byte[] readSystemResource(String name) {
        try (java.io.InputStream in = ClassLoader.getSystemResourceAsStream(name)) {
            return in == null ? null : in.readAllBytes();
        } catch (Exception e) {
            return null;
        }
    }

    private static void verifyLater(Instrumentation inst) {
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
                AgentLog.log("verifier: KahluaThread never loaded, swap never verified");
                return;
            }
            Class.forName("pzluajit.agent.Verifier")
                    .getMethod("run", Instrumentation.class)
                    .invoke(null, inst);
        } catch (Throwable t) {
            AgentLog.log("verifier failed: " + t + (t.getCause() != null ? " caused by: " + t.getCause() : ""));
            Runtime.getRuntime().halt(70);
        }
    }

    private PreMain() {
    }
}
