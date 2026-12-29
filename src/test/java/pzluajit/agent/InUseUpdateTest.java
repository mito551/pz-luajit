package pzluajit.agent;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pzluajit.zb.Main;

import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Windows keeps the jar and the loader DLL of the running game open: neither can be replaced, so an update goes to a second name. */
class InUseUpdateTest {
    @TempDir Path game;
    private final Set<String> open = new HashSet<>();
    private LauncherJson.Mover stock;

    @BeforeEach
    void windows() {
        stock = LauncherJson.mover;
        LauncherJson.mover = (from, to) -> {
            if (open.contains(to.getFileName().toString())) throw new AccessDeniedException(to.toString());
            stock.move(from, to);
        };
    }

    @AfterEach
    void restore() {
        LauncherJson.mover = stock;
    }

    @Test
    void theNextLaunchRunsTheNewJar() throws Exception {
        Path mod = Files.writeString(game.resolve("mod.jar"), "v2"), jar = Files.writeString(game.resolve("pz-luajit.jar"), "v1");
        Path second = game.resolve("pz-luajit-2.jar"), json = json("-javaagent:" + jar);

        open.add("pz-luajit.jar");
        assertTrue(Main.refresh(mod, jar));
        assertEquals("v1", Files.readString(jar), "the running game's jar is left alone");
        assertEquals("v2", Files.readString(second));
        assertTrue(Files.readString(json).contains("\"-javaagent:" + quoted(second) + "\""), Files.readString(json));
        assertFalse(Files.readString(json).contains("pz-luajit.jar"), "one agent only");
        assertFalse(Main.refresh(mod, jar), "already waiting for the next launch");

        // that launch runs from the second name; the version after it goes back to the first
        open.clear();
        open.add("pz-luajit-2.jar");
        assertFalse(Main.refresh(mod, jar), "current");
        assertTrue(Files.readString(json).contains("pz-luajit-2.jar"));
        Files.writeString(mod, "v3");
        assertTrue(Main.refresh(mod, jar));
        assertEquals("v3", Files.readString(jar));
        assertTrue(Files.readString(json).contains("\"-javaagent:" + quoted(jar) + "\""), Files.readString(json));
        try (var left = Files.list(game)) {
            assertEquals(0, left.filter(p -> p.toString().endsWith(".tmp")).count());
        }
    }

    @Test
    void aChangedLoaderDoesNotStopTheUpdate() throws Exception {
        Files.createDirectories(game.resolve("jre64/bin"));
        Files.writeString(game.resolve("jre64/bin/instrument.dll"), "");
        Files.writeString(game.resolve("pz-luajit-agent.dll"), "old loader");
        Path mod = Files.writeString(game.resolve("mod.jar"), "v2"), jar = Files.writeString(game.resolve("pz-luajit.jar"), "v1");
        Path json = json("-agentpath:" + game.resolve("pz-luajit-agent.dll") + "=" + jar);
        open.add("pz-luajit.jar");
        open.add("pz-luajit-agent.dll");

        assertTrue(Main.refresh(mod, jar));
        assertTrue(Files.readString(json).contains("-agentpath:" + quoted(game.resolve("pz-luajit-agent-2.dll")) + "=" + quoted(game.resolve("pz-luajit-2.jar"))), Files.readString(json));
        assertEquals("old loader", Files.readString(game.resolve("pz-luajit-agent.dll")));
        assertTrue(Files.size(game.resolve("pz-luajit-agent-2.dll")) > 1000);
    }

    @Test
    void aLauncherWithoutTheAgentStaysAsItIs() throws Exception {
        Path mod = Files.writeString(game.resolve("mod.jar"), "v2"), jar = Files.writeString(game.resolve("pz-luajit.jar"), "v1");
        Path json = json("-Xmx4g");
        String before = Files.readString(json);
        assertTrue(Main.refresh(mod, jar));
        assertEquals(before, Files.readString(json));
    }

    /** A Windows path as it stands in the launcher file. */
    private static String quoted(Object text) {
        return text.toString().replace("\\", "\\\\");
    }

    private Path json(String arg) throws Exception {
        return Files.writeString(game.resolve("ProjectZomboid64.json"), "{\n\t\"vmArgs\": [\n\t\t\"" + quoted(arg) + "\",\n\t\t\"-agentlib:zbNative\"\n\t]\n}\n");
    }
}
