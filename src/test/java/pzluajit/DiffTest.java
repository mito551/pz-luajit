package pzluajit;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import pzluajit.oracle.KahluaOracle;
import se.krka.kahlua.j2se.J2SEPlatform;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.luaj.compiler.LuaCompiler;
import se.krka.kahlua.vm.KahluaThread;
import se.krka.kahlua.vm.LuaClosure;

/**
 * Runs every src/test/lua/diff/&lt;name&gt;.lua chunk on the stock oracle and on a fresh
 * game environment and compares the normalised results. First line of each file:
 * "-- expect: same" or "-- expect: diverge D&lt;n&gt;".
 */
public class DiffTest {

    private static Path repoRoot() {
        try {
            Path p = Paths.get(DiffTest.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            return p.getParent() == null ? p : p.getParent().getParent();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String norm(Object v) {
        if (v == null) return "nil";
        if (v instanceof Boolean b) return "b" + b;
        if (v instanceof Double d) return "d" + Double.doubleToRawLongBits(d);
        if (v instanceof String s) return "s:" + s;
        if (v instanceof se.krka.kahlua.vm.KahluaTable) return "<table>";
        return "<" + v.getClass().getName() + ">";
    }

    private static String[] results(Object[] r) {
        // r = {status, v1, ...} from pcall; oracle already normalises exotic values to "<type>"
        List<String> out = new ArrayList<>();
        for (int i = 1; i < r.length; i++) out.add(norm(r[i]));
        return out.toArray(new String[0]);
    }

    private static Object[] runOnMine(String lua, String name) throws Exception {
        J2SEPlatform p = new J2SEPlatform();
        KahluaTableImpl env = (KahluaTableImpl) p.newEnvironment();
        LuaClosure c = LuaCompiler.loadstring(lua, "diff/" + name, env);
        KahluaThread thread = new KahluaThread(p, env);
        return thread.pcall(c, new Object[0]);
    }

    @TestFactory
    Stream<DynamicTest> diffCorpus() throws Exception {
        Path dir = repoRoot().resolve("src/test/lua/diff");
        assertTrue(Files.isDirectory(dir), "diff corpus dir missing: " + dir);
        try (Stream<Path> files = Files.list(dir)) {
            List<Path> sorted = files.filter(f -> f.toString().endsWith(".lua")).sorted().toList();
            assertFalse(sorted.isEmpty(), "no diff files");
            return sorted.stream().map(f -> DynamicTest.dynamicTest(f.getFileName().toString(), () -> runOne(f)));
        }
    }

    /** Oracle rig artifact: stock island cannot link zombie↔kahlua signatures (single loader in the real game).
     * The LinkageError can surface as the chunk's failure OR as a caught error message inside nested pcall results. */
    private static boolean oracleUnavailable(Object[] oracleRaw) {
        for (Object o : oracleRaw) {
            if (o instanceof String s && s.contains("loader constraint violation")) {
                return true;
            }
        }
        return oracleRaw.length > 1 && oracleRaw[0] == Boolean.FALSE
                && String.valueOf(oracleRaw[1]).contains("java.lang.LinkageError");
    }

    private void runOne(Path f) throws Exception {
        String content = Files.readString(f);
        String firstLine = content.split("\n", 2)[0].trim();
        String name = f.getFileName().toString();
        Object[] oracleRaw = pzluajit.oracle.KahluaOracle.run(content);
        String[] oracle = results(oracleRaw);
        Object[] mineRaw = runOnMine(content, name);
        String[] mine = results(mineRaw);
        if (firstLine.equals("-- expect: same")) {
            if (oracleUnavailable(oracleRaw)) {
                assertTrue(mineRaw.length > 0 && mineRaw[0] == Boolean.TRUE,
                        name + ": oracle unavailable (loader-constraint rig artifact); mine must succeed");
            } else {
                assertArrayEquals(oracle, mine, name + ": mine differs from oracle");
            }
        } else if (firstLine.startsWith("-- expect: diverge")) {
            assertFalse(java.util.Arrays.equals(oracle, mine),
                    name + ": marked divergent (" + firstLine + ") but results now match — update the docs row");
        } else {
            fail(name + ": first line must be '-- expect: same' or '-- expect: diverge D<n>', got: " + firstLine);
        }
    }
}
