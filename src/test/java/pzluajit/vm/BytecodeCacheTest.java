package pzluajit.vm;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import se.krka.kahlua.j2se.J2SEPlatform;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.KahluaThread;
import se.krka.kahlua.vm.LuaClosure;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** Tests for {@link BytecodeCache} single-pack LuaJIT bytecode caching. */
class BytecodeCacheTest {

    @Test
    void coldPopulatesAndWarmHitsPackWithExactLineNumbers(@TempDir Path tmp) throws Exception {
        byte[] src = (
                "local function boom(x)\n" +
                "  if x == 0 then error('line2boom') end\n" +
                "  return x * 3 + 1\n" +
                "end\n" +
                "return boom\n"
        ).getBytes(StandardCharsets.UTF_8);

        J2SEPlatform platform = new J2SEPlatform();
        KahluaTable env = platform.newEnvironment();
        KahluaThread thread = new KahluaThread(platform, env);

        // Cold load
        BytecodeCache cold = new BytecodeCache(tmp, true);
        LuaState state = LuaState.current();
        state.setBytecodeCache(cold);
        LuaClosure chunk1 = state.loadAndWrap(src, "test/boom.lua", env);
        LuaClosure fn1 = (LuaClosure) thread.call(chunk1, null);
        assertEquals(13.0, ((Number) thread.call(fn1, new Object[]{4.0})).doubleValue());
        assertEquals(0, cold.hits());
        assertEquals(1, cold.misses());
        assertEquals(1, cold.size());
        cold.flush();
        assertTrue(Files.isRegularFile(tmp.resolve("bccache.pack")));

        // Warm load from persisted pack
        BytecodeCache warm = new BytecodeCache(tmp, true);
        assertEquals(1, warm.size());
        state.setBytecodeCache(warm);
        LuaClosure chunk2 = state.loadAndWrap(src, "test/boom.lua", env);
        assertEquals(1, warm.hits());
        assertEquals(0, warm.misses());
        LuaClosure fn2 = (LuaClosure) thread.call(chunk2, null);
        assertEquals(13.0, ((Number) thread.call(fn2, new Object[]{4.0})).doubleValue());

        // Verify debug line numbers preserved in error message/trace
        RuntimeException err = assertThrows(RuntimeException.class, () -> thread.call(fn2, new Object[]{0.0}));
        assertTrue(err.getMessage().contains("line2boom") && err.getMessage().contains(":2:"),
                "Expected line 2 in error: " + err.getMessage());
    }

    @Test
    void modifiedSourceMissesAndSanitizedFileHitsCache(@TempDir Path tmp) {
        J2SEPlatform platform = new J2SEPlatform();
        KahluaTable env = platform.newEnvironment();
        KahluaThread thread = new KahluaThread(platform, env);
        BytecodeCache cache = new BytecodeCache(tmp, true);
        LuaState state = LuaState.current();
        state.setBytecodeCache(cache);

        // D14 float suffix 1.5f requires LuaSourceSanitizer on cold parse, then hits raw-source key on warm!
        byte[] d14Src = "return 1.5f + 2.5f".getBytes(StandardCharsets.UTF_8);
        LuaClosure c1 = state.loadAndWrap(d14Src, "sanitized.lua", env);
        assertEquals(4.0, ((Number) thread.call(c1, null)).doubleValue());
        assertEquals(0, cache.hits());

        LuaClosure c2 = state.loadAndWrap(d14Src, "sanitized.lua", env);
        assertEquals(4.0, ((Number) thread.call(c2, null)).doubleValue());
        assertEquals(1, cache.hits());

        // Modified source must miss
        byte[] modSrc = "return 1.5f + 3.5f".getBytes(StandardCharsets.UTF_8);
        LuaClosure c3 = state.loadAndWrap(modSrc, "sanitized.lua", env);
        assertEquals(5.0, ((Number) thread.call(c3, null)).doubleValue());
        assertEquals(1, cache.hits());
        assertEquals(2, cache.misses());
    }

    @Test
    void untrustedBytecodeStillRejectedAndCorruptCacheEvictsCleanly(@TempDir Path tmp) {
        J2SEPlatform platform = new J2SEPlatform();
        KahluaTable env = platform.newEnvironment();
        KahluaThread thread = new KahluaThread(platform, env);
        BytecodeCache cache = new BytecodeCache(tmp, true);
        LuaState state = LuaState.current();
        state.setBytecodeCache(cache);

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> state.loadAndWrap(new byte[]{0x1B, 'L', 'J', 2}, "evil.lua", env));
        assertTrue(ex.getMessage().contains("bytecode not supported"));

        // Corrupt entry in cache -> evicts and falls back to source parse
        byte[] src = "return 42".getBytes(StandardCharsets.UTF_8);
        BytecodeCache.Key key = BytecodeCache.keyOf(src, "@corrupt.lua");
        cache.put(key, new byte[]{0x1B, 'L', 'J', 0, 0, 0, 0});
        LuaClosure c = state.loadAndWrap(src, "corrupt.lua", env);
        assertEquals(42.0, ((Number) thread.call(c, null)).doubleValue());
    }

    private static BytecodeCache.Key key(int n) {
        return BytecodeCache.keyOf(new byte[] {(byte) n}, "k");
    }

    @Test
    void anotherCompilerStartsAfresh(@TempDir Path tmp) {
        BytecodeCache a = new BytecodeCache(tmp, true, "library a", 100);
        a.put(key(1), new byte[] {1, 2, 3});
        a.flush();
        assertEquals(1, new BytecodeCache(tmp, true, "library a", 100).size());
        assertEquals(0, new BytecodeCache(tmp, true, "library b", 100).size());
    }

    @Test
    void aDamagedEntryIsLeftOutAloneAndTheRestStay(@TempDir Path tmp) throws Exception {
        BytecodeCache a = new BytecodeCache(tmp, true, "t", 1000);
        a.put(key(1), new byte[] {11, 11, 11, 11});
        a.put(key(2), new byte[] {22, 22, 22, 22});
        a.flush();
        Path pack = tmp.resolve("bccache.pack");
        byte[] all = Files.readAllBytes(pack);
        all[all.length - 1] ^= 1;   // the last body
        Files.write(pack, all);
        assertEquals(1, new BytecodeCache(tmp, true, "t", 1000).size());
    }

    @Test
    void aFullFileKeepsWhatThisSessionLoaded(@TempDir Path tmp) {
        BytecodeCache first = new BytecodeCache(tmp, true, "t", 30);
        for (int i = 0; i < 3; i++) first.put(key(i), new byte[10]);
        first.flush();
        BytecodeCache second = new BytecodeCache(tmp, true, "t", 30);
        assertNotNull(second.get(key(0)));
        second.put(key(8), new byte[10]);   // the file is full: one that nobody asked for goes
        second.flush();
        BytecodeCache third = new BytecodeCache(tmp, true, "t", 30);
        assertEquals(3, third.size());
        assertNotNull(third.get(key(0)));
        assertNotNull(third.get(key(8)));
    }
}
