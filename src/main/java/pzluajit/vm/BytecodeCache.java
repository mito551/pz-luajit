package pzluajit.vm;

import pzluajit.agent.AgentConfig;
import pzluajit.agent.AgentLog;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Single-pack LuaJIT bytecode cache ({@code ~/Zomboid/pz-luajit/bccache.pack}).
 * Keys entries by SHA-256 of {@code rawSourceBytes || 0x00 || chunkNameUtf8} so sanitized
 * chunks hit directly on warm boots without re-running LuaSourceSanitizer or LuaJIT's lexer/parser.
 */
public final class BytecodeCache {
    private static final byte[] MAGIC = "PZLJBC01".getBytes(StandardCharsets.US_ASCII);
    private static final String FORMAT_TAG = "luajit21-d1ord-" + System.getProperty("os.arch", "unknown");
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
    private final ConcurrentHashMap<Key, byte[]> entries = new ConcurrentHashMap<>(2048);
    private final AtomicLong totalBytes = new AtomicLong();
    private final AtomicBoolean dirty = new AtomicBoolean(false);
    private final AtomicInteger hits = new AtomicInteger();
    private final AtomicInteger misses = new AtomicInteger();

    public BytecodeCache(Path dir, boolean enabled) {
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
        } else {
            misses.incrementAndGet();
        }
        return bc;
    }

    public void put(Key key, byte[] bc) {
        if (!enabled || key == null || bc == null || bc.length == 0 || bc.length > MAX_ENTRY_BYTES) {
            return;
        }
        if (entries.size() >= MAX_ENTRIES) {
            return;
        }
        long after = totalBytes.addAndGet(bc.length);
        if (after > MAX_TOTAL_BYTES) {
            totalBytes.addAndGet(-bc.length);
            return;
        }
        byte[] prev = entries.put(key, bc);
        if (prev != null) {
            totalBytes.addAndGet(-prev.length);
        }
        dirty.set(true);
    }

    public void evict(Key key) {
        if (!enabled || key == null) {
            return;
        }
        byte[] removed = entries.remove(key);
        if (removed != null) {
            totalBytes.addAndGet(-removed.length);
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
            if (!FORMAT_TAG.equals(new String(tagBytes, StandardCharsets.UTF_8))) {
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
                if (len <= 0 || len > MAX_ENTRY_BYTES) {
                    entries.clear();
                    totalBytes.set(0);
                    return;
                }
                bytes += len;
                if (bytes > MAX_TOTAL_BYTES) {
                    break;
                }
                byte[] bc = new byte[len];
                in.readFully(bc);
                entries.put(new Key(digest), bc);
            }
            totalBytes.set(bytes);
        } catch (IOException e) {
            entries.clear();
            totalBytes.set(0);
            AgentLog.log("bccache load skipped: " + e);
        }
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
            byte[] tagBytes = FORMAT_TAG.getBytes(StandardCharsets.UTF_8);
            // Snapshot count + entries cleanly
            Map.Entry<Key, byte[]>[] snap = entries.entrySet().toArray(Map.Entry[]::new);
            try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(part), 65536))) {
                out.write(MAGIC);
                out.writeInt(tagBytes.length);
                out.write(tagBytes);
                out.writeInt(snap.length);
                for (Map.Entry<Key, byte[]> e : snap) {
                    out.write(e.getKey().digest);
                    byte[] bc = e.getValue();
                    out.writeInt(bc.length);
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
