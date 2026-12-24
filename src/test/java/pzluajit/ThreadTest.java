package pzluajit;

import java.util.Arrays;
import org.junit.jupiter.api.Test;
import se.krka.kahlua.integration.LuaCaller;
import se.krka.kahlua.integration.LuaReturn;
import se.krka.kahlua.luaj.compiler.LuaCompiler;
import se.krka.kahlua.vm.Coroutine;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.KahluaThread;

import java.lang.reflect.InvocationTargetException;

import static org.junit.jupiter.api.Assertions.*;

/** Runs the fact-5 init sequence through the stock integration classes on top
 *  of the shadow VM classes. */
class ThreadTest {

    private static final class Env {
        se.krka.kahlua.j2se.J2SEPlatform platform;
        KahluaTable env;
        KahluaThread thread, thread2;
        LuaCaller caller;
    }

    private static Env init() throws Exception {
        Env e = new Env();
        e.platform = new se.krka.kahlua.j2se.J2SEPlatform();
        e.env = e.platform.newEnvironment();
        e.thread = new KahluaThread(e.platform, e.env);
        e.thread2 = new KahluaThread(e.platform, e.env);
        Class<?> cm = Class.forName("se.krka.kahlua.converter.KahluaConverterManager");
        e.caller = new LuaCaller((se.krka.kahlua.converter.KahluaConverterManager) cm.getDeclaredConstructor().newInstance());
        return e;
    }

    @Test
    void callerPcallAddsOne() throws Exception {
        Env e = init();
        se.krka.kahlua.vm.LuaClosure chunk = LuaCompiler.loadstring(
                "return function(x) return x + 1 end", "t.lua", e.env);
        // calling the chunk yields the inner function(x); calling that with 1.0 yields 2.0
        Object[] r0 = e.thread.pcall(chunk);
        assertEquals(Boolean.TRUE, r0[0]);
        se.krka.kahlua.vm.LuaClosure closure = (se.krka.kahlua.vm.LuaClosure) r0[1];
        Object[] r = e.caller.pcall(e.thread, closure, 1.0);
        assertEquals(Boolean.TRUE, r[0]);
        assertEquals(2.0, r[1]);
    }

    @Test
    void pcallErrorShape() throws Exception {
        Env e = init();
        se.krka.kahlua.vm.LuaClosure closure = LuaCompiler.loadstring("error('x')", "e.lua", e.env);
        Object[] r = e.thread.pcall(closure, new Object[0]);
        assertEquals(4, r.length);
        assertEquals(Boolean.FALSE, r[0]);
        assertTrue(((String) r[1]).endsWith("x"));
    }

    @Test
    void pcallErrorCountsLikeStock() throws Exception {
        Env e = init();
        se.krka.kahlua.vm.LuaClosure closure = LuaCompiler.loadstring("error('x')", "e.lua", e.env);
        int before = KahluaThread.errorCount;
        e.thread.pcall(closure, new Object[0]);
        int mineDelta = KahluaThread.errorCount - before;
        int stockDelta = pzluajit.oracle.KahluaOracle.pcallErrorCountDelta("error('x')");
        assertEquals(stockDelta, mineDelta);
    }

    /** The game pcalls table.rawget("complete") of timed actions that have none. */
    @Test
    void pcallOfNilFailsWithoutLoggingLikeStock() throws Exception {
        Env e = init();
        int before = KahluaThread.errorCount;
        assertEquals(Boolean.FALSE, e.thread.pcall(null, new Object[] {1.0})[0]);
        assertEquals(Boolean.FALSE, e.caller.pcall(e.thread, null, 1.0)[0]);
        e.thread.pcallvoid(null, 1.0);
        assertNull(e.thread.pcallBoolean(null, 1.0));
        assertEquals(pzluajit.oracle.KahluaOracle.pcallErrorCountDelta(null), KahluaThread.errorCount - before);
    }

    @Test
    void protectedCallReturnsLuaFail() throws Exception {
        Env e = init();
        se.krka.kahlua.vm.LuaClosure closure = LuaCompiler.loadstring("error('x')", "e.lua", e.env);
        LuaReturn ret = e.caller.protectedCall(e.thread, closure);
        assertFalse(ret.isSuccess());
        assertNotNull(ret.getErrorString());
        assertFalse(ret.getErrorString().isEmpty());
    }

    @Test
    void loadstringSetsEnv() throws Exception {
        Env e = init();
        se.krka.kahlua.vm.LuaClosure closure = LuaCompiler.loadstring("zz = 1", "c.lua", e.env);
        e.thread.pcallvoid(closure, new Object[0]);
        assertEquals(1.0, e.env.rawget("zz"));
    }

    @Test
    void syntaxErrorClassMatchesStock() throws Exception {
        Env e = init();
        Class<?> lc = pzluajit.oracle.KahluaOracle.stock("se.krka.kahlua.luaj.compiler.LuaCompiler");
        java.lang.reflect.Method m = null;
        for (java.lang.reflect.Method cand : lc.getDeclaredMethods()) {
            if (cand.getName().equals("loadstring") && cand.getParameterCount() == 3
                    && cand.getParameterTypes()[0] == String.class) {
                m = cand;
                m.setAccessible(true);
                break;
            }
        }
        assertNotNull(m, "no 3-arg loadstring on stock LuaCompiler");
        Object plat = pzluajit.oracle.KahluaOracle.stock("se.krka.kahlua.j2se.J2SEPlatform")
                .getDeclaredConstructor().newInstance();
        Object stockEnv = pzluajit.oracle.KahluaOracle.stock("se.krka.kahlua.j2se.J2SEPlatform")
                .getMethod("newEnvironment").invoke(plat);
        Class<?> stockClass;
        try {
            m.invoke(null, "ret", "s.lua", stockEnv);
            fail("stock loadstring did not throw");
            return;
        } catch (InvocationTargetException ite) {
            stockClass = ite.getCause().getClass();
        }
        Class<?> mine;
        try {
            LuaCompiler.loadstring("ret", "s.lua", e.env);
            fail("my loadstring did not throw");
            return;
        } catch (RuntimeException ex) {
            mine = ex.getClass();
        }
        assertEquals(stockClass.getName(), mine.getName(), "stock=" + stockClass + " mine=" + mine);
    }

    @Test
    void secondEnvironmentIsIndependent() throws Exception {
        Env e = init();
        KahluaTable env2 = e.platform.newEnvironment();
        se.krka.kahlua.vm.LuaClosure c1 = LuaCompiler.loadstring("return 1", "one.lua", e.env);
        KahluaThread t2 = new KahluaThread(e.platform, env2);
        assertNull(env2.rawget("zz"));
        LuaCaller caller2 = new LuaCaller((se.krka.kahlua.converter.KahluaConverterManager) Class.forName("se.krka.kahlua.converter.KahluaConverterManager")
                .getDeclaredConstructor().newInstance());
        assertThrows(IllegalStateException.class, () -> caller2.pcall(t2, c1, 1.0));
    }

    @Test
    void tablegetHonoursIndexMetamethod() throws Exception {
        Env e = init();
        KahluaTable t = (KahluaTable) e.thread.pcall(LuaCompiler.loadstring(
                "return setmetatable({}, {__index = function(tt, k) return k .. '!' end})",
                "mt.lua", e.env), new Object[0])[1];
        assertEquals("hi!", e.thread.tableget(t, "hi"));
    }

    @Test
    void rootCoroutineExists() throws Exception {
        Env e = init();
        Coroutine c = e.thread.getCurrentCoroutine();
        assertNotNull(c);
    }

    @Test
    void stockPrintWorks() throws Exception {
        Env e = init();
        se.krka.kahlua.vm.LuaClosure c = se.krka.kahlua.luaj.compiler.LuaCompiler.loadstring("return pcall(function() print('x') end)", "p.lua", e.env);
        Object[] r = e.caller.pcall(e.thread, c);
        assertEquals(Boolean.TRUE, r[0], "r=" + Arrays.toString(r));
        assertEquals(Boolean.TRUE, r[1]);
    }

    @Test
    void getfenvWorks() throws Exception {
        Env e = init();
        se.krka.kahlua.vm.LuaClosure c = se.krka.kahlua.luaj.compiler.LuaCompiler.loadstring("return getfenv(0)", "g.lua", e.env);
        Object[] r = e.caller.pcall(e.thread, c);
        assertEquals(Boolean.TRUE, r[0], "r=" + Arrays.toString(r));
        assertSame(e.env, r[1]);
    }}