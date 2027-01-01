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

    /**
     * A weak-keyed table still hands an object out after its finalizer ran (Lua's own rule), and the script may
     * keep it again. Stock Kahlua never invalidates it, so its handle must last as long as Lua can reach it.
     */
    @Test
    void weakKeyedTableKeepsHandle() throws Exception {
        Object o = new Object();
        s.setGlobal("isO", (JavaFunction) (frame, n) -> { frame.push(frame.get(0) == o); return 1; });
        s.setGlobal("o", o);
        s.doString("w.lua", "w = setmetatable({}, {__mode='k'}) w[o] = true o = nil collectgarbage()".getBytes());
        s.drainReleases();
        assertArrayEquals(new Object[]{true}, s.doString("w2.lua", "for k in pairs(w) do keep = k return isO(k) end".getBytes()));
        for (int i = 0; i < 3; i++) {
            s.doString("w3.lua", "collectgarbage()".getBytes());
            s.drainReleases();
        }
        assertArrayEquals(new Object[]{true}, s.doString("w4.lua", "return isO(keep)".getBytes()));
        int held = s.liveHandleCount();
        s.doString("w5.lua", "keep = nil".getBytes());
        for (int i = 0; i < 3; i++) {
            s.doString("w6.lua", "collectgarbage()".getBytes());
            s.drainReleases();
        }
        assertEquals(held - 1, s.liveHandleCount());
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

    @Test
    void exposedObjectUserdataReleasedAutomaticallyOnNextEntry() throws Exception {
        se.krka.kahlua.j2se.J2SEPlatform p = new se.krka.kahlua.j2se.J2SEPlatform();
        se.krka.kahlua.j2se.KahluaTableImpl env = (se.krka.kahlua.j2se.KahluaTableImpl) p.newEnvironment();
        LuaState st = env.state;
        se.krka.kahlua.j2se.KahluaTableImpl cm = (se.krka.kahlua.j2se.KahluaTableImpl) env.rawget("__classmetatables");
        se.krka.kahlua.j2se.KahluaTableImpl mt = st.newTable();
        mt.rawset("__index", st.newTable());
        cm.rawset(Holder.class, mt);

        int baseline = st.liveHandleCount();
        for (int i = 0; i < 500; i++) {
            st.setGlobal("h", new Holder());
        }
        st.setGlobal("h", null);
        // collectgarbage() queues __gc releases; the next Java entry (doString) drains them automatically
        st.doString("gc.lua", "collectgarbage() collectgarbage()".getBytes());
        st.doString("tick.lua", "return 1".getBytes());
        assertTrue(st.liveHandleCount() <= baseline + 50,
                "exposed userdata handles leaked: " + st.liveHandleCount() + " (baseline=" + baseline + ")");
        st.close();
    }

    @Test
    void luaExceptionCarriesLuaTrace() {
        pzluajit.vm.LuaException ex = org.junit.jupiter.api.Assertions.assertThrows(
                pzluajit.vm.LuaException.class,
                () -> s.doString("boom.lua", "local function f() error('kapow', 0) end\nlocal r = f()\nreturn r".getBytes()));
        assertTrue(ex.getMessage().contains("kapow"), ex.getMessage());
        assertTrue(ex.luaTrace != null && ex.luaTrace.contains("at f:1"), "trace=" + ex.luaTrace);
    }

    @Test
    void upvalueStateAddressPreservesFull64BitPointer() throws Exception {
        // Pointers above 2^53 lose low bits if round-tripped through IEEE-754 double.
        long highPtr = 0x5555_5555_5555_5557L;
        long[] observed = new long[1];
        java.lang.invoke.MethodHandle target = java.lang.invoke.MethodHandles.lookup().findStatic(
                BridgeTest.class,
                "captureUpvalueAddress",
                java.lang.invoke.MethodType.methodType(int.class, java.lang.foreign.MemorySegment.class));
        java.lang.foreign.MemorySegment stub = pzluajit.ffi.LuaJit.createUpcallStub(target);
        lastObservedAddress = 0L;
        s.lock.lock();
        try {
            java.lang.foreign.MemorySegment l = s.L();
            int base = pzluajit.ffi.LuaJit.getTop(l);
            try {
                pzluajit.ffi.LuaJit.pushLightUserdata(l, java.lang.foreign.MemorySegment.ofAddress(highPtr));
                pzluajit.ffi.LuaJit.pushCClosure(l, stub, 1);
                assertEquals(pzluajit.ffi.LuaJit.LUA_OK, pzluajit.ffi.LuaJit.pcall(l, 0, 0, 0));
                observed[0] = lastObservedAddress;
            } finally {
                pzluajit.ffi.LuaJit.setTop(l, base);
            }
        } finally {
            s.lock.unlock();
        }
        assertEquals(highPtr, observed[0]);
    }

    private static volatile long lastObservedAddress;

    private static int captureUpvalueAddress(java.lang.foreign.MemorySegment l) {
        lastObservedAddress = pzluajit.ffi.LuaJit.upvalueStateAddress(l);
        return 0;
    }

    @Test
    void staleFinalizerDoesNotReleaseReusedHandle() throws Exception {
        // Exercise LuaJIT incremental GC clearing weak userdataByHandle before __gc runs:
        // re-pushing the same Java object allocates a second userdata while the first is on mmudata.
        // The first userdata's stale __gc must never release the live handle or a subsequent JavaFunction.
        Object[] pinned = new Object[32];
        for (int i = 0; i < pinned.length; i++) {
            pinned[i] = new Object();
        }
        JavaFunction[] fns = new JavaFunction[64];
        for (int i = 0; i < fns.length; i++) {
            final double idx = i;
            fns[i] = (frame, n) -> {
                frame.push(idx);
                return 1;
            };
        }
        s.doString("setup.lua", "fns = {}; live = {}".getBytes());
        for (int round = 0; round < 40; round++) {
            for (int i = 0; i < pinned.length; i++) {
                s.setGlobal("tmp", pinned[i]);
            }
            s.setGlobal("tmp", null);
            // Incremental GC steps: separateudata + clearweak happens before all __gc finalizers drain.
            s.doString("step.lua", "for i = 1, 20 do local t = {i, i+1} end; collectgarbage('step', 1)".getBytes());
            for (int i = 0; i < pinned.length; i++) {
                s.setGlobal("tmp", pinned[i]);
                s.doString("pin.lua", ("live[" + (i + 1) + "] = tmp").getBytes());
            }
            if (round < fns.length) {
                s.setGlobal("fn", fns[round]);
                s.doString("fn.lua", ("fns[" + (round + 1) + "] = fn").getBytes());
            }
            s.doString("drop.lua", "for i = 1, #live do live[i] = nil end; collectgarbage('step', 1)".getBytes());
        }
        s.doString("fin.lua", "collectgarbage('collect'); collectgarbage('collect')".getBytes());
        s.drainReleases();

        for (int i = 0; i < 40; i++) {
            Object[] r = s.doString("call.lua", ("return fns[" + (i + 1) + "]()").getBytes());
            assertArrayEquals(new Object[]{(double) i}, r, "JavaFunction " + i + " corrupted");
        }
    }
}
