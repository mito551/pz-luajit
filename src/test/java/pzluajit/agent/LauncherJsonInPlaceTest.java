package pzluajit.agent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Windows: the running launcher holds ProjectZomboid64.json open; every rename over it is refused, writing into it works. */
class LauncherJsonInPlaceTest {
    @Test
    void installWritesInPlaceWhenTheFileCannotBeReplaced(@TempDir Path tmp) throws Exception {
        String before = "{\"vmArgs\": [\"-Xmx3072m\", \"-agentlib:zbNative\"]}";
        Path json = Files.writeString(tmp.resolve("ProjectZomboid64.json"), before);
        LauncherJson.Mover stock = LauncherJson.mover;
        LauncherJson.mover = (from, to) -> { throw new FileSystemException(to.toString(), null, "used by another process"); };
        try {
            assertTrue(LauncherJson.install(json, "C:\\Games\\PZ\\pz-luajit.jar").changed());
        } finally {
            LauncherJson.mover = stock;
        }
        assertTrue(Files.readString(json).contains("pz-luajit"), Files.readString(json));
        assertEquals(before, Files.readString(LauncherJson.backupPath(json)));
        assertFalse(Files.exists(json.resolveSibling("ProjectZomboid64.json.tmp-pzluajit")), "no temp file left");
    }
}
