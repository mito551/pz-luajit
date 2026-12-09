package pzluajit.agent;

import java.io.InputStream;
import java.security.MessageDigest;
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
            for (String line : new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\n")) {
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

    public static String hash(byte[] bytes) throws Exception {
        StringBuilder sb = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(bytes)) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }
}
