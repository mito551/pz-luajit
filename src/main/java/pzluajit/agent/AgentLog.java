package pzluajit.agent;

import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Synchronized file-only logger writing to {@code pz-luajit.log} in the game's folder.
 * Never writes to stdout or stderr and carries zero {@code pzluajit.vm}/{@code ffi} references.
 */
public final class AgentLog {
    private static final Path LOG = GameDir.path("pz-luajit.log");

    private AgentLog() {
    }

    public static synchronized void log(String msg) {
        try {
            if (LOG.getParent() != null) {
                Files.createDirectories(LOG.getParent());
            }
            try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(LOG, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND), true)) {
                w.println(msg);
            }
        } catch (Exception ignored) {
            // file-only logging; never stdout/stderr
        }
    }
}
