package pzluajit;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class WorkshopPackageTest {
    @Test
    void packagesKeepTheItemIdAndRejectABadZip(@TempDir Path tmp) throws Exception {
        Assumptions.assumeTrue(new ProcessBuilder("bash", "-c", "command -v unzip >/dev/null").start().waitFor() == 0);
        Path good = zip(tmp.resolve("good.zip"), "mods/PZLuaJIT/42/media/java/pz-luajit.jar", "mods/PZLuaJIT/42/mod.info");
        Path dest = tmp.resolve("item");
        Path txt = dest.resolve("workshop.txt");

        assertEquals(0, run(dest, good));
        String first = Files.readString(txt);
        assertTrue(first.contains("title=Light as Lightning (Optimization mod: Replace Kahlua with LuaJIT)\n"), first);
        assertTrue(first.contains("visibility=private\n"), first);
        assertTrue(Files.exists(dest.resolve("preview.png")));

        Files.writeString(txt, first.replace("version=1\n", "version=1\nid=123\n").replace("visibility=private", "visibility=unlisted"));
        assertEquals(0, run(dest, good));
        String second = Files.readString(txt);
        assertTrue(second.contains("id=123\n") && second.contains("visibility=unlisted\n"), second);

        assertNotEquals(0, run(dest, zip(tmp.resolve("bad.zip"), "readme")));
        assertTrue(Files.exists(dest.resolve("Contents/mods/PZLuaJIT/42/media/java/pz-luajit.jar")), "old contents kept");
    }

    private static Path zip(Path out, String... names) throws Exception {
        try (var z = new ZipOutputStream(Files.newOutputStream(out))) {
            for (String n : names) {
                z.putNextEntry(new ZipEntry(n));
                z.write('x');
            }
        }
        return out;
    }

    private static int run(Path dest, Path zip) throws Exception {
        var pb = new ProcessBuilder("bash", PreMainTest.ROOT + "/scripts/workshop-package.sh", "--zip", zip.toString())
                .redirectErrorStream(true);
        pb.environment().put("PZ_WORKSHOP", dest.toString());
        pb.environment().put("ZBS_KEY", "/nonexistent");   // the fake jar is not signed with the real key
        Process p = pb.start();
        p.getInputStream().readAllBytes();
        return p.waitFor();
    }
}
