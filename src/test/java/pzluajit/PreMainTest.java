package pzluajit;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;
import java.util.jar.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.*;

/** Child-JVM tests of the delivery agent. Each child runs on the host JDK with the agent jar. */
final class PreMainTest {
    static final String PZ_GAME = TestPaths.pzGame().toString();
    static final String ROOT = TestPaths.repoRoot().toString();
    static final String JAVA = System.getProperty("java.home") + "/bin/java";
    static String agentJar;

    @TempDir
    static Path home;

    @BeforeAll
    static void buildJars() throws Exception {
        agentJar = ROOT + "/build/pz-luajit.jar";
        if (!Files.exists(Paths.get(agentJar))) {
            Process p = new ProcessBuilder("bash", ROOT + "/scripts/build.sh").inheritIO().start();
            assertEquals(0, p.waitFor(), "build.sh failed");
        }
        // testagent.jar: EarlyLoaderAgent with a Premain-Class manifest
        Manifest mf = new Manifest();
        mf.getMainAttributes().putValue("Manifest-Version", "1.0");
        mf.getMainAttributes().putValue("Premain-Class", "pzluajit.testagent.EarlyLoaderAgent");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(Paths.get(ROOT + "/build/testagent.jar")), mf)) {
            out.putNextEntry(new JarEntry("pzluajit/testagent/EarlyLoaderAgent.class"));
            out.write(Files.readAllBytes(Paths.get(ROOT + "/build/test-classes/pzluajit/testagent/EarlyLoaderAgent.class")));
        }
        // pzluajit-bad.jar: same jar with one wrong hash in shadow.idx
        Path bad = Paths.get(ROOT + "/build/pzluajit-bad.jar");
        try (ZipInputStream in = new ZipInputStream(Files.newInputStream(Paths.get(agentJar)));
             JarOutputStream out = new JarOutputStream(Files.newOutputStream(bad))) {
            ZipEntry e;
            byte[] buf = new byte[1 << 16];
            while ((e = in.getNextEntry()) != null) {
                out.putNextEntry(new JarEntry(e.getName()));
                if (e.getName().equals("shadow.idx")) {
                    String idx = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                    String[] lines = idx.split("\n");
                    String[] parts = lines[0].split(" ");
                    parts[1] = "0000000000000000000000000000000000000000000000000000000000000000";
                    lines[0] = parts[0] + " " + parts[1];
                    out.write(String.join("\n", lines).getBytes(StandardCharsets.UTF_8));
                } else {
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
                out.closeEntry();
            }
        }
    }

    /** Runs the child JVM with the agent and returns combined stdout+stderr. */
    static String child(String mainClass, String extraAgent, String classpath, java.nio.file.Path userHome, String... gameArgs) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(JAVA, "--enable-native-access=ALL-UNNAMED");
        if (extraAgent != null) {
            pb.command().add("-javaagent:" + extraAgent);
        }
        pb.command().add("-javaagent:" + agentJar);
        pb.command().add("-cp");
        pb.command().add(classpath);
        pb.command().add("-Duser.home=" + userHome);
        pb.command().add("-Dpz.game.jar=" + PZ_GAME + "/projectzomboid.jar");
        pb.command().add(mainClass);
        pb.command().addAll(List.of(gameArgs));
        pb.directory(Paths.get(PZ_GAME).toFile());
        pb.redirectErrorStream(true);
        Process p = pb.start();
        byte[] out;
        try (InputStream in = p.getInputStream()) {
            out = in.readAllBytes();
        }
        assertTrue(p.waitFor() == 0, "child failed: " + new String(out, StandardCharsets.UTF_8));
        return new String(out, StandardCharsets.UTF_8);
    }

    static String agentClasspath() {
        return ROOT + "/build/test-classes:" + PZ_GAME + "/projectzomboid.jar";
    }

    static String logOf(java.nio.file.Path userHome) throws Exception {
        Path log = userHome.resolve("Zomboid").resolve("pz-luajit.log");
        assertTrue(Files.exists(log), "no agent log written");
        return Files.readString(log);
    }

    @Test
    void swapsAllNine() throws Exception {
        String out = child("pzluajit.probe.AgentMain", null, agentClasspath(), home);
        assertTrue(out.contains("field=true"), out);
        assertTrue(logOf(home).contains("active: 9 classes"), logOf(home));
    }

    @Test
    void agentAfterEarlyLoaderLeavesGameStock() throws Exception {
        home2();
        String out = child("pzluajit.probe.AgentMain", ROOT + "/build/testagent.jar", agentClasspath(), home2);
        assertFalse(out.contains("field=true"), out);
        assertTrue(logOf(home2).contains("loaded too early"), logOf(home2));
    }

    static Path home2;

    static void home2() {
        home2 = Paths.get(home.toString() + "2");
    }

    @Test
    void stockHashMismatchLeavesGameStock() throws Exception {
        home3();
        String saved = agentJar;
        agentJar = ROOT + "/build/pzluajit-bad.jar";
        try {
            String out = child("pzluajit.probe.AgentMain", null, agentClasspath(), home3);
            assertFalse(out.contains("field=true"), out);
            assertTrue(logOf(home3).contains("stock class changed"), logOf(home3));
        } finally {
            agentJar = saved;
        }
    }

    static Path home3;

    static void home3() {
        home3 = Paths.get(home.toString() + "3");
    }

    @Test
    void killSwitch() throws Exception {
        home4();
        Path zomboid = Paths.get(home4.toString(), "Zomboid");
        Files.createDirectories(zomboid);
        Files.writeString(zomboid.resolve("pz-luajit.properties"), "enabled=false\n");
        String out = child("pzluajit.probe.AgentMain", null, agentClasspath(), home4);
        assertFalse(out.contains("field=true"), out);
        assertTrue(logOf(home4).contains("disabled by pz-luajit.properties"), logOf(home4));
    }

    /** The game started with -cachedir=: log and switch are in that folder, a switch from ~/Zomboid counts until it has its own. */
    @Test
    void followsCacheDir() throws Exception {
        Path own = Paths.get(home.toString() + "-cachedir"), games = own.resolve("my games");
        Files.createDirectories(own.resolve("Zomboid"));
        Files.createDirectories(games);
        Files.writeString(own.resolve("Zomboid").resolve("pz-luajit.properties"), "enabled=false\n");
        String out = child("pzluajit.probe.AgentMain", null, agentClasspath(), own, "-debug", "-cachedir=" + games);
        assertFalse(out.contains("field=true"), out);
        assertTrue(Files.readString(games.resolve("pz-luajit.log")).contains("disabled by pz-luajit.properties"));
        assertFalse(Files.exists(own.resolve("Zomboid").resolve("pz-luajit.log")));

        Files.writeString(games.resolve("pz-luajit.properties"), "enabled=true\n");
        out = child("pzluajit.probe.AgentMain", null, agentClasspath(), own, "-cachedir=" + games);
        assertTrue(out.contains("field=true"), out);
        assertTrue(Files.isDirectory(games.resolve("pz-luajit")), "caches and the native library");
        assertFalse(Files.exists(own.resolve("Zomboid").resolve("pz-luajit")));
    }

    static Path home4;

    static void home4() {
        home4 = Paths.get(home.toString() + "4");
    }

    @Test
    void oracleLoaderIsNotSwapped() throws Exception {
        // test-classes only: the agent jar is on the system path but stores shadows under /shadow/
        String out = child("pzluajit.probe.OracleMain", null, ROOT + "/build/test-classes", home);
        assertTrue(out.contains("oracle=false"), out);
    }

    @Test
    void nothingOnStdout() throws Exception {
        home5();
        String out = child("pzluajit.probe.AgentMain", null, agentClasspath(), home5);
        for (String line : out.split("\n")) {
            assertFalse(line.contains("pz-luajit"), "agent wrote to stdout: " + line);
        }
    }

    static Path home5;

    static void home5() {
        home5 = Paths.get(home.toString() + "5");
    }

    @Test
    void installAgentRoundTrip(@TempDir Path tmp) throws Exception {
        // the script refuses to touch any JSON while the game runs; skip when it does
        Process pg = new ProcessBuilder("pgrep", "-f", "ProjectZomboid64").start();
        if (pg.waitFor() == 0) {
            return; // game running on this machine; round-trip is environment-independent
        }
        Path json = tmp.resolve("ProjectZomboid64.json");
        Files.writeString(json, "{\"vmArgs\":[\"-Xmx7680m\",\"-XX:AOTCacheOutput=x\",\"-Dpzoptpreloader.aotManaged=true\",\"-Xlog:aot\",\"-XX:-AOTClassLinking\"]}");
        runInstall(json, null);
        String after = Files.readString(json);
        assertTrue(after.contains("-javaagent:"), after);
        assertTrue(after.matches("(?s)\\{\\s*\"vmArgs\"\\s*:\\s*\\[\\s*\"-javaagent:.*"), "javaagent not first: " + after);
        assertFalse(after.contains("AOTCacheOutput"), after);
        assertFalse(after.contains("pzoptpreloader"), after);
        runInstall(json, "--remove");
        assertEquals("{\"vmArgs\":[\"-Xmx7680m\",\"-XX:AOTCacheOutput=x\",\"-Dpzoptpreloader.aotManaged=true\",\"-Xlog:aot\",\"-XX:-AOTClassLinking\"]}",
                Files.readString(json));
    }

    @Test
    void installAgentUsesAgentpathOnWindowsLayout(@TempDir Path tmp) throws Exception {
        Process pg = new ProcessBuilder("pgrep", "-f", "ProjectZomboid64").start();
        if (pg.waitFor() == 0) {
            return;
        }
        Files.createDirectories(tmp.resolve("jre64/bin"));
        Files.writeString(tmp.resolve("jre64/bin/instrument.dll"), "fake");
        Path json = tmp.resolve("ProjectZomboid64.json");
        String original = "{\"vmArgs\":[\"-Xmx7680m\",\"-agentlib:zbNative\",\"-XX:AOTCacheOutput=x\"]}";
        Files.writeString(json, original);
        runInstall(json, null);
        String after = Files.readString(json);
        assertTrue(after.contains("-agentpath:"), after);
        assertFalse(after.contains("-javaagent:"), after);
        assertFalse(after.contains("AOTCacheOutput"), after);
        assertTrue(Files.isRegularFile(tmp.resolve("pz-luajit-agent.dll")), "loader DLL extracted");
        runInstall(json, "--remove");
        assertEquals(original, Files.readString(json));
    }

    @Test
    void collectJvmArgsIncludesRuntimeInputArguments() {
        java.util.List<String> expected = java.lang.management.ManagementFactory.getRuntimeMXBean().getInputArguments();
        java.util.List<String> actual = PreMain.collectJvmArgs();
        assertTrue(actual.containsAll(expected), "missing runtime input args: " + expected + " vs " + actual);
    }

    static void runInstall(Path json, String mode) throws Exception {
        var pb = new ProcessBuilder("bash", ROOT + "/scripts/install-agent.sh");
        if (mode != null) pb.command().add(mode);
        pb.environment().put("PZ_JSON", json.toString());
        pb.redirectErrorStream(true);
        Process p = pb.start();
        byte[] out;
        try (InputStream in = p.getInputStream()) {
            out = in.readAllBytes();
        }
        assertEquals(0, p.waitFor(), new String(out, StandardCharsets.UTF_8));
    }
}
