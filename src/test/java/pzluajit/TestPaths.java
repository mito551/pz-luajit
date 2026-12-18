package pzluajit;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** Shared repo-root and Project Zomboid install path resolution for tests. */
final class TestPaths {
    private TestPaths() {
    }

    static Path repoRoot() {
        try {
            Path loc = Paths.get(TestPaths.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            // build/test-classes -> build -> repo root
            return loc.getParent() != null && loc.getParent().getParent() != null
                    ? loc.getParent().getParent()
                    : Paths.get(".");
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    static Path pzGame() {
        String env = System.getenv("PZ_GAME");
        if (env != null && !env.isBlank()) {
            return Paths.get(env);
        }
        Path cwd = Paths.get(System.getProperty("user.dir"));
        if (Files.isRegularFile(cwd.resolve("projectzomboid.jar"))) {
            return cwd;
        }
        return Paths.get(System.getProperty("user.home"),
                ".steam", "steam", "steamapps", "common", "ProjectZomboid");
    }
}
