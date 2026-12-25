package pzluajit.vm;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/** A large mod list has far more hot code than LuaJIT's default 1000 traces; past the limit it throws all of them away. */
class TraceLimitTest {
    private static final String CODE = """
            local jit = require("jit")
            local stops, flushes = 0, 0
            jit.attach(function(what)
                if what == "stop" then stops = stops + 1 elseif what == "flush" then flushes = flushes + 1 end
            end, "trace")
            local fns = {}
            for i = 1, 3000 do
                fns[i] = loadstring("local n = ... local x = 0 for i = 1, n do x = x + i * " .. i .. " end return x")
            end
            for round = 1, 3 do
                for i = 1, #fns do fns[i](200) end
            end
            return stops, flushes
            """;

    @Test
    void manyHotFunctionsStayCompiled() {
        try (LuaState s = LuaState.create()) {
            Object[] r = s.doString("many.lua", CODE.getBytes(StandardCharsets.UTF_8));
            assertTrue(((Number) r[0]).intValue() >= 3000, "compiled " + r[0]);
            assertEquals(0, ((Number) r[1]).intValue(), "all compiled code was thrown away");
        }
    }
}
