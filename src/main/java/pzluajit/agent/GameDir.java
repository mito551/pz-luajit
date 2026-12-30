package pzluajit.agent;

import java.io.File;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** The game's folder: {@code ~/Zomboid}, or the one its {@code -cachedir=} option names. Asked of the process: the agent runs before the game reads its arguments. */
public final class GameDir {
    private static final Path CUSTOM = cacheDir(arguments());

    private GameDir() {
    }

    public static Path path(String name) {
        return (CUSTOM != null ? CUSTOM : home()).resolve(name);
    }

    /** A settings file: the one in the game's folder, or the one from {@code ~/Zomboid} while there is none. */
    public static Path settings(String name) {
        Path own = path(name);
        return Files.exists(own) ? own : home().resolve(name);
    }

    private static Path home() {
        return Path.of(System.getProperty("user.home"), "Zomboid");
    }

    /** Read as the game reads it: the last one counts. */
    static Path cacheDir(List<String> args) {
        Path dir = null;
        for (String a : args) {
            if (!a.startsWith("-cachedir=")) {
                continue;
            }
            String v = a.replace("-cachedir=", "").trim().replace("/", File.separator);
            if (!v.isEmpty()) {
                dir = new File(v).getAbsoluteFile().toPath();
            }
        }
        return dir;
    }

    private static List<String> arguments() {
        try {
            if (File.separatorChar == '\\') {
                return split(windowsLine());
            }
            Path linux = Path.of("/proc/self/cmdline"); // whole; ProcessHandle gives up on a long one
            if (Files.exists(linux)) {
                return List.of(new String(Files.readAllBytes(linux), StandardCharsets.UTF_8).split("\0"));
            }
            return List.of(ProcessHandle.current().info().arguments().orElse(new String[0]));
        } catch (Throwable t) {
            return List.of(); // AgentLog needs this class for its own path
        }
    }

    /** ProcessHandle has no arguments on Windows. */
    private static String windowsLine() throws Throwable {
        var get = Linker.nativeLinker().downcallHandle(
                SymbolLookup.libraryLookup("kernel32", Arena.global()).find("GetCommandLineW").orElseThrow(),
                FunctionDescriptor.of(ValueLayout.ADDRESS));
        return ((MemorySegment) get.invokeExact()).reinterpret(1 << 16).getString(0, StandardCharsets.UTF_16LE); // Windows allows 32767 characters
    }

    /** A Windows command line in its arguments: blanks part them, except between quotes. */
    static List<String> split(String line) {
        List<String> args = new ArrayList<>();
        StringBuilder arg = new StringBuilder();
        boolean quoted = false;
        for (char c : (line + ' ').toCharArray()) {
            if (c == '"') {
                quoted = !quoted;
            } else if (quoted || c != ' ' && c != '\t') {
                arg.append(c);
            } else if (!arg.isEmpty()) {
                args.add(arg.toString());
                arg.setLength(0);
            }
        }
        return args;
    }
}
