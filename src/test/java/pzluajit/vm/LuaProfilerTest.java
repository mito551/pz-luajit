package pzluajit.vm;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import se.krka.kahlua.converter.KahluaConverterManager;
import se.krka.kahlua.integration.expose.LuaJavaClassExposer;
import se.krka.kahlua.j2se.J2SEPlatform;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.KahluaThread;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class LuaProfilerTest {
    private static final String CODE = """
            local function busy(n)
                local x = 0
                for i = 1, n do
                    x = (x + i * 7) % 1000003
                end
                return x
            end
            local calls = 0
            while calls < 60 do
                busy(3000000)
                calls = calls + 1
            end
            """;

    @Test
    @EnabledOnOs(OS.LINUX)
    void namesTheHotLineAndItsState() {
        LuaProfiler.on = true;
        LuaState s = null;
        try {
            J2SEPlatform platform = new J2SEPlatform();
            KahluaTable env = platform.newEnvironment();
            new KahluaThread(platform, env);
            s = LuaState.current();
            assertNotNull(s.profile, "the profiler must load");

            Object[] r = s.pcall(s.loadAndWrap(CODE.getBytes(StandardCharsets.UTF_8), "hot.lua", env));
            assertEquals(Boolean.TRUE, r[0], () -> String.valueOf(r[1]));

            String raw = LuaProfiler.take();
            String summary = LuaProfiler.summary();
            assertTrue(raw.lines().anyMatch(l -> l.matches("N .*hot\\.lua:10;hot\\.lua:[345] \\d+(\\.0)?")), raw);
            String first = summary.lines().skip(5).findFirst().orElse("");
            assertTrue(first.matches(".*hot\\.lua:[345]"), summary);
            assertTrue(summary.matches("(?s).*\\d+ .*stop=\\d+.*"), summary);
            assertFalse(LuaProfiler.take().contains("hot.lua"), "taking the samples starts a new window");
        } finally {
            LuaProfiler.on = false;
            if (s != null) {
                s.close();
            }
        }
    }

    public static class Thing {
        private double size = 3;

        public double getSize() {
            return size;
        }

        public String describe(String what) {
            return what + size;
        }
    }

    @Test
    @EnabledOnOs(OS.LINUX)
    void countsTheJavaFunctionsLuaCalls() {
        LuaProfiler.on = true;
        LuaState s = null;
        try {
            J2SEPlatform platform = new J2SEPlatform();
            KahluaTable env = platform.newEnvironment();
            new KahluaThread(platform, env);
            s = LuaState.current();
            new LuaJavaClassExposer(new KahluaConverterManager(), platform, env, env) {
                @Override
                public boolean shouldExpose(Class<?> type) {
                    return type == Thing.class;
                }
            }.exposeLikeJavaRecursively(Thing.class, env);
            env.rawset("thing", new Thing());
            LuaProfiler.takeJava();

            String code = "for i = 1, 7 do thing:describe('x') end for i = 1, 1000 do thing:getSize() end";
            Object[] r = s.pcall(s.loadAndWrap(code.getBytes(StandardCharsets.UTF_8), "calls.lua", env));
            assertEquals(Boolean.TRUE, r[0], () -> String.valueOf(r[1]));

            String calls = LuaProfiler.takeJava();
            assertTrue(calls.lines().anyMatch(l -> l.matches("7 \\d+\\.\\d{3} Thing\\.describe")), calls);
            assertTrue(calls.lines().anyMatch(l -> l.matches("\\d+ 0\\.000 Thing\\.getSize \\(leaf\\)")), calls);
            assertEquals("", LuaProfiler.takeJava(), "taking the counts starts a new window");
        } finally {
            LuaProfiler.on = false;
            if (s != null) {
                s.close();
            }
        }
    }
}
