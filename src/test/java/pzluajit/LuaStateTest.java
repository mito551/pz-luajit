package pzluajit;

import org.junit.jupiter.api.Test;
import pzluajit.vm.LuaException;
import pzluajit.vm.LuaState;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LuaStateTest {
    private static byte[] utf(String s) { return s.getBytes(StandardCharsets.UTF_8); }

    @Test
    void evalArithmetic() throws LuaException {
        try (LuaState s = LuaState.create()) {
            byte[][] r = s.doStringRaw("chunk1", utf("return 1+1"));
            assertEquals(1, r.length);
            assertArrayEquals(utf("2"), r[0]);
        }
    }

    @Test
    void syntaxErrorThrows() {
        try (LuaState s = LuaState.create()) {
            LuaException ex = assertThrows(LuaException.class, () -> s.doStringRaw("chunk1", utf("if")));
            assertTrue(ex.getMessage().contains("chunk1:1:"), ex.getMessage());
        }
    }

    @Test
    void nulBytesKept() throws LuaException {
        try (LuaState s = LuaState.create()) {
            byte[][] r = s.doStringRaw("n", utf("return \"a\\0b\""));
            assertArrayEquals(new byte[]{0x61, 0x00, 0x62}, r[0]);
        }
    }

    @Test
    void invalidUtf8Kept() throws LuaException {
        try (LuaState s = LuaState.create()) {
            byte[][] r = s.doStringRaw("n", utf("return \"\\255\\254\""));
            assertArrayEquals(new byte[]{(byte) 0xFF, (byte) 0xFE}, r[0]);
        }
    }

    @Test
    void lockSerializesThreads() throws Exception {
        try (LuaState s = LuaState.create()) {
            Runnable run = () -> {
                try {
                    for (int i = 0; i < 1000; i++) s.doStringRaw("t", utf("x = (x or 0) + 1"));
                } catch (LuaException e) {
                    throw new RuntimeException(e);
                }
            };
            Thread a = new Thread(run, "lock-a");
            Thread b = new Thread(run, "lock-b");
            a.start(); b.start(); a.join(); b.join();
            assertEquals("2000", new String(s.doStringRaw("t", utf("return x"))[0], StandardCharsets.UTF_8));
        }
    }

    @Test
    void useAfterCloseThrows() throws LuaException {
        LuaState s = LuaState.create();
        s.doStringRaw("t", utf("return 1"));
        s.close();
        s.close(); // idempotent
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> s.doStringRaw("t", utf("return 1")));
        assertEquals("pz-luajit: state closed", ex.getMessage());
    }

    @Test
    void gc64Enabled() throws LuaException {
        byte[][] pad = new byte[12][];
        for (int i = 0; i < 12; i++) pad[i] = new byte[256 << 20]; // 3 GB of committed Java heap first
        try (LuaState s = LuaState.create()) {
            byte[][] r = s.doStringRaw("g", utf("return tostring(jit.arch)"));
            assertEquals("x64", new String(r[0], StandardCharsets.UTF_8));
        }
    }
}
