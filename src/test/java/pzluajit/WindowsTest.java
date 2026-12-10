package pzluajit;

import org.junit.jupiter.api.Test;
import pzluajit.vm.LuaState;
import se.krka.kahlua.vm.JavaFunction;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Task 17 (M6): the Windows JVM under Wine loads lua51.dll. Every test is a
 * no-op on the Linux host (@EnabledIfSystemProperty-style guard) and runs
 * only through scripts/test-wine.sh.
 */
class WindowsTest {

    private static boolean isWindowsJvm() {
        return System.getProperty("os.name", "").contains("Windows");
    }

    @Test
    void loadsDll() throws Exception {
        assumeTrue(isWindowsJvm());
        Path lib = pzluajit.ffi.NativeLib.resolve();
        assertEquals("lua51.dll", lib.getFileName().toString());
        assertTrue(Files.size(lib) > 300_000, lib.toString());
        try (LuaState s = LuaState.create()) {
            byte[][] r = s.doStringRaw("v", "return 1+1".getBytes(StandardCharsets.UTF_8));
            assertEquals("2", new String(r[0], StandardCharsets.UTF_8));
        }
    }

    @Test
    void extractDirWithNonAsciiHome() throws Exception {
        assumeTrue(isWindowsJvm());
        String realHome = System.getProperty("user.home");
        Path tmp = Files.createTempDirectory("имя_名_pzluajit");
        try {
            System.setProperty("user.home", tmp.toString());
            Path lib = pzluajit.ffi.NativeLib.resolve();
            assertTrue(lib.startsWith(tmp), "extracted under the non-ASCII home: " + lib);
            assertTrue(Files.exists(lib));
        } finally {
            System.setProperty("user.home", realHome);
        }
    }

    @Test
    void secondProcessReusesExtractedDll() throws Exception {
        assumeTrue(isWindowsJvm());
        String javaBin = System.getProperty("java.home") + "/bin/java.exe";
        String cp = System.getProperty("java.class.path");
        String out1 = runProbe(javaBin, cp);
        String out2 = runProbe(javaBin, cp);
        String m1 = mtimeOf(out1);
        String m2 = mtimeOf(out2);
        assertEquals(m1, m2, "second run reused the extracted dll (no re-extraction)");
        assertTrue(out1.contains("res=2"), out1);
        assertTrue(out2.contains("res=2"), out2);
    }

    private static String mtimeOf(String probeOutput) {
        for (String tok : probeOutput.split("\\s+")) {
            if (tok.startsWith("mtime=")) {
                return tok;
            }
        }
        throw new AssertionError("no mtime in probe output: " + probeOutput);
    }

    private static String runProbe(String javaBin, String cp) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(
                javaBin,
                "--enable-native-access=ALL-UNNAMED",
                "-cp", cp,
                "pzluajit.probe.WineProbe");
        pb.redirectErrorStream(true);
        Process p = pb.start();
        byte[] out = p.getInputStream().readAllBytes();
        p.waitFor();
        String text = new String(out, StandardCharsets.UTF_8);
        assertEquals(0, p.exitValue(), text);
        return text;
    }

    @Test
    void errorUnwindLoop() throws Exception {
        assumeTrue(isWindowsJvm());
        try (LuaState s = LuaState.create()) {
            JavaFunction flaky = (frame, nargs) -> {
                Object flag = frame.get(0);
                if (Boolean.TRUE.equals(flag)) {
                    throw new IllegalStateException("unwind me");
                }
                return frame.push(0.0);
            };
            s.setGlobal("f", flaky);
            // Java throws inside a Lua pcall, one million times, JIT on.
            s.doString("loop", "for i = 1, 1e6 do local ok = pcall(f, i % 2 == 0) end".getBytes(StandardCharsets.UTF_8));
            // Java calls back into Lua while the upcall is on the stack, same loop depth.
            JavaFunction reenter = (frame, nargs) -> {
                Object[] r = s.pcall(s.globals().rawget("g"), 1.0);
                return frame.push(Boolean.TRUE.equals(r[0]) ? r[1] : null);
            };
            s.setGlobal("re", reenter);
            s.doString("init2", "g = function(x) return x end".getBytes(StandardCharsets.UTF_8));
            s.doString("loop2", "for i = 1, 1e6 do re() end".getBytes(StandardCharsets.UTF_8));
        }
    }

    @Test
    void nestedCallbackDepth150() throws Exception {
        assumeTrue(isWindowsJvm());
        try (LuaState s = LuaState.create()) {
            int[] depth = {150};
            JavaFunction step = (frame, nargs) -> {
                int d = depth[0]--;
                if (d <= 0) {
                    return frame.push(0.0);
                }
                s.setGlobal("n", (double) (d - 1));
                Object[] r = s.doString("step", "return javaStep(n)".getBytes(StandardCharsets.UTF_8));
                return frame.push(r[0]);
            };
            s.setGlobal("javaStep", step);
            Object[] r = s.doString("outer", "return javaStep(150)".getBytes(StandardCharsets.UTF_8));
            assertEquals(0.0, r[0]);
        }
    }

    @Test
    void luaStackOverflowIsCatchable() throws Exception {
        assumeTrue(isWindowsJvm());
        try (LuaState s = LuaState.create()) {
            Object[] r = s.doString("so", "local function f() return 1 + f() end return pcall(f)".getBytes(StandardCharsets.UTF_8));
            assertEquals(Boolean.FALSE, r[0]);
        }
    }

    @Test
    void crlfSource() throws Exception {
        try (LuaState s = LuaState.create()) {
            byte[] src = "local x = 1\r\nlocal y = 2\r\nerror('boom')".getBytes(StandardCharsets.UTF_8);
            pzluajit.vm.LuaException e = assertThrows(pzluajit.vm.LuaException.class,
                    () -> s.doString("media/lua/crlf.lua", src));
            assertTrue(e.getMessage().contains(":3:"), e.getMessage());
        }
    }

    @Test
    void bomSource() throws Exception {
        try (LuaState s = LuaState.create()) {
            byte[] bom = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
            byte[] src = "return 7".getBytes(StandardCharsets.UTF_8);
            byte[] chunk = new byte[bom.length + src.length];
            System.arraycopy(bom, 0, chunk, 0, bom.length);
            System.arraycopy(src, 0, chunk, bom.length, src.length);
            Object[] r = s.doString("bom.lua", chunk);
            assertEquals(7.0, r[0]);
        }
    }
}
