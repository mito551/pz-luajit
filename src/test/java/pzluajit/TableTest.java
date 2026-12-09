package pzluajit;

import org.junit.jupiter.api.Test;
import pzluajit.vm.LuaState;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.KahluaTableIterator;
import se.krka.kahlua.vm.LuaClosure;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class TableTest {
    private final LuaState s = LuaState.create();

    private Object[] run(String src) throws Exception {
        return run("t.lua", src);
    }

    private Object[] run(String chunkName, String src) throws Exception {
        return s.doString(chunkName, src.getBytes("UTF-8"));
    }

    private KahluaTableImpl table(String lua) throws Exception {
        return (KahluaTableImpl) run("t.lua", "return " + lua)[0];
    }

    @Test
    void rawgetRawset() {
        KahluaTableImpl t = s.newTable();
        t.rawset("a", 1.0);
        assertEquals(1.0, t.rawget("a"));
        Object o = new Object();
        t.rawset(2.0, "x");
        t.rawset(Boolean.TRUE, 1.0);
        t.rawset(o, "v");
        assertEquals("x", t.rawget(2.0));
        assertEquals(1.0, t.rawget(Boolean.TRUE));
        assertEquals("v", t.rawget(o));
    }

    @Test
    void rawsetNullRemoves() {
        KahluaTableImpl t = s.newTable();
        t.rawset("a", "x");
        t.rawset("a", null);
        assertTrue(t.isEmpty());
        assertEquals(0, t.size());
    }

    @Test
    void intOverloads() throws Exception {
        KahluaTableImpl t = s.newTable();
        t.rawset(1, "a");
        assertEquals("a", t.rawget(1));
        s.setGlobal("t", t);
        assertEquals("a", run("return t[1]")[0]);
    }

    @Test
    void lenOfSequence() throws Exception {
        assertEquals(3, table("{1,2,3}").len());
    }

    @Test
    void sizeCountsAllKeys() throws Exception {
        assertEquals(4, table("{a=1,b=2,c=3,d=4}").size());
    }

    @Test
    void iteratorSeesAllKeys() throws Exception {
        KahluaTableImpl t = table("{a=1,b=2,c=3,d=4,e=5}");
        KahluaTableIterator it = t.iterator();
        Set<Object> keys = new HashSet<>();
        while (it.advance()) keys.add(it.getKey());
        assertEquals(5, keys.size());
    }

    @Test
    void wipeDuringIterationDoesNotThrow() throws Exception {
        KahluaTableImpl t = table("{a=1,b=2,c=3}");
        KahluaTableIterator it = t.iterator();
        assertTrue(it.advance());
        t.wipe();
        assertDoesNotThrow(() -> { it.advance(); it.advance(); });
    }

    @Test
    void metatableRoundTrip() {
        KahluaTableImpl t = s.newTable();
        KahluaTableImpl mt = s.newTable();
        t.setMetatable(mt);
        assertSame(mt, t.getMetatable());
    }

    @Test
    void sameLuaTableSameProxy() throws Exception {
        Object[] r = run("t.lua", "t = {}; return t, t");
        assertSame(r[0], r[1]);
        assertSame(r[0], run("return t")[0]);
    }

    @Test
    void sameFunctionSameProxy() throws Exception {
        Object[] r = run("return print, print");
        assertSame(r[0], r[1]);
        assertSame(r[0], run("return print")[0]);
    }

    @Test
    void proxyReleasedAfterJavaGc() throws Exception {
        for (int i = 0; i < 1000; i++) s.newTable();
        long deadline = System.currentTimeMillis() + 10000;
        int released = 0;
        while (System.currentTimeMillis() < deadline) {
            System.gc();
            Thread.sleep(20);
            released += s.drainReleases();
            if (released >= 900) break;
        }
        assertTrue(released >= 900, "released only " + released);
    }

    @Test
    void delegateViewIsLive() throws Exception {
        KahluaTableImpl t = s.newTable();
        t.delegate.put("k", 1.0);
        s.setGlobal("t", t);
        assertEquals(1.0, run("return t.k")[0]);
        run("t.z = 5");
        assertEquals(5.0, t.delegate.get("z"));
        assertEquals(2, t.delegate.size());
    }

    @Test
    void closurePrototypeFilled() throws Exception {
        Object[] r = run("media/lua/x.lua", "\n\nlocal function foo() end\nreturn foo");
        LuaClosure c = (LuaClosure) r[0];
        assertEquals("media/lua/x.lua", c.prototype.filename);
        assertEquals("x.lua", c.prototype.file);
        assertEquals(3, c.prototype.lines[0]);
    }

    @Test
    void otherStateRejected() throws Exception {
        LuaState s2 = LuaState.create();
        try {
            KahluaTableImpl t = s.newTable();
            IllegalStateException ex = assertThrows(IllegalStateException.class, () -> s2.setGlobal("t", t));
            assertTrue(ex.getMessage().contains("another Lua state"), ex.getMessage());
        } finally {
            s2.close();
        }
    }

    @Test
    void globalsIsLuaGlobalsTable() throws Exception {
        run("g.lua", "x = 1");
        assertEquals(1.0, s.globals().rawget("x"));
    }
}
