package pzluajit;

import org.junit.jupiter.api.Test;
import pzluajit.ffi.NativeLib;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NativeLibTest {
    @Test
    void resolveReturnsExistingFile() throws Exception {
        Path p = NativeLib.resolve();
        assertTrue(Files.exists(p), "resolved path does not exist: " + p);
        assertTrue(Files.size(p) > 300_000, "native library too small: " + Files.size(p));
    }

    @Test
    void resolveTwiceReturnsSamePath() {
        assertEquals(NativeLib.resolve(), NativeLib.resolve());
    }

    @Test
    void unsupportedPlatformThrows() {
        String orig = System.getProperty("os.name");
        System.setProperty("os.name", "Mac OS X");
        try {
            UnsupportedOperationException ex = assertThrows(UnsupportedOperationException.class, NativeLib::resolve);
            assertEquals("pz-luajit: unsupported platform Mac OS X/" + System.getProperty("os.arch"), ex.getMessage());
        } finally {
            System.setProperty("os.name", orig);
        }
    }

    @Test
    void windowsLibraryIsPackaged() throws Exception {
        try (var in = NativeLibTest.class.getResourceAsStream("/native/windows-x86_64/lua51.dll")) {
            assertNotNull(in, "resource /native/windows-x86_64/lua51.dll missing from build/classes");
            assertEquals(0x4D, in.read(), "missing MZ header");
            assertEquals(0x5A, in.read(), "missing MZ header");
        }
    }
}
