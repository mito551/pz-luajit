package pzluajit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pzluajit.agent.AgentConfig;
import pzluajit.agent.AgentGates;
import pzluajit.agent.ClassSwapper;
import pzluajit.agent.ShadowIndex;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Fast in-process tests of AgentConfig, AgentGates, and ClassSwapper (no child JVMs). */
class AgentGatesTest {

    private static final byte[] SHADOW = "shadow-bytecode".getBytes(StandardCharsets.UTF_8);

    private static Map<String, String> indexOf(String name, byte[] bytes) {
        return Map.of(name, ShadowIndex.hash(bytes));
    }

    @Test
    void allowsWhenAllGatesPass() {
        byte[] stock = "stock-bytecode".getBytes(StandardCharsets.UTF_8);
        String cls = "se/krka/kahlua/vm/KahluaThread";
        String reason = AgentGates.abortReason(new AgentGates.Inputs(
                true,
                List.of("-Xmx4g", "-javaagent:pz-luajit.jar"),
                indexOf(cls, stock),
                res -> (cls + ".class").equals(res) ? stock : null,
                name -> cls.equals(name) ? SHADOW : null,
                List.of("java/lang/Object", "pzluajit/PreMain")));
        assertNull(reason);
    }

    @Test
    void abortsOnKillSwitch() {
        String reason = AgentGates.abortReason(new AgentGates.Inputs(
                false, List.of(), Map.of(), res -> null, name -> null, List.of()));
        assertEquals("disabled by pz-luajit.properties", reason);
    }

    @Test
    void abortsOnAotArguments() {
        for (String flag : List.of("-XX:AOTCache=foo.aot", "-XX:AOTCacheOutput=bar.aot")) {
            String reason = AgentGates.abortReason(new AgentGates.Inputs(
                    true, List.of("-Xmx4g", flag), Map.of(), res -> null, name -> null, List.of()));
            assertTrue(reason.contains("AOT argument present (" + flag + ")"), reason);
        }
    }

    @Test
    void abortsWhenStockClassMissing() {
        String cls = "se/krka/kahlua/vm/KahluaThread";
        String reason = AgentGates.abortReason(new AgentGates.Inputs(
                true, List.of(), Map.of(cls, "deadbeef"), res -> null, name -> SHADOW, List.of()));
        assertTrue(reason.contains("stock class missing: " + cls), reason);
    }

    @Test
    void abortsWhenStockHashDiffers() {
        String cls = "se/krka/kahlua/vm/KahluaThread";
        byte[] actual = "different-bytes".getBytes(StandardCharsets.UTF_8);
        String reason = AgentGates.abortReason(new AgentGates.Inputs(
                true, List.of(), Map.of(cls, "0000"), res -> actual, name -> SHADOW, List.of()));
        assertTrue(reason.contains("stock class changed: " + cls), reason);
    }

    @Test
    void abortsWhenShadowClassMissingFromJar() {
        byte[] stock = "stock-bytecode".getBytes(StandardCharsets.UTF_8);
        String cls = "se/krka/kahlua/vm/KahluaThread";
        String reason = AgentGates.abortReason(new AgentGates.Inputs(
                true, List.of(), indexOf(cls, stock), res -> stock, name -> null, List.of()));
        assertTrue(reason.contains("shadow class missing from jar: " + cls), reason);
    }

    @Test
    void abortsWhenShadowClassLoadedTooEarly() {
        byte[] stock = "stock-bytecode".getBytes(StandardCharsets.UTF_8);
        String cls = "se/krka/kahlua/vm/KahluaThread";
        String reason = AgentGates.abortReason(new AgentGates.Inputs(
                true, List.of(), indexOf(cls, stock), res -> stock, name -> SHADOW, List.of("java/lang/String", cls)));
        assertTrue(reason.contains("loaded too early") && reason.contains(cls), reason);
    }

    @Test
    void classSwapperReturnsPreloadedShadowBytes() {
        String cls = "se/krka/kahlua/vm/KahluaThread";
        ClassSwapper swapper = new ClassSwapper(Map.of(cls, SHADOW));
        assertArrayEquals(SHADOW, swapper.transform(ClassLoader.getSystemClassLoader(), cls, null, null, null));
        assertNull(swapper.transform(ClassLoader.getSystemClassLoader(), "java/lang/String", null, null, null));
        assertNull(swapper.transform(ClassLoader.getSystemClassLoader(), cls, Object.class, null, null));
    }

    @Test
    void agentConfigParsesDefaultsAndFlags(@TempDir Path tmp) throws Exception {
        assertEquals(AgentConfig.DEFAULTS, AgentConfig.load(tmp.resolve("missing.properties")));

        Path props = tmp.resolve("pz-luajit.properties");
        Files.writeString(props, "enabled = FALSE \nstats = true\n");
        AgentConfig cfg = AgentConfig.load(props);
        assertFalse(cfg.enabled());
        assertTrue(cfg.statsEnabled());

        Files.writeString(props, "enabled=true\nstats=false\nbytecodeCache=false\nprofile=true\n");
        AgentConfig cfg2 = AgentConfig.load(props);
        assertTrue(cfg2.enabled());
        assertFalse(cfg2.statsEnabled());
        assertFalse(cfg2.bytecodeCache());
        assertTrue(cfg2.profile());
    }

    @Test
    void bakedModeAllowsAotFlagsWhenShadowAndStockMatch() {
        byte[] stock = "stock-bytecode".getBytes(StandardCharsets.UTF_8);
        String cls = "se/krka/kahlua/vm/KahluaThread";
        AgentGates.Decision decision = AgentGates.evaluate(new AgentGates.Inputs(
                true,
                List.of("-Xmx4g", "-XX:AOTCache=client.aot", "-XX:AOTMode=on"),
                indexOf(cls, stock),
                res -> (cls + ".class").equals(res) ? SHADOW : null,
                name -> cls.equals(name) ? SHADOW : null,
                List.of("java/lang/Object"),
                res -> (cls + ".class").equals(res) ? stock : null));
        assertEquals(AgentGates.Mode.BAKED, decision.mode());
        assertNull(decision.reason());
    }

    @Test
    void bakedModeAbortsWhenStockGameJarChanged() {
        byte[] stock = "stock-bytecode".getBytes(StandardCharsets.UTF_8);
        byte[] patchedStock = "newer-game-build".getBytes(StandardCharsets.UTF_8);
        String cls = "se/krka/kahlua/vm/KahluaThread";
        AgentGates.Decision decision = AgentGates.evaluate(new AgentGates.Inputs(
                true,
                List.of("-XX:AOTCache=client.aot"),
                indexOf(cls, stock),
                res -> (cls + ".class").equals(res) ? SHADOW : null,
                name -> cls.equals(name) ? SHADOW : null,
                List.of(),
                res -> (cls + ".class").equals(res) ? patchedStock : null));
        assertEquals(AgentGates.Mode.STOCK, decision.mode());
        assertTrue(decision.reason().contains("game jar changed while baked shadow present: " + cls), decision.reason());
    }

    @Test
    void liveSwapBlocksAotModeFlag() {
        byte[] stock = "stock-bytecode".getBytes(StandardCharsets.UTF_8);
        String cls = "se/krka/kahlua/vm/KahluaThread";
        AgentGates.Decision decision = AgentGates.evaluate(new AgentGates.Inputs(
                true,
                List.of("-XX:AOTMode=record"),
                indexOf(cls, stock),
                res -> (cls + ".class").equals(res) ? stock : null,
                name -> cls.equals(name) ? SHADOW : null,
                List.of(),
                res -> (cls + ".class").equals(res) ? stock : null));
        assertEquals(AgentGates.Mode.STOCK, decision.mode());
        assertTrue(decision.reason().contains("AOT argument present (-XX:AOTMode=record)"), decision.reason());
    }
}
