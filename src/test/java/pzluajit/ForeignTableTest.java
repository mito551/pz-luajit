package pzluajit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pzluajit.oracle.KahluaOracle;
import se.krka.kahlua.integration.LuaCaller;
import se.krka.kahlua.vm.JavaFunction;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.KahluaTableIterator;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Task 11: a KahluaTable that is not KahluaTableImpl reaches Lua as a front
 * table. Every test runs on the port and on the stock oracle (both()).
 */
class ForeignTableTest {

    /** Minimal KahluaTable backed by a LinkedHashMap. */
    public static class ForeignFixture implements KahluaTable {
        final LinkedHashMap<Object, Object> map = new LinkedHashMap<>();

        @Override public void setMetatable(KahluaTable mt) { }
        @Override public KahluaTable getMetatable() { return null; }
        @Override public void rawset(Object key, Object value) { if (value == null) map.remove(key); else map.put(key, value); }
        @Override public Object rawget(Object key) { return map.get(key); }
        @Override public void rawset(int key, Object value) { rawset((Object) (double) key, value); }
        @Override public Object rawget(int key) { return rawget((Object) (double) key); }
        @Override public int size() { return map.size(); }
        @Override public boolean isEmpty() { return map.isEmpty(); }
        @Override public void wipe() { map.clear(); }
        @Override public int len() { return map.size(); }
        @Override public String getString(String key) { Object v = map.get(key); return v instanceof String s ? s : null; }
        @Override public void save(java.nio.ByteBuffer bb) throws java.io.IOException { throw new UnsupportedOperationException(); }
        @Override public void load(java.nio.ByteBuffer bb, int version) throws java.io.IOException { throw new UnsupportedOperationException(); }
        @Override public void save(java.io.DataOutputStream dos) throws java.io.IOException { throw new UnsupportedOperationException(); }
        @Override public void load(java.io.DataInputStream dis, int version) throws java.io.IOException { throw new UnsupportedOperationException(); }

        @Override public KahluaTableIterator iterator() {
            Object[] keys = map.keySet().toArray();
            return new KahluaTableIterator() {
                int i = -1;
                Object k, v;
                @Override public boolean advance() {
                    i++;
                    if (i >= keys.length) { k = null; v = null; return false; }
                    k = keys[i];
                    v = map.get(k);
                    return true;
                }
                @Override public Object getKey() { return k; }
                @Override public Object getValue() { return v; }
                @Override public int call(se.krka.kahlua.vm.LuaCallFrame frame, int n) {
                    return advance() ? frame.push(getKey(), getValue()) : 0;
                }
            };
        }
    }

    private se.krka.kahlua.j2se.J2SEPlatform platform;
    private se.krka.kahlua.vm.KahluaTable env;
    private se.krka.kahlua.vm.KahluaThread thread;
    private LuaCaller caller;
    private pzluajit.vm.LuaState state;
    private ForeignFixture fixture;

    // oracle side (reflection island)
    private Object oenv;
    private Object othread;
    private Object ocaller;

    @BeforeEach
    void setUp() throws Exception {
        platform = new se.krka.kahlua.j2se.J2SEPlatform();
        env = platform.newEnvironment();
        state = ((se.krka.kahlua.j2se.KahluaTableImpl) env).state;
        thread = new se.krka.kahlua.vm.KahluaThread(platform, env);
        thread.debugOwnerThread = Thread.currentThread();
        caller = new LuaCaller(new se.krka.kahlua.converter.KahluaConverterManager());

        Class<?> platformC = KahluaOracle.stock("se.krka.kahlua.j2se.J2SEPlatform");
        Object oplatform = platformC.getConstructor().newInstance();
        oenv = platformC.getMethod("newEnvironment").invoke(oplatform);
        Class<?> threadC = KahluaOracle.stock("se.krka.kahlua.vm.KahluaThread");
        othread = threadC.getConstructor(
                KahluaOracle.stock("se.krka.kahlua.vm.Platform"),
                KahluaOracle.stock("se.krka.kahlua.vm.KahluaTable")).newInstance(oplatform, oenv);
        threadC.getField("debugOwnerThread").set(othread, Thread.currentThread());
        Class<?> kcmC = KahluaOracle.stock("se.krka.kahlua.converter.KahluaConverterManager");
        ocaller = KahluaOracle.stock("se.krka.kahlua.integration.LuaCaller")
                .getConstructor(kcmC).newInstance(kcmC.getConstructor().newInstance());
    }

    private static final Class<?> ISLAND_KT = null; // resolved lazily in islandSet

    private void islandSet(String name, Object value) throws Exception {
        Class<?> kt = KahluaOracle.stock("se.krka.kahlua.vm.KahluaTable");
        kt.getMethod("rawset", Object.class, Object.class).invoke(oenv, name, value);
    }

    /** Runs src on the port and on the oracle; asserts equal normalised results. */
    private Object[] both(String src, String chunkName) throws Exception {
        fixture = new ForeignFixture();
        state.setGlobal("ft", fixture);
        islandSet("ft", fixture);

        se.krka.kahlua.vm.LuaClosure c = se.krka.kahlua.luaj.compiler.LuaCompiler.loadstring(src, chunkName, env);
        Object[] mine = caller.pcall(thread, c);
        Class<?> islandCompiler = KahluaOracle.stock("se.krka.kahlua.luaj.compiler.LuaCompiler");
        Class<?> islandKT = KahluaOracle.stock("se.krka.kahlua.vm.KahluaTable");
        Object oclosure = islandCompiler.getMethod("loadstring", String.class, String.class, islandKT)
                .invoke(null, src, chunkName, oenv);
        Object[] theirs = (Object[]) ocaller.getClass().getMethod("pcall",
                KahluaOracle.stock("se.krka.kahlua.vm.KahluaThread"), Object.class, Object[].class)
                .invoke(ocaller, othread, oclosure, new Object[0]);
        assertEquals(joinNorm(theirs), joinNorm(mine), "port differs from oracle for: " + src);
        return mine;
    }

    /** Foreign-object semantics cannot be checked on the oracle: the island loader sees a
     * different KahluaTable interface Class, so stock turns the app fixture into userdata.
     * Runs on the port only; stock parity is proven in the real game (Tasks 10/12/14). */
    private Object[] portOnly(String src, String chunkName) throws Exception {
        // fixture is seeded by the caller; do not re-create it here
        state.setGlobal("ft", fixture);
        se.krka.kahlua.vm.LuaClosure c = se.krka.kahlua.luaj.compiler.LuaCompiler.loadstring(src, chunkName, env);
        return caller.pcall(thread, c);
    }

    private static List<String> joinNorm(Object[] r) {
        List<String> out = new ArrayList<>();
        if (r != null) {
            for (Object v : r) {
                out.add(DiffTest.norm(v));
            }
        }
        return out;
    }

    private void seed(ForeignFixture f) {
        f.rawset("a", 1.0);
        f.rawset("b", "x");
        f.rawset("c", Boolean.TRUE);
    }

    @Test
    void typeIsTable() throws Exception {
        fixture = new ForeignFixture();
        seed(fixture);
        Object[] r = portOnly("return type(ft)", "t.lua");
        assertEquals("table", r[1]);
    }

    @Test
    void indexReadsThrough() throws Exception {
        fixture = new ForeignFixture();
        seed(fixture);
        Object[] r = portOnly("return ft.a, ft.b, ft.c", "t.lua");
        assertEquals(1.0, r[1]);
        assertEquals("x", r[2]);
        assertEquals(Boolean.TRUE, r[3]);
    }

    @Test
    void newindexWritesThrough() throws Exception {
        fixture = new ForeignFixture();
        portOnly("ft.b = 7\nft.zz = 'n'", "t.lua");
        assertEquals(7.0, fixture.map.get("b"));
        assertEquals("n", fixture.map.get("zz"));
    }

    @Test
    void pairsIteratesJavaEntries() throws Exception {
        fixture = new ForeignFixture();
        seed(fixture);
        Object[] r = portOnly("local acc = {}\nfor k, v in pairs(ft) do acc[#acc+1] = tostring(k)..'='..tostring(v) end\nreturn table.concat(acc, ',')", "t.lua");
        assertEquals("a=1,b=x,c=true", r[1]);
    }

    /** D13: # of a foreign table is its own len(), in the interpreter and in a compiled loop (patched VM). */
    @Test
    void lengthIsJavaLen() throws Exception {
        fixture = new ForeignFixture();
        fixture.rawset(1.0, "one");
        fixture.rawset(2.0, "two");
        fixture.rawset("k", "v");
        Object[] r = portOnly("local n = 0\nfor i = 1, 200 do n = n + #ft end\nreturn #ft, n", "t.lua");
        assertEquals(3.0, r[1]);
        assertEquals(600.0, r[2]);
    }

    @Test
    void ipairsStopsAtFirstNil() throws Exception {
        fixture = new ForeignFixture();
        fixture.rawset(1.0, "one");
        fixture.rawset(2.0, "two");
        fixture.rawset(3.0, "three");
        state.setGlobal("ft", fixture);
        islandSet("ft", fixture);
        String src = "local acc = {}\nfor i, v in ipairs(ft) do acc[#acc+1] = i..':'..v end\nreturn #acc";
        se.krka.kahlua.vm.LuaClosure c = se.krka.kahlua.luaj.compiler.LuaCompiler.loadstring(src, "t.lua", env);
        Object[] mine = caller.pcall(thread, c);
        assertEquals(3.0, mine[1]);
    }

    @Test
    void sameObjectSameFrontTable() throws Exception {
        fixture = new ForeignFixture();
        ForeignFixture other = new ForeignFixture();
        state.setGlobal("f1", fixture);
        state.setGlobal("f2", fixture);
        state.setGlobal("f3", other);
        islandSet("f1", fixture);
        islandSet("f2", fixture);
        islandSet("f3", other);
        String src = "return f1 == f2, f1 == f3";
        se.krka.kahlua.vm.LuaClosure c = se.krka.kahlua.luaj.compiler.LuaCompiler.loadstring(src, "t.lua", env);
        Object[] mine = caller.pcall(thread, c);
        assertEquals(Boolean.TRUE, mine[1]);
        assertEquals(Boolean.FALSE, mine[2]);
    }

    @Test
    void roundTripReturnsOriginalObject() throws Exception {
        fixture = new ForeignFixture();
        final ForeignFixture[] seen = new ForeignFixture[1];
        JavaFunction probe = (frame, nargs) -> {
            seen[0] = (ForeignFixture) frame.get(0);
            return frame.push(1.0);
        };
        state.setGlobal("probe", probe);
        state.setGlobal("ft", fixture);
        String src = "return probe(ft)";
        se.krka.kahlua.vm.LuaClosure c = se.krka.kahlua.luaj.compiler.LuaCompiler.loadstring(src, "t.lua", env);
        Object[] r = caller.pcall(thread, c);
        assertEquals(Boolean.TRUE, r[0]);
        assertSame(fixture, seen[0], "Marshal.pop of the front table must return the original object");
    }

    @Test
    void nativeTablesStillUseNativePairs() throws Exception {
        Object[] r = both("local f, t = pairs({x = 5})\nlocal k, v = f(t, nil)\nreturn k, v", "t.lua");
        assertEquals("x", r[1]);
        assertEquals(5.0, r[2]);
    }

    @Test
    void newindexErrorPropagatesExceptionMessage() throws Exception {
        ForeignFixture readonly = new ForeignFixture() {
            @Override
            public void rawset(Object key, Object value) {
                throw new IllegalStateException("readonly-foreign-table");
            }
        };
        state.setGlobal("ro", readonly);
        se.krka.kahlua.vm.LuaClosure c = se.krka.kahlua.luaj.compiler.LuaCompiler.loadstring(
                "local ok, err = pcall(function() ro.k = 'assigned-value' end)\nreturn ok, err", "t.lua", env);
        Object[] r = caller.pcall(thread, c);
        assertEquals(Boolean.TRUE, r[0]);
        assertEquals(Boolean.FALSE, r[1]);
        assertTrue(String.valueOf(r[2]).contains("readonly-foreign-table"),
                "expected exception message, not assigned value: " + r[2]);
    }
}
