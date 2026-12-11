package se.krka.kahlua.j2se;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;

import pzluajit.vm.LuaState;
import pzluajit.vm.TableWireCodec;

import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.KahluaTableIterator;
import se.krka.kahlua.vm.KahluaUtil;

/**
 * Shadow of the stock class. Backed by a Lua table in the native state;
 * delegate is a live AbstractMap view over it. Wire save/load delegates
 * to {@link TableWireCodec} (pinned by TableWireTest).
 */
public final class KahluaTableImpl implements KahluaTable {
    public static final String PZLUAJIT = "1";
    public static final int MAX_NESTING = TableWireCodec.MAX_NESTING;
    public static final String NESTING_EXCEEDED_MESSAGE = TableWireCodec.NESTING_EXCEEDED_MESSAGE;

    public final LuaState state;
    /** registry reference of the backing Lua table; -1 until assigned. */
    public int ref;
    /** proxy id in the state's proxy tables; -1 until assigned. */
    public int id;

    public final Map<Object, Object> delegate = new pzluajit.vm.TableDelegate(this);

    private KahluaTable reloadReplace;

    /** Internal: proxy created by CrossHeapRegistry for an existing Lua table. */
    public KahluaTableImpl(LuaState state, int ref, int id) {
        this.state = state;
        this.ref = ref;
        this.id = id;
    }

    /** Stock constructor: creates a new Lua table in the current state and copies the map in. */
    public KahluaTableImpl(Map<Object, Object> m) {
        this(LuaState.currentOrFallback(), -1, -1);
        state.initTableFromMap(this, m);
    }

    public void setMetatable(KahluaTable mt) { state.tableSetMetatable(this, mt); }
    public KahluaTable getMetatable() { return state.tableGetMetatable(this); }

    public int size() {
        return state.tableSize(this);
    }

    public boolean isEmpty() {
        return state.tableIsEmpty(this);
    }

    public void rawset(Object key, Object value) {
        if (reloadReplace != null) {
            reloadReplace.rawset(key, value);
            return;
        }
        state.tableRawSet(this, key, value);
    }

    public void rawset(int key, Object value) {
        rawset(KahluaUtil.toDouble((long) key), value);
    }

    public Object rawget(Object key) {
        if (reloadReplace != null) return reloadReplace.rawget(key);
        Object v = state.tableRawGet(this, key);
        if (v != null) return v;
        // The game's fork answers a missing key from the metatable chain (metatables, not __index),
        // recursing through each metatable's rawget: Java finds inherited Lua class methods
        // (OnChunkLoaded, newLuaObjectAt) this way. Iterative, and a cycle ends after 100 hops
        // (stock overflows the stack instead).
        KahluaTable mt = state.tableGetMetatable(this);
        for (int hops = 0; mt instanceof KahluaTableImpl m && hops < 100; hops++) {
            v = m.delegate.get(key);
            if (v != null) return v;
            mt = m.getMetatable();
        }
        return mt == null || mt instanceof KahluaTableImpl ? null : mt.rawget(key);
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
        return new pzluajit.vm.TableIterator(this, keySnapshot().toArray());
    }

    public void wipe() {
        state.tableWipe(this);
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
        TableWireCodec.save(this, bb);
    }

    public void load(ByteBuffer bb, int version) throws IOException {
        TableWireCodec.load(this, bb, version, 0, state::newTable);
    }

    public void load(ByteBuffer bb, int version, int nesting) throws IOException {
        TableWireCodec.load(this, bb, version, nesting, state::newTable);
    }

    /** Server-build descriptor (older Kahlua revision): load one tagged value. */
    public Object load(ByteBuffer bb, int version, byte tag) throws IOException {
        return TableWireCodec.loadValue(bb, version, tag, state::newTable);
    }

    public void save(DataOutputStream dos) throws IOException {
        TableWireCodec.save(this, dos);
    }

    public void load(DataInputStream dis, int version, int nesting) throws IOException {
        TableWireCodec.load(this, dis, version, nesting, state::newTable);
    }

    public void load(DataInputStream dis, int version) throws IOException {
        TableWireCodec.load(this, dis, version, 0, state::newTable);
    }

    /** Server-build descriptor (older Kahlua revision): load one tagged value. */
    public Object load(DataInputStream dis, int version, byte tag) throws IOException {
        return TableWireCodec.loadValue(dis, version, tag, state::newTable);
    }

    // ------------------------------------------------------------------ internals

    private List<Object> keySnapshot() {
        return state.tableKeySnapshot(this);
    }

    public Set<Entry<Object, Object>> entrySet() {
        Map<Object, Object> out = new LinkedHashMap<>();
        for (Object k : keySnapshot()) out.put(k, rawget(k));
        return out.entrySet();
    }
}
