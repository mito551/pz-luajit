package pzluajit.vm;

import se.krka.kahlua.vm.ChunkOrigin;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-state registry mapping loaded chunk names (without leading {@code '@'}) to the
 * {@link ChunkOrigin} they were loaded with (Build 42.23 mod attribution).
 */
final class ChunkOrigins {
    private final ConcurrentHashMap<String, ChunkOrigin> origins = new ConcurrentHashMap<>();

    ChunkOrigin originOf(String chunkName) {
        return chunkName == null ? null : origins.get(chunkName);
    }

    /**
     * Registers origin under the chunk name and returns the name to load with. Short names
     * collide across mods, so a different origin on a taken name falls back to its full path
     * or a disambiguated key; omitted chunk names (e.g. Lua {@code loadstring(src)}) still
     * carry the caller's origin.
     */
    String register(String chunkName, ChunkOrigin origin) {
        if (origin == null || origin.equals(ChunkOrigin.NONE)) {
            return chunkName;
        }
        String key = chunkName;
        if (key == null) {
            key = origin.filename() != null ? origin.filename()
                    : (origin.file() != null ? origin.file() : "stdin");
        }
        ChunkOrigin prev = origins.putIfAbsent(key, origin);
        if (prev == null || prev.equals(origin)) {
            return key;
        }
        String alt = origin.filename();
        if (alt != null && !alt.equals(key)) {
            ChunkOrigin prevAlt = origins.putIfAbsent(alt, origin);
            if (prevAlt == null || prevAlt.equals(origin)) {
                return alt;
            }
        }
        String prefix = origin.modId() != null ? origin.modId() + ":" : "";
        for (int n = 1; ; n++) {
            String unique = prefix + key + "#" + n;
            ChunkOrigin existing = origins.putIfAbsent(unique, origin);
            if (existing == null || existing.equals(origin)) {
                return unique;
            }
        }
    }
}
