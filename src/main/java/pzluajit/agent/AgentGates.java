package pzluajit.agent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Pure pre-swap Safety Gate evaluator for the delivery agent.
 * Supports both live-swap (ClassSwapper) and classpath-baked shadow mode (AOT compatible):
 * when all indexed classes on the classpath already equal /shadow/*.class AND the stock game jar
 * on disk still matches /shadow.idx, returns {@link Mode#BAKED} without registering ClassSwapper.
 * Zero {@code pzluajit.vm}/{@code ffi} references.
 */
public final class AgentGates {
    private AgentGates() {
    }

    public enum Mode { STOCK, LIVE_SWAP, BAKED }

    public record Decision(Mode mode, String reason) {}

    public record Inputs(
            boolean enabled,
            List<String> jvmArgs,
            Map<String, String> shadowIndex,
            Function<String, byte[]> stockBytesLookup,
            Function<String, byte[]> shadowBytesLookup,
            Collection<String> loadedClassInternalNames,
            Function<String, byte[]> stockJarLookup) {
        public Inputs(
                boolean enabled,
                List<String> jvmArgs,
                Map<String, String> shadowIndex,
                Function<String, byte[]> stockBytesLookup,
                Function<String, byte[]> shadowBytesLookup,
                Collection<String> loadedClassInternalNames) {
            this(enabled, jvmArgs, shadowIndex, stockBytesLookup, shadowBytesLookup, loadedClassInternalNames, null);
        }
    }

    /** Evaluates safety gates and returns the operating mode plus optional abort reason. */
    public static Decision evaluate(Inputs in) {
        // 1. Kill switch
        if (!in.enabled()) {
            return new Decision(Mode.STOCK, "disabled by pz-luajit.properties");
        }
        Map<String, String> index = in.shadowIndex();
        // Check baked-shadow mode: every indexed classpath entry already equals the jar's /shadow/<name>.class
        if (index != null && !index.isEmpty()) {
            boolean allBaked = true;
            for (String cls : index.keySet()) {
                byte[] cp = in.stockBytesLookup().apply(cls + ".class");
                byte[] sh = in.shadowBytesLookup().apply(cls);
                if (cp == null || sh == null || sh.length == 0 || !Arrays.equals(cp, sh)) {
                    allBaked = false;
                    break;
                }
            }
            if (allBaked) {
                if (in.stockJarLookup() == null) {
                    return new Decision(Mode.STOCK, "baked shadow present but stock game jar lookup unavailable, game runs stock");
                }
                for (Map.Entry<String, String> e : index.entrySet()) {
                    byte[] stock = in.stockJarLookup().apply(e.getKey() + ".class");
                    if (stock == null) {
                        return new Decision(Mode.STOCK, "stock class missing from game jar while baked shadow present: " + e.getKey() + ", game runs stock");
                    }
                    if (!ShadowIndex.hash(stock).equals(e.getValue())) {
                        return new Decision(Mode.STOCK, "game jar changed while baked shadow present: " + e.getKey() + ", game runs stock");
                    }
                }
                // Baked mode skips ClassSwapper, so JDK 25 AOT flags are fully compatible.
                return new Decision(Mode.BAKED, null);
            }
        }
        // 2. Live-swap mode: AOT arguments conflict with classfile-transforming agents
        if (in.jvmArgs() != null) {
            for (String a : in.jvmArgs()) {
                if (a != null && (a.startsWith("-XX:AOTCache=") || a.startsWith("-XX:AOTCacheOutput=") || a.startsWith("-XX:AOTMode="))) {
                    return new Decision(Mode.STOCK, "AOT argument present (" + a + "), game runs stock");
                }
            }
        }
        // 3. Stock bytes must still match the SHA-256 hashes recorded in /shadow.idx,
        //    and every shadow class must be preloaded from the jar so swapping is all-or-nothing.
        if (index != null) {
            for (Map.Entry<String, String> e : index.entrySet()) {
                byte[] stock = in.stockBytesLookup().apply(e.getKey() + ".class");
                if (stock == null) {
                    return new Decision(Mode.STOCK, "stock class missing: " + e.getKey() + ", game runs stock");
                }
                if (!ShadowIndex.hash(stock).equals(e.getValue())) {
                    return new Decision(Mode.STOCK, "stock class changed: " + e.getKey() + ", game runs stock");
                }
                byte[] shadow = in.shadowBytesLookup().apply(e.getKey());
                if (shadow == null || shadow.length == 0) {
                    return new Decision(Mode.STOCK, "shadow class missing from jar: " + e.getKey() + ", game runs stock");
                }
            }
        }
        // 4. Shadow classes must not already be loaded before ClassSwapper registers
        List<String> early = new ArrayList<>();
        if (in.loadedClassInternalNames() != null && index != null) {
            for (String loaded : in.loadedClassInternalNames()) {
                if (index.containsKey(loaded)) {
                    early.add(loaded);
                }
            }
        }
        if (!early.isEmpty()) {
            return new Decision(Mode.STOCK, "loaded too early: " + early + ", game runs stock");
        }
        return new Decision(Mode.LIVE_SWAP, null);
    }

    /** Returns why the game must run stock, or null when every gate passes. */
    public static String abortReason(Inputs in) {
        return evaluate(in).reason();
    }
}
