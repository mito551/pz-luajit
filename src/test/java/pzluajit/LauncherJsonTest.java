package pzluajit;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import pzluajit.agent.LauncherJson;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.*;

/** ProjectZomboid64.json editing: the Java editor (ZombieBuddy entry, bat installer) and install-pz-luajit.sh. */
class LauncherJsonTest {
    /** Shaped like the real launcher file: tabs, Windows backslash paths, nested per-OS vmArgs. */
    static final String SAMPLE = "{\n"
            + "\t\"mainClass\": \"zombie/gameStates/MainScreenState\",\n"
            + "\t\"classpath\": [\n\t\t\".\",\n\t\t\"projectzomboid.jar\"\n\t],\n"
            + "\t\"vmArgs\": [\n"
            + "\t\t\"-agentlib:zbNative\",\n"
            + "\t\t\"-Xmx8192m\",\n"
            + "\t\t\"-XX:AOTCacheOutput=x.aot\",\n"
            + "\t\t\"-Dpzoptpreloader.aotManaged=true\",\n"
            + "\t\t\"-Xlog:aot=info\",\n"
            + "\t\t\"-XX:-AOTClassLinking\",\n"
            + "\t\t\"-Xlog:gc*:file=C:\\\\Users\\\\me\\\\Zomboid\\\\gc.log:time\"\n"
            + "\t],\n"
            + "\t\"windows\": {\n\t\t\"6.1\": {\n\t\t\t\"vmArgs\": [\n\t\t\t\t\"-XX:+UseG1GC\"\n\t\t\t]\n\t\t}\n\t}\n"
            + "}\n";

    private static final String AGENT = "-javaagent:C:\\Games\\PZ\\pz-luajit.jar";

    @Test
    void installPrependsAgentAndDropsAotFlagsButKeepsNestedVmArgs() {
        String out = LauncherJson.patchVmArgs(SAMPLE, AGENT);
        assertTrue(out.contains("\"vmArgs\": [\n\t\t\"-javaagent:C:\\\\Games\\\\PZ\\\\pz-luajit.jar\",\n\t\t\"-agentlib:zbNative\""), out);
        assertFalse(out.contains("AOTCacheOutput"), out);
        assertFalse(out.contains("aotManaged"), out);
        assertFalse(out.contains("-Xlog:aot"), out);
        assertFalse(out.contains("AOTClassLinking"), out);
        assertTrue(out.contains("-Xmx8192m"), out);
        assertTrue(out.contains("-Xlog:gc*:file=C:\\\\Users\\\\me\\\\Zomboid\\\\gc.log:time"), "backslashes survive: " + out);
        assertTrue(out.contains("\"-XX:+UseG1GC\""), "nested windows.vmArgs untouched: " + out);
        assertTrue(out.contains("\"classpath\": [\n\t\t\".\","), "other keys untouched: " + out);
    }

    @Test
    void installIsIdempotentAndReplacesAnOldAgentPath() {
        String once = LauncherJson.patchVmArgs(SAMPLE, AGENT);
        assertEquals(once, LauncherJson.patchVmArgs(once, AGENT));
        String moved = LauncherJson.patchVmArgs(once, "-javaagent:D:\\Other\\pz-luajit.jar");
        assertEquals(1, moved.split("pz-luajit\\.jar", -1).length - 1, moved);
        assertTrue(moved.contains("D:\\\\Other\\\\pz-luajit.jar"), moved);
    }

    @Test
    void removeTakesOutOnlyThePzLuaJitAgent() {
        String zbAgent = LauncherJson.patchVmArgs(SAMPLE, "-javaagent:ZombieBuddy.jar");
        String both = LauncherJson.patchVmArgs(zbAgent, AGENT);
        String removed = LauncherJson.patchVmArgs(both, null);
        assertFalse(removed.contains("pz-luajit"), removed);
        assertTrue(removed.contains("-javaagent:ZombieBuddy.jar"), removed);
        assertEquals(removed, LauncherJson.patchVmArgs(removed, null));
    }

    @Test
    void missingVmArgsIsAnErrorNotASilentNoOp() {
        assertThrows(IllegalArgumentException.class,
                () -> LauncherJson.patchVmArgs("{\"windows\":{\"vmArgs\":[\"-x\"]}}", AGENT));
    }

    @Test
    void installWritesBackupOnceAndRemoveKeepsIt(@TempDir Path tmp) throws Exception {
        Path json = tmp.resolve("ProjectZomboid64.json");
        Files.writeString(json, SAMPLE, StandardCharsets.UTF_8);

        LauncherJson.EditResult first = LauncherJson.install(json, "C:\\Games\\PZ\\pz-luajit.jar");
        assertTrue(first.changed());
        assertTrue(first.backupCreated());
        assertEquals(SAMPLE, Files.readString(LauncherJson.backupPath(json)));

        LauncherJson.EditResult second = LauncherJson.install(json, "C:\\Games\\PZ\\pz-luajit.jar");
        assertFalse(second.changed());

        // a later edit by another tool must survive both a re-install and a remove
        Files.writeString(json, Files.readString(json).replace("-Xmx8192m", "-Xmx4096m"));
        assertTrue(LauncherJson.remove(json));
        String after = Files.readString(json);
        assertFalse(after.contains("pz-luajit"), after);
        assertTrue(after.contains("-Xmx4096m"), after);
        assertEquals(SAMPLE, Files.readString(LauncherJson.backupPath(json)), "backup is never overwritten");
    }

    /** Windows game layout: the loader DLL lands next to the JSON and loads the jar first (no second java.dll). */
    @Test
    void windowsLayoutUsesTheLoaderDll(@TempDir Path tmp) throws Exception {
        Path json = tmp.resolve("ProjectZomboid64.json");
        Files.writeString(json, SAMPLE.replace("\"-agentlib:zbNative\"", "\"-javaagent:C:\\\\Games\\\\PZ\\\\pz-luajit.jar\",\n\t\t\"-agentlib:zbNative\""));
        Files.createDirectories(tmp.resolve("jre64/bin"));
        Files.writeString(tmp.resolve("jre64/bin/instrument.dll"), "");

        LauncherJson.EditResult r = LauncherJson.install(json, "C:\\Games\\PZ\\pz-luajit.jar");
        assertEquals("-agentpath:C:\\Games\\PZ\\pz-luajit-agent.dll=C:\\Games\\PZ\\pz-luajit.jar", r.agentArg());
        String after = Files.readString(json);
        assertTrue(after.indexOf("-agentpath:") < after.indexOf("-agentlib:zbNative"), after);
        assertFalse(after.contains("-javaagent:"), "old -javaagent entry replaced: " + after);
        assertTrue(Files.size(tmp.resolve("pz-luajit-agent.dll")) > 0, "loader extracted next to the JSON");
        assertFalse(LauncherJson.install(json, "C:\\Games\\PZ\\pz-luajit.jar").changed());
        assertTrue(LauncherJson.remove(json));
        assertFalse(Files.readString(json).contains("pz-luajit"));
    }

    @Test
    void shellInstallerRoundTrip(@TempDir Path tmp) throws Exception {
        Assumptions.assumeTrue(runs("bash", "-c", "command -v python3 >/dev/null"), "python3 not available");
        Path script = Paths.get(PreMainTest.ROOT, "scripts", "install-pz-luajit.sh");
        Path game = Files.createDirectories(tmp.resolve("ProjectZomboid"));
        Path json = game.resolve("ProjectZomboid64.json");
        Files.writeString(json, SAMPLE, StandardCharsets.UTF_8);
        Path jar = tmp.resolve("pz-luajit.jar");
        Files.writeString(jar, "not-really-a-jar");
        Path modJar = Files.createDirectories(tmp.resolve("Zomboid/mods/PZLuaJIT/42/media/java")).resolve("pz-luajit.jar");
        Files.writeString(modJar, "older-build");

        String out = sh(script, tmp, json, "--jar", jar.toString());
        assertEquals("not-really-a-jar", Files.readString(modJar), "stale mod copy updated");
        String after = Files.readString(json);
        String agent = "-javaagent:" + game.resolve("pz-luajit.jar");
        assertTrue(after.matches("(?s)\\{.*\"vmArgs\": \\[\\s*\"" + java.util.regex.Pattern.quote(agent) + "\",\\s*\"-agentlib:zbNative\".*"),
                "agent must be first: " + after + " / " + out);
        assertFalse(after.contains("AOTCacheOutput"), after);
        assertEquals("not-really-a-jar", Files.readString(game.resolve("pz-luajit.jar")), "jar copied next to the launcher JSON");
        assertEquals(SAMPLE, Files.readString(Path.of(json + ".bak-pzluajit")), "backup holds the original");

        sh(script, tmp, json, "--jar", jar.toString()); // idempotent
        assertEquals(after, Files.readString(json));

        sh(script, tmp, json, "--remove");
        String removed = Files.readString(json);
        assertFalse(removed.contains("pz-luajit"), removed);
        assertTrue(removed.contains("-agentlib:zbNative"), removed);
    }

    /** Proton/Wine game: the shell installer extracts the loader DLL from the jar and writes -agentpath first. */
    @Test
    void shellInstallerWindowsGameUsesTheLoaderDll(@TempDir Path tmp) throws Exception {
        Assumptions.assumeTrue(runs("bash", "-c", "command -v python3 >/dev/null"), "python3 not available");
        Path script = Paths.get(PreMainTest.ROOT, "scripts", "install-pz-luajit.sh");
        Path game = Files.createDirectories(tmp.resolve("ProjectZomboid"));
        Path json = game.resolve("ProjectZomboid64.json");
        Files.writeString(json, SAMPLE.replace("\"-agentlib:zbNative\"", "\"-javaagent:Z:/old/pz-luajit.jar\",\n\t\t\"-agentlib:zbNative\""));
        Path jar = tmp.resolve("pz-luajit.jar");
        try (var z = new java.util.zip.ZipOutputStream(Files.newOutputStream(jar))) {
            z.putNextEntry(new java.util.zip.ZipEntry("native/windows-x86_64/pz-luajit-agent.dll"));
            z.write("MZ-loader".getBytes(StandardCharsets.UTF_8));
        }

        Files.writeString(game.resolve("ProjectZomboid64.exe"), "");
        assertNotEquals(0, run(script, tmp, json, "native", "--jar", jar.toString()), "native refused on the Windows build");
        sh("proton", script, tmp, json, "--jar", jar.toString());
        String after = Files.readString(json);
        String agent = "-agentpath:Z:" + game.resolve("pz-luajit-agent.dll") + "=Z:" + game.resolve("pz-luajit.jar");
        assertTrue(after.matches("(?s)\\{.*\"vmArgs\": \\[\\s*\"" + java.util.regex.Pattern.quote(agent) + "\",\\s*\"-agentlib:zbNative\".*"),
                "loader must be first: " + after);
        assertFalse(after.contains("-javaagent:"), "old -javaagent entry replaced: " + after);
        assertEquals("MZ-loader", Files.readString(game.resolve("pz-luajit-agent.dll")), "DLL extracted from the jar");

        sh("proton", script, tmp, json, "--remove");
        assertFalse(Files.readString(json).contains("pz-luajit"));
    }

    /** Dedicated server: plain -javaagent first, ahead of ZombieBuddy's own -javaagent. */
    @Test
    void shellInstallerServer(@TempDir Path tmp) throws Exception {
        Assumptions.assumeTrue(runs("bash", "-c", "command -v python3 >/dev/null"), "python3 not available");
        Path script = Paths.get(PreMainTest.ROOT, "scripts", "install-pz-luajit.sh");
        Path server = Files.createDirectories(tmp.resolve("pz-server-linux"));
        Path json = server.resolve("ProjectZomboid64.json");
        Files.writeString(json, "{\"vmArgs\": [\"-javaagent:ZombieBuddy.jar\", \"-Xmx8g\"]}");
        Files.writeString(server.resolve("ProjectZomboid64"), "");
        Path jar = tmp.resolve("pz-luajit.jar");
        Files.writeString(jar, "not-really-a-jar");

        String out = sh("server", script, tmp, json, "--jar", jar.toString());
        String after = Files.readString(json);
        assertTrue(after.matches("(?s).*\\[\\s*\"" + java.util.regex.Pattern.quote("-javaagent:" + server.resolve("pz-luajit.jar"))
                + "\",\\s*\"-javaagent:ZombieBuddy.jar\".*"), after);
        assertTrue(out.contains("Start the server"), out);
        assertNotEquals(0, run(script, tmp, json, "bogus", "--remove"), "unknown target refused");
    }

    private static int run(Path script, Path cwd, Path json, String target, String... args) throws Exception {
        var cmd = new java.util.ArrayList<>(java.util.List.of("bash", script.toString()));
        cmd.addAll(java.util.List.of(args));
        ProcessBuilder pb = new ProcessBuilder(cmd).directory(cwd.toFile()).redirectErrorStream(true);
        pb.environment().put("HOME", cwd.toString());
        pb.environment().put("PZ_JSON", json.toString());
        pb.environment().put("PZ_TARGET", target);
        pb.environment().put("PZ_LUAJIT_ALLOW_RUNNING", "1");
        Process p = pb.start();
        p.getInputStream().readAllBytes();
        return p.waitFor();
    }

    private static boolean runs(String... cmd) throws Exception {
        return new ProcessBuilder(cmd).redirectErrorStream(true).start().waitFor() == 0;
    }

    private static String sh(Path script, Path cwd, Path json, String... args) throws Exception {
        return sh("native", script, cwd, json, args);
    }

    private static String sh(String style, Path script, Path cwd, Path json, String... args) throws Exception {
        var cmd = new java.util.ArrayList<String>();
        cmd.add("bash");
        cmd.add(script.toString());
        cmd.addAll(java.util.List.of(args));
        ProcessBuilder pb = new ProcessBuilder(cmd).directory(cwd.toFile()).redirectErrorStream(true);
        pb.environment().put("HOME", cwd.toString());
        pb.environment().put("PZ_JSON", json.toString());
        pb.environment().put("PZ_TARGET", style);
        pb.environment().put("PZ_LUAJIT_ALLOW_RUNNING", "1");
        Process p = pb.start();
        byte[] out;
        try (InputStream in = p.getInputStream()) {
            out = in.readAllBytes();
        }
        String text = new String(out, StandardCharsets.UTF_8);
        assertEquals(0, p.waitFor(), text);
        return text;
    }
}
