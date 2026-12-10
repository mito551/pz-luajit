package pzluajit.agent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Pure pre-swap Safety Gate evaluator for the delivery agent.
 * Takes immutable JVM/classpath inputs and returns {@link Decision.Allow} or {@link Decision.Abort},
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
            Collection<String> loadedClassInternalNames) {
    }

    public sealed interface Decision permits Decision.Allow, Decision.Abort {
        record Allow(int shadowCount) implements Decision {
        }

        record Abort(String reason) implements Decision {
        }
    }

    public static Decision evaluate(Inputs in) throws Exception {
        // 1. Kill switch
        if (!in.enabled()) {
            return new Decision.Abort("disabled by pz-luajit.properties");
        }
        // 2. AOT arguments conflict with classfile-transforming agents
        if (in.jvmArgs() != null) {
            for (String a : in.jvmArgs()) {
                if (a != null && (a.startsWith("-XX:AOTCache=") || a.startsWith("-XX:AOTCacheOutput="))) {
                    return new Decision.Abort("AOT argument present (" + a + "), game runs stock");
                }
            }
        }
        // 3. Stock bytes must still match the SHA-256 hashes recorded in /shadow.idx
        Map<String, String> index = in.shadowIndex();
        for (Map.Entry<String, String> e : index.entrySet()) {
            byte[] stock = in.stockBytesLookup().apply(e.getKey() + ".class");
            if (stock == null) {
                return new Decision.Abort("stock class missing: " + e.getKey() + ", game runs stock");
            }
            if (!ShadowIndex.hash(stock).equals(e.getValue())) {
                return new Decision.Abort("stock class changed: " + e.getKey() + ", game runs stock");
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
            return new Decision.Abort("loaded too early: " + early + ", game runs stock");
        }
        return new Decision.Allow(index.size());
    }
}
