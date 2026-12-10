package pzluajit.vm;

import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.KahluaTableIterator;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Project Zomboid binary wire codec for Lua tables.
 * Unifies the {@link ByteBuffer} and {@link DataInputStream}/{@link DataOutputStream}
 * transports behind private wire adapters so tag encoding, versioning, and nesting
 * live in one deep module testable without a native LuaJIT VM.
 */
public final class TableWireCodec {
    public static final int MAX_NESTING = 256;
    public static final String NESTING_EXCEEDED_MESSAGE = "lua table nesting exceeded";

    private TableWireCodec() {
    }

    // ---- ByteBuffer entry points ----

    public static void save(KahluaTable table, ByteBuffer bb) throws IOException {
        saveTable(table, new ByteBufferOut(bb));
    }

    public static void load(KahluaTableImpl table, ByteBuffer bb, int version, int nesting) throws IOException {
        load(table, bb, version, nesting, table.state::newTable);
    }

    public static void load(KahluaTable table, ByteBuffer bb, int version, int nesting,
            Supplier<? extends KahluaTable> newTable) throws IOException {
        loadTable(table, new ByteBufferIn(bb), version, nesting, newTable);
    }

    public static Object loadValue(LuaState state, ByteBuffer bb, int version, byte tag) throws IOException {
        return loadValue(bb, version, tag, state::newTable);
    }

    public static Object loadValue(ByteBuffer bb, int version, byte tag,
            Supplier<? extends KahluaTable> newTable) throws IOException {
        return readValue(new ByteBufferIn(bb), version, tag, 0, newTable);
    }

    // ---- DataStream entry points ----

    public static void save(KahluaTable table, DataOutputStream dos) throws IOException {
        saveTable(table, new StreamOut(dos));
    }

    public static void load(KahluaTableImpl table, DataInputStream dis, int version, int nesting) throws IOException {
        load(table, dis, version, nesting, table.state::newTable);
    }

    public static void load(KahluaTable table, DataInputStream dis, int version, int nesting,
            Supplier<? extends KahluaTable> newTable) throws IOException {
        loadTable(table, new StreamIn(dis), version, nesting, newTable);
    }

    public static Object loadValue(LuaState state, DataInputStream dis, int version, byte tag) throws IOException {
        return loadValue(dis, version, tag, state::newTable);
    }

    public static Object loadValue(DataInputStream dis, int version, byte tag,
            Supplier<? extends KahluaTable> newTable) throws IOException {
        return readValue(new StreamIn(dis), version, tag, 0, newTable);
    }

    // ---- Unified wire algorithm ----

    private static void saveTable(KahluaTable table, WireOut out) throws IOException {
        List<Object[]> entries = saveableEntries(table);
        out.writeInt(entries.size());
        for (Object[] e : entries) {
            byte keyTag = (byte) e[0];
            byte valueTag = (byte) e[2];
            out.writeByte(keyTag);
            writeValue(out, keyTag, e[1]);
            out.writeByte(valueTag);
            writeValue(out, valueTag, e[3]);
        }
    }

    private static void writeValue(WireOut out, byte tag, Object v) throws IOException {
        switch (tag) {
            case 0 -> out.writeString((String) v);
            case 1 -> out.writeDouble((Double) v);
            case 3 -> out.writeByte((Boolean) v ? (byte) 1 : (byte) 0);
            case 2 -> saveTable((KahluaTable) v, out);
            default -> throw new RuntimeException("pz-luajit: cannot save tag " + tag);
        }
    }

    private static KahluaTable loadTable(KahluaTable table, WireIn in, int version, int nesting,
            Supplier<? extends KahluaTable> newTable) throws IOException {
        int count = in.readInt();
        if (in.wipeOnLoad()) {
            table.wipe();
        }
        if (version >= 25) {
            for (int i = 0; i < count; i++) {
                byte keyTag = in.readByte();
                Object key = readValue(in, version, keyTag, nesting, newTable);
                byte valueTag = in.readByte();
                Object value = readValue(in, version, valueTag, nesting, newTable);
                table.rawset(key, value);
            }
        } else {
            for (int i = 0; i < count; i++) {
                byte valueTag = in.readByte();
                String key = in.readString();
                Object value = readValue(in, version, valueTag, nesting, newTable);
                table.rawset(key, value);
            }
        }
        return table;
    }

    private static Object readValue(WireIn in, int version, byte tag, int nesting,
            Supplier<? extends KahluaTable> newTable) throws IOException {
        return switch (tag) {
            case 0 -> in.readString();
            case 1 -> in.readDouble();
            case 3 -> in.readByte() != 0 ? Boolean.TRUE : Boolean.FALSE;
            case 2 -> {
                if (nesting + 1 < MAX_NESTING) {
                    yield loadTable(newTable.get(), in, version, nesting + 1, newTable);
                }
                throw new RuntimeException(NESTING_EXCEEDED_MESSAGE);
            }
            default -> throw new RuntimeException("pz-luajit: unknown save tag " + tag);
        };
    }

    private static List<Object[]> saveableEntries(KahluaTable table) {
        List<Object[]> out = new ArrayList<>();
        KahluaTableIterator it = table.iterator();
        if (it == null) {
            return out;
        }
        while (it.advance()) {
            Object k = it.getKey();
            Object v = it.getValue();
            byte keyTag = tagOf(k);
            byte valueTag = tagOf(v);
            if (keyTag == -1 || valueTag == -1) {
                continue;
            }
            out.add(new Object[]{keyTag, k, valueTag, v});
        }
        return out;
    }

    private static byte tagOf(Object v) {
        if (v instanceof String) return 0;
        if (v instanceof Double) return 1;
        if (v instanceof Boolean) return 3;
        if (v instanceof KahluaTable) return 2;
        return -1;
    }

    // ---- Internal transport seam: two real wire adapters ----

    private interface WireOut {
        void writeInt(int v) throws IOException;
        void writeByte(byte v) throws IOException;
        void writeDouble(double v) throws IOException;
        void writeString(String s) throws IOException;
    }

    private interface WireIn {
        boolean wipeOnLoad();
        int readInt() throws IOException;
        byte readByte() throws IOException;
        double readDouble() throws IOException;
        String readString() throws IOException;
    }

    private static final class ByteBufferOut implements WireOut {
        private final ByteBuffer bb;

        ByteBufferOut(ByteBuffer bb) {
            this.bb = bb;
        }

        @Override public void writeInt(int v) { bb.putInt(v); }
        @Override public void writeByte(byte v) { bb.put(v); }
        @Override public void writeDouble(double v) { bb.putDouble(v); }

        @Override
        public void writeString(String s) {
            if (s == null || s.isEmpty()) {
                bb.putShort((short) 0);
                return;
            }
            byte[] b = s.getBytes(StandardCharsets.UTF_8);
            bb.putShort((short) b.length);
            bb.put(b);
        }
    }

    private static final class ByteBufferIn implements WireIn {
        private final ByteBuffer bb;

        ByteBufferIn(ByteBuffer bb) {
            this.bb = bb;
        }

        @Override public boolean wipeOnLoad() { return true; }
        @Override public int readInt() { return bb.getInt(); }
        @Override public byte readByte() { return bb.get(); }
        @Override public double readDouble() { return bb.getDouble(); }

        @Override
        public String readString() {
            short n = bb.getShort();
            if (n == 0) return "";
            byte[] b = new byte[n];
            bb.get(b);
            return new String(b, StandardCharsets.UTF_8);
        }
    }

    private static final class StreamOut implements WireOut {
        private final DataOutputStream dos;

        StreamOut(DataOutputStream dos) {
            this.dos = dos;
        }

        @Override public void writeInt(int v) throws IOException { dos.writeInt(v); }
        @Override public void writeByte(byte v) throws IOException { dos.writeByte(v); }
        @Override public void writeDouble(double v) throws IOException { dos.writeDouble(v); }

        @Override
        public void writeString(String s) throws IOException {
            if (s == null) {
                dos.writeInt(0);
                return;
            }
            dos.writeInt(s.length());
            for (int i = 0; i < s.length(); i++) {
                dos.writeChar(s.charAt(i));
            }
        }
    }

    private static final class StreamIn implements WireIn {
        private final DataInputStream dis;

        StreamIn(DataInputStream dis) {
            this.dis = dis;
        }

        @Override public boolean wipeOnLoad() { return false; }
        @Override public int readInt() throws IOException { return dis.readInt(); }
        @Override public byte readByte() throws IOException { return dis.readByte(); }
        @Override public double readDouble() throws IOException { return dis.readDouble(); }

        @Override
        public String readString() throws IOException {
            int len = dis.readInt();
            if (len == 0) return "";
            if (len > 65536) {
                throw new RuntimeException("GameWindow.ReadString: string is too long, corrupted save?");
            }
            StringBuilder sb = new StringBuilder(len);
            for (int i = 0; i < len; i++) {
                sb.append(dis.readChar());
            }
            return sb.toString();
        }
    }
}
