package pzluajit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pzluajit.agent.AgentConfig;
import pzluajit.agent.AgentGates;
import pzluajit.agent.ShadowIndex;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Fast in-process tests of AgentConfig and AgentGates (no child JVMs). */
class AgentGatesTest {

    private static Map<String, String> indexOf(String name, byte[] bytes) throws Exception {
        return Map.of(name, ShadowIndex.hash(bytes));
    }

    @Test
    void allowsWhenAllGatesPass() throws Exception {
        byte[] stock = "stock-bytecode".getBytes(StandardCharsets.UTF_8);
        String cls = "se/krka/kahlua/vm/KahluaThread";
        AgentGates.Decision d = AgentGates.evaluate(new AgentGates.Inputs(
                true,
                List.of("-Xmx4g", "-javaagent:pz-luajit.jar"),
                indexOf(cls, stock),
                res -> (cls + ".class").equals(res) ? stock : null,
                List.of("java/lang/Object", "pzluajit/PreMain")));
        assertEquals(new AgentGates.Decision.Allow(1), d);
    }

    @Test
    void abortsOnKillSwitch() throws Exception {
        AgentGates.Decision d = AgentGates.evaluate(new AgentGates.Inputs(
                false, List.of(), Map.of(), res -> null, List.of()));
        AgentGates.Decision.Abort abort = assertInstanceOf(AgentGates.Decision.Abort.class, d);
        assertEquals("disabled by pz-luajit.properties", abort.reason());
    }

    @Test
    void abortsOnAotArguments() throws Exception {
        for (String flag : List.of("-XX:AOTCache=foo.aot", "-XX:AOTCacheOutput=bar.aot")) {
            AgentGates.Decision d = AgentGates.evaluate(new AgentGates.Inputs(
                    true, List.of("-Xmx4g", flag), Map.of(), res -> null, List.of()));
            AgentGates.Decision.Abort abort = assertInstanceOf(AgentGates.Decision.Abort.class, d);
            assertTrue(abort.reason().contains("AOT argument present (" + flag + ")"), abort.reason());
        }
    }

    @Test
    void abortsWhenStockClassMissing() throws Exception {
        String cls = "se/krka/kahlua/vm/KahluaThread";
        AgentGates.Decision d = AgentGates.evaluate(new AgentGates.Inputs(
                true, List.of(), Map.of(cls, "deadbeef"), res -> null, List.of()));
        AgentGates.Decision.Abort abort = assertInstanceOf(AgentGates.Decision.Abort.class, d);
        assertTrue(abort.reason().contains("stock class missing: " + cls), abort.reason());
    }

    @Test
    void abortsWhenStockHashDiffers() throws Exception {
        String cls = "se/krka/kahlua/vm/KahluaThread";
        byte[] actual = "different-bytes".getBytes(StandardCharsets.UTF_8);
        AgentGates.Decision d = AgentGates.evaluate(new AgentGates.Inputs(
                true, List.of(), Map.of(cls, "0000"), res -> actual, List.of()));
        AgentGates.Decision.Abort abort = assertInstanceOf(AgentGates.Decision.Abort.class, d);
        assertTrue(abort.reason().contains("stock class changed: " + cls), abort.reason());
    }

    @Test
    void abortsWhenShadowClassLoadedTooEarly() throws Exception {
        byte[] stock = "stock-bytecode".getBytes(StandardCharsets.UTF_8);
        String cls = "se/krka/kahlua/vm/KahluaThread";
        AgentGates.Decision d = AgentGates.evaluate(new AgentGates.Inputs(
                true, List.of(), indexOf(cls, stock), res -> stock, List.of("java/lang/String", cls)));
        AgentGates.Decision.Abort abort = assertInstanceOf(AgentGates.Decision.Abort.class, d);
        assertTrue(abort.reason().contains("loaded too early") && abort.reason().contains(cls), abort.reason());
    }

    @Test
    void agentConfigParsesDefaultsAndFlags(@TempDir Path tmp) throws Exception {
        assertEquals(AgentConfig.DEFAULTS, AgentConfig.load(tmp.resolve("missing.properties")));

        Path props = tmp.resolve("pz-luajit.properties");
        Files.writeString(props, "enabled = FALSE \nstats = true\n");
        AgentConfig cfg = AgentConfig.load(props);
        assertFalse(cfg.enabled());
        assertTrue(cfg.statsEnabled());

        Files.writeString(props, "enabled=true\nstats=false\n");
        AgentConfig cfg2 = AgentConfig.load(props);
        assertTrue(cfg2.enabled());
        assertFalse(cfg2.statsEnabled());
    }
}
