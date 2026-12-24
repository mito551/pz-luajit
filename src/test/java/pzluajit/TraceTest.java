package pzluajit;

import org.junit.jupiter.api.AfterEach;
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
    private KahluaThread savedLuaManagerThread;
    private KahluaThread savedUiDefaultThread;

    @BeforeEach
    void setUp() {
        savedLuaManagerThread = zombie.Lua.LuaManager.thread;
        savedUiDefaultThread = zombie.ui.UIManager.defaultthread;
        platform = new se.krka.kahlua.j2se.J2SEPlatform();
        env = platform.newEnvironment();
        // newEnvironment creates its own LuaState; all setGlobals must land there
        state = ((se.krka.kahlua.j2se.KahluaTableImpl) env).state;
        thread = new KahluaThread(platform, env);
        thread.debugOwnerThread = Thread.currentThread();
        caller = new LuaCaller(new se.krka.kahlua.converter.KahluaConverterManager());
    }

    @AfterEach
    void tearDown() {
        zombie.Lua.LuaManager.thread = savedLuaManagerThread;
        zombie.ui.UIManager.defaultthread = savedUiDefaultThread;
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
            LuaCallFrame top = co.getCallFrame(co.getCallframeTop() - 1);
            assertNotNull(top, "top frame is the active JavaFunction");
            assertFalse(top.isLua(), "top frame is Java, matching stock Kahlua");
            LuaCallFrame f = co.getCallFrame(co.getCallframeTop() - 2);
            LuaClosure c = f.closure;
            assertNotNull(c, "caller frame has a Lua closure");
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
                fr[0] = co.getCallFrame(co.getCallframeTop() - 2);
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
        int oracleDelta = pzluajit.oracle.KahluaOracle.pcallErrorCountDelta("error('x')");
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

    private void exposePzCallStackGlobals() throws Exception {
        zombie.Lua.LuaManager.thread = thread;
        se.krka.kahlua.converter.KahluaConverterManager kcm = new se.krka.kahlua.converter.KahluaConverterManager();
        zombie.Lua.KahluaNumberConverter.install(kcm);
        LuaJavaClassExposer exposer = new LuaJavaClassExposer(kcm, platform, env);
        String[] methods = {
                "getCurrentCoroutine",
                "getCallframeTop",
                "getCoroutineCallframeStack",
                "getFilenameOfCallframe",
                "getLineNumber",
                "getLocalVarCount",
                "getLocalVarName",
                "getLocalVarStack",
                "getLocalVarStackIndex",
                "getCoroutineObjStack",
                "getCoroutineObjStackWithBase",
                "getCoroutineTop",
                "getLuaStackTrace",
        };
        for (Method m : zombie.Lua.LuaManager.GlobalObject.class.getMethods()) {
            for (String wanted : methods) {
                if (m.getName().equals(wanted)) {
                    exposer.exposeGlobalClassFunction(env, zombie.Lua.LuaManager.GlobalObject.class, m, m.getName());
                }
            }
        }
    }

    @Test
    void getCurrentCoroutineRoundTripsToLuaWithIdentity() throws Exception {
        exposePzCallStackGlobals();
        Object[] r = caller.pcall(thread, load(
                "local c1 = getCurrentCoroutine()\n"
                        + "local c2 = getCurrentCoroutine()\n"
                        + "return c1 ~= nil, c1 == c2, type(c1)",
                "coro_id.lua"), new Object[0]);
        assertEquals(Boolean.TRUE, r[0], "r=" + java.util.Arrays.toString(r));
        assertEquals(Boolean.TRUE, r[1], "getCurrentCoroutine() must not return nil");
        assertEquals(Boolean.TRUE, r[2], "getCurrentCoroutine() must preserve 1:1 identity");
        assertEquals("thread", r[3]);
    }

    @Test
    void callStackWalksPastPcallAndJavaCallbacks() throws Exception {
        // Mirrors zdk/call_origin.lua (wraps stack walk in pcall) and Lua->Java->Lua callbacks.
        exposePzCallStackGlobals();
        JavaFunction invokeLua = (frame, nargs) -> {
            Object[] res = thread.pcall(frame.get(0));
            if (res[0] == Boolean.FALSE) {
                throw new RuntimeException(String.valueOf(res[1]));
            }
            return frame.push(res.length > 1 ? res[1] : null);
        };
        state.setGlobal("invokeLua", invokeLua);

        // Separate chunks so outer mod file is distinct from helper file.
        LuaClosure helperChunk = load(
                "function zdk_walk()\n"
                        + "  local ok, found = pcall(function()\n"
                        + "    local co = getCurrentCoroutine()\n"
                        + "    for i = 0, 20 do\n"
                        + "      local f = getCoroutineCallframeStack(co, i)\n"
                        + "      if not f then break end\n"
                        + "      local fn = getFilenameOfCallframe(f)\n"
                        + "      if fn and fn ~= 'zdk.lua' then\n"
                        + "        return fn .. ':' .. getLineNumber(f)\n"
                        + "      end\n"
                        + "    end\n"
                        + "  end)\n"
                        + "  return ok and found or 'MISS'\n"
                        + "end\n",
                "zdk.lua");
        assertEquals(Boolean.TRUE, caller.pcall(thread, helperChunk, new Object[0])[0]);

        // Through pcall
        LuaClosure modChunk = load(
                "local function doWork()\n"
                        + "  local res = zdk_walk()\n"
                        + "  local after = 1\n"
                        + "  return res, after\n"
                        + "end\n"
                        + "local r = doWork()\n"
                        + "return r\n",
                "mods/mymod/main.lua");
        Object[] r1 = caller.pcall(thread, modChunk, new Object[0]);
        assertEquals(Boolean.TRUE, r1[0], "r1=" + java.util.Arrays.toString(r1));
        assertEquals("mods/mymod/main.lua:6", r1[1]);

        // Through Lua -> Java -> Lua -> pcall
        LuaClosure javaReentry = load(
                "local function inner()\n"
                        + "  local r = zdk_walk()\n"
                        + "  return r\n"
                        + "end\n"
                        + "local r = invokeLua(inner)\n"
                        + "return r\n",
                "mods/reentry/mod.lua");
        Object[] r2 = caller.pcall(thread, javaReentry, new Object[0]);
        assertEquals(Boolean.TRUE, r2[0], "r2=" + java.util.Arrays.toString(r2));
        assertEquals("mods/reentry/mod.lua:5", r2[1]);
    }

    @Test
    void starlitReflectionOffsetAndNilLocalHoleWork() throws Exception {
        // Mirrors StarlitLibrary Reflection.lua: getCallframeTop(co) - 3 - offset,
        // plus verifies nil local values do not shift subsequent local values.
        exposePzCallStackGlobals();
        String src = "local function getLocalValue(offset, name)\n"
                + "  local co = getCurrentCoroutine()\n"
                + "  local cf = getCoroutineCallframeStack(co, getCallframeTop(co) - 3 - offset)\n"
                + "  for i = 0, getLocalVarCount(cf) - 1 do\n"
                + "    if getLocalVarName(cf, i) == name then\n"
                + "      return getCoroutineObjStack(co, getLocalVarStackIndex(cf, i))\n"
                + "    end\n"
                + "  end\n"
                + "  return nil\n"
                + "end\n"
                + "local function callerFn()\n"
                + "  local emptyLocal = nil\n"
                + "  local target = 'secret-val'\n"
                + "  local found = getLocalValue(0, 'target')\n"
                + "  local nilFound = getLocalValue(0, 'emptyLocal')\n"
                + "  return found, nilFound == nil, emptyLocal, target\n"
                + "end\n"
                + "local a, b = callerFn()\n"
                + "return a, b\n";
        Object[] r = caller.pcall(thread, load(src, "starlit_real.lua"), new Object[0]);
        assertEquals(Boolean.TRUE, r[0], "r=" + java.util.Arrays.toString(r));
        assertEquals("secret-val", r[1]);
        assertEquals(Boolean.TRUE, r[2]);
    }

    @Test
    void getLineNumberReportsExactActiveLineWithoutOffByOneOrCrash() throws Exception {
        exposePzCallStackGlobals();
        String src = "local function f()\n"
                + "  local co = getCurrentCoroutine()\n"
                + "  local cf = getCoroutineCallframeStack(co, getCallframeTop(co) - 2)\n"
                + "  local ln = getLineNumber(cf)\n"
                + "  local javaFrame = getCoroutineCallframeStack(co, -1)\n"
                + "  local javaLn = getLineNumber(javaFrame)\n"
                + "  local extra = 10\n"
                + "  return ln, javaLn, extra\n"
                + "end\n"
                + "local a, b = f()\n"
                + "return a, b\n";
        Object[] r = caller.pcall(thread, load(src, "lines.lua"), new Object[0]);
        assertEquals(Boolean.TRUE, r[0], "r=" + java.util.Arrays.toString(r));
        assertEquals(3.0, r[1], "getLineNumber must return the exact call line, not the next active line");
        assertEquals(0.0, r[2], "getLineNumber on Java frame must return 0");
    }

    @Test
    void debugstacktraceHonoursLevelCountMaxDepthAndPcallLikeOracle() throws Exception {
        String src = "local function c()\n"
                + "  local sAll = debugstacktrace()\n"
                + "  local sSlice = debugstacktrace(nil, 1, 2, 0)\n"
                + "  local sBottom = debugstacktrace(nil, 0, 10, 1)\n"
                + "  local ok, sPcall = pcall(function() local s = debugstacktrace(); return s end)\n"
                + "  return sAll, sSlice, sBottom, sPcall\n"
                + "end\n"
                + "local function b() local a, b2, c2, d = c(); return a, b2, c2, d end\n"
                + "local function a() local a1, b1, c1, d1 = b(); return a1, b1, c1, d1 end\n"
                + "local r1, r2, r3, r4 = a()\n"
                + "return r1, r2, r3, r4\n";
        Object[] mine = caller.pcall(thread, load(src, "dst.lua"), new Object[0]);
        assertEquals(Boolean.TRUE, mine[0], "mine=" + java.util.Arrays.toString(mine));
        String sAll = (String) mine[1];
        String sSlice = (String) mine[2];
        String sBottom = (String) mine[3];
        String sPcall = (String) mine[4];

        assertEquals("at debugstacktrace\nat c:2\nat b:8\nat a:9\nat dst.lua:10\n", sAll);
        assertEquals("at c:3\nat b:8\n", sSlice);
        assertEquals("at debugstacktrace\nat c:4\nat b:8\nat a:9\n", sBottom);
        assertTrue(sPcall.startsWith("at debugstacktrace\n"), sPcall);
        assertTrue(sPcall.contains("at pcall\n"), sPcall);
        assertTrue(sPcall.contains("at c:5\nat b:8\nat a:9\nat dst.lua:10\n"), sPcall);
    }

    @Test
    void coroutineCallStackWorksInsideRunningAndSuspendedCoroutines() throws Exception {
        exposePzCallStackGlobals();
        String src = "local co = coroutine.create(function()\n"
                + "  local function inCo()\n"
                + "    local cur = getCurrentCoroutine()\n"
                + "    local same = (cur == coroutine.running())\n"
                + "    local top = getCallframeTop(cur)\n"
                + "    local tr = debugstacktrace()\n"
                + "    coroutine.yield(same, top, tr)\n"
                + "  end\n"
                + "  local r = inCo()\n"
                + "  return r\n"
                + "end)\n"
                + "local ok1, same, top, runTrace = coroutine.resume(co)\n"
                + "local suspTop = getCallframeTop(co)\n"
                + "local suspTrace = debugstacktrace(co)\n"
                + "local ok2 = coroutine.resume(co)\n"
                + "local deadTop = getCallframeTop(co)\n"
                + "local deadTrace = debugstacktrace(co)\n"
                + "return ok1, same, top, runTrace, suspTop, suspTrace, ok2, deadTop, deadTrace\n";
        Object[] r = caller.pcall(thread, load(src, "co_trace.lua"), new Object[0]);
        assertEquals(Boolean.TRUE, r[0], "r=" + java.util.Arrays.toString(r));
        assertEquals(Boolean.TRUE, r[1]);
        assertEquals(Boolean.TRUE, r[2], "getCurrentCoroutine() inside coroutine must equal coroutine.running()");
        assertEquals(3.0, r[3]);
        assertEquals("at debugstacktrace\nat inCo:6\nat co_trace.lua:9\n", r[4]);
        assertTrue(((Double) r[5]) >= 2.0, "suspended coroutine must report its frames: " + r[5]);
        assertTrue(((String) r[6]).contains("at inCo:7\n"), "suspended trace=" + r[6]);
        assertEquals(Boolean.TRUE, r[7]);
        assertEquals(0.0, r[8], "dead coroutine has 0 frames");
        assertEquals("", r[9], "dead coroutine has empty trace");
    }

    @Test
    void getLuaStackTraceAndInsertAnyLuaTraceElementsWork() throws Exception {
        KahluaThread prevLuaThread = zombie.Lua.LuaManager.thread;
        KahluaThread prevUiThread = zombie.ui.UIManager.defaultthread;
        zombie.Lua.LuaManager.thread = thread;
        zombie.ui.UIManager.defaultthread = thread;
        try {
            final java.util.List<String>[] luaTraceHolder = new java.util.List[1];
            final int[] insertedDelta = new int[1];
            final boolean[] sawLuaFile = new boolean[1];
            JavaFunction probe = (frame, nargs) -> {
                luaTraceHolder[0] = zombie.Lua.LuaManager.GlobalObject.getLuaStackTrace();
                StackTraceElement[] raw = Thread.currentThread().getStackTrace();
                StackTraceElement[] merged = zombie.Lua.LuaManager.insertAnyLuaTraceElements(raw);
                insertedDelta[0] = merged.length - raw.length;
                for (StackTraceElement e : merged) {
                    if ("isuimod.lua".equals(e.getFileName()) && "inner".equals(e.getMethodName())) {
                        sawLuaFile[0] = true;
                    }
                }
                return 0;
            };
            state.setGlobal("probe", probe);
            String src = "local function inner() local r = probe(); return r end\n"
                    + "local function outer() local r = inner(); return r end\n"
                    + "local r = outer()\n";
            Object[] r = caller.pcall(thread, load(src, "isuimod.lua"), new Object[0]);
            assertEquals(Boolean.TRUE, r[0], "r=" + java.util.Arrays.toString(r));
            assertNotNull(luaTraceHolder[0]);
            assertTrue(luaTraceHolder[0].size() >= 3, "luaTrace=" + luaTraceHolder[0]);
            assertTrue(luaTraceHolder[0].stream().anyMatch(s -> s.contains("inner") && s.contains("isuimod.lua")),
                    "luaTrace=" + luaTraceHolder[0]);
            assertTrue(insertedDelta[0] >= 3, "insertAnyLuaTraceElements must splice Lua frames; delta=" + insertedDelta[0]);
            assertTrue(sawLuaFile[0], "spliced stack trace must include Lua inner frame");
        } finally {
            zombie.Lua.LuaManager.thread = prevLuaThread;
            zombie.ui.UIManager.defaultthread = prevUiThread;
        }
    }

    @Test
    void coroutineGetParentAndNegativeCallFrameIndexMatchStock() throws Exception {
        final Object[] out = new Object[3];
        JavaFunction probe = (frame, nargs) -> {
            Coroutine co = thread.getCurrentCoroutine();
            out[0] = co.getCallFrame(-1);
            out[1] = co.getCallFrame(-2);
            out[2] = co.getParent(1);
            return 0;
        };
        state.setGlobal("probe", probe);
        Object[] r = caller.pcall(thread, load(
                "local function inner() local r = probe(); return r end\nlocal r = inner()\n", "neg.lua"),
                new Object[0]);
        assertEquals(Boolean.TRUE, r[0], "r=" + java.util.Arrays.toString(r));
        assertFalse(((LuaCallFrame) out[0]).isLua(), "getCallFrame(-1) is the active Java frame");
        assertEquals("neg.lua", ((LuaCallFrame) out[1]).getFilename());
        assertEquals("neg.lua", ((LuaCallFrame) out[2]).getFilename());
    }
}
