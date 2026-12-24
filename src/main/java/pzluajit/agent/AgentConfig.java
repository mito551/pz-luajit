package pzluajit.agent;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Reader for {@code ~/Zomboid/pz-luajit.properties}.
 * Zero {@code pzluajit.vm}/{@code ffi} references so it is safe to call from {@code PreMain}.
 */
public record AgentConfig(boolean enabled, boolean statsEnabled, boolean bytecodeCache, boolean profile) {
    public static final AgentConfig DEFAULTS = new AgentConfig(true, false, true, false);

    public AgentConfig(boolean enabled, boolean statsEnabled) {
        this(enabled, statsEnabled, true, false);
    }

    public static Path defaultPath() {
        return Paths.get(System.getProperty("user.home"), "Zomboid", "pz-luajit.properties");
    }

    public static AgentConfig loadDefault() {
        return load(defaultPath());
    }

    public static AgentConfig load(Path propsPath) {
        if (propsPath == null || !Files.exists(propsPath)) {
            return DEFAULTS;
        }
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(propsPath)) {
            p.load(in);
        } catch (Exception e) {
            AgentLog.log("pz-luajit.properties unreadable: " + e);
            return DEFAULTS;
        }
        boolean enabled = !"false".equalsIgnoreCase(String.valueOf(p.getProperty("enabled")).trim());
        boolean stats = "true".equalsIgnoreCase(String.valueOf(p.getProperty("stats")).trim());
        boolean bcCache = !"false".equalsIgnoreCase(String.valueOf(p.getProperty("bytecodeCache")).trim());
        boolean profile = "true".equalsIgnoreCase(String.valueOf(p.getProperty("profile")).trim());
        return new AgentConfig(enabled, stats, bcCache, profile);
    }
}
