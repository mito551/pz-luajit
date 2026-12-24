package pzluajit.agent;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

/** Reads /shadow.idx (lines: <internal name> <SHA-256 of the stock class bytes>). */
public final class ShadowIndex {
    private ShadowIndex() {
    }

    public static Map<String, String> read() throws Exception {
        Map<String, String> index = new LinkedHashMap<>();
        try (InputStream in = ShadowIndex.class.getResourceAsStream("/shadow.idx")) {
            if (in == null) {
                throw new IllegalStateException("pz-luajit: shadow.idx missing from agent jar");
            }
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
                String t = line.trim();
                if (t.isEmpty()) continue;
                int sp = t.indexOf(' ');
                if (sp <= 0) throw new IllegalStateException("pz-luajit: bad shadow.idx line: " + t);
                index.put(t.substring(0, sp), t.substring(sp + 1).trim());
            }
        }
        return index;
    }

    public static byte[] stored(String internalName) {
        try (InputStream in = ShadowIndex.class.getResourceAsStream("/shadow/" + internalName + ".class")) {
            return in == null ? null : in.readAllBytes();
        } catch (Exception e) {
            return null;
        }
    }

    /** Pre-loads all shadow class bytecodes present in the agent jar for the indexed names. */
    public static Map<String, byte[]> loadAll(Map<String, String> index) {
        Map<String, byte[]> loaded = new LinkedHashMap<>(index.size());
        for (String name : index.keySet()) {
            byte[] bytes = stored(name);
            if (bytes != null) {
                loaded.put(name, bytes);
            }
        }
        return loaded;
    }

    public static String hash(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError("SHA-256 missing from JCA", e);
        }
    }

    /**
     * Reads raw class bytes directly from the stock projectzomboid.jar on disk (bypassing the classpath
     * so a woven/unified jar ahead of it does not mask stock-hash verification in baked-shadow mode).
     */
    public static java.util.function.Function<String, byte[]> stockJarLookup() {
        String prop = System.getProperty("pzluajit.stockJar");
        if (prop == null || prop.isBlank()) prop = System.getProperty("pz.game.jar");
        java.nio.file.Path jarPath = (prop != null && !prop.isBlank())
                ? java.nio.file.Path.of(prop)
                : java.nio.file.Path.of("projectzomboid.jar");
        return stockJarLookup(jarPath);
    }

    public static java.util.function.Function<String, byte[]> stockJarLookup(java.nio.file.Path jarPath) {
        if (jarPath == null || !java.nio.file.Files.isRegularFile(jarPath)) return name -> null;
        return entryName -> {
            try (var zf = new java.util.zip.ZipFile(jarPath.toFile())) {
                var e = zf.getEntry(entryName);
                if (e == null) return null;
                try (InputStream in = zf.getInputStream(e)) { return in.readAllBytes(); }
            } catch (Exception ex) {
                return null;
            }
        };
    }
}
