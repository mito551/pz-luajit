package pzluajit;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;

import pzluajit.vm.LuaState;
import se.krka.kahlua.j2se.J2SEPlatform;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.luaj.compiler.LuaCompiler;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.KahluaThread;
import se.krka.kahlua.vm.LuaClosure;

public class LibTest {

    private static KahluaTableImpl freshEnv() {
        J2SEPlatform p = new J2SEPlatform();
        return (KahluaTableImpl) p.newEnvironment();
    }

    /** The oracle's fresh-environment name set: globals plus library members, String keys only. */
    private static Set<String> oracleNames() throws Exception {
        Class<?> plat = pzluajit.oracle.KahluaOracle.stock("se.krka.kahlua.j2se.J2SEPlatform");
        LuaState.create(); // zombie classes on the parent resolve J2SEPlatform to the shadow; keep a current state
        Object env = plat.getConstructor().newInstance().getClass().getMethod("newEnvironment").invoke(plat.getConstructor().newInstance());
        return walkNames(env);
    }

    @SuppressWarnings("unchecked")
    private static TreeSet<String> walkNames(Object table) throws Exception {
        return walkNames(table, new java.util.IdentityHashMap<>());
    }

    @SuppressWarnings("unchecked")
    private static TreeSet<String> walkNames(Object table, Map<Object, Object> seen) throws Exception {
        TreeSet<String> out = new TreeSet<>();
        if (seen.put(table, table) != null) return out; // _G references itself
        Map<Object, Object> delegate = (Map<Object, Object>) table.getClass().getField("delegate").get(table);
        for (Map.Entry<Object, Object> e : delegate.entrySet()) {
            Object k = e.getKey();
            if (!(k instanceof String)) continue; // internal worker-thread/class-metatable keys
            out.add((String) k);
            Object v = e.getValue();
            if (v != null && v.getClass().getName().equals("se.krka.kahlua.j2se.KahluaTableImpl")) {
                for (String sub : walkNames(v, seen)) out.add(k + "." + sub);
            }
        }
        return out;
    }

    private static Set<String> envNames(KahluaTableImpl env) throws Exception {
        return walkNames(env);
    }

    @Test
    void namesMatchOracle() throws Exception {
        Set<String> oracle = oracleNames();
        KahluaTableImpl env = freshEnv();
        Set<String> mine = envNames(env);
        TreeSet<String> missing = new TreeSet<>(oracle);
        missing.removeAll(mine);
        TreeSet<String> extra = new TreeSet<>(mine);
        extra.removeAll(oracle);
        assertTrue(missing.isEmpty(), "missing names from game env: " + missing);
        assertTrue(extra.isEmpty(), "extra names in game env: " + extra);
    }

    private static Object get(KahluaTableImpl env, String path) {
        Object cur = env;
        int dot = path.lastIndexOf('.');
        String leaf = path;
        if (dot >= 0) {
            cur = env.rawget(path.substring(0, dot));
            leaf = path.substring(dot + 1);
        }
        return cur instanceof KahluaTableImpl t ? t.rawget(leaf) : null;
    }

    private static final String[] FORBIDDEN = {
            "io", "os.clock", "os.execute", "os.remove", "os.rename", "os.exit",
            "os.getenv", "os.tmpname", "package", "require", "debug", "ffi", "jit",
            "bit", "dofile", "loadfile", "load", "newproxy", "next", "xpcall",
            "module", "gcinfo", "string.dump", "math.random"
    };

    @Test
    void forbiddenNamesAbsent() {
        KahluaTableImpl env = freshEnv();
        for (String name : FORBIDDEN) {
            assertNull(get(env, name), name + " must be absent");
        }
    }

    @Test
    void bytecodeRejected() throws Exception {
        // a real LuaJIT dump from an unsandboxed raw state
        LuaState raw = LuaState.create();
        byte[] dumped = raw.doStringRaw("dump.lua", "return string.dump(function() end)".getBytes())[0];
        raw.close();
        assertTrue(dumped.length > 4 && dumped[0] == 27, "dump starts with ESC");
        J2SEPlatform p = new J2SEPlatform();
        KahluaTableImpl env = (KahluaTableImpl) p.newEnvironment();
        LuaState s = env.state;
        // via the game loadstring Lua function
        Object[] r = s.doString("br.lua", "return loadstring(\"\\27Lua\")".getBytes());
        assertNull(r[0], "loadstring must refuse bytecode");
        assertTrue(String.valueOf(r[1]).contains("bytecode not supported"), "message: " + r[1]);
        // via the byte-level API with real dumped bytes
        assertThrows(RuntimeException.class, () -> s.loadAndWrap(dumped, "dumped.lua", env),
                "loadAndWrap must refuse a \\27 chunk");
    }

    @Test
    void stdlibLuaWasRun() throws Exception {
        KahluaTableImpl env = freshEnv();
        LuaState s = env.state;
        Object[] r = s.doString("sl.lua", "return tostring(table.sort)".getBytes());
        String repr = String.valueOf(r[0]);
        assertFalse(repr.contains("builtin"), "table.sort must be the stdlib.lua quicksort, got: " + repr);
    }

    @Test
    void sortMatchesOracle() throws Exception {
        String lua = """
                local t = {}
                for i = 1, 20 do t[i] = (i * 7) % 10 end
                table.sort(t, function(a, b) return a <= b end)
                local out = {}
                for i = 1, 20 do out[i] = t[i] end
                return table.concat(out, ',')
                """;
        Object[] oracle = pzluajit.oracle.KahluaOracle.run(lua);
        KahluaTableImpl env = freshEnv();
        LuaState s = env.state;
        LuaClosure c = LuaCompiler.loadstring(lua, "sort.lua", env);
        KahluaThread thread = new KahluaThread(new J2SEPlatform(), env);
        Object[] mine = thread.pcall(c, new Object[0]);
        assertEquals(oracle.length, mine.length);
        for (int i = 0; i < oracle.length; i++) assertEquals(oracle[i], mine[i], "element " + i);
    }

    @Test
    void versionMatchesStockOracle() throws Exception {
        Object[] oracle = pzluajit.oracle.KahluaOracle.run("return _VERSION");
        KahluaTableImpl env = freshEnv();
        assertEquals(oracle[1], env.rawget("_VERSION"));
        assertEquals(se.krka.kahlua.Version.VERSION + " (J2SE)", env.rawget("_VERSION"));
    }

    @Test
    void tableIterIteratesJavaIterable() throws Exception {
        KahluaTableImpl env = freshEnv();
        LuaState s = env.state;
        s.setGlobal("items", java.util.List.of("alpha", "beta", "gamma"));
        Object[] r = s.doString("iter.lua", """
                local out = {}
                for i, v in table.iter(items) do
                    out[i] = i .. ':' .. v
                end
                return table.concat(out, ',')
                """.getBytes());
        assertEquals("1:alpha,2:beta,3:gamma", r[0]);
    }
}
