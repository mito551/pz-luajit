package pzluajit;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every member in docs/consumed-kahlua-api.md must exist on the shadow class
 *  with the same descriptor and at least the stock access level. */
class ApiParityTest {

    record Row(String kind, String owner, String name, String desc, String source, String status) {}

    private static List<Row> rows() throws Exception {
        Path doc = Paths.get(System.getProperty("user.dir")).resolve("docs/consumed-kahlua-api.md");
        if (!Files.exists(doc)) {
            doc = repoRoot().resolve("docs/consumed-kahlua-api.md");
        }
        List<Row> out = new ArrayList<>();
        for (String line : Files.readAllLines(doc)) {
            if (!line.startsWith("| Method") && !line.startsWith("| Field")) continue;
            String[] p = line.split("\\|");
            // "| kind | owner | name | desc | source | status |"
            out.add(new Row(p[1].trim(), p[2].trim(), p[3].trim(), p[4].trim(), p[5].trim(), p[6].trim()));
        }
        assertTrue(out.size() >= 100, "doc rows parsed: " + out.size());
        return out;
    }

    private static Class<?> remap(Class<?> p) {
        String n = p.getName();
        try {
            return (n.startsWith("se.krka.") || n.startsWith("org.luaj.")) ? STOCK.loadClass(n) : p;
        } catch (ClassNotFoundException e) {
            return p;
        }
    }

    private static Path repoRoot() throws Exception {
        Path loc = Paths.get(ApiParityTest.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        // build/test-classes -> build -> repo root
        return loc.getParent() != null && loc.getParent().getParent() != null
                ? loc.getParent().getParent()
                : Paths.get(".");
    }

    private static final URLClassLoader STOCK = buildStock();

    private static URLClassLoader buildStock() {
        try {
            return new URLClassLoader(
                    new java.net.URL[] { repoRootUnchecked().resolve("build/game-classes").toUri().toURL() },
                    ApiParityTest.class.getClassLoader()) {
                @Override
                protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                    synchronized (getClassLoadingLock(name)) {
                        Class<?> c = findLoadedClass(name);
                        if (c == null && (name.startsWith("se.krka.kahlua.") || name.startsWith("org.luaj."))) {
                            try { c = findClass(name); } catch (ClassNotFoundException ignored) { }
                        }
                        if (c == null) c = super.loadClass(name, false);
                        if (resolve) resolveClass(c);
                        return c;
                    }
                }
            };
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static Path repoRootUnchecked() {
        try { return repoRoot(); } catch (Exception e) { throw new RuntimeException(e); }
    }

    private static int rank(int mods) {
        if (Modifier.isPublic(mods)) return 3;
        if (Modifier.isProtected(mods)) return 2;
        if (Modifier.isPrivate(mods)) return 0;
        return 1;
    }

    private static Class<?> type(String desc, int[] pos) throws Exception {
        char c = desc.charAt(pos[0]);
        switch (c) {
            case 'B': pos[0]++; return byte.class;
            case 'C': pos[0]++; return char.class;
            case 'D': pos[0]++; return double.class;
            case 'F': pos[0]++; return float.class;
            case 'I': pos[0]++; return int.class;
            case 'J': pos[0]++; return long.class;
            case 'S': pos[0]++; return short.class;
            case 'Z': pos[0]++; return boolean.class;
            case 'V': pos[0]++; return void.class;
            case 'L': {
                int end = desc.indexOf(';', pos[0]);
                if (end < 0) throw new IllegalArgumentException("bad descriptor at " + pos[0] + ": " + desc);
                String name = desc.substring(pos[0] + 1, end).replace('/', '.');
                pos[0] = end + 1;
                return Class.forName(name);
            }
            case '[': pos[0]++; return type(desc, pos).arrayType();
            default: throw new IllegalArgumentException("bad descriptor at " + pos[0] + ": " + desc);
        }
    }

    private static Class<?> fieldType(String desc) throws Exception {
        int[] pos = { 0 };
        Class<?> t = type(desc, pos);
        return t;
    }

    @Test
    void everyConsumedMemberExists() throws Exception {
        int checked = 0;
        StringBuilder fails = new StringBuilder();
        for (Row r : rows()) {
            Class<?> mine;
            Class<?> stock;
            try {
                mine = Class.forName(r.owner());
                stock = STOCK.loadClass(r.owner());
            } catch (ClassNotFoundException e) {
                fails.append("missing class ").append(r.owner()).append('\n');
                continue;
            }
            String desc = r.desc().startsWith(":") ? r.desc().substring(1) : r.desc();
            String name = r.name().replace("\"", "");
            try {
                if (r.kind().equals("Fieldref")) {
                    Field f = mine.getDeclaredField(name);
                    stock.getDeclaredField(name);
                    assertTrue(fieldType(desc).equals(f.getType()), "type mismatch " + r);
                    assertTrue(rank(f.getModifiers()) >= rank(stock.getDeclaredField(name).getModifiers()),
                            "access below stock: " + r);
                } else {
                    int[] pos = { 1 };
                    List<Class<?>> params = new ArrayList<>();
                    while (desc.charAt(pos[0]) != ')') params.add(type(desc, pos));
                    // stock classes see se.krka./org.luaj. types through the stock loader
                    Class<?>[] stockParams = params.stream().map(p -> remap(p)).toArray(Class<?>[]::new);
                    Class<?>[] mineParams = params.toArray(new Class<?>[0]);
                    int mineAccess;
                    int stockAccess;
                    if (name.equals("<init>")) {
                        mineAccess = rank(mine.getDeclaredConstructor(mineParams).getModifiers());
                        stockAccess = rank(stock.getDeclaredConstructor(stockParams).getModifiers());
                    } else {
                        mineAccess = rank(mine.getDeclaredMethod(name, mineParams).getModifiers());
                        stockAccess = rank(stock.getDeclaredMethod(name, stockParams).getModifiers());
                    }
                    assertTrue(mineAccess >= stockAccess, "access below stock: " + r);
                }
                checked++;
            } catch (ReflectiveOperationException | IllegalArgumentException e) {
                fails.append(r).append(" -> ").append(e).append('\n');
            }
        }
        assertTrue(fails.isEmpty(), checked + " checked, failures:\n" + fails);
    }

    @Test
    void shapeCheckPasses() throws Exception {
        Path root = repoRoot();
        Path jar = Paths.get(System.getenv().getOrDefault("PZ_GAME",
                "/home/mitori/.steam/steam/steamapps/common/ProjectZomboid")).resolve("projectzomboid.jar");
        Process p = new ProcessBuilder("java", root.resolve("tools/ShapeCheck.java").toString(),
                jar.toString(),
                root.resolve("build/classes/se/krka/kahlua/j2se/J2SEPlatform.class").toString(),
                root.resolve("build/classes/se/krka/kahlua/vm/KahluaThread$Entry.class").toString())
                .redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes());
        int code = p.waitFor();
        assertTrue(code == 0, "ShapeCheck exit " + code + ":\n" + out);
    }
}
