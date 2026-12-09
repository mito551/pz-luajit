package pzluajit.agent;

import java.lang.instrument.ClassFileTransformer;

import pzluajit.PreMain;
import java.security.ProtectionDomain;
import java.util.Map;

/** Swaps the 9 Kahlua shadow classes at load time. Never loads a class; never touches stdout. */
public final class ClassSwapper implements ClassFileTransformer {
    private final Map<String, String> index;

    public ClassSwapper(Map<String, String> index) {
        this.index = index;
    }

    @Override
    public byte[] transform(ClassLoader loader, String name, Class<?> classBeingRedefined,
                            ProtectionDomain pd, byte[] original) {
        try {
            if (classBeingRedefined != null) return null;
            boolean systemLoader = loader == null || loader == ClassLoader.getSystemClassLoader();
            if (!systemLoader || name == null || !index.containsKey(name)) return null;
            byte[] bytes = ShadowIndex.stored(name);
            if (bytes == null) {
                PreMain.log("missing in jar, left stock: " + name);
                return null;
            }
            PreMain.log("swapped " + name);
            return bytes;
        } catch (Throwable t) {
            PreMain.log("swap failed, left stock: " + name + " (" + t + ")");
            return null;
        }
    }
}
