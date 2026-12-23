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
    void delegateReadsStayRawWithAPinnedKey() throws Exception {
        Object[] r = run("raw.lua", "local own = {Type = 'a', f = false, sub = {}}"
                + "; return own, setmetatable({}, {__index = {Type = 'b'}, Type = 'c'})");
        KahluaTableImpl own = (KahluaTableImpl) r[0], child = (KahluaTableImpl) r[1];
        for (int i = 0; i < 2; i++) {   // second pass reads through the pinned ref
            assertEquals("a", own.delegate.get("Type"));
            assertTrue(own.delegate.containsKey("Type"));
            assertTrue(own.delegate.containsKey("f"), "false is a present value");
            assertTrue(own.delegate.containsKey("sub"));
            assertNull(child.delegate.get("Type"), "delegate is raw: no metatable walk");
            assertFalse(child.delegate.containsKey("Type"));
            assertFalse(own.delegate.containsKey("never interned \u00e9"));
        }
        own.rawset("Type", null);
        assertNull(own.delegate.get("Type"));
        assertFalse(own.delegate.containsKey("Type"));
    }

    @Test
    void rawgetFallbackStopsAtOneLevelOnMetatableCycles() throws Exception {
        Object[] r = run("cyc.lua", "local C = {}; C.__index = C; setmetatable(C, C)"
                + "; local A, B = {}, {x = 1}; setmetatable(A, B); setmetatable(B, A); return C, A");
        assertNull(((KahluaTableImpl) r[0]).rawget("absent"));
        assertEquals(1.0, ((KahluaTableImpl) r[1]).rawget("x"));
        assertNull(((KahluaTableImpl) r[1]).rawget("absent"));
    }

    @Test
    void rawgetFallbackWalksWholeMetatableChainLikeStock() throws Exception {
        KahluaTableImpl o = (KahluaTableImpl) run("chain.lua", "local Base = {OnChunkLoaded = function() end}"
                + "; local Mid = setmetatable({}, Base); return setmetatable({}, setmetatable({}, Mid))")[0];
        assertNotNull(o.rawget("OnChunkLoaded"), "method three metatables up must be found, as in stock");
    }

    @Test
    void luaInheritsMetamethodsThroughMetatableChainLikeStock() throws Exception {   // D16
        Object[] r = run("d16.lua", "local Base = {__index = function(t, k) return 'base:' .. k end"
                + ", __tostring = function() return 'B' end}"
                + "; local Derived = setmetatable({}, Base); local o = setmetatable({}, Derived)"
                + "; local hits = 0; for i = 1, 300 do if o.x == 'base:x' then hits = hits + 1 end end"
                + "; local Late = {}; local o2 = setmetatable({}, setmetatable({}, Late))"
                + "; for i = 1, 300 do local _ = o2.y end; Late.__index = function() return 'late' end"
                + "; return hits, tostring(o), o2.y");
        assertArrayEquals(new Object[]{300.0, "B", "late"}, r);
    }

    @Test
    void nilKeyWriteDoesNotRaiseAsInStock() throws Exception {
        // HorseMod builds {[CharacterTrait.MISSING] = 2}; stock Kahlua accepts the nil key
        String src = "local k; local t = {a = 1, [k] = 2, b = 3}; "
                + "for i = 1, 200 do t[k] = i; rawset(t, k, i) end; return t.a, t.b"; // hot loop: JIT path
        Object[] stock = pzluajit.oracle.KahluaOracle.run(src);
        Object[] r = run("nilkey.lua", src);
        assertArrayEquals(new Object[]{stock[1], stock[2]}, r);
    }

    static final class Indexed {}

    @Test
    void classIndexFollowsMetatableChainWithoutHanging() throws Exception {
        KahluaTableImpl env = (KahluaTableImpl) new se.krka.kahlua.j2se.J2SEPlatform().newEnvironment();
        LuaState es = env.state;
        es.setGlobal("obj", new Indexed());   // pushed before its class metatable exists: dispatches via classidx
        Object[] r = es.doString("ci.lua", ("local Base = {inherited = 'b'}; Base.__index = Base"
                + "; local T = setmetatable({own = 't'}, Base); return {__index = T}").getBytes("UTF-8"));
        ((KahluaTableImpl) env.rawget("__classmetatables")).rawset(Indexed.class, r[0]);
        Object[] out = assertTimeoutPreemptively(java.time.Duration.ofSeconds(5), () ->
                es.doString("ci2.lua", "return obj.own, obj.inherited, obj.missing".getBytes("UTF-8")));
        assertArrayEquals(new Object[]{"t", "b", null}, out);
    }

    @Test
    void userdataAndNumbersUseClassMetatables() throws Exception {
        KahluaTableImpl env = (KahluaTableImpl) new se.krka.kahlua.j2se.J2SEPlatform().newEnvironment();
        LuaState es = env.state;
        // newrandom() and array userdata: their metatables are registered by the stock libs
        Object[] r = es.doString("ud.lua", ("return newrandom():random(3, 3), getmetatable == nil"
                ).getBytes("UTF-8"));
        assertEquals(3.0, r[0]);
        // stock: (5):intValue() resolves through __classmetatables[Double.class]
        Object[] mt = es.doString("nm.lua", "return {__index = {twice = function(n) return n * 2 end}}"
                .getBytes("UTF-8"));
        ((KahluaTableImpl) env.rawget("__classmetatables")).rawset(Double.class, mt[0]);
        Object[] out = es.doString("nm2.lua", "local n = 21; return n:twice()".getBytes("UTF-8"));
        assertEquals(42.0, out[0]);
    }

    @Test
    void otherThreadTableLandsInEnvironmentState() throws Exception {
        se.krka.kahlua.j2se.J2SEPlatform p = new se.krka.kahlua.j2se.J2SEPlatform();
        LuaState.setPrimary(null);
        Object[] early = new Object[1];
        Object[] afterEnv = new Object[1];
        java.util.concurrent.CountDownLatch earlyDone = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch envReady = new java.util.concurrent.CountDownLatch(1);
        Thread th = new Thread(() -> {
            early[0] = p.newTable(); // early stats caller runs before any newEnvironment() -> fallback state
            earlyDone.countDown();
            try {
                envReady.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            afterEnv[0] = p.newTable(); // after newEnvironment(), thread promotes to PRIMARY
        });
        th.start();
        earlyDone.await();
        KahluaTableImpl env = (KahluaTableImpl) p.newEnvironment();
        envReady.countDown();
        th.join();
        assertNotSame(env.state, ((KahluaTableImpl) early[0]).state);
        assertSame(env.state, ((KahluaTableImpl) afterEnv[0]).state);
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
    void luaSideSetmetatableVisibleToJava() throws Exception {
        Object[] r = run("mt.lua", "local mt = {Type='X'}; local o = setmetatable({}, mt); return o, mt");
        KahluaTableImpl o = (KahluaTableImpl) r[0];
        assertSame(r[1], o.getMetatable());
        assertEquals("X", o.getMetatable().getString("Type"));
    }

    @Test
    void javaRawgetFallsBackToMetatable() throws Exception {
        Object[] r = run("mt2.lua", "local C = {m = function() end}; C.__index = C; return setmetatable({own=1}, C)");
        KahluaTableImpl o = (KahluaTableImpl) r[0];
        assertNotNull(o.rawget("m"));
        assertNull(o.rawget("absent"));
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
    void collectedProxyDoesNotAliasLiveLuaTable() throws Exception {
        // Keep a Lua table alive in Lua globals while dropping its Java proxy so Cleaner drains it.
        run("live = { tag = 'original' }");
        int proxyCount = 0;
        {
            KahluaTableImpl transientProxy = (KahluaTableImpl) run("return live")[0];
            assertEquals("original", transientProxy.rawget("tag"));
            proxyCount = s.liveProxyCount();
        }
        long deadline = System.currentTimeMillis() + 10000;
        int drained = 0;
        while (System.currentTimeMillis() < deadline && drained == 0) {
            System.gc();
            Thread.sleep(20);
            drained += s.drainReleases();
        }
        assertTrue(drained > 0, "expected transient proxy to drain (liveProxyCount=" + proxyCount + ")");

        // Allocate a different Lua value (closure + table) that reuses any recycled proxy id.
        Object otherClosure = run("return function() return 99 end")[0];
        KahluaTableImpl otherTable = (KahluaTableImpl) run("other = { tag = 'other' }; return other")[0];
        assertEquals("other", otherTable.rawget("tag"));

        // Re-wrapping the still-live Lua table must return a table proxy for 'live', never an alias.
        Object liveAgain = run("return live")[0];
        assertTrue(liveAgain instanceof KahluaTableImpl,
                "expected KahluaTableImpl for live table, got " + liveAgain.getClass().getName()
                        + " (otherClosure=" + otherClosure + ")");
        assertNotSame(otherTable, liveAgain);
        assertEquals("original", ((KahluaTableImpl) liveAgain).rawget("tag"));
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
        assertEquals("media/lua/x.lua", c.prototype.origin.filename());
        assertEquals("x.lua", c.prototype.origin.file());
        assertEquals(3, c.prototype.lines[0]);
    }

    /** The game names the arguments of a multiplayer action by them (NetTimedAction.set, BuildAction.write). */
    @Test
    void closurePrototypeNamesItsParameters() throws Exception {
        Object[] r = run("local T = {}\nfunction T:new(character, item, time) local x = 1 end\n"
            + "return T.new, function(a, ...) end, function() local z end");
        assertArrayEquals(new String[]{"self", "character", "item", "time"}, ((LuaClosure) r[0]).prototype.locvars);
        assertEquals(4, ((LuaClosure) r[0]).prototype.numParams);
        assertArrayEquals(new String[]{"a"}, ((LuaClosure) r[1]).prototype.locvars);
        assertEquals(0, ((LuaClosure) r[2]).prototype.locvars.length);
    }

    @Test
    void otherStateTableCrossesLiveAndFunctionsAreRejected() throws Exception {
        LuaState s2 = LuaState.create();
        try {
            KahluaTableImpl t = s.newTable();
            t.rawset("a", 1.0);
            s2.setGlobal("t", t);
            Object[] r = s2.doString("x.lua", "t.b = 2; return t.a, t".getBytes("UTF-8"));
            assertEquals(1.0, r[0]);
            assertSame(t, r[1], "a crossed table comes back as the same Java object");
            assertEquals(2.0, t.rawget("b"), "writes from the other state land in the original table");

            LuaClosure fn = (LuaClosure) run("f.lua", "return function() end")[0];
            IllegalStateException ex = assertThrows(IllegalStateException.class, () -> s2.setGlobal("f", fn));
            assertTrue(ex.getMessage().contains("cannot cross"), ex.getMessage());
        } finally {
            s2.close();
        }
    }

    @Test
    void oppositeCrossStateReadsErrorInsteadOfDeadlocking() throws Exception {
        LuaState s2 = LuaState.create();
        KahluaTableImpl a = s.newTable();
        KahluaTableImpl b = s2.newTable();
        s.setGlobal("other", b);
        s2.setGlobal("other", a);
        byte[] loop = "for i = 1, 200000 do local _ = other.x end".getBytes("UTF-8");
        Thread t1 = new Thread(() -> { try { s.doString("l1.lua", loop); } catch (RuntimeException ignored) { } });
        Thread t2 = new Thread(() -> { try { s2.doString("l2.lua", loop); } catch (RuntimeException ignored) { } });
        t1.setDaemon(true);
        t2.setDaemon(true);
        t1.start();
        t2.start();
        t1.join(60_000);
        t2.join(60_000);
        // A deadlocked state cannot even be closed: leave it to the daemon threads.
        assertFalse(t1.isAlive() || t2.isAlive(), "threads crossing states in opposite directions deadlocked");
        s2.close();
    }

    @Test
    void setMetatableAcrossStatesKeepsIdentityAndJavaLookups() throws Exception {
        LuaState s2 = LuaState.create();
        try {
            KahluaTableImpl t = s.newTable();
            KahluaTableImpl mt = s2.newTable();          // e.g. a table built in the fallback state
            mt.rawset("OnChunkLoaded", "method");
            t.setMetatable(mt);                           // threw IllegalStateException before
            assertSame(mt, t.getMetatable());
            assertEquals("method", t.rawget("OnChunkLoaded"), "Java rawget walks into the other state's table");
        } finally {
            s2.close();
        }
    }

    @Test
    void globalsIsLuaGlobalsTable() throws Exception {
        run("g.lua", "x = 1");
        assertEquals(1.0, s.globals().rawget("x"));
    }

    @Test
    void mapConstructedTablePreservesProxyIdentity() throws Exception {
        java.util.Map<Object, Object> m = new java.util.LinkedHashMap<>();
        m.put("a", 42.0);
        m.put("b", "ok");
        KahluaTableImpl t = new KahluaTableImpl(m);
        s.setGlobal("mt", t);
        Object[] r = run("return mt");
        assertSame(t, r[0], "Map-constructed KahluaTableImpl must preserve 1:1 Lua proxy identity");
        assertEquals(42.0, run("return mt.a")[0]);
        assertEquals("ok", run("return mt.b")[0]);
    }

    @Test
    void mapConstructedTableFallsBackWhenNoThreadLocalState() throws Exception {
        java.util.concurrent.atomic.AtomicReference<Throwable> err = new java.util.concurrent.atomic.AtomicReference<>();
        java.util.concurrent.atomic.AtomicReference<Object> got = new java.util.concurrent.atomic.AtomicReference<>();
        Thread worker = new Thread(() -> {
            try {
                java.util.Map<Object, Object> m = new java.util.HashMap<>();
                m.put("k", "v");
                KahluaTableImpl t = new KahluaTableImpl(m);
                got.set(t.rawget("k"));
            } catch (Throwable ex) {
                err.set(ex);
            }
        });
        worker.start();
        worker.join();
        assertNull(err.get(), () -> "unexpected failure: " + err.get());
        assertEquals("v", got.get());
    }

    @Test
    void failedRawsetLeavesNativeStackBalanced() throws Exception {
        LuaState s2 = LuaState.create();
        try {
            Object foreign = s2.doString("f.lua", "return function() end".getBytes("UTF-8"))[0];  // cannot cross
            KahluaTableImpl local = s.newTable();
            for (int i = 0; i < 64; i++) {
                assertThrows(IllegalStateException.class, () -> local.rawset("bad", foreign));
            }
            assertEquals(1.0, run("return 1")[0]);
            local.rawset("good", 7.0);
            assertEquals(7.0, local.rawget("good"));
        } finally {
            s2.close();
        }
    }

    @Test
    void loadAndWrapSanitizesUnknownLua51EscapesAndFloatSuffixesTogether() throws Exception {
        // Mirrors tsarslib ATAActionsTools.lua (both 0.0f and '\.') and KillCount ("\TchernoLib")
        String src = "local x = 0.0f\nlocal a = '\\.'\nlocal b = \"\\TchernoLib\"\nlocal c = \"\\\\keep\\n\"\nreturn x, a, b, c";
        se.krka.kahlua.vm.LuaClosure fn = s.loadAndWrap(
                src.getBytes(java.nio.charset.StandardCharsets.UTF_8), "compat.lua", s.globals());
        Object[] r = s.pcall(fn);
        assertEquals(Boolean.TRUE, r[0]);
        assertEquals(0.0, r[1]);
        assertEquals(".", r[2]);
        assertEquals("TchernoLib", r[3]);
        assertEquals("\\keep\n", r[4]);
    }

    @Test
    void pairsStatefulAndForLoopCoexistUnderJit() throws Exception {
        // D18: heating up for-in pairs(t) must not compile a caller-blind trace for
        // pairs() or tail-calling wrappers that breaks 1-result stateful pairs(t) callers.
        se.krka.kahlua.j2se.J2SEPlatform p = new se.krka.kahlua.j2se.J2SEPlatform();
        KahluaTableImpl env = (KahluaTableImpl) p.newEnvironment();
        LuaState gs = env.state;
        String src = """
                local function tailPairs(t)
                    return pairs(t)
                end
                local function vargPairs(...)
                    return pairs(...)
                end
                local t = { a = 1, b = 2, c = 3 }
                local forSum = 0
                for i = 1, 200 do
                    for _, v in pairs(t) do forSum = forSum + v end
                    for _, v in tailPairs(t) do forSum = forSum + v end
                    for _, v in vargPairs(t) do forSum = forSum + v end
                end
                local iterSum = 0
                for i = 1, 200 do
                    local it1 = pairs(t)
                    while true do
                        local k, v = it1()
                        if k == nil then break end
                        iterSum = iterSum + v
                    end
                    local it2 = tailPairs(t)
                    while true do
                        local k, v = it2()
                        if k == nil then break end
                        iterSum = iterSum + v
                    end
                    local it3 = vargPairs(t)
                    while true do
                        local k, v = it3()
                        if k == nil then break end
                        iterSum = iterSum + v
                    end
                end
                return forSum, iterSum
                """;
        Object[] r = gs.doString("d18_jit.lua", src.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertEquals(3600.0, r[0]);
        assertEquals(3600.0, r[1]);
    }
}
