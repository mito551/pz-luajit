package pzluajit;

import org.junit.jupiter.api.Test;
import pzluajit.oracle.KahluaOracle;
import pzluajit.vm.LuaState;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.KahluaTableIterator;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Wire format parity with stock KahluaTableImpl.save/load, driven through KahluaOracle.
 * Entry order on the wire may differ (D1), so content is compared, not bytes — except
 * byteIdentityAt25, where both sides are built with the same insertion order.
 */
class TableWireTest {
    private final LuaState s = LuaState.create();

    // ---------- corpus: name -> {lua chunk, stock-side map} ----------

    private static Map<String, Object[]> corpus() {
        Map<String, Object[]> c = new LinkedHashMap<>();
        c.put("empty", new Object[]{"return {}", new LinkedHashMap<>()});
        Map<Object, Object> abc = new LinkedHashMap<>();
        abc.put("a", 1.0); abc.put("b", "x"); abc.put("c", Boolean.TRUE);
        c.put("abc", new Object[]{"return {a=1, b=\"x\", c=true}", abc});
        Map<Object, Object> keys = new LinkedHashMap<>();
        keys.put(1.0, "a"); keys.put(2.0, "b"); keys.put(3.0, "c");
        keys.put(4.0, "d"); keys.put(5.0, "e"); keys.put(-1.0, "neg"); keys.put(0.5, "half");
        c.put("keys", new Object[]{"return {[-1]=\"neg\", [0.5]=\"half\", [1]=\"a\", [2]=\"b\", [3]=\"c\", [4]=\"d\", [5]=\"e\"}", keys});
        Map<Object, Object> nums = new LinkedHashMap<>();
        nums.put("nan", Double.longBitsToDouble(0xfff8000000000000L)); // LuaJIT x86 canonical -nan
        nums.put("inf", Double.POSITIVE_INFINITY);
        nums.put("ninf", Double.NEGATIVE_INFINITY); nums.put("nz", -0.0); nums.put("big", 1e308);
        c.put("nums", new Object[]{"return {nan=0/0, inf=1/0, ninf=-1/0, nz=-0.0, big=1e308}", nums});
        Map<Object, Object> strings = new LinkedHashMap<>();
        strings.put("s1", ""); strings.put("s2", "\0"); strings.put("s3", "é"); strings.put("s4", "中");
        c.put("strings", new Object[]{"return {s1=\"\", s2=\"\\0\", s3=\"é\", s4=\"中\"}", strings});
        c.put("big70k", new Object[]{"return {v=string.rep(\"a\",70000)}", big70kMap()});
        c.put("nested", new Object[]{"return {a={b={c={d={e=42}}}}}", nestedMap()});
        return c;
    }

    private static Map<Object, Object> big70kMap() {
        Map<Object, Object> m = new LinkedHashMap<>();
        m.put("v", "a".repeat(70000));
        return m;
    }

    private static Map<Object, Object> nestedMap() {
        // mirrors the Lua chunk {a={b={c={d={e=42}}}}}: five named levels
        Map<Object, Object> m = new LinkedHashMap<>();
        Map<Object, Object> b = new LinkedHashMap<>();
        Map<Object, Object> c = new LinkedHashMap<>();
        Map<Object, Object> d = new LinkedHashMap<>();
        Map<Object, Object> e = new LinkedHashMap<>();
        e.put("e", 42.0);
        d.put("d", e); c.put("c", d); b.put("b", c); m.put("a", b);
        return m;
    }

    // ---------- stock side via oracle ----------

    private static Class<?> stockClass() throws Exception {
        return KahluaOracle.stock("se.krka.kahlua.j2se.KahluaTableImpl");
    }

    private static Object stockTable(Map<Object, Object> m) throws Exception {
        Object t = stockClass().getConstructor(Map.class).newInstance(new LinkedHashMap<>());
        for (Map.Entry<Object, Object> e : m.entrySet()) {
            Object v = e.getValue();
            Object sv = (v instanceof Map) ? stockTable((Map<Object, Object>) v) : v;
            stockInvoke(t, "rawset", new Class[]{Object.class, Object.class}, e.getKey(), sv);
        }
        return t;
    }

    private static byte[] stockSave(Object t) throws Exception {
        ByteBuffer bb = ByteBuffer.allocate(512 * 1024).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        stockInvoke(t, "save", new Class[]{ByteBuffer.class}, bb);
        bb.flip();
        byte[] out = new byte[bb.remaining()];
        bb.get(out);
        return out;
    }

    /** The loaded stock table, or the Throwable that loading produced. */
    private static Object stockLoad(byte[] b, int version) throws Exception {
        Object t = stockClass().getConstructor(Map.class).newInstance(new LinkedHashMap<>());
        try {
            stockInvoke(t, "load", new Class[]{ByteBuffer.class, int.class},
                    ByteBuffer.wrap(b).order(java.nio.ByteOrder.LITTLE_ENDIAN), version);
            return t;
        } catch (java.lang.reflect.InvocationTargetException e) {
            return e.getCause();
        }
    }

    private static Object stockInvoke(Object o, String name, Class<?>[] types, Object... args) throws Exception {
        Method m = o.getClass().getMethod(name, types);
        return m.invoke(o, args);
    }

    // ---------- my side ----------

    private KahluaTableImpl luaTable(String chunk) throws Exception {
        return (KahluaTableImpl) s.doString("wire.lua", chunk.getBytes("UTF-8"))[0];
    }

    private byte[] mySave(KahluaTableImpl t) throws Exception {
        ByteBuffer bb = ByteBuffer.allocate(512 * 1024).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        t.save(bb);
        bb.flip();
        byte[] out = new byte[bb.remaining()];
        bb.get(out);
        return out;
    }

    private KahluaTableImpl myLoad(byte[] b, int version) throws Exception {
        KahluaTableImpl t = s.newTable();
        t.load(ByteBuffer.wrap(b).order(java.nio.ByteOrder.LITTLE_ENDIAN), version);
        return t;
    }

    // ---------- structural content comparison ----------

    private static List<String> content(Object table) throws Exception {
        Map<Object, Object> entries;
        if (table instanceof KahluaTableImpl) {
            entries = new LinkedHashMap<>();
            KahluaTableIterator it = ((KahluaTableImpl) table).iterator();
            if (it != null) {
                while (it.advance()) entries.put(it.getKey(), it.getValue());
            }
        } else {
            Field f;
            try {
                f = table.getClass().getField("delegate");
            } catch (NoSuchFieldException e) {
                throw new AssertionError("no delegate field on " + table.getClass()
                        + " (" + table + ")", e);
            }
            @SuppressWarnings("unchecked")
            Map<Object, Object> d = (Map<Object, Object>) f.get(table);
            entries = d;
        }
        List<String> out = new ArrayList<>();
        for (Map.Entry<Object, Object> e : entries.entrySet()) {
            out.add(norm(e.getKey()) + "=" + norm(e.getValue()));
        }
        Collections.sort(out);
        return out;
    }

    private static List<String> spec(Map<Object, Object> m) throws Exception {
        List<String> out = new ArrayList<>();
        for (Map.Entry<Object, Object> e : m.entrySet()) {
            out.add(norm(e.getKey()) + "=" + norm(e.getValue()));
        }
        Collections.sort(out);
        return out;
    }

    private static String norm(Object v) throws Exception {
        if (v == null) return "nil";
        if (v instanceof Double d) {
            double x = d == 0.0 ? 0.0 : d; // -0.0 == +0.0 at every crossing (stock BoxedStaticValues)
            return "n" + Double.doubleToRawLongBits(x);
        }
        if (v instanceof Boolean) return "b" + v;
        if (v instanceof String) return "s[" + v + "]";
        if (v instanceof Map) { // plain spec maps: recurse directly, no reflection
            List<String> inner = new ArrayList<>();
            for (Map.Entry<Object, Object> e : ((Map<Object, Object>) v).entrySet()) {
                inner.add(norm(e.getKey()) + "=" + norm(e.getValue()));
            }
            Collections.sort(inner);
            return "map" + inner;
        }
        if (v instanceof KahluaTableImpl || (v != null && !isSimple(v))) return "map" + content(v);
        return "<" + v.getClass().getName() + ">";
    }

    private static boolean isSimple(Object v) {
        return v instanceof Double || v instanceof Boolean || v instanceof String;
    }

    private static void assertContent(Object loaded, Map<Object, Object> m) throws Exception {
        assertEquals(spec(m), content(loaded), "table content mismatch");
    }

    private static Map<Object, Object> mapOf(Object... kv) {
        Map<Object, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put(kv[i], kv[i + 1]);
        return m;
    }

    // ---------- tests ----------

    @Test
    void shadowSaveStockLoad() throws Exception {
        for (Map.Entry<String, Object[]> e : corpus().entrySet()) {
            String name = e.getKey();
            if (name.equals("nested")) continue; // stock load tag-2 needs LuaManager.platform; unit-test linkage breaks it
            String lua = (String) e.getValue()[0];
            Map<Object, Object> m = (Map<Object, Object>) e.getValue()[1];
            byte[] mine = mySave(luaTable(lua));
            // v25 only: at v8 the old-format parser reads new-format bytes as garbage,
            // and hash-key save order (D1) makes the two byte streams non-identical, so
            // cross-loader v8 parity is meaningless. Same-bytes parity lives in stockSaveShadowLoad.
            Object stockResult = stockLoad(mine, 25);
            if (name.equals("big70k")) {
                // the 70k string truncates at the short length (stock behaviour)
                Object ref = stockLoad(stockSave(stockTable(m)), 25);
                assertFalse(stockResult instanceof Throwable, "stock load threw: " + stockResult);
                assertFalse(ref instanceof Throwable, "reference load threw: " + ref);
                assertEquals(content(ref), content(stockResult), "truncation parity");
                continue;
            }
            if (stockResult instanceof Throwable) {
                fail(name + " stock load threw: " + stockResult);
            }
            assertContent(stockResult, m);
        }
    }

    @Test
    void stockSaveShadowLoad() throws Exception {
        for (Map.Entry<String, Object[]> e : corpus().entrySet()) {
            String name = e.getKey();
            String lua = (String) e.getValue()[0];
            Map<Object, Object> m = (Map<Object, Object>) e.getValue()[1];
            byte[] stockBytes = stockSave(stockTable(m));
            KahluaTableImpl t = luaTable(lua);
            for (int version : new int[]{25, 8}) {
                if (name.equals("big70k")) {
                    // the 70k string truncates at the short length on the buffer path (or
                    // the stream path rejects len > 65536): match the stock reference outcome
                    Object ref = stockLoad(stockBytes, version);
                    if (ref instanceof Throwable refEx) {
                        Throwable mine = null;
                        try {
                            myLoad(stockBytes, version);
                        } catch (RuntimeException ex) {
                            mine = ex;
                        }
                        assertEquals(refEx.getClass(), mine == null ? Object.class : mine.getClass(),
                                name + " exception parity");
                    } else {
                        KahluaTableImpl loaded = myLoad(stockBytes, version);
                        assertEquals(content(ref), content(loaded), name + " truncated parity");
                    }
                    continue;
                }
                if (version == 8 && !name.equals("empty")) {
                    // old-format outcomes must match the stock reference exactly
                    Object ref = stockLoad(stockBytes, version);
                    if (ref instanceof Throwable refEx) {
                        Throwable mine = null;
                        try {
                            myLoad(stockBytes, version);
                        } catch (RuntimeException ex) {
                            mine = ex;
                        }
                        assertEquals(refEx.getClass(), mine == null ? Object.class : mine.getClass(),
                                name + " v8 exception parity");
                    } else {
                        KahluaTableImpl loaded = myLoad(stockBytes, version);
                        assertEquals(content(ref), content(loaded), name + " v8 truncated parity");
                    }
                    continue;
                }
                KahluaTableImpl loaded = myLoad(stockBytes, version);
                assertContent(loaded, m);
                assertEquals(t.size(), loaded.size(), name + " size");
            }
        }
    }

    @Test
    void streamVariantsMatchBufferVariants() throws Exception {
        for (Map.Entry<String, Object[]> e : corpus().entrySet()) {
            String name = e.getKey();
            String lua = (String) e.getValue()[0];
            Map<Object, Object> m = (Map<Object, Object>) e.getValue()[1];
            KahluaTableImpl t = luaTable(lua);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            t.save(new DataOutputStream(bos));
            byte[] streamBytes = bos.toByteArray();
            KahluaTableImpl loaded = s.newTable();
            Throwable streamThrown = null;
            try {
                loaded.load(new DataInputStream(new ByteArrayInputStream(streamBytes)), 25);
            } catch (RuntimeException ex) {
                streamThrown = ex;
            }
            if (name.equals("big70k")) {
                // buffer save truncates to the short length (stock behaviour) and the single
                // entry still loads; stream save writes len=70000 > 65536 and stock rejects it
                KahluaTableImpl viaBb = s.newTable();
                viaBb.load(ByteBuffer.wrap(mySave(t)).order(java.nio.ByteOrder.LITTLE_ENDIAN), 25);
                Object ref = stockLoad(stockSave(stockTable(m)), 25);
                assertFalse(ref instanceof Throwable, "reference load threw: " + ref);
                assertEquals(content(ref), content(viaBb), "buffer truncation parity");
                assertNotNull(streamThrown, "stream variant must fail like stock for a 70k string");
                continue;
            }
            assertNull(streamThrown, name + " stream load threw");
            assertContent(loaded, m);
            assertContent(myLoad(mySave(t), 25), m);
        }
    }

    @Test
    void fnUserdataSkippedInSave() throws Exception {
        s.setGlobal("obj", new Object());
        KahluaTableImpl t = (KahluaTableImpl) s.doString("wire.lua",
                "t = {k='v'}; t.f = print; t.o = obj; return t".getBytes("UTF-8"))[0];
        byte[] mine = mySave(t);
        Map<Object, Object> stockMirror = mapOf("k", "v", "skipme", new Object());
        byte[] stockBytes = stockSave(stockTable(stockMirror));
        Map<Object, Object> expect = mapOf("k", "v");
        assertContent(stockLoad(mine, 25), expect);
        assertContent(myLoad(stockBytes, 25), expect);
    }

    @Test
    void byteIdentityAt25() throws Exception {
        // Single hash key so Lua's hash iteration order (D1) cannot reorder the entries:
        // the inner table has array keys 1..2, which iterate in insertion order.
        Map<Object, Object> m = new LinkedHashMap<>();
        Map<Object, Object> sub = new LinkedHashMap<>();
        sub.put(1.0, "one"); sub.put(2.0, 2.5);
        m.put("sub", sub);
        KahluaTableImpl t = s.newTable();
        for (Map.Entry<Object, Object> e : m.entrySet()) {
            if (e.getValue() instanceof Map) {
                KahluaTableImpl st = s.newTable();
                for (Map.Entry<Object, Object> e2 : ((Map<Object, Object>) e.getValue()).entrySet()) {
                    st.rawset(e2.getKey(), e2.getValue());
                }
                t.rawset(e.getKey(), st);
            } else {
                t.rawset(e.getKey(), e.getValue());
            }
        }
        assertArrayEquals(stockSave(stockTable(m)), mySave(t), "save bytes must be byte-identical");
    }

    @Test
    void oldFormatHandcrafted() throws Exception {
        // [count=1][keyTag=1][string "5"][value double 42.0]: old format loads {"5" -> 42.0}
        ByteBuffer bb = ByteBuffer.allocate(64).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        bb.putInt(1);
        bb.put((byte) 1);
        bb.putShort((short) 1);
        bb.put((byte) '5');
        bb.putDouble(42.0);
        byte[] bytes = new byte[bb.position()];
        bb.flip();
        bb.get(bytes);
        Object stockResult = stockLoad(bytes, 8);
        KahluaTableImpl mine = myLoad(bytes, 8);
        Map<Object, Object> expect = mapOf("5", 42.0);
        assertContent(stockResult, expect);
        assertContent(mine, expect);
    }

    @Test
    void streamLoadDoesNotWipe() throws Exception {
        KahluaTableImpl t = s.newTable();
        t.rawset("pre", 9.0);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        DataOutputStream dos = new DataOutputStream(bos);
        dos.writeInt(1);
        dos.writeByte(0); GameWindowLike.writeString(dos, "k"); // keyTag + key (new format)
        dos.writeByte(1); dos.writeDouble(1.0);                 // valueTag + value
        t.load(new DataInputStream(new ByteArrayInputStream(bos.toByteArray())), 25);
        assertEquals(2, t.size(), "stream load must not wipe");
        assertEquals(9.0, t.rawget("pre"));
        assertEquals(1.0, t.rawget("k"));
    }

    /** Minimal GameWindow.WriteString(DataOutputStream) replica for the handcrafted stream above. */
    private static class GameWindowLike {
        static void writeString(DataOutputStream dos, String s) throws Exception {
            if (s == null) { dos.writeInt(0); return; }
            dos.writeInt(s.length());
            dos.writeChars(s);
        }
    }
}
