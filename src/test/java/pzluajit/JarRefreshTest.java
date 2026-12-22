package pzluajit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pzluajit.zb.Main;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class JarRefreshTest {
    @Test
    void refreshReplacesOnlyAnExistingDifferentJar(@TempDir Path tmp) throws Exception {
        Path mod = Files.writeString(tmp.resolve("mod.jar"), "new");
        Path game = tmp.resolve("pz-luajit.jar");
        assertFalse(Main.refresh(mod, game), "nothing installed: nothing to create");
        assertFalse(Files.exists(game));
        Files.writeString(game, "old");
        assertTrue(Main.refresh(mod, game));
        assertEquals("new", Files.readString(game));
        assertFalse(Main.refresh(mod, game), "already current");
        assertFalse(Files.exists(tmp.resolve("pz-luajit.jar.tmp")));
    }
}
