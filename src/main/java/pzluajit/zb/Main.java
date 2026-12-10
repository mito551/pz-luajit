package pzluajit.zb;

import pzluajit.agent.AgentConfig;
import pzluajit.agent.AgentLog;
import pzluajit.agent.LauncherJson;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Optional ZombieBuddy mod entry point ({@code javaPkgName=pzluajit.zb}).
 * <p>
 * Because ZombieBuddy loads stock Kahlua classes before running mod entries, {@code pz-luajit}
 * cannot swap the 9 shadow classes within the same JVM boot. Instead, when the user enables the
 * mod under ZombieBuddy, this entry checks whether the swap is already active; if not, it installs
 * {@code -javaagent:<this-jar>} as the first entry of {@code ProjectZomboid64.json} (respecting the
 * {@code enabled=false} kill switch in {@code ~/Zomboid/pz-luajit.properties}) so LuaJIT activates
 * automatically on the next game restart.
 * <p>
 * Carries zero compile-time dependency on ZombieBuddy and zero {@code pzluajit.vm}/{@code ffi} references.
 */
public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        try {
            // PreMain.mark: "1" swap registered, "0" plus pzluajit.reason when a gate kept the game on stock Kahlua, unset = no agent.
            String marker = System.getProperty("pzluajit.active");
            if ("1".equals(marker) || isSwapActive()) {
                logBoth("[pz-luajit] ACTIVE: LuaJIT 2.1 runs the game's Lua (9 Kahlua classes swapped by the -javaagent)");
                return;
            }
            if ("0".equals(marker)) {
                logBoth("[pz-luajit] installed but NOT active this launch: " + System.getProperty("pzluajit.reason", "no reason given")
                        + ". The game runs stock Kahlua; details in Zomboid/pz-luajit.log");
                return;
            }
            if (!AgentConfig.loadDefault().enabled()) {
                logBoth("[pz-luajit] disabled by ~/Zomboid/pz-luajit.properties (enabled=false); leaving ProjectZomboid64.json unchanged");
                return;
            }
            Path jarPath = resolveOwnJar();
            if (jarPath == null || !Files.isRegularFile(jarPath)) {
                logBoth("[pz-luajit] cannot locate pz-luajit.jar; run install-pz-luajit.bat / install-pz-luajit.sh manually");
                return;
            }
            Path launcherJson = Path.of("ProjectZomboid64.json").toAbsolutePath().normalize();
            if (!Files.isRegularFile(launcherJson)) {
                logBoth("[pz-luajit] ProjectZomboid64.json not found in " + launcherJson.getParent()
                        + "; run install-pz-luajit.bat / install-pz-luajit.sh manually");
                return;
            }
            // Reference a stable copy next to the launcher JSON instead of the (movable) Workshop path.
            Path stableJar = launcherJson.resolveSibling("pz-luajit.jar");
            if (!sameFile(jarPath, stableJar)) {
                Files.copy(jarPath, stableJar, StandardCopyOption.REPLACE_EXISTING);
            }
            LauncherJson.EditResult res = LauncherJson.install(launcherJson, stableJar.toString());
            if (res.changed()) {
                logBoth("[pz-luajit] installed " + res.agentArg() + " as first vmArgs entry in " + launcherJson
                        + (res.backupCreated() ? " (backup saved to ProjectZomboid64.json.bak-pzluajit)" : "")
                        + ". Restart Project Zomboid once to activate LuaJIT.");
            } else {
                logBoth("[pz-luajit] -javaagent is already configured in " + launcherJson
                        + " (" + res.agentArg() + "), but Kahlua was not swapped this boot — check ~/Zomboid/pz-luajit.log.");
            }
        } catch (Throwable t) {
            logBoth("[pz-luajit] ZombieBuddy bootstrap failed: " + t);
        }
    }

    private static boolean sameFile(Path a, Path b) {
        try {
            return Files.exists(b) && Files.isSameFile(a, b);
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isSwapActive() {
        try {
            Class<?> kt = Class.forName("se.krka.kahlua.vm.KahluaThread", false, ClassLoader.getSystemClassLoader());
            kt.getField("PZLUAJIT");
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static Path resolveOwnJar() {
        try {
            var cs = Main.class.getProtectionDomain().getCodeSource();
            if (cs == null || cs.getLocation() == null) {
                return null;
            }
            URI uri = cs.getLocation().toURI();
            return Path.of(uri).toAbsolutePath().normalize();
        } catch (Exception e) {
            return null;
        }
    }

    private static void logBoth(String msg) {
        AgentLog.log(msg);
        try {
            Class<?> zbLogger = Class.forName("me.zed_0xff.zombie_buddy.Logger");
            zbLogger.getMethod("info", String.class, Object[].class)
                    .invoke(null, msg, new Object[0]);
        } catch (Throwable ignored) {
            // ZombieBuddy logger unavailable (e.g. unit test)
        }
    }
}
