package pzluajit;

import pzluajit.agent.AgentConfig;
import pzluajit.agent.AgentGates;
import pzluajit.agent.AgentLog;
import pzluajit.agent.ClassSwapper;
import pzluajit.agent.ShadowIndex;

import java.lang.instrument.Instrumentation;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Agent entry. Logs to ~/Zomboid/pz-luajit.log only; never touches stdout/stderr.
 *  Must not reference pzluajit.vm or pzluajit.ffi (loaded later via the verifier thread). */
public final class PreMain {

    public static void log(String msg) {
        AgentLog.log(msg);
    }

    public static void premain(String args, Instrumentation inst) {
        try {
            install(inst);
        } catch (Throwable t) {
            log("FAILED, game runs stock: " + t);
        }
    }

    static void install(Instrumentation inst) {
        try {
            installInner(inst);
        } catch (Throwable t) {
            log("FAILED, game runs stock: " + t);
            mark(false, "FAILED: " + t);
        }
    }

    /** pzluajit.active=1 once the swap is registered, 0 plus pzluajit.reason when the game runs stock (read by PZ Butter). */
    static void mark(boolean active, String reason) {
        System.setProperty("pzluajit.active", active ? "1" : "0");
        if (reason != null) System.setProperty("pzluajit.reason", reason);
    }

    private static void installInner(Instrumentation inst) throws Exception {
        AgentConfig config = AgentConfig.loadDefault();
        List<String> jvmArgs = ProcessHandle.current().info().arguments()
                .map(Arrays::asList)
                .orElse(Collections.emptyList());
        Map<String, String> index = config.enabled() ? ShadowIndex.read() : Collections.emptyMap();
        List<String> loaded = new ArrayList<>();
        for (Class<?> c : inst.getAllLoadedClasses()) {
            loaded.add(c.getName().replace('.', '/'));
        }
        AgentGates.Decision decision = AgentGates.evaluate(new AgentGates.Inputs(
                config.enabled(), jvmArgs, index, PreMain::readSystemResource, loaded));
        if (decision instanceof AgentGates.Decision.Abort abort) {
            log(abort.reason());
            mark(false, abort.reason());
            return;
        }
        int count = ((AgentGates.Decision.Allow) decision).shadowCount();
        inst.addTransformer(new ClassSwapper(index), false);
        log("registered: " + count + " classes");
        mark(true, null);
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
                log("verifier: KahluaThread never loaded, swap never verified");
                return;
            }
            Class.forName("pzluajit.agent.Verifier")
                    .getMethod("run", Instrumentation.class)
                    .invoke(null, inst);
        } catch (Throwable t) {
            log("verifier failed: " + t + (t.getCause() != null ? " caused by: " + t.getCause() : ""));
            Runtime.getRuntime().halt(70);
        }
    }

    private PreMain() {
    }
}
