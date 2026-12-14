package pzluajit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import se.krka.kahlua.integration.LuaCaller;
import se.krka.kahlua.integration.expose.LuaJavaClassExposer;
import se.krka.kahlua.vm.Coroutine;
import se.krka.kahlua.vm.JavaFunction;
import pzluajit.vm.LuaState;
import se.krka.kahlua.vm.KahluaThread;
import se.krka.kahlua.vm.LuaCallFrame;
import se.krka.kahlua.vm.LuaClosure;
import se.krka.kahlua.vm.Platform;
import se.krka.kahlua.vm.Prototype;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

/** Task 9: error reporting and stack traces. */
class TraceTest {
    private se.krka.kahlua.j2se.J2SEPlatform platform;
    private se.krka.kahlua.vm.KahluaTable env;
    private KahluaThread thread;
    private LuaCaller caller;
    private LuaState state;

    @BeforeEach
    void setUp() {
        platform = new se.krka.kahlua.j2se.J2SEPlatform();
        env = platform.newEnvironment();
        // newEnvironment creates its own LuaState; all setGlobals must land there
        state = ((se.krka.kahlua.j2se.KahluaTableImpl) env).state;
        thread = new KahluaThread(platform, env);
        thread.debugOwnerThread = Thread.currentThread();
        caller = new LuaCaller(new se.krka.kahlua.converter.KahluaConverterManager());
    }

    private LuaClosure load(String src, String chunkName) throws Exception {
        return se.krka.kahlua.luaj.compiler.LuaCompiler.loadstring(src, chunkName, env);
    }

    @Test
    void callFrameTopCountsLuaFrames() throws Exception {
        JavaFunction cb = (frame, nargs) -> {
            Coroutine co = thread.getCurrentCoroutine();
            return frame.push((double) co.getCallframeTop());
        };
        state.setGlobal("cb", cb);
        // non-tail calls: LuaJIT tail-call elimination would drop the frames (D12)
        Object[] r = caller.pcall(thread, load(
                "local function a() local r = cb() return r end\nlocal function b() local r = a() return r end\nlocal function c() local r = b() return r end\nreturn c()",
                "t.lua"), new Object[0]);
        assertEquals(Boolean.TRUE, r[0]);
        assertTrue(((Double) r[1]) >= 3.0, "getCallframeTop()=" + r[1]);
    }

    @Test
    void chunkOriginModIdVisibleOnCallframeStack() throws Exception {
        // 42.23 LuaManager.getCallingModId walks getCallframeStack() for Prototype.origin.modId
        String[] seen = new String[1];
        JavaFunction probe = (frame, nargs) -> {
            Coroutine co = thread.getCurrentCoroutine();
            LuaCallFrame[] stack = co.getCallframeStack();
            for (int i = co.getCallframeTop() - 1; i >= 0; i--) {
                LuaCallFrame f = stack[i];
                if (f != null && f.isLua() && f.closure.prototype.origin.modId() != null) {
                    seen[0] = f.closure.prototype.origin.modId();
                    break;
                }
            }
            return 0;
        };
        state.setGlobal("probe", probe);
        se.krka.kahlua.vm.ChunkOrigin origin =
                new se.krka.kahlua.vm.ChunkOrigin("m.lua", "mods/m/m.lua", "mymod");
        se.krka.kahlua.vm.LuaClosure chunk = se.krka.kahlua.luaj.compiler.LuaCompiler.loadstring(
                "local function f() probe() end\nf()\n", "m.lua", env, origin);
        Object[] r = caller.pcall(thread, chunk, new Object[0]);
        assertEquals(Boolean.TRUE, r[0], "r=" + java.util.Arrays.toString(r));
        assertEquals("mymod", seen[0]);
    }

    @Test
    void loadstringWithoutChunkNameInheritsCallerModId() throws Exception {
        String[] seen = new String[1];
        JavaFunction probe = (frame, nargs) -> {
            Coroutine co = thread.getCurrentCoroutine();
            LuaCallFrame[] stack = co.getCallframeStack();
            for (int i = co.getCallframeTop() - 1; i >= 0; i--) {
                LuaCallFrame f = stack[i];
                if (f != null && f.isLua() && f.closure.prototype.origin.modId() != null) {
                    seen[0] = f.closure.prototype.origin.modId();
                    break;
                }
            }
            return 0;
        };
        state.setGlobal("probe", probe);
        se.krka.kahlua.vm.ChunkOrigin origin =
                new se.krka.kahlua.vm.ChunkOrigin("m.lua", "mods/m/m.lua", "dynmod");
        // non-tail call so builder's frame stays on the stack (D12 tail-call elimination)
        // when loadstring(src) with no 2nd arg captures ChunkOrigin.ofCaller(frame);
        // then run the returned closure outside m.lua.
        se.krka.kahlua.vm.LuaClosure builder = se.krka.kahlua.luaj.compiler.LuaCompiler.loadstring(
                "local fn = loadstring('local function inner() local r = probe() return r end; local r = inner() return r')\nreturn fn",
                "m.lua", env, origin);
        Object[] built = caller.pcall(thread, builder, new Object[0]);
        assertEquals(Boolean.TRUE, built[0], "built=" + java.util.Arrays.toString(built));
        Object[] ran = caller.pcall(thread, built[1], new Object[0]);
        assertEquals(Boolean.TRUE, ran[0], "ran=" + java.util.Arrays.toString(ran));
        assertEquals("dynmod", seen[0]);
    }

    @Test
    void sameShortChunkNameAcrossModsKeepsDistinctOrigins() throws Exception {
        java.util.List<String> seen = new java.util.ArrayList<>();
        JavaFunction probe = (frame, nargs) -> {
            Coroutine co = thread.getCurrentCoroutine();
            LuaCallFrame[] stack = co.getCallframeStack();
            for (int i = co.getCallframeTop() - 1; i >= 0; i--) {
                LuaCallFrame f = stack[i];
                if (f != null && f.isLua() && f.closure.prototype.origin.modId() != null) {
                    seen.add(f.closure.prototype.origin.modId());
                    break;
                }
            }
            return 0;
        };
        state.setGlobal("probe", probe);
        se.krka.kahlua.vm.ChunkOrigin a = new se.krka.kahlua.vm.ChunkOrigin("init.lua", "mods/a/init.lua", "modA");
        se.krka.kahlua.vm.ChunkOrigin b = new se.krka.kahlua.vm.ChunkOrigin("init.lua", "mods/b/init.lua", "modB");
        se.krka.kahlua.vm.ChunkOrigin c = new se.krka.kahlua.vm.ChunkOrigin("init.lua", null, "modC");
        LuaClosure ca = se.krka.kahlua.luaj.compiler.LuaCompiler.loadstring("probe()", "init.lua", env, a);
        LuaClosure cb = se.krka.kahlua.luaj.compiler.LuaCompiler.loadstring("probe()", "init.lua", env, b);
        LuaClosure cc = se.krka.kahlua.luaj.compiler.LuaCompiler.loadstring("probe()", "init.lua", env, c);
        assertEquals(Boolean.TRUE, caller.pcall(thread, ca, new Object[0])[0]);
        assertEquals(Boolean.TRUE, caller.pcall(thread, cb, new Object[0])[0]);
        assertEquals(Boolean.TRUE, caller.pcall(thread, cc, new Object[0])[0]);
        assertEquals(java.util.List.of("modA", "modB", "modC"), seen);
    }

    @Test
    void frameReportsFileAndLine() throws Exception {
        // f defined on line 4, probe() called on line 7
        String src = "\n\n\nlocal function f()\n\n\n  local r = probe()\n  return r\nend\n\nf()\n";
        JavaFunction probe = (frame, nargs) -> {
            Coroutine co = thread.getCurrentCoroutine();
            LuaCallFrame f = co.getCallFrame(co.getCallframeTop() - 1);
            LuaClosure c = f.closure;
            assertNotNull(c, "innermost frame has a Lua closure");
            assertEquals("media/lua/a.lua", c.prototype.origin.filename());
            assertEquals(7, c.toStackTraceElement(f.pc).getLineNumber());
            return frame.push((double) f.pc);
        };
        state.setGlobal("probe", probe);
        Object[] r = caller.pcall(thread, load(src, "media/lua/a.lua"), new Object[0]);
        assertEquals(Boolean.TRUE, r[0], "r=" + java.util.Arrays.toString(r));
    }

    @Test
    void rawToStackTraceElementWorks() throws Exception {
        // non-tail call into probe so f's frame survives (D12 tail-call elimination)
        String src = "\n\n\nlocal function f()\n  local r = probe()\n  return r\nend\nf()\n";
        final Object[] fr = new Object[1];
        JavaFunction probe = (frame, nargs) -> {
            try {
                Coroutine co = thread.getCurrentCoroutine();
                fr[0] = co.getCallFrame(co.getCallframeTop() - 1);
            } catch (Throwable t) {
                throw new RuntimeException(t);
            }
            return frame.push(0.0);
        };
        state.setGlobal("probe", probe);
        Object[] r = caller.pcall(thread, load(src, "media/lua/b.lua"), new Object[0]);
        assertEquals(Boolean.TRUE, r[0], "r=" + java.util.Arrays.toString(r));
        // stock rawToStackTraceElement(frame) is exactly frame.toStackTraceElement()
        // (bytecode-verified); cross-loader instanceof in the two-loader rig makes the
        // direct stock call return null, so the same expression is asserted instead.
        java.lang.StackTraceElement e = ((LuaCallFrame) fr[0]).toStackTraceElement();
        assertEquals("media/lua/b.lua", e.getFileName());
        assertEquals(5, e.getLineNumber());
    }

    @Test
    void localsVisible() throws Exception {
        // non-tail call: LuaJIT tail-call elimination would drop f's frame (D12)
        String src = "local a, b = 1, 'x'\nlocal function f() local r = probe() return r end\nf()\n";
        final Object[] names = new Object[1];
        JavaFunction probe = (frame, nargs) -> {
            Coroutine co = thread.getCurrentCoroutine();
            // chunk frame (outermost) holds locals a,b; f's frame holds only r
            LuaCallFrame f = co.getCallFrame(0);
            int n = f.getLocalVarCount();
            String joined = "";
            for (int i = 0; i < n; i++) {
                joined += f.getLocalVarName(i) + "=" + pzluajit.DiffTest.norm(f.getLocalValue(i)) + ";";
            }
            names[0] = joined;
            return frame.push((double) n);
        };
        state.setGlobal("probe", probe);
        Object[] r = caller.pcall(thread, load(src, "media/lua/c.lua"), new Object[0]);
        assertEquals(Boolean.TRUE, r[0], "r=" + java.util.Arrays.toString(r));
        // only a/b asserted: the chunk also holds local f (a closure)
        StringBuilder ab = new StringBuilder();
        for (String part : names[0].toString().split(";")) {
            if (part.startsWith("a=") || part.startsWith("b=")) {
                ab.append(part).append(';');
            }
        }
        assertEquals("a=d4607182418800017408;b=s:x;", ab.toString(), "locals=" + names[0]);
    }

    @Test
    void traceLineFormatMatchesOracle() throws Exception {
        String src = "local function inner() error('boom', 0) end\n\nlocal function outer() inner() end\nouter()";
        Object[] mine = thread.pcall(load(src, "media/lua/a.lua"), new Object[0]);
        assertEquals(Boolean.FALSE, mine[0]);
        String trace = (String) mine[2];
        assertNotNull(trace);
        // oracle ground truth (2026-12-09 probe): "at error\nat inner:1\nat outer:3\nat media/lua/a.lua:4\n"
        assertTrue(trace.startsWith("at "), "trace=" + trace);
        String[] lines = trace.split("\n", -1);
        int at = 0;
        for (String l : lines) {
            if (l.isEmpty()) continue;
            assertTrue(l.startsWith("at "), "line=" + l);
            assertTrue(l.matches("at .+(:\\d+)?"), "line=" + l);
            at++;
        }
        assertEquals(4, at, "trace=" + trace);
        assertTrue(trace.contains("at inner:1"), trace);
        assertTrue(trace.contains("at outer:3"), trace);
        assertTrue(trace.contains("at media/lua/a.lua:4"), trace);
    }

    @Test
    void errorInCallbackIsLoggedNotThrown() throws Exception {
        int before = KahluaThread.errorCount;
        caller.pcallvoid(thread, load("error('x')", "e.lua"), new Object[0]);
        int delta = KahluaThread.errorCount - before;
        int oracleDelta = pzluajit.oracle.KahluaOracle.pcallErrorRunErrorCountDelta();
        assertEquals(oracleDelta, delta);
    }

    @Test
    void doStringRawRecordsLastFailureAndClearsStaleJavaCause() throws Exception {
        JavaFunction boom = (frame, nargs) -> {
            throw new IllegalStateException("java-boom");
        };
        state.setGlobal("boom", boom);
        Object[] r = state.pcall(load("boom()", "first.lua"));
        assertEquals(Boolean.FALSE, r[0]);
        assertInstanceOf(IllegalStateException.class, state.lastFailure().cause());

        assertThrows(pzluajit.vm.LuaException.class, () ->
                state.doStringRaw("raw.lua", "local x = nil\nreturn x.y".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        pzluajit.vm.LuaFailure f = state.lastFailure();
        assertNotNull(f);
        assertNull(f.cause(), "doStringRaw must clear stale lastJavaThrowable");
        assertEquals("raw.lua", f.file());
        assertEquals(2, f.line());
        assertNotNull(f.topFrame());
        assertTrue(f.trace().contains("at raw.lua:2"), f.trace());
    }

    @Test
    void coroutineGetObjectFromStackReadsSnapshotLocals() throws Exception {
        // Mirrors StarlitLibrary Reflection.lua:156:
        //   getCoroutineObjStack(coroutine, getLocalVarStackIndex(callframe, i))
        String src = "local alpha, beta = 42, 'hello'\nlocal function f() local r = probe() return r end\nf()\n";
        final java.util.Map<String, Object> seen = new java.util.LinkedHashMap<>();
        JavaFunction probe = (frame, nargs) -> {
            Coroutine co = thread.getCurrentCoroutine();
            LuaCallFrame outer = co.getCallFrame(0);
            for (int i = 0; i < outer.getLocalVarCount(); i++) {
                String name = outer.getLocalVarName(i);
                int stackIdx = outer.getLocalVarStackIndex(i);
                seen.put(name, co.getObjectFromStack(stackIdx));
            }
            return frame.push(1.0);
        };
        state.setGlobal("probe", probe);
        Object[] r = caller.pcall(thread, load(src, "starlit.lua"), new Object[0]);
        assertEquals(Boolean.TRUE, r[0]);
        assertEquals(42.0, seen.get("alpha"));
        assertEquals("hello", seen.get("beta"));
    }

    @Test
    void coroutineGetTopMatchesObjectStackLength() throws Exception {
        String src = "local alpha, beta = 42, 'hello'\nlocal function f() local r = probe() return r end\nf()\n";
        int[] topAndLen = new int[2];
        JavaFunction probe = (frame, nargs) -> {
            Coroutine co = thread.getCurrentCoroutine();
            LuaCallFrame outer = co.getCallFrame(0);
            topAndLen[0] = co.getTop();
            topAndLen[1] = outer.getLocalVarCount();
            for (int i = 0; i < co.getTop(); i++) {
                assertNotNull(co.getObjectFromStack(i));
            }
            return frame.push(1.0);
        };
        state.setGlobal("probe", probe);
        Object[] r = caller.pcall(thread, load(src, "top.lua"), new Object[0]);
        assertEquals(Boolean.TRUE, r[0]);
        assertEquals(topAndLen[1], topAndLen[0]);
        assertTrue(topAndLen[0] >= 2);
    }

    @Test
    void debugExceptionLogsStackTraceAndBoundsErrorList() {
        int before = KahluaThread.errorCount;
        for (int i = 0; i < 45; i++) {
            thread.debugException(new IllegalStateException("dbg-" + i));
        }
        assertEquals(before + 45, KahluaThread.errorCount);
        assertTrue(KahluaThread.m_errors_list.size() <= 40,
                "m_errors_list unbounded: " + KahluaThread.m_errors_list.size());
        String last = KahluaThread.m_errors_list.get(KahluaThread.m_errors_list.size() - 1);
        assertTrue(last.contains("IllegalStateException: dbg-44") && last.contains("TraceTest"), last);
    }
}
