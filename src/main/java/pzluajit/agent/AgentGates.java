package pzluajit.agent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Pure pre-swap Safety Gate evaluator for the delivery agent.
 * Takes immutable JVM/classpath inputs and returns the abort reason, or null to allow the swap,
 * keeping safety-gate logic fast and testable in-process without spawning child JVMs.
 * Zero {@code pzluajit.vm}/{@code ffi} references.
 */
public final class AgentGates {
    private AgentGates() {
    }

    public record Inputs(
            boolean enabled,
            List<String> jvmArgs,
            Map<String, String> shadowIndex,
            Function<String, byte[]> stockBytesLookup,
            Function<String, byte[]> shadowBytesLookup,
            Collection<String> loadedClassInternalNames) {
    }

    /** Returns why the game must run stock, or null when every gate passes. */
    public static String abortReason(Inputs in) {
        // 1. Kill switch
        if (!in.enabled()) {
            return "disabled by pz-luajit.properties";
        }
        // 2. AOT arguments conflict with classfile-transforming agents
        if (in.jvmArgs() != null) {
            for (String a : in.jvmArgs()) {
                if (a != null && (a.startsWith("-XX:AOTCache=") || a.startsWith("-XX:AOTCacheOutput="))) {
                    return "AOT argument present (" + a + "), game runs stock";
                }
            }
        }
        // 3. Stock bytes must still match the SHA-256 hashes recorded in /shadow.idx,
        //    and every shadow class must be preloaded from the jar so swapping is all-or-nothing.
        Map<String, String> index = in.shadowIndex();
        for (Map.Entry<String, String> e : index.entrySet()) {
            byte[] stock = in.stockBytesLookup().apply(e.getKey() + ".class");
            if (stock == null) {
                return "stock class missing: " + e.getKey() + ", game runs stock";
            }
            if (!ShadowIndex.hash(stock).equals(e.getValue())) {
                return "stock class changed: " + e.getKey() + ", game runs stock";
            }
            byte[] shadow = in.shadowBytesLookup().apply(e.getKey());
            if (shadow == null || shadow.length == 0) {
                return "shadow class missing from jar: " + e.getKey() + ", game runs stock";
            }
        }
        // 4. Shadow classes must not already be loaded before ClassSwapper registers
        List<String> early = new ArrayList<>();
        if (in.loadedClassInternalNames() != null) {
            for (String loaded : in.loadedClassInternalNames()) {
                if (index.containsKey(loaded)) {
                    early.add(loaded);
                }
            }
        }
        if (!early.isEmpty()) {
            return "loaded too early: " + early + ", game runs stock";
        }
        return null;
    }
}
