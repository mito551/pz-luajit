package pzluajit.vm;

import pzluajit.agent.AgentConfig;
import pzluajit.agent.AgentLog;
import pzluajit.ffi.NativeLib;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.CRC32;

/**
 * Single-pack LuaJIT bytecode cache ({@code ~/Zomboid/pz-luajit/bccache.pack}).
 * Keys entries by SHA-256 of {@code rawSourceBytes || 0x00 || chunkNameUtf8} so sanitized
 * chunks hit directly on warm boots without re-running LuaSourceSanitizer or LuaJIT's lexer/parser.
 */
public final class BytecodeCache {
    private static final byte[] MAGIC = "PZLJBC02".getBytes(StandardCharsets.US_ASCII);
    private static final int MAX_ENTRIES = 16_384;
    private static final long MAX_TOTAL_BYTES = 64L * 1024 * 1024;
    private static final int MAX_ENTRY_BYTES = 8 * 1024 * 1024;

    private static volatile BytecodeCache sharedInstance;

    public static final class Key {
        final byte[] digest;
        private final int hash;

        private Key(byte[] digest) {
            this.digest = digest;
            this.hash = ((digest[0] & 0xFF) << 24)
                    | ((digest[1] & 0xFF) << 16)
                    | ((digest[2] & 0xFF) << 8)
                    | (digest[3] & 0xFF);
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public boolean equals(Object o) {
            return this == o || (o instanceof Key other && hash == other.hash && Arrays.equals(digest, other.digest));
        }
    }

    private final Path packPath;
    private final boolean enabled;
    private final String tag;
    private final long maxTotalBytes;
    private final ConcurrentHashMap<Key, byte[]> entries = new ConcurrentHashMap<>(2048);
    /** Loaded or compiled in this session: these stay when the file is full. */
    private final Set<Key> used = ConcurrentHashMap.newKeySet();
    private final AtomicBoolean dirty = new AtomicBoolean(false);
    private final AtomicInteger hits = new AtomicInteger();
    private final AtomicInteger misses = new AtomicInteger();

    public BytecodeCache(Path dir, boolean enabled) {
        this(dir, enabled, enabled ? compilerId() : "", MAX_TOTAL_BYTES);
    }

    BytecodeCache(Path dir, boolean enabled, String tag, long maxTotalBytes) {
        this.tag = tag;
        this.maxTotalBytes = maxTotalBytes;
        this.packPath = dir == null ? null : dir.resolve("bccache.pack");
        this.enabled = enabled && this.packPath != null;
        if (this.enabled) {
            load();
        }
    }

    public static BytecodeCache shared() {
        BytecodeCache cur = sharedInstance;
        if (cur != null) {
            return cur;
        }
        synchronized (BytecodeCache.class) {
            if (sharedInstance == null) {
                boolean propAllow = !"false".equalsIgnoreCase(System.getProperty("pzluajit.bccache"));
                boolean enabled = propAllow && AgentConfig.loadDefault().bytecodeCache();
                String dirProp = System.getProperty("pzluajit.bccache.dir");
                Path dir = (dirProp != null && !dirProp.isEmpty())
                        ? Paths.get(dirProp)
                        : Paths.get(System.getProperty("user.home"), "Zomboid", "pz-luajit");
                BytecodeCache cache = new BytecodeCache(dir, enabled);
                if (enabled) {
                    Runtime.getRuntime().addShutdownHook(new Thread(cache::flush, "pz-luajit-bccache-flush"));
                }
                sharedInstance = cache;
            }
            return sharedInstance;
        }
    }

    /**
     * What the bytecode depends on besides the source: the LuaJIT library and the fix-ups made before compiling. LuaJIT does not
     * check bytecode from another build, so a change of either starts the file afresh.
     */
    private static String compilerId() {
        try (InputStream in = BytecodeCache.class.getResourceAsStream("LuaSourceSanitizer.class")) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(Files.readAllBytes(NativeLib.resolve()));
            md.update(in.readAllBytes());
            return HexFormat.of().formatHex(md.digest());
        } catch (Exception e) {
            AgentLog.log("bccache starts afresh: " + e);
            return "unknown-" + System.nanoTime();
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public int size() {
        return entries.size();
    }

    public int hits() {
        return hits.get();
    }

    public int misses() {
        return misses.get();
    }

    public static Key keyOf(byte[] rawSrc, String chunkName) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(rawSrc);
            md.update((byte) 0);
            md.update(chunkName.getBytes(StandardCharsets.UTF_8));
            return new Key(md.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public byte[] get(Key key) {
        if (!enabled || key == null) {
            return null;
        }
        byte[] bc = entries.get(key);
        if (bc != null) {
            hits.incrementAndGet();
            used.add(key);
        } else {
            misses.incrementAndGet();
        }
        return bc;
    }

    public void put(Key key, byte[] bc) {
        if (!enabled || key == null || bc == null || bc.length == 0 || bc.length > MAX_ENTRY_BYTES) {
            return;
        }
        entries.put(key, bc);
        used.add(key);
        dirty.set(true);
    }

    public void evict(Key key) {
        if (!enabled || key == null) {
            return;
        }
        used.remove(key);
        if (entries.remove(key) != null) {
            dirty.set(true);
        }
    }

    private void load() {
        if (!Files.isRegularFile(packPath)) {
            return;
        }
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(Files.newInputStream(packPath), 65536))) {
            byte[] magic = new byte[MAGIC.length];
            in.readFully(magic);
            if (!Arrays.equals(magic, MAGIC)) {
                return;
            }
            int tagLen = in.readInt();
            if (tagLen <= 0 || tagLen > 256) {
                return;
            }
            byte[] tagBytes = new byte[tagLen];
            in.readFully(tagBytes);
            if (!tag.equals(new String(tagBytes, StandardCharsets.UTF_8))) {
                return;
            }
            int count = in.readInt();
            if (count < 0 || count > MAX_ENTRIES) {
                return;
            }
            long bytes = 0;
            for (int i = 0; i < count; i++) {
                byte[] digest = new byte[32];
                in.readFully(digest);
                int len = in.readInt();
                int crc = in.readInt();
                if (len <= 0 || len > MAX_ENTRY_BYTES) {
                    entries.clear();
                    return;
                }
                bytes += len;
                if (bytes > maxTotalBytes) {
                    break;
                }
                byte[] bc = new byte[len];
                in.readFully(bc);
                if (crc == crc(bc)) {   // a damaged one is compiled from its source again
                    entries.put(new Key(digest), bc);
                }
            }
        } catch (IOException e) {
            entries.clear();
            AgentLog.log("bccache load skipped: " + e);
        }
    }

    private static int crc(byte[] b) {
        CRC32 c = new CRC32();
        c.update(b);
        return (int) c.getValue();
    }

    /** This session's entries, then older ones while there is room: a full file drops the Lua of removed and updated mods. */
    private List<Map.Entry<Key, byte[]>> toKeep() {
        List<Map.Entry<Key, byte[]>> keep = new ArrayList<>();
        long bytes = 0;
        for (boolean now : new boolean[] {true, false}) {
            for (Map.Entry<Key, byte[]> e : entries.entrySet()) {
                int len = e.getValue().length;
                if (used.contains(e.getKey()) != now || keep.size() >= MAX_ENTRIES || bytes + len > maxTotalBytes) {
                    continue;
                }
                bytes += len;
                keep.add(e);
            }
        }
        return keep;
    }

    public void flush() {
        if (!enabled || !dirty.compareAndSet(true, false)) {
            return;
        }
        try {
            Path parent = packPath.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Path part = packPath.resolveSibling(packPath.getFileName() + ".part");
            byte[] tagBytes = tag.getBytes(StandardCharsets.UTF_8);
            List<Map.Entry<Key, byte[]>> snap = toKeep();
            try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(part), 65536))) {
                out.write(MAGIC);
                out.writeInt(tagBytes.length);
                out.write(tagBytes);
                out.writeInt(snap.size());
                for (Map.Entry<Key, byte[]> e : snap) {
                    out.write(e.getKey().digest);
                    byte[] bc = e.getValue();
                    out.writeInt(bc.length);
                    out.writeInt(crc(bc));
                    out.write(bc);
                }
            }
            try {
                Files.move(part, packPath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(part, packPath, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            dirty.set(true);
            AgentLog.log("bccache flush failed: " + e);
        }
    }
}
