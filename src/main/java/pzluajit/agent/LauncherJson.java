package pzluajit.agent;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Pure editor for Project Zomboid's {@code ProjectZomboid64.json} {@code vmArgs} array.
 * Inserts {@code -javaagent:<jarPath>} as the first entry (ahead of {@code -agentlib:zbNative}); on a Windows game
 * layout {@code -agentpath:<dir>/pz-luajit-agent.dll=<jarPath>} instead (see {@code native/loader/pz-luajit-agent.c}),
 * removes conflicting AOT flags, and writes a one-time {@code .bak-pzluajit} backup.
 * Zero external dependencies and zero {@code pzluajit.vm}/{@code ffi} references.
 */
public final class LauncherJson {
    private static final Pattern AOT_ARG = Pattern.compile(
            "^-XX:AOTCache=.*|^-XX:AOTCacheOutput=.*|^-Dpzoptpreloader\\.aotManaged=.*|^-Xlog:aot.*|^-XX:-AOTClassLinking$");

    private LauncherJson() {
    }

    /**
     * CLI used by install-pz-luajit.bat / install-pz-luajit.sh (runs on the game's bundled JRE):
     * <pre>
     *   java -cp pz-luajit.jar pzluajit.agent.LauncherJson install &lt;ProjectZomboid64.json&gt; &lt;pz-luajit.jar&gt;
     *   java -cp pz-luajit.jar pzluajit.agent.LauncherJson remove  &lt;ProjectZomboid64.json&gt;
     * </pre>
     */
    public static void main(String[] args) {
        try {
            if (args.length == 3 && "install".equals(args[0])) {
                EditResult r = install(Path.of(args[1]), args[2]);
                if (r.changed()) {
                    System.out.println("pz-luajit: installed " + r.agentArg() + " as first vmArgs entry"
                            + (r.backupCreated() ? " (backup: " + backupPath(Path.of(args[1])).getFileName() + ")" : ""));
                } else {
                    System.out.println("pz-luajit: already installed, nothing to change");
                }
                return;
            }
            if (args.length == 2 && "remove".equals(args[0])) {
                System.out.println(remove(Path.of(args[1]))
                        ? "pz-luajit: removed from " + args[1]
                        : "pz-luajit: nothing to remove");
                return;
            }
            System.err.println("usage: LauncherJson install <ProjectZomboid64.json> <pz-luajit.jar> | remove <ProjectZomboid64.json>");
            System.exit(2);
        } catch (Throwable t) {
            System.err.println("pz-luajit: " + t.getMessage());
            System.exit(1);
        }
    }

    public record EditResult(boolean changed, boolean backupCreated, String agentArg) {
    }

    /**
     * Installs {@code -javaagent:<jarPath>} as the first {@code vmArgs} entry in {@code jsonPath}.
     * No-op (returns {@code changed=false}) if it is already first and no conflicting AOT flags remain.
     */
    public static EditResult install(Path jsonPath, String jarPath) throws IOException {
        String original = Files.readString(jsonPath, StandardCharsets.UTF_8);
        String agentArg = agentArg(jsonPath, jarPath);
        String updated = patchVmArgs(original, agentArg);
        if (updated.equals(original)) {
            return new EditResult(false, false, agentArg);
        }
        Path backup = backupPath(jsonPath);
        boolean backupCreated = false;
        if (!Files.exists(backup)) {
            Files.copy(jsonPath, backup);
            backupCreated = true;
        }
        writeAtomically(jsonPath, updated);
        return new EditResult(true, backupCreated, agentArg);
    }

    /**
     * Removes only the {@code -javaagent:...pz-luajit...} entry, leaving every other edit (other mods,
     * the user's own flags) intact. The {@code .bak-pzluajit} backup is kept so the original AOT flags
     * can still be restored by hand.
     */
    public static boolean remove(Path jsonPath) throws IOException {
        if (!Files.exists(jsonPath)) {
            return false;
        }
        String original = Files.readString(jsonPath, StandardCharsets.UTF_8);
        String updated = patchVmArgs(original, null);
        if (updated.equals(original)) {
            return false;
        }
        writeAtomically(jsonPath, updated);
        return true;
    }

    static final String LOADER = "pz-luajit-agent.dll";

    /**
     * Windows game (jre64\bin\instrument.dll next to the JSON): a plain -javaagent ahead of ZombieBuddy
     * cannot resolve instrument.dll's java.dll/jli.dll from the game root, so the loader DLL goes next to
     * the jar and loads it. Elsewhere libinstrument finds its dependencies itself.
     */
    static String agentArg(Path jsonPath, String jarPath) throws IOException {
        if (!Files.isRegularFile(jsonPath.resolveSibling("jre64/bin/instrument.dll"))) {
            return "-javaagent:" + jarPath;
        }
        byte[] dll;
        try (java.io.InputStream in = LauncherJson.class.getResourceAsStream("/native/windows-x86_64/" + LOADER)) {
            if (in == null) throw new IOException("pz-luajit: " + LOADER + " missing from pz-luajit.jar");
            dll = in.readAllBytes();
        }
        String loader = place(dll, jsonPath.resolveSibling(LOADER)).at().getFileName().toString();
        int cut = Math.max(jarPath.lastIndexOf('/'), jarPath.lastIndexOf('\\')) + 1;
        return "-agentpath:" + jarPath.substring(0, cut) + loader + "=" + jarPath;
    }

    public record Placed(Path at, boolean written) {}

    /**
     * Puts {@code content} at {@code target}, or under its second name (x-2.jar) while that file is in use: Windows refuses to replace
     * what the running game holds open. Only one of the two names is ever in use, so the updates take turns. The caller points the launcher
     * at the returned path.
     */
    public static Placed place(byte[] content, Path target) throws IOException {
        String name = target.getFileName().toString();
        int dot = name.lastIndexOf('.');
        List<Path> names = List.of(target, target.resolveSibling(name.substring(0, dot) + "-2" + name.substring(dot)));
        for (Path p : names) {
            if (Files.isRegularFile(p) && java.util.Arrays.equals(Files.readAllBytes(p), content)) return new Placed(p, false);
        }
        Path tmp = target.resolveSibling(name + ".tmp");
        IOException refused = null;
        try {
            Files.write(tmp, content);
            for (Path p : names) {
                try {
                    mover.move(tmp, p);
                    return new Placed(p, true);
                } catch (IOException e) {
                    if (refused == null) refused = e;
                }
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
        throw refused;
    }

    /** Lets the installed agent entry start {@code jar}; false when it already does or the launcher has no such entry. */
    public static boolean pointAt(Path jsonPath, Path jar) throws IOException {
        if (!Files.isRegularFile(jsonPath)) {
            return false;
        }
        String json = Files.readString(jsonPath, StandardCharsets.UTF_8);
        int start = findTopLevelVmArgsArrayStart(json), end = start < 0 ? -1 : findMatchingBracket(json, start);
        if (end < 0) {
            return false;
        }
        for (String arg : parseStringArray(json, start + 1, end)) {
            if (isPzLuaJitAgentArg(arg)) {
                return !arg.endsWith(jar.getFileName().toString()) && install(jsonPath, jar.toString()).changed();
            }
        }
        return false;
    }

    public static Path backupPath(Path jsonPath) {
        return jsonPath.resolveSibling(jsonPath.getFileName().toString() + ".bak-pzluajit");
    }

    /** Pure string transformation on the top-level {@code "vmArgs": [ ... ]} array. */
    public static String patchVmArgs(String json, String agentArgToPrepend) {
        int arrayStart = findTopLevelVmArgsArrayStart(json);
        if (arrayStart < 0) {
            throw new IllegalArgumentException("pz-luajit: top-level \"vmArgs\" array not found in launcher JSON");
        }
        int arrayEnd = findMatchingBracket(json, arrayStart);
        if (arrayEnd < 0) {
            throw new IllegalArgumentException("pz-luajit: unterminated \"vmArgs\" array in launcher JSON");
        }

        List<String> existing = parseStringArray(json, arrayStart + 1, arrayEnd);
        List<String> next = new ArrayList<>(existing.size() + 1);
        if (agentArgToPrepend != null) {
            next.add(agentArgToPrepend);
        }
        for (String arg : existing) {
            if (isPzLuaJitAgentArg(arg)) {
                continue;
            }
            if (agentArgToPrepend != null && AOT_ARG.matcher(arg).matches()) {
                continue;
            }
            next.add(arg);
        }
        if (next.equals(existing)) {
            return json;
        }

        String formatted = formatStringArray(next, detectIndent(json, arrayStart));
        return json.substring(0, arrayStart) + formatted + json.substring(arrayEnd + 1);
    }

    private static boolean isPzLuaJitAgentArg(String arg) {
        return (arg.startsWith("-javaagent:") || arg.startsWith("-agentpath:"))
                && arg.toLowerCase(java.util.Locale.ROOT).contains("pz-luajit");
    }

    /** Finds the '[' of the top-level (depth 1) "vmArgs" property, ignoring nested "windows" vmArgs. */
    private static int findTopLevelVmArgsArrayStart(String s) {
        int depth = 0;
        int len = s.length();
        int i = 0;
        while (i < len) {
            char c = s.charAt(i);
            if (c == '"') {
                int end = scanStringEnd(s, i);
                if (end < 0) return -1;
                if (depth == 1) {
                    String key = unescapeJsonString(s.substring(i + 1, end));
                    int p = skipWs(s, end + 1);
                    if ("vmArgs".equals(key) && p < len && s.charAt(p) == ':') {
                        p = skipWs(s, p + 1);
                        if (p < len && s.charAt(p) == '[') {
                            return p;
                        }
                    }
                }
                i = end + 1;
                continue;
            }
            if (c == '{' || c == '[') depth++;
            else if (c == '}' || c == ']') depth--;
            i++;
        }
        return -1;
    }

    private static int findMatchingBracket(String s, int openIdx) {
        int depth = 0;
        int len = s.length();
        int i = openIdx;
        while (i < len) {
            char c = s.charAt(i);
            if (c == '"') {
                int end = scanStringEnd(s, i);
                if (end < 0) return -1;
                i = end + 1;
                continue;
            }
            if (c == '[') depth++;
            else if (c == ']') {
                depth--;
                if (depth == 0) return i;
            }
            i++;
        }
        return -1;
    }

    private static List<String> parseStringArray(String s, int from, int to) {
        List<String> out = new ArrayList<>();
        int i = from;
        while (i < to) {
            char c = s.charAt(i);
            if (c == '"') {
                int end = scanStringEnd(s, i);
                if (end < 0 || end >= to) {
                    throw new IllegalArgumentException("pz-luajit: unterminated string in vmArgs");
                }
                out.add(unescapeJsonString(s.substring(i + 1, end)));
                i = end + 1;
            } else {
                i++;
            }
        }
        return out;
    }

    private static int scanStringEnd(String s, int openQuote) {
        int len = s.length();
        int i = openQuote + 1;
        while (i < len) {
            char c = s.charAt(i);
            if (c == '\\') {
                i += 2;
                continue;
            }
            if (c == '"') return i;
            i++;
        }
        return -1;
    }

    private static int skipWs(String s, int i) {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
        return i;
    }

    private static String detectIndent(String s, int arrayStart) {
        int lineStart = s.lastIndexOf('\n', arrayStart);
        if (lineStart < 0) return "\t";
        StringBuilder indent = new StringBuilder();
        for (int i = lineStart + 1; i < arrayStart; i++) {
            char c = s.charAt(i);
            if (c == ' ' || c == '\t') indent.append(c);
            else break;
        }
        return indent.isEmpty() ? "\t" : indent.toString();
    }

    private static String formatStringArray(List<String> items, String baseIndent) {
        if (items.isEmpty()) {
            return "[]";
        }
        String step = baseIndent.startsWith("\t") ? "\t" : "  ";
        String itemIndent = baseIndent + step;
        StringBuilder sb = new StringBuilder("[\n");
        for (int i = 0; i < items.size(); i++) {
            sb.append(itemIndent).append('"').append(escapeJsonString(items.get(i))).append('"');
            if (i + 1 < items.size()) {
                sb.append(',');
            }
            sb.append('\n');
        }
        sb.append(baseIndent).append(']');
        return sb.toString();
    }

    static String escapeJsonString(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    static String unescapeJsonString(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        int len = s.length();
        for (int i = 0; i < len; i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < len) {
                char n = s.charAt(++i);
                switch (n) {
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    case '/' -> sb.append('/');
                    case 'b' -> sb.append('\b');
                    case 'f' -> sb.append('\f');
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case 'u' -> {
                        if (i + 4 < len) {
                            sb.append((char) Integer.parseInt(s.substring(i + 1, i + 5), 16));
                            i += 4;
                        }
                    }
                    default -> sb.append(n);
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /** The rename step; the test swaps it to refuse, as Windows does. */
    interface Mover { void move(Path from, Path to) throws IOException; }
    static Mover mover = (from, to) -> Files.move(from, to, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);

    private static void writeAtomically(Path target, String content) throws IOException {
        Path tmp = target.resolveSibling(target.getFileName().toString() + ".tmp-pzluajit");
        try {
            Files.writeString(tmp, content, StandardCharsets.UTF_8);
            try {
                mover.move(tmp, target);
            } catch (IOException e) {
                // Windows: the running launcher holds the JSON open, so it can be written but not replaced (the backup is the safety net)
                Files.writeString(target, content, StandardCharsets.UTF_8);
                if (!Files.readString(target, StandardCharsets.UTF_8).equals(content)) {
                    throw new IOException(target + " does not hold what was written");
                }
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }
}
