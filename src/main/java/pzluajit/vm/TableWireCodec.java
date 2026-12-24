package pzluajit.vm;

import pzluajit.ffi.LuaJit;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.KahluaTableIterator;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ObjIntConsumer;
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
        if (table instanceof KahluaTableImpl impl && tryNativeSave(impl, bb)) {
            return;
        }
        saveTable(table, new ByteBufferOut(bb));
    }

    public static void load(KahluaTable table, ByteBuffer bb, int version, int nesting,
            Supplier<? extends KahluaTable> newTable) throws IOException {
        if (table instanceof KahluaTableImpl impl && tryNativeLoad(impl, bb, version, nesting)) {
            return;
        }
        loadTable(table, new ByteBufferIn(bb), version, nesting, newTable);
    }

    /** One native save/load attempt over the first {@code len} bytes of {@code seg}. */
    @FunctionalInterface
    private interface WireOp {
        int run(MemorySegment seg, int len);
    }

    /**
     * Runs {@code op} on a heap ByteBuffer through an off-heap window that starts at the 64KB scratch
     * and doubles (up to {@code remaining}) while the codec reports {@code PZ_WIRE_OVERFLOW}, so a table
     * costs O(its own wire size) in copies instead of O(whatever is left in the buffer).
     * {@code fill} copies the window's input bytes in first (load) or is null (save).
     */
    private static int runWindowed(LuaState.ThreadState ts, int remaining, ObjIntConsumer<MemorySegment> fill, WireOp op,
                                   MemorySegment[] used) {
        int cap = Math.min(remaining, LuaJit.PZ_WIRE_SCRATCH_CAP);
        MemorySegment seg = ts.scratch.wireBuf;
        if (fill != null) {
            fill.accept(seg, cap);
        }
        int rc = op.run(seg, cap);
        used[0] = seg;
        if (rc != LuaJit.PZ_WIRE_OVERFLOW || cap == remaining) {
            return rc;
        }
        try (Arena arena = Arena.ofConfined()) {
            while (rc == LuaJit.PZ_WIRE_OVERFLOW && cap < remaining) {
                cap = (int) Math.min((long) cap * 2, remaining);
                seg = arena.allocate(cap, 8);
                if (fill != null) {
                    fill.accept(seg, cap);
                }
                rc = op.run(seg, cap);
            }
            if (rc >= 0 && fill == null) {
                // Save output lives in the confined window: hand back a heap copy before the arena closes.
                MemorySegment out = MemorySegment.ofArray(new byte[rc]);
                MemorySegment.copy(seg, 0L, out, 0L, rc);
                used[0] = out;
            }
            return rc;
        }
    }
    private static boolean tryNativeSave(KahluaTableImpl impl, ByteBuffer bb) {
        int remaining = bb.remaining();
        if (remaining < 4) {
            return false;
        }
        boolean be = bb.order() == ByteOrder.BIG_ENDIAN;
        LuaState st = impl.state;
        LuaState.ThreadState ts = LuaState.threadState();
        LuaState prev = st.enterFast(ts);
        try {
            MemorySegment l = st.activeOrMainL();
            if (bb.isDirect()) {
                int written = LuaJit.pzTableSaveBb(l, impl.ref, MemorySegment.ofBuffer(bb), remaining, be);
                if (written >= 0) {
                    bb.position(bb.position() + written);
                    return true;
                }
                return false;
            }
            MemorySegment[] used = new MemorySegment[1];
            int written = runWindowed(ts, remaining, null,
                    (seg, len) -> LuaJit.pzTableSaveBb(l, impl.ref, seg, len, be), used);
            if (written >= 0) {
                copySegmentToByteBuffer(used[0], written, bb);
                return true;
            }
            return false;
        } finally {
            st.exitFast(ts, prev);
        }
    }

    private static void copySegmentToByteBuffer(MemorySegment src, int len, ByteBuffer bb) {
        if (len == 0) {
            return;
        }
        if (bb.hasArray()) {
            int offset = bb.arrayOffset() + bb.position();
            MemorySegment.copy(src, ValueLayout.JAVA_BYTE, 0L, bb.array(), offset, len);
            bb.position(bb.position() + len);
        } else {
            byte[] tmp = new byte[len];
            MemorySegment.copy(src, ValueLayout.JAVA_BYTE, 0L, tmp, 0, len);
            bb.put(tmp);
        }
    }

    private static boolean tryNativeLoad(KahluaTableImpl impl, ByteBuffer bb, int version, int nesting) {
        int remaining = bb.remaining();
        if (remaining < 4) {
            return false;
        }
        boolean be = bb.order() == ByteOrder.BIG_ENDIAN;
        LuaState st = impl.state;
        LuaState.ThreadState ts = LuaState.threadState();
        LuaState prev = st.enterFast(ts);
        try {
            st.bumpMutationGen();
            MemorySegment l = st.activeOrMainL();
            int consumed;
            if (bb.isDirect()) {
                consumed = LuaJit.pzTableLoadBb(l, impl.ref, MemorySegment.ofBuffer(bb), remaining, version, nesting, be);
            } else {
                // A retry after OVERFLOW is safe: pz_table_load_bb clears the table before reading.
                consumed = runWindowed(ts, remaining, (seg, len) -> copyByteBufferToSegment(bb, len, seg),
                        (seg, len) -> LuaJit.pzTableLoadBb(l, impl.ref, seg, len, version, nesting, be),
                        new MemorySegment[1]);
            }
            if (consumed >= 0) {
                bb.position(bb.position() + consumed);
                st.classMetatables.invalidateIf(impl);
                return true;
            }
            if (consumed == LuaJit.PZ_WIRE_NESTING) {
                throw new RuntimeException(NESTING_EXCEEDED_MESSAGE);
            }
            return false;
        } finally {
            st.exitFast(ts, prev);
        }
    }

    private static void copyByteBufferToSegment(ByteBuffer bb, int len, MemorySegment dst) {
        if (bb.hasArray()) {
            MemorySegment.copy(bb.array(), bb.arrayOffset() + bb.position(), dst, ValueLayout.JAVA_BYTE, 0L, len);
        } else {
            byte[] tmp = new byte[len];
            int pos = bb.position();
            bb.get(tmp);
            bb.position(pos);
            MemorySegment.copy(tmp, 0, dst, ValueLayout.JAVA_BYTE, 0L, len);
        }
    }

    public static Object loadValue(ByteBuffer bb, int version, byte tag,
            Supplier<? extends KahluaTable> newTable) throws IOException {
        return readValue(new ByteBufferIn(bb), version, tag, 0, newTable);
    }

    // ---- DataStream entry points ----

    public static void save(KahluaTable table, DataOutputStream dos) throws IOException {
        saveTable(table, new StreamOut(dos));
    }

    public static void load(KahluaTable table, DataInputStream dis, int version, int nesting,
            Supplier<? extends KahluaTable> newTable) throws IOException {
        loadTable(table, new StreamIn(dis), version, nesting, newTable);
    }

    public static Object loadValue(DataInputStream dis, int version, byte tag,
            Supplier<? extends KahluaTable> newTable) throws IOException {
        return readValue(new StreamIn(dis), version, tag, 0, newTable);
    }

    private record WireEntry(byte keyTag, Object key, byte valueTag, Object value) {
    }

    // ---- Unified wire algorithm ----

    private static void saveTable(KahluaTable table, WireOut out) throws IOException {
        List<WireEntry> entries = saveableEntries(table);
        out.writeInt(entries.size());
        for (WireEntry e : entries) {
            out.writeByte(e.keyTag());
            writeValue(out, e.keyTag(), e.key());
            out.writeByte(e.valueTag());
            writeValue(out, e.valueTag(), e.value());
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

    private static List<WireEntry> saveableEntries(KahluaTable table) {
        List<WireEntry> out = new ArrayList<>();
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
            out.add(new WireEntry(keyTag, k, valueTag, v));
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
