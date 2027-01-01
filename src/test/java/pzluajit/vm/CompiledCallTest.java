package pzluajit.vm;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import se.krka.kahlua.converter.KahluaConverterManager;
import se.krka.kahlua.integration.expose.LuaJavaClassExposer;
import se.krka.kahlua.j2se.J2SEPlatform;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.KahluaThread;
import zombie.Lua.KahluaNumberConverter;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

/** The compiled form of a Java function is kept by handle id: found again when warm, gone with the handle. */
class CompiledCallTest {
    public static class Thing {
        public String describe(String what) {
            return "<" + what + ">";
        }

        public String pick(double n) {
            return "number";
        }

        public String pick(String s) {
            return "string";
        }
    }

    private LuaState s;
    private KahluaTable env;

    @BeforeEach
    void setUp() {
        J2SEPlatform platform = new J2SEPlatform();
        env = platform.newEnvironment();
        new KahluaThread(platform, env);
        s = LuaState.current();
        KahluaConverterManager converters = new KahluaConverterManager();
        KahluaNumberConverter.install(converters);
        new LuaJavaClassExposer(converters, platform, env, env) {
            @Override
            public boolean shouldExpose(Class<?> type) {
                return type == Thing.class;
            }
        }.exposeLikeJavaRecursively(Thing.class, env);
        env.rawset("thing", new Thing());
    }

    @AfterEach
    void tearDown() {
        s.close();
    }

    private Object lua(String code) {
        Object[] r = s.pcall(s.loadAndWrap(code.getBytes(StandardCharsets.UTF_8), "calls.lua", env));
        assertEquals(Boolean.TRUE, r[0], () -> String.valueOf(r[1]));
        return r.length > 1 ? r[1] : null;
    }

    @Test
    void warmCallsAreFoundByHandle() {
        int describe = s.registry.putHandle(lua("return thing.describe"));
        assertNull(s.registry.compiledCall(describe));
        assertEquals("<20>", lua("local r for i = 1, 20 do r = thing:describe(tostring(i)) end return r"));
        assertNotNull(s.registry.compiledCall(describe));
        // A number is no String: the compiled call declines, stock converts or reports it as before.
        assertEquals("<x>", lua("pcall(thing.describe, thing, {}) return thing:describe('x')"));
    }

    @Test
    void warmOverloadsStillPickByArgument() {
        int pick = s.registry.putHandle(lua("return thing.pick"));
        assertEquals("number,string", lua("local a, b for i = 1, 20 do a, b = thing:pick(i), thing:pick('s') end return a .. ',' .. b"));
        assertNotNull(s.registry.compiledCall(pick));
    }

    @Test
    void newConvertersEndTheOldCall() {
        int describe = s.registry.putHandle(lua("return thing.describe"));
        lua("for i = 1, 20 do thing:describe('x') end");
        Object before = s.registry.compiledCall(describe);
        FastInvoker.onJavaConverterAdded(null);
        assertEquals("<y>", lua("local r for i = 1, 20 do r = thing:describe('y') end return r"));
        assertNotSame(before, s.registry.compiledCall(describe));
    }

    @Test
    void aReusedHandleStartsClean() {
        int id = s.registry.putHandle(new Object());
        s.registry.keepCompiledCall(id, "old");
        s.registry.markHandleReleased(s.registry.nextUserdataHandle(id));
        lua("collectgarbage()");   // a handle is released a collection cycle after its __gc
        s.registry.drainReleases(s.mainL());
        assertNull(s.registry.compiledCall(id));
        assertEquals(id, s.registry.putHandle(new Object()));
        assertNull(s.registry.compiledCall(id));
    }
}
