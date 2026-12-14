package pzluajit.vm;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class StatsTest {
    @Test
    void activeStateAndSampleWorkOffCreatorThread() throws Exception {
        LuaState s = LuaState.create();
        LuaState.setPrimary(s);
        try {
            AtomicReference<String> out = new AtomicReference<>();
            AtomicReference<Throwable> err = new AtomicReference<>();
            Thread daemon = new Thread(() -> {
                try {
                    assertNull(LuaState.current(), "daemon thread has no ThreadLocal state");
                    LuaState active = LuaState.activeStateForStats();
                    assertSame(s, active);
                    out.set(Stats.sample(active));
                } catch (Throwable t) {
                    err.set(t);
                }
            }, "test-stats-daemon");
            daemon.start();
            daemon.join(5_000);
            assertNull(err.get(), () -> "daemon failed: " + err.get());
            String line = out.get();
            assertNotNull(line);
            assertTrue(line.matches("stats: handles=\\d+ proxies=\\d+ luaKB=\\d+"), line);
        } finally {
            s.close();
        }
    }
}
