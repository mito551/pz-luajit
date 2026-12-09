package se.krka.kahlua.j2se;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.lang.foreign.MemorySegment;

import pzluajit.ffi.LuaJit;
import pzluajit.vm.LuaState;
import pzluajit.vm.Marshal;
import pzluajit.vm.Proxies;

import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.KahluaTableIterator;
import se.krka.kahlua.vm.KahluaUtil;

import static pzluajit.ffi.LuaJit.LUA_REGISTRYINDEX;

/**
 * Shadow of the stock class. Backed by a Lua table in the native state;
 * delegate is a live AbstractMap view over it. Wire save/load replicates the
 * stock byte format exactly (pinned by TableWireTest).
 */
public final class KahluaTableImpl implements KahluaTable {
    public static final int MAX_NESTING = 256;
    public static final String NESTING_EXCEEDED_MESSAGE = "lua table nesting exceeded";

    public final LuaState state;
    /** registry reference of the backing Lua table; -1 until assigned. */
    public int ref;
    /** proxy id in the state's proxy tables; -1 until assigned. */
    public int id;

    public final Map<Object, Object> delegate = new AbstractMap<>() {
        @Override public Set<Entry<Object, Object>> entrySet() { return KahluaTableImpl.this.entrySet(); }
        @Override public Object get(Object key) { return rawget(key); }
        @Override public Object put(Object key, Object value) {
            Object old = rawget(key);
            rawset(key, value);
            return old;
        }
        @Override public Object remove(Object key) {
            Object old = rawget(key);
            rawset(key, null);
            return old;
        }
        @Override public boolean containsKey(Object key) { return rawget(key) != null; }
        @Override public int size() { return KahluaTableImpl.this.size(); }
        @Override public void clear() { wipe(); }
    };

    private KahluaTable metatable;
    private KahluaTable reloadReplace;

    /** Internal: proxy created by Proxies.wrapAt for an existing Lua table. */
    public KahluaTableImpl(LuaState state, int ref, int id) {
        this.state = state;
        this.ref = ref;
        this.id = id;
    }

    /** Stock constructor: creates a new Lua table in the current state and copies the map in. */
    public KahluaTableImpl(Map<Object, Object> m) {
        this(LuaState.current(), -1, -1);
        LuaState s = state;
        MemorySegment l = s.L();
        s.lock.lock();
        try {
            LuaJit.lua_createtable_ptr(l, 0, 0);
            this.ref = LuaJit.luaL_ref_ptr(l, LUA_REGISTRYINDEX);
            this.id = s.proxyNewId();
            s.proxyByIdSet(id, new WeakReference<>(this));
            Proxies.registerCleanable(this, s, ref, id);
            for (Map.Entry<Object, Object> e : m.entrySet()) {
                rawset(e.getKey(), e.getValue());
            }
        } finally {
            s.lock.unlock();
        }
    }

    public void setMetatable(KahluaTable mt) { metatable = mt; }
    public KahluaTable getMetatable() { return metatable; }

    public int size() {
        state.lock.lock();
        try {
            MemorySegment l = state.L();
            int base = LuaJit.lua_gettop_ptr(l);
            rawgetSelf(l);                                    // [t]
            int n = 0;
            LuaJit.lua_pushnil_ptr(l);
            while (LuaJit.lua_next_ptr(l, -2) != 0) {
                n++;
                LuaJit.lua_pop(l, 1);                         // keep key for next iteration
            }
            LuaJit.lua_settop_ptr(l, base);
            return n;
        } finally {
            state.lock.unlock();
        }
    }

    public boolean isEmpty() {
        state.lock.lock();
        try {
            MemorySegment l = state.L();
            int base = LuaJit.lua_gettop_ptr(l);
            rawgetSelf(l);
            LuaJit.lua_pushnil_ptr(l);
            boolean empty = LuaJit.lua_next_ptr(l, -2) == 0;
            LuaJit.lua_settop_ptr(l, base);
            return empty;
        } finally {
            state.lock.unlock();
        }
    }

    public void rawset(Object key, Object value) {
        if (key == null) throw new IllegalArgumentException("pz-luajit: nil key");
        if (key instanceof Double d && d.isNaN()) throw new IllegalArgumentException("pz-luajit: NaN key");
        state.lock.lock();
        try {
            if (reloadReplace != null) {
                reloadReplace.rawset(key, value);
                return;
            }
            MemorySegment l = state.L();
            int base = LuaJit.lua_gettop_ptr(l);
            rawgetSelf(l);                                    // [t]
            Marshal.push(l, state, key);
            Marshal.push(l, state, value);
            LuaJit.lua_rawset_ptr(l, -3);
            LuaJit.lua_settop_ptr(l, base);
            if (state.classCmTable == this) {
                state.bumpClassMtGen();
            }
        } finally {
            state.lock.unlock();
        }
    }

    public void rawset(int key, Object value) {
        rawset(KahluaUtil.toDouble((long) key), value);
    }

    public Object rawget(Object key) {
        state.lock.lock();
        try {
            if (reloadReplace != null) return reloadReplace.rawget(key);
            MemorySegment l = state.L();
            int base = LuaJit.lua_gettop_ptr(l);
            rawgetSelf(l);                                    // [t]
            Marshal.push(l, state, key);
            LuaJit.lua_rawget_ptr(l, -2);                     // [t, v]
            Object v = Marshal.pop(l, state, -1);
            LuaJit.lua_settop_ptr(l, base);
            return v;
        } finally {
            state.lock.unlock();
        }
    }

    public Object rawget(int key) {
        return rawget(KahluaUtil.toDouble((long) key));
    }

    public String rawgetStr(Object key) { return (String) rawget(key); }
    public KahluaTableImpl rawgetTable(Object key) { return (KahluaTableImpl) rawget(key); }

    public int rawgetInt(Object key) {
        Object v = rawget(key);
        if (v instanceof Double d) return d.intValue();
        if (v instanceof Integer i) return i.intValue();
        return -1;
    }

    public boolean rawgetBool(Object key) {
        Object v = rawget(key);
        return v instanceof Boolean b && b;
    }

    public float rawgetFloat(Object key) {
        Object v = rawget(key);
        if (v instanceof Double d) return d.floatValue();
        if (v instanceof Float f) return f.floatValue();
        return -1.0f;
    }

    public float tryGetFloat(Object key, float def) {
        Object v = rawget(key);
        if (v instanceof Double d) return d.floatValue();
        return def;
    }

    public int len() {
        return KahluaUtil.len(this, 0, 2 * size());
    }

    public KahluaTableIterator iterator() {
        List<Object> keys = keySnapshot();
        if (keys.isEmpty()) return new TableIterator(this, null);
        return new TableIterator(this, keys.toArray());
    }

    public void wipe() {
        state.lock.lock();
        try {
            for (Object k : keySnapshot()) rawset(k, null);
        } finally {
            state.lock.unlock();
        }
    }

    public String getString(String key) { return (String) rawget(key); }

    public KahluaTableImpl getRewriteTable() { return (KahluaTableImpl) reloadReplace; }
    public void setRewriteTable(Object t) { reloadReplace = (KahluaTableImpl) t; }

    public String toString() {
        Object type = rawget("Type");
        return type instanceof String s
                ? "<" + s + ">@" + System.identityHashCode(this)
                : "<table?>@" + System.identityHashCode(this);
    }

    // ------------------------------------------------------------------ wire format

    public void save(ByteBuffer bb) throws IOException {
        List<Object[]> entries = saveableEntries();
        bb.putInt(entries.size());
        for (Object[] e : entries) {
            byte keyTag = (byte) e[0];
            byte valueTag = (byte) e[2];
            bb.put(keyTag);
            saveValue(bb, keyTag, e[1]);
            bb.put(valueTag);
            saveValue(bb, valueTag, e[3]);
        }
    }

    public void load(ByteBuffer bb, int version) throws IOException {
        loadNested(bb, version, 0);
    }

    public void load(ByteBuffer bb, int version, int nesting) throws IOException {
        loadNested(bb, version, nesting);
    }

    private KahluaTableImpl loadNested(ByteBuffer bb, int version, int nesting) throws IOException {
        int count = bb.getInt();
        wipe();
        if (version >= 25) {
            for (int i = 0; i < count; i++) {
                byte keyTag = bb.get();
                Object key = loadValue(bb, version, keyTag, nesting);
                byte valueTag = bb.get();
                Object value = loadValue(bb, version, valueTag, nesting);
                rawset(key, value);
            }
        } else {
            for (int i = 0; i < count; i++) {
                byte valueTag = bb.get();
                String key = readStringBB(bb);
                Object value = loadValue(bb, version, valueTag, nesting);
                rawset(key, value);
            }
        }
        return this;
    }

    private Object loadValue(ByteBuffer bb, int version, byte tag, int nesting) throws IOException {
        switch (tag) {
            case 0: return readStringBB(bb);
            case 1: return bb.getDouble();
            case 3: return bb.get() != 0 ? Boolean.TRUE : Boolean.FALSE;
            case 2:
                if (nesting + 1 < MAX_NESTING) {
                    KahluaTableImpl t = state.newTable();
                    return t.loadNested(bb, version, nesting + 1);
                }
                throw new RuntimeException(NESTING_EXCEEDED_MESSAGE);
            default:
                throw new RuntimeException("pz-luajit: unknown save tag " + tag);
        }
    }

    private void saveValue(ByteBuffer bb, byte tag, Object v) throws IOException {
        switch (tag) {
            case 0: writeStringBB(bb, (String) v); break;
            case 1: bb.putDouble((Double) v); break;
            case 3: bb.put((Boolean) v ? (byte) 1 : (byte) 0); break;
            case 2: ((KahluaTableImpl) v).save(bb); break;
            default: throw new RuntimeException("pz-luajit: cannot save tag " + tag);
        }
    }

    public void save(DataOutputStream dos) throws IOException {
        List<Object[]> entries = saveableEntries();
        dos.writeInt(entries.size());
        for (Object[] e : entries) {
            byte keyTag = (byte) e[0];
            byte valueTag = (byte) e[2];
            dos.writeByte(keyTag);
            saveValue(dos, keyTag, e[1]);
            dos.writeByte(valueTag);
            saveValue(dos, valueTag, e[3]);
        }
    }

    public void load(DataInputStream dis, int version, int nesting) throws IOException {
        loadNested(dis, version, nesting);
    }

    public void load(DataInputStream dis, int version) throws IOException {
        loadNested(dis, version, 0);
    }

    private KahluaTableImpl loadNested(DataInputStream dis, int version, int nesting) throws IOException {
        int count = dis.readInt();
        if (version >= 25) {
            for (int i = 0; i < count; i++) {
                byte keyTag = dis.readByte();
                Object key = loadValue(dis, version, keyTag, nesting);
                byte valueTag = dis.readByte();
                Object value = loadValue(dis, version, valueTag, nesting);
                rawset(key, value);
            }
        } else {
            for (int i = 0; i < count; i++) {
                byte valueTag = dis.readByte();
                String key = readStringDIS(dis);
                Object value = loadValue(dis, version, valueTag, nesting);
                rawset(key, value);
            }
        }
        return this;
    }

    private Object loadValue(DataInputStream dis, int version, byte tag, int nesting) throws IOException {
        switch (tag) {
            case 0: return readStringDIS(dis);
            case 1: return dis.readDouble();
            case 3: return dis.readByte() != 0 ? Boolean.TRUE : Boolean.FALSE;
            case 2:
                if (nesting + 1 < MAX_NESTING) {
                    KahluaTableImpl t = state.newTable();
                    return t.loadNested(dis, version, nesting + 1);
                }
                throw new RuntimeException(NESTING_EXCEEDED_MESSAGE);
            default:
                throw new RuntimeException("pz-luajit: unknown save tag " + tag);
        }
    }

    private void saveValue(DataOutputStream dos, byte tag, Object v) throws IOException {
        switch (tag) {
            case 0: writeStringDOS(dos, (String) v); break;
            case 1: dos.writeDouble((Double) v); break;
            case 3: dos.writeByte((Boolean) v ? 1 : 0); break;
            case 2: ((KahluaTableImpl) v).save(dos); break;
            default: throw new RuntimeException("pz-luajit: cannot save tag " + tag);
        }
    }

    // ------------------------------------------------------------------ internals

    private List<Object> keySnapshot() {
        state.lock.lock();
        try {
            MemorySegment l = state.L();
            int base = LuaJit.lua_gettop_ptr(l);
            rawgetSelf(l);
            List<Object> keys = new ArrayList<>();
            LuaJit.lua_pushnil_ptr(l);
            while (LuaJit.lua_next_ptr(l, -2) != 0) {
                keys.add(Marshal.pop(l, state, -2));
                LuaJit.lua_pop(l, 1);
            }
            LuaJit.lua_settop_ptr(l, base);
            return keys;
        } finally {
            state.lock.unlock();
        }
    }

    /** Saveable entries as {keyTag, key, valueTag, value} in snapshot order. */
    private List<Object[]> saveableEntries() {
        List<Object[]> out = new ArrayList<>();
        for (Object k : keySnapshot()) {
            Object v = rawget(k);
            byte keyTag = tagOf(k);
            byte valueTag = tagOf(v);
            if (keyTag == -1 || valueTag == -1) continue;
            out.add(new Object[]{keyTag, k, valueTag, v});
        }
        return out;
    }

    private static byte tagOf(Object v) {
        if (v instanceof String) return 0;
        if (v instanceof Double) return 1;
        if (v instanceof Boolean) return 3;
        if (v instanceof KahluaTableImpl) return 2;
        return -1;
    }

    private void rawgetSelf(MemorySegment l) {
        LuaJit.lua_rawgeti_ptr(l, LUA_REGISTRYINDEX, ref);
    }

    private Set<Entry<Object, Object>> entrySet() {
        Map<Object, Object> out = new LinkedHashMap<>();
        for (Object k : keySnapshot()) out.put(k, rawget(k));
        return out.entrySet();
    }

    /** Snapshot iteration like the stock anonymous iterator: keys fixed at creation, values read live. */
    private static final class TableIterator implements KahluaTableIterator {
        private final KahluaTableImpl t;
        private final Object[] keys;
        private Object curKey;
        private Object curValue;
        private int keyIndex;

        TableIterator(KahluaTableImpl t, Object[] keys) {
            this.t = java.util.Objects.requireNonNull(t);
            this.keys = keys;
        }

        public boolean advance() {
            if (keys == null || keyIndex >= keys.length) {
                curKey = null;
                curValue = null;
                return false;
            }
            curKey = keys[keyIndex];
            curValue = t.delegate.get(curKey);
            keyIndex++;
            return true;
        }

        public Object getKey() { return curKey; }
        public Object getValue() { return curValue; }

        public int call(se.krka.kahlua.vm.LuaCallFrame frame, int n) {
            if (advance()) {
                return frame.push(getKey(), getValue());
            }
            return 0;
        }
    }

    // GameWindow string codec replicas (byte-identical to stock).

    private static void writeStringBB(ByteBuffer bb, String s) {
        if (s == null || s.isEmpty()) {
            bb.putShort((short) 0);
            return;
        }
        byte[] b = s.getBytes(StandardCharsets.UTF_8);
        bb.putShort((short) b.length);
        bb.put(b);
    }

    private static String readStringBB(ByteBuffer bb) {
        short n = bb.getShort();
        if (n == 0) return "";
        byte[] b = new byte[n];
        bb.get(b);
        return new String(b, StandardCharsets.UTF_8);
    }

    private static void writeStringDOS(DataOutputStream dos, String s) throws IOException {
        if (s == null) {
            dos.writeInt(0);
            return;
        }
        dos.writeInt(s.length());
        for (int i = 0; i < s.length(); i++) dos.writeChar(s.charAt(i));
    }

    private static String readStringDIS(DataInputStream dis) throws IOException {
        int len = dis.readInt();
        if (len == 0) return "";
        if (len > 65536) throw new RuntimeException("GameWindow.ReadString: string is too long, corrupted save?");
        StringBuilder sb = new StringBuilder(len);
        for (int i = 0; i < len; i++) sb.append(dis.readChar());
        return sb.toString();
    }
}
