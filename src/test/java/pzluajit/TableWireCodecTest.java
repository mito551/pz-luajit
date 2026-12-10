package pzluajit;

import org.junit.jupiter.api.Test;
import pzluajit.vm.TableWireCodec;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.KahluaTableIterator;
import se.krka.kahlua.vm.LuaCallFrame;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;

import static org.junit.jupiter.api.Assertions.*;

/** Fast in-process tests for TableWireCodec using a map-backed KahluaTable (no native LuaJIT VM). */
class TableWireCodecTest {

    private static final class MapTable implements KahluaTable {
        final LinkedHashMap<Object, Object> map = new LinkedHashMap<>();

        @Override public void setMetatable(KahluaTable mt) { }
        @Override public KahluaTable getMetatable() { return null; }
        @Override public void rawset(Object k, Object v) { if (v == null) map.remove(k); else map.put(k, v); }
        @Override public Object rawget(Object k) { return map.get(k); }
        @Override public void rawset(int k, Object v) { rawset((Object) (double) k, v); }
        @Override public Object rawget(int k) { return rawget((Object) (double) k); }
        @Override public int size() { return map.size(); }
        @Override public boolean isEmpty() { return map.isEmpty(); }
        @Override public void wipe() { map.clear(); }
        @Override public int len() { return map.size(); }
        @Override public String getString(String k) { return (String) map.get(k); }
        @Override public void save(ByteBuffer bb) { throw new UnsupportedOperationException(); }
        @Override public void load(ByteBuffer bb, int v) { throw new UnsupportedOperationException(); }
        @Override public void save(DataOutputStream dos) { throw new UnsupportedOperationException(); }
        @Override public void load(DataInputStream dis, int v) { throw new UnsupportedOperationException(); }

        @Override
        public KahluaTableIterator iterator() {
            Object[] keys = map.keySet().toArray();
            return new KahluaTableIterator() {
                int i = -1;
                @Override public boolean advance() { return ++i < keys.length; }
                @Override public Object getKey() { return keys[i]; }
                @Override public Object getValue() { return map.get(keys[i]); }
                @Override public int call(LuaCallFrame f, int n) { return 0; }
            };
        }
    }

    @Test
    void byteBufferWipesExistingEntriesWhileStreamMerges() throws Exception {
        MapTable src = new MapTable();
        src.rawset("a", 1.0);
        src.rawset("b", "two");
        src.rawset("c", Boolean.TRUE);
        src.rawset("skipObj", new Object());

        ByteBuffer bb = ByteBuffer.allocate(256).order(ByteOrder.LITTLE_ENDIAN);
        TableWireCodec.save(src, bb);
        bb.flip();

        MapTable bbDest = new MapTable();
        bbDest.rawset("existing", "gone");
        TableWireCodec.load(bbDest, bb, 25, 0, MapTable::new);
        assertNull(bbDest.rawget("existing"), "ByteBuffer load must wipe existing keys");
        assertEquals(1.0, bbDest.rawget("a"));
        assertEquals("two", bbDest.rawget("b"));
        assertEquals(Boolean.TRUE, bbDest.rawget("c"));
        assertNull(bbDest.rawget("skipObj"));

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        TableWireCodec.save(src, new DataOutputStream(baos));
        MapTable streamDest = new MapTable();
        streamDest.rawset("existing", "kept");
        TableWireCodec.load(streamDest, new DataInputStream(new ByteArrayInputStream(baos.toByteArray())), 25, 0, MapTable::new);
        assertEquals("kept", streamDest.rawget("existing"), "DataInputStream load must merge without wiping");
        assertEquals(1.0, streamDest.rawget("a"));
    }

    @Test
    void nestingLimitEnforcedOnBothTransports() throws Exception {
        MapTable root = new MapTable();
        MapTable cur = root;
        for (int i = 0; i < 4; i++) {
            MapTable child = new MapTable();
            cur.rawset("n", child);
            cur = child;
        }

        ByteBuffer bb = ByteBuffer.allocate(512).order(ByteOrder.LITTLE_ENDIAN);
        TableWireCodec.save(root, bb);
        bb.flip();
        RuntimeException bbEx = assertThrows(RuntimeException.class, () ->
                TableWireCodec.load(new MapTable(), bb, 25, TableWireCodec.MAX_NESTING - 2, MapTable::new));
        assertEquals(TableWireCodec.NESTING_EXCEEDED_MESSAGE, bbEx.getMessage());

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        TableWireCodec.save(root, new DataOutputStream(baos));
        RuntimeException disEx = assertThrows(RuntimeException.class, () ->
                TableWireCodec.load(new MapTable(), new DataInputStream(new ByteArrayInputStream(baos.toByteArray())),
                        25, TableWireCodec.MAX_NESTING - 2, MapTable::new));
        assertEquals(TableWireCodec.NESTING_EXCEEDED_MESSAGE, disEx.getMessage());
    }

    @Test
    void corruptedStreamStringLengthRejected() throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        DataOutputStream dos = new DataOutputStream(baos);
        dos.writeInt(1);      // 1 entry
        dos.writeByte(0);     // key tag: string
        dos.writeInt(70_000); // > 65536 cap
        RuntimeException ex = assertThrows(RuntimeException.class, () ->
                TableWireCodec.load(new MapTable(), new DataInputStream(new ByteArrayInputStream(baos.toByteArray())),
                        25, 0, MapTable::new));
        assertTrue(ex.getMessage().contains("string is too long"), ex.getMessage());
    }

    @Test
    void preVersion25FormatUsesStringKeysWithoutKeyTag() throws Exception {
        ByteBuffer bb = ByteBuffer.allocate(64).order(ByteOrder.LITTLE_ENDIAN);
        bb.putInt(1);        // count
        bb.put((byte) 1);    // valueTag = double
        byte[] key = "old".getBytes(StandardCharsets.UTF_8);
        bb.putShort((short) key.length);
        bb.put(key);
        bb.putDouble(99.5);
        bb.flip();

        MapTable dest = new MapTable();
        TableWireCodec.load(dest, bb, 8, 0, MapTable::new);
        assertEquals(99.5, dest.rawget("old"));
    }

    @Test
    void unknownTagRejected() {
        ByteBuffer bb = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN);
        bb.putInt(1);
        bb.put((byte) 9);
        bb.flip();
        RuntimeException ex = assertThrows(RuntimeException.class, () ->
                TableWireCodec.load(new MapTable(), bb, 25, 0, MapTable::new));
        assertTrue(ex.getMessage().contains("unknown save tag 9"), ex.getMessage());
    }
}
