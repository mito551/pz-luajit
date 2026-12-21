package pzluajit.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import java.util.Map;

/**
 * Swaps the preloaded Kahlua shadow classes at load time. Every shadow class's bytecode is
 * validated and loaded into memory by the Safety Gate before registration, so no per-class
 * I/O failure can leave the VM half-swapped. Never loads a class; never touches stdout.
 */
public final class ClassSwapper implements ClassFileTransformer {
    private final Map<String, byte[]> shadowBytes;

    public ClassSwapper(Map<String, byte[]> shadowBytes) {
        this.shadowBytes = Map.copyOf(shadowBytes);
    }

    @Override
    public byte[] transform(ClassLoader loader, String name, Class<?> classBeingRedefined,
                            ProtectionDomain pd, byte[] original) {
        if (classBeingRedefined != null) return null;
        boolean systemLoader = loader == null || loader == ClassLoader.getSystemClassLoader();
        if (!systemLoader || name == null) return null;
        byte[] bytes = shadowBytes.get(name);
        if (bytes != null) {
            AgentLog.log("swapped " + name);
            return bytes;
        }
        return TierBTransformer.transformIfTarget(name, original);
    }
}
