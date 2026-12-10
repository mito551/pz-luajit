package pzluajit;

import org.junit.jupiter.api.Test;
import pzluajit.vm.LuaState;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.JavaFunction;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BridgeTest {
    private final LuaState s = LuaState.create();

    @Test
    void javaFunctionCallable() throws Exception {
        s.setGlobal("f", (JavaFunction) (frame, n) -> {
            frame.push(((Double) frame.get(0)) + 1.0);
            return 1;
        });
        Object[] r = s.doString("f.lua", "return f(41)".getBytes());
        assertArrayEquals(new Object[]{42.0}, r);
    }

    /** Stock Java functions build tables via frame.getPlatform() (VoiceManager:RecordDevices in MainOptions). */
    @Test
    void javaFunctionFrameHasPlatform() throws Exception {
        s.setGlobal("f", (JavaFunction) (frame, n) -> {
            frame.push(frame.getPlatform().newTable());
            return 1;
        });
        Object[] r = s.doString("f.lua", "return type(f())".getBytes());
        assertArrayEquals(new Object[]{"table"}, r);
    }

    @Test
    void javaFunctionIdentity() throws Exception {
        JavaFunction fn = (frame, n) -> 0;
        s.setGlobal("f", fn);
        Object[] r = s.doString("f.lua", "return f".getBytes());
        assertSame(fn, r[0]);
    }

    @Test
    void javaObjectIdentity() throws Exception {
        Object o = new Object();
        s.setGlobal("a", o);
        s.setGlobal("b", o);
        Object[] r = s.doString("o.lua", "return a == b, ({[a]=1})[b]".getBytes());
        assertArrayEquals(new Object[]{Boolean.TRUE, 1.0}, r);
    }

    @Test
    void javaExceptionBecomesLuaError() throws Exception {
        JavaFunction fn = (frame, n) -> {
            throw new IllegalStateException("boom");
        };
        s.setGlobal("f", fn);
        Object[] r = s.doString("e.lua", "return pcall(f)".getBytes());
        assertEquals(Boolean.FALSE, r[0]);
        String msg = (String) r[1];
        assertTrue(msg.contains("IllegalStateException") && msg.contains("boom"), msg);
        assertArrayEquals(new Object[]{1.0}, s.doString("a.lua", "return 1".getBytes()));

        Object[] p = s.pcall(fn);
        assertEquals(4, p.length);
        assertSame(Boolean.FALSE, p[0]);
        assertTrue(((String) p[1]).contains("boom"));
        assertTrue(p[3] instanceof Throwable);
    }

    @Test
    void numberIsDouble() throws Exception {
        assertArrayEquals(new Object[]{1.0}, s.doString("n.lua", "return 1".getBytes()));
        s.setGlobal("x", 42);
        assertArrayEquals(new Object[]{"userdata"}, s.doString("n2.lua", "return type(x)".getBytes()));
    }

    @Test
    void stringConversion() throws Exception {
        s.setGlobal("s", "a\0b");
        assertArrayEquals(new Object[]{3.0}, s.doString("s.lua", "return #s".getBytes()));
        Object[] r = s.doString("s2.lua", "return \"\\255\"".getBytes());
        assertEquals("\uFFFD", r[0]);
    }

    @Test
    void handleReleasedAfterGc() throws Exception {
        for (int i = 0; i < 10000; i++) {
            s.setGlobal("x", new Object());
        }
        s.doString("g.lua", "collectgarbage() collectgarbage()".getBytes());
        int drained = s.drainReleases();
        assertTrue(drained > 0, "drained " + drained);
        assertTrue(s.liveHandleCount() < 100, "handles size " + s.liveHandleCount());
    }

    @Test
    void resurrectionKeepsLiveHandle() throws Exception {
        Object o = new Object();
        s.setGlobal("o", o);
        s.doString("r.lua", "o = nil".getBytes());
        s.doString("r2.lua", "collectgarbage('collect')".getBytes());
        s.setGlobal("o", o);
        s.drainReleases();
        assertArrayEquals(new Object[]{o}, s.doString("r3.lua", "return o".getBytes()));
    }

    @Test
    void nestedCallbackDepth() throws Exception {
        s.setGlobal("javaStep", (JavaFunction) (frame, n) -> {
            double d = (Double) frame.get(0);
            if (d <= 0) {
                frame.push(0.0);
                return 1;
            }
            s.setGlobal("n", d - 1.0);
            Object[] r = s.doString("r.lua", "return javaStep(n)".getBytes());
            frame.push((Double) r[0]);
            return 1;
        });
        Object[] r = s.doString("d.lua", "return javaStep(150)".getBytes());
        assertArrayEquals(new Object[]{0.0}, r);
    }

    static class Holder { Object t; }

    @Test
    void crossHeapCycleIsCounted() throws Exception {
        Holder h = new Holder();
        KahluaTableImpl t = s.newTable();
        h.t = t;
        s.setGlobal("o", h);
        s.setGlobal("t", t);
        s.doString("cycle.lua", "t.self = o".getBytes("UTF-8"));
        s.setGlobal("o", null);
        s.setGlobal("t", null);
        h = null;
        t = null;
        int size = -1;
        for (int i = 0; i < 3; i++) {
            System.gc();
            s.doString("cycle.lua", "collectgarbage()".getBytes("UTF-8"));
            s.drainReleases();
            size = s.liveHandleCount();
        }
        System.out.println("[crossHeapCycle] handles after collect=" + size);
        assertTrue(size >= 1, "cross-heap cycle leak expected, liveHandleCount()=" + size);
    }

    @Test
    void pushNilReturnsOneNilResult() throws Exception {
        s.setGlobal("retNil", (JavaFunction) (frame, n) -> frame.pushNil());
        Object[] r = s.doString("nil.lua", "return select('#', retNil()), retNil() == nil".getBytes("UTF-8"));
        assertEquals(1.0, r[0], "pushNil() must push 1 nil result");
        assertEquals(Boolean.TRUE, r[1]);
    }
}
