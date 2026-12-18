package pzluajit.vm;

import pzluajit.ffi.LuaJit;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.KahluaTable;

import java.lang.foreign.MemorySegment;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * All Lua table operations for one {@link LuaState}: raw access, metatable-chain fallback,
 * iteration snapshots, wiping, and metamethod-honouring {@link #get}/{@link #set}.
 */
public final class LuaTables {
    private static final int MAX_METATABLE_HOPS = 100;

    private final LuaState state;

    LuaTables(LuaState state) {
        this.state = state;
    }

    /** Metamethod-respecting Lua index ({@code t[k]}). */
    public Object get(Object table, Object key) {
        return state.bridge.tableGet(table, key);
    }

    /** Metamethod-respecting Lua newindex ({@code t[k] = v}). */
    public void set(Object table, Object key, Object value) {
        state.bridge.tableSet(table, key, value);
    }

    /** New empty Lua table wrapped as its proxy. */
    public KahluaTableImpl newTable() {
        try (LuaState.LuaScope s = state.enter()) {
            LuaJit.createTable(s.l, 0, 0);
            return (KahluaTableImpl) state.registry.wrapAt(s.l, -1);
        }
    }

    /** The state's global table wrapped as its proxy. */
    public KahluaTableImpl globals() {
        try (LuaState.LuaScope s = state.enter()) {
            LuaJit.pushValue(s.l, LuaJit.LUA_GLOBALSINDEX);
            return (KahluaTableImpl) state.registry.wrapAt(s.l, -1);
        }
    }

    /** Allocates a Lua table for a Map-constructed KahluaTableImpl, registers 1:1 proxy identity, and copies entries. */
    public void initFromMap(KahluaTableImpl table, Map<Object, Object> m) {
        try (LuaState.LuaScope s = state.enter()) {
            state.registry.bindNewTable(s.l, table);
            if (m != null) {
                for (Map.Entry<Object, Object> e : m.entrySet()) {
                    rawSet(table, e.getKey(), e.getValue());
                }
            }
        }
    }

    public int size(KahluaTableImpl table) {
        try (LuaState.LuaScope s = state.enter()) {
            LuaJit.pushRegistryRef(s.l, table.ref);
            int n = 0;
            LuaJit.pushNil(s.l);
            while (LuaJit.next(s.l, -2)) {
                n++;
                LuaJit.pop(s.l, 1);
            }
            return n;
        }
    }

    public boolean isEmpty(KahluaTableImpl table) {
        try (LuaState.LuaScope s = state.enter()) {
            LuaJit.pushRegistryRef(s.l, table.ref);
            LuaJit.pushNil(s.l);
            return !LuaJit.next(s.l, -2);
        }
    }

    public void rawSet(KahluaTableImpl table, Object key, Object value) {
        if (key == null) throw new IllegalArgumentException("pz-luajit: nil key");
        if (key instanceof Double d && d.isNaN()) throw new IllegalArgumentException("pz-luajit: NaN key");
        try (LuaState.LuaScope s = state.enter()) {
            LuaJit.pushRegistryRef(s.l, table.ref);
            s.push(key);
            s.push(value);
            LuaJit.rawSet(s.l, -3);
            state.classMetatables.invalidateIf(table);
        }
    }

    public void rawSetInt(KahluaTableImpl table, int key, Object value) {
        try (LuaState.LuaScope s = state.enter()) {
            LuaJit.pushRegistryRef(s.l, table.ref);
            s.push(value);
            LuaJit.rawSetI(s.l, -2, key);
            state.classMetatables.invalidateIf(table);
        }
    }

    public Object rawGet(KahluaTableImpl table, Object key) {
        try (LuaState.LuaScope s = state.enter()) {
            LuaJit.pushRegistryRef(s.l, table.ref);
            s.push(key);
            LuaJit.rawGet(s.l, -2);
            return s.pop(-1);
        }
    }

    /**
     * KahluaTableImpl.rawget with metatable-chain fallback in a single lock entry,
     * walking metatables on the Lua stack without wrapping intermediate metatables as proxies.
     */
    public Object rawGetWithMetatable(KahluaTableImpl table, Object key) {
        try (LuaState.LuaScope s = state.enter()) {
            MemorySegment l = s.l;
            LuaJit.pushRegistryRef(l, table.ref);                      // [t]
            s.push(key);                                               // [t, k]
            LuaJit.rawGet(l, -2);                                      // [t, v]
            int vt = LuaJit.type(l, -1);
            if (vt != LuaJit.LUA_TNIL && vt != LuaJit.LUA_TNONE) {
                return s.pop(-1);
            }
            LuaJit.pop(l, 1);                                          // [t]
            if (!LuaJit.getMetatable(l, -1)) {                         // [t, mt?]
                return null;
            }
            Object foreign = state.bridge.foreignObjectAt(l, -1);
            if (foreign instanceof KahluaTable fmt) {
                return fmt.rawget(key);
            }
            LuaJit.replace(l, -2);                                     // [mt]
            s.push(key);                                               // [mt, k]
            int keyIdx = s.base + 2;
            for (int hops = 0; hops < MAX_METATABLE_HOPS; hops++) {
                LuaJit.pushValue(l, keyIdx);                           // [cur, k, k]
                LuaJit.rawGet(l, -3);                                  // [cur, k, v]
                vt = LuaJit.type(l, -1);
                if (vt != LuaJit.LUA_TNIL && vt != LuaJit.LUA_TNONE) {
                    return s.pop(-1);
                }
                LuaJit.pop(l, 1);                                      // [cur, k]
                if (!LuaJit.getMetatable(l, s.base + 1)) {             // [cur, k, nextMt?]
                    return null;
                }
                foreign = state.bridge.foreignObjectAt(l, -1);
                if (foreign instanceof KahluaTable fmt) {
                    return fmt.rawget(key);
                }
                LuaJit.replace(l, s.base + 1);                         // [nextMt, k]
            }
            return null;
        }
    }

    /** Integer-key rawget with metatable-chain fallback, avoiding Double boxing. */
    public Object rawGetIntWithMetatable(KahluaTableImpl table, int key) {
        try (LuaState.LuaScope s = state.enter()) {
            MemorySegment l = s.l;
            LuaJit.pushRegistryRef(l, table.ref);                      // [t]
            LuaJit.rawGetI(l, -1, key);                                // [t, v]
            int vt = LuaJit.type(l, -1);
            if (vt != LuaJit.LUA_TNIL && vt != LuaJit.LUA_TNONE) {
                return s.pop(-1);
            }
            LuaJit.pop(l, 1);                                          // [t]
            for (int hops = 0; hops < MAX_METATABLE_HOPS; hops++) {
                if (!LuaJit.getMetatable(l, -1)) {                     // [cur, mt?]
                    return null;
                }
                Object foreign = state.bridge.foreignObjectAt(l, -1);
                if (foreign instanceof KahluaTable fmt) {
                    return fmt.rawget(key);
                }
                LuaJit.replace(l, -2);                                 // [mt]
                LuaJit.rawGetI(l, -1, key);                            // [mt, v]
                vt = LuaJit.type(l, -1);
                if (vt != LuaJit.LUA_TNIL && vt != LuaJit.LUA_TNONE) {
                    return s.pop(-1);
                }
                LuaJit.pop(l, 1);                                      // [mt]
            }
            return null;
        }
    }

    /** The table's real Lua metatable (Lua-side setmetatable included), or null. */
    public KahluaTable getMetatable(KahluaTableImpl table) {
        try (LuaState.LuaScope s = state.enter()) {
            LuaJit.pushRegistryRef(s.l, table.ref);
            if (!LuaJit.getMetatable(s.l, -1)) return null;
            return (KahluaTable) s.pop(-1);
        }
    }

    public void setMetatable(KahluaTableImpl table, KahluaTable mt) {
        try (LuaState.LuaScope s = state.enter()) {
            LuaJit.pushRegistryRef(s.l, table.ref);
            if (mt == null) LuaJit.pushNil(s.l); else s.push(mt);
            LuaJit.setMetatable(s.l, -2);
        }
    }

    public List<Object> keySnapshot(KahluaTableImpl table) {
        try (LuaState.LuaScope s = state.enter()) {
            LuaJit.pushRegistryRef(s.l, table.ref);
            List<Object> keys = new ArrayList<>();
            LuaJit.pushNil(s.l);
            while (LuaJit.next(s.l, -2)) {
                keys.add(s.pop(-2));
                LuaJit.pop(s.l, 1);
            }
            return keys;
        }
    }

    public void wipe(KahluaTableImpl table) {
        try (LuaState.LuaScope s = state.enter()) {
            state.bridge.tableClear(s.l, table.ref);
            state.classMetatables.invalidateIf(table);
        }
    }
}
