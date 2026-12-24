package pzluajit.vm;

import pzluajit.ffi.LuaJit;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.Coroutine;
import se.krka.kahlua.vm.JavaFunction;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.LuaClosure;

import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * All Lua table operations for one {@link LuaState}: critical-safe C raw access,
 * metatable-chain fallback, pinned hot string-key cache, fast table {@code __index}
 * dispatch (for {@code UIManager.tableget}), and fused rawset helpers.
 */
public final class LuaTables {
    private static final int MAX_METATABLE_HOPS = 100;
    private static final int KEY_CACHE_SIZE = 256;
    private static final int KEY_CACHE_MASK = KEY_CACHE_SIZE - 1;
    private static final int MAX_PINNED_KEY_LEN = 64;

    private final LuaState state;
    private final String[] keyCacheStr = new String[KEY_CACHE_SIZE];
    private final int[] keyCacheRef = new int[KEY_CACHE_SIZE];
    private KahluaTableImpl cachedGlobals;

    LuaTables(LuaState state) {
        this.state = state;
    }

    /** Cached globals proxy (1:1 for the life of the state). */
    KahluaTableImpl cachedGlobals() {
        KahluaTableImpl g = cachedGlobals;
        return g != null ? g : globals();
    }

    /** Metamethod-respecting Lua index ({@code t[k]}). Critical C fast path for table {@code __index} chains. */
    public Object get(Object table, Object key) {
        if (table instanceof KahluaTableImpl t && t.state == state && key instanceof String s) {
            LuaState.ThreadState ts = LuaState.threadState();
            LuaState prevEntered = state.enterRead(ts);
            try {
                MemorySegment l = state.activeOrMainL();
                MemorySegment out = ts.scratch.pzVal;
                int slot = s.hashCode() & KEY_CACHE_MASK;
                String ck = keyCacheStr[slot];
                int tag;
                if (ck == s || (ck != null && ck.equals(s))) {
                    tag = LuaJit.pzTableGetStrRef(l, t.ref, keyCacheRef[slot], out);
                } else {
                    tag = LuaJit.pzTableGetStr(l, t.ref, s, out);
                    if (tag != LuaJit.PZ_TAG_NIL && tag != LuaJit.PZ_TAG_SLOW && s.length() <= MAX_PINNED_KEY_LEN) {
                        pinKey(l, slot, s);
                    }
                }
                if (tag != LuaJit.PZ_TAG_SLOW) {
                    Object decoded = Marshal.decodePzVal(state, tag, out, 0L);
                    if (decoded != Marshal.NEEDS_SLOW_POP) {
                        return decoded;
                    }
                }
            } finally {
                state.exitFast(ts, prevEntered);
            }
        }
        return state.bridge.tableGet(table, key);
    }

    /** Metamethod-respecting Lua newindex ({@code t[k] = v}). */
    public void set(Object table, Object key, Object value) {
        state.bridge.tableSet(table, key, value);
    }

    /** New empty Lua table wrapped as its proxy in a single C call. */
    public KahluaTableImpl newTable() {
        LuaState.ThreadState ts = LuaState.threadState();
        LuaState prevEntered = state.enterFast(ts);
        try {
            return state.registry.createNewTableProxy(state.activeOrMainL());
        } finally {
            state.exitFast(ts, prevEntered);
        }
    }

    /** The state's global table wrapped as its proxy. */
    public KahluaTableImpl globals() {
        KahluaTableImpl g = cachedGlobals;
        if (g != null) {
            return g;
        }
        try (LuaState.LuaScope s = state.enter()) {
            LuaJit.pushValue(s.l, LuaJit.LUA_GLOBALSINDEX);
            cachedGlobals = (KahluaTableImpl) state.registry.wrapAt(s.l, -1);
            return cachedGlobals;
        }
    }

    /** Allocates a Lua table for a Map-constructed KahluaTableImpl, registers 1:1 proxy identity, and copies entries. */
    public void initFromMap(KahluaTableImpl table, Map<Object, Object> m) {
        LuaState.ThreadState ts = LuaState.threadState();
        LuaState prevEntered = state.enterFast(ts);
        try {
            state.registry.bindNewTable(state.activeOrMainL(), table);
            if (m != null) {
                for (Map.Entry<Object, Object> e : m.entrySet()) {
                    rawSet(table, e.getKey(), e.getValue());
                }
            }
        } finally {
            state.exitFast(ts, prevEntered);
        }
    }

    public int size(KahluaTableImpl table) {
        LuaState.ThreadState ts = LuaState.threadState();
        LuaState prevEntered = state.enterRead(ts);
        try {
            return LuaJit.pzTableSize(state.activeOrMainL(), table.ref);
        } finally {
            state.exitFast(ts, prevEntered);
        }
    }

    public boolean isEmpty(KahluaTableImpl table) {
        LuaState.ThreadState ts = LuaState.threadState();
        LuaState prevEntered = state.enterRead(ts);
        try {
            return LuaJit.pzTableIsEmpty(state.activeOrMainL(), table.ref);
        } finally {
            state.exitFast(ts, prevEntered);
        }
    }

    public void rawSet(KahluaTableImpl table, Object key, Object value) {
        if (key == null) throw new IllegalArgumentException("pz-luajit: nil key");
        if (key instanceof Double d && d.isNaN()) throw new IllegalArgumentException("pz-luajit: NaN key");
        if (key instanceof String s) {
            LuaState.ThreadState ts = LuaState.threadState();
            LuaState prevEntered = state.enterFast(ts);
            try {
                MemorySegment l = state.activeOrMainL();
                if (value == null) {
                    LuaJit.pzRawsetStrNil(l, table.ref, s);
                    state.bumpMutationGen();
                    state.classMetatables.invalidateIf(table);
                    return;
                }
                if (value instanceof Double d) {
                    LuaJit.pzRawsetStrNum(l, table.ref, s, d);
                    state.bumpMutationGen();
                    state.classMetatables.invalidateIf(table);
                    return;
                }
                if (value instanceof Boolean b) {
                    LuaJit.pzRawsetStrBool(l, table.ref, s, b);
                    state.bumpMutationGen();
                    state.classMetatables.invalidateIf(table);
                    return;
                }
                if (value instanceof String vs) {
                    LuaJit.pzRawsetStrStr(l, table.ref, s, vs);
                    state.bumpMutationGen();
                    state.classMetatables.invalidateIf(table);
                    return;
                }
                if (value instanceof JavaFunction jf && !(jf instanceof se.krka.kahlua.integration.expose.LuaJavaInvoker)) {
                    int id = state.registry.putHandle(jf);
                    LuaJit.pzRawsetStrJfunc(l, table.ref, s, id);
                    state.bumpMutationGen();
                    state.classMetatables.invalidateIf(table);
                    return;
                }
                if (value instanceof KahluaTableImpl vt && vt.state == state) {
                    LuaJit.pzRawsetStrRef(l, table.ref, s, vt.ref);
                    state.bumpMutationGen();
                    state.classMetatables.invalidateIf(table);
                    return;
                }
                if (value instanceof LuaClosure vc && vc.state == state) {
                    LuaJit.pzRawsetStrRef(l, table.ref, s, vc.ref);
                    state.bumpMutationGen();
                    state.classMetatables.invalidateIf(table);
                    return;
                }
                if (value instanceof Coroutine vco && vco.state == state) {
                    LuaJit.pzRawsetStrRef(l, table.ref, s, vco.ref);
                    state.bumpMutationGen();
                    state.classMetatables.invalidateIf(table);
                    return;
                }
            } finally {
                state.exitFast(ts, prevEntered);
            }
        }
        try (LuaState.LuaScope s = state.enter()) {
            LuaJit.pushRegistryRef(s.l, table.ref);
            s.push(key);
            s.push(value);
            LuaJit.rawSet(s.l, -3);
            state.bumpMutationGen();
            state.classMetatables.invalidateIf(table);
        }
    }

    public void rawSetInt(KahluaTableImpl table, int key, Object value) {
        if (value == null) {
            LuaState.ThreadState ts = LuaState.threadState();
            LuaState prevEntered = state.enterFast(ts);
            try {
                LuaJit.pzRawsetIntNil(state.activeOrMainL(), table.ref, key);
                state.bumpMutationGen();
                state.classMetatables.invalidateIf(table);
                return;
            } finally {
                state.exitFast(ts, prevEntered);
            }
        }
        if (value instanceof Double d) {
            LuaState.ThreadState ts = LuaState.threadState();
            LuaState prevEntered = state.enterFast(ts);
            try {
                LuaJit.pzRawsetIntNum(state.activeOrMainL(), table.ref, key, d);
                state.bumpMutationGen();
                state.classMetatables.invalidateIf(table);
                return;
            } finally {
                state.exitFast(ts, prevEntered);
            }
        }
        try (LuaState.LuaScope s = state.enter()) {
            LuaJit.pushRegistryRef(s.l, table.ref);
            s.push(value);
            LuaJit.rawSetI(s.l, -2, key);
            state.bumpMutationGen();
            state.classMetatables.invalidateIf(table);
        }
    }

    public Object rawGet(KahluaTableImpl table, Object key) {
        if (key instanceof String s) {
            LuaState.ThreadState ts = LuaState.threadState();
            LuaState prevEntered = state.enterRead(ts);
            try {
                int gen = state.mutationGen;
                if (table.rawDirectCacheGen == gen) {
                    String ck = table.rawDirectCacheKey;
                    if (ck == s || (ck != null && ck.equals(s))) {
                        return table.rawDirectCacheVal;
                    }
                }
                MemorySegment out = ts.scratch.pzVal;
                int tag = probeRaw(table, s, out);
                Object decoded = Marshal.decodePzVal(state, tag, out, 0L);
                if (decoded != Marshal.NEEDS_SLOW_POP) {
                    if (state.mutationGen == gen) {
                        table.rawDirectCacheKey = s;
                        table.rawDirectCacheVal = decoded;
                        table.rawDirectCacheGen = gen;
                    }
                    return decoded;
                }
            } finally {
                state.exitFast(ts, prevEntered);
            }
        }
        try (LuaState.LuaScope s = state.enter()) {
            LuaJit.pushRegistryRef(s.l, table.ref);
            s.push(key);
            LuaJit.rawGet(s.l, -2);
            return s.pop(-1);
        }
    }

    /** {@code rawGet(table, key) != null} without decoding the value. */
    boolean rawHas(KahluaTableImpl table, String key) {
        LuaState.ThreadState ts = LuaState.threadState();
        LuaState prevEntered = state.enterRead(ts);
        try {
            int gen = state.mutationGen;
            if (table.rawDirectCacheGen == gen) {
                String ck = table.rawDirectCacheKey;
                if (ck == key || (ck != null && ck.equals(key))) {
                    return table.rawDirectCacheVal != null;
                }
            }
            MemorySegment out = ts.scratch.pzVal;
            return probeRaw(table, key, out) != LuaJit.PZ_TAG_NIL;
        } finally {
            state.exitFast(ts, prevEntered);
        }
    }

    /** Raw string-key read into {@code out} through the pinned-key cache; returns out->tag. Caller holds lock. */
    private int probeRaw(KahluaTableImpl table, String s, MemorySegment out) {
        MemorySegment l = state.activeOrMainL();
        int slot = s.hashCode() & KEY_CACHE_MASK;
        String ck = keyCacheStr[slot];
        if (ck == s || (ck != null && ck.equals(s))) {
            return LuaJit.pzRawgetStrRef(l, table.ref, keyCacheRef[slot], out);
        }
        int tag = LuaJit.pzRawgetStrDirect(l, table.ref, s, out);
        if (tag != LuaJit.PZ_TAG_NIL && s.length() <= MAX_PINNED_KEY_LEN) {
            pinKey(l, slot, s);
        }
        return tag;
    }

    /**
     * KahluaTableImpl.rawget with metatable-chain fallback: generation-validated 1-entry cache
     * backed by a critical-safe single C call for String keys (with pinned hot-key ref cache),
     * falling back only for unproxied GC objects or non-String keys.
     */
    public Object rawGetWithMetatable(KahluaTableImpl table, Object key) {
        if (key instanceof String s) {
            LuaState.ThreadState ts = LuaState.threadState();
            LuaState prevEntered = state.enterRead(ts);
            try {
                int gen = state.mutationGen;
                if (table.rawMtCacheGen == gen) {
                    String ck = table.rawMtCacheKey;
                    if (ck == s || (ck != null && ck.equals(s))) {
                        return table.rawMtCacheVal;
                    }
                }
                Object miss = rawGetWithMetatableMiss(table, s, ts, gen);
                if (miss != Marshal.NEEDS_SLOW_POP) {
                    return miss;
                }
            } finally {
                state.exitFast(ts, prevEntered);
            }
        }
        return rawGetWithMetatableSlow(table, key);
    }

    private Object rawGetWithMetatableMiss(KahluaTableImpl table, String s, LuaState.ThreadState ts, int gen) {
        MemorySegment l = state.activeOrMainL();
        MemorySegment out = ts.scratch.pzVal;
        int slot = s.hashCode() & KEY_CACHE_MASK;
        String ck = keyCacheStr[slot];
        int tag;
        if (ck == s || (ck != null && ck.equals(s))) {
            tag = LuaJit.pzRawgetStrRefMt(l, table.ref, keyCacheRef[slot], out);
        } else {
            tag = LuaJit.pzRawgetStrMt(l, table.ref, s, out);
            if (tag > LuaJit.PZ_TAG_NIL && s.length() <= MAX_PINNED_KEY_LEN) {
                pinKey(l, slot, s);
            }
        }
        if (tag < 0) {
            int fid = (int) out.get(ValueLayout.JAVA_LONG, LuaJit.PZ_VAL_DATA_OFF);
            Object foreign = state.registry.getHandle(fid);
            return foreign instanceof KahluaTable fmt ? fmt.rawget(s) : null;
        }
        Object decoded = Marshal.decodePzVal(state, tag, out, 0L);
        if (decoded != Marshal.NEEDS_SLOW_POP && state.mutationGen == gen) {
            table.rawMtCacheKey = s;
            table.rawMtCacheVal = decoded;
            table.rawMtCacheGen = gen;
        }
        return decoded;
    }

    private Object rawGetWithMetatableSlow(KahluaTableImpl table, Object key) {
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

    /** Integer-key rawget with metatable-chain fallback: single critical C call, zero Double boxing. */
    public Object rawGetIntWithMetatable(KahluaTableImpl table, int key) {
        LuaState.ThreadState ts = LuaState.threadState();
        LuaState prevEntered = state.enterRead(ts);
        try {
            MemorySegment l = state.activeOrMainL();
            MemorySegment out = ts.scratch.pzVal;
            int tag = LuaJit.pzRawgetIntMt(l, table.ref, key, out);
            if (tag < 0) {
                int fid = (int) out.get(ValueLayout.JAVA_LONG, LuaJit.PZ_VAL_DATA_OFF);
                Object foreign = state.registry.getHandle(fid);
                if (foreign instanceof KahluaTable fmt) {
                    return fmt.rawget(key);
                }
                return null;
            }
            Object decoded = Marshal.decodePzVal(state, tag, out, 0L);
            if (decoded != Marshal.NEEDS_SLOW_POP) {
                return decoded;
            }
        } finally {
            state.exitFast(ts, prevEntered);
        }
        return rawGetIntWithMetatableSlow(table, key);
    }

    private Object rawGetIntWithMetatableSlow(KahluaTableImpl table, int key) {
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

    /** The table's real Lua metatable (Lua-side setmetatable included), or null. Generation-cached critical C fast path. */
    public KahluaTable getMetatable(KahluaTableImpl table) {
        LuaState.ThreadState ts = LuaState.threadState();
        LuaState prevEntered = state.enterRead(ts);
        try {
            int gen = state.mutationGen;
            if (table.mtCacheGen == gen) {
                return table.mtCache;
            }
            MemorySegment out = ts.scratch.pzVal;
            int tag = LuaJit.pzGetMetatable(state.activeOrMainL(), table.ref, out);
            Object decoded = Marshal.decodePzVal(state, tag, out, 0L);
            if (decoded != Marshal.NEEDS_SLOW_POP) {
                KahluaTable mt = (KahluaTable) decoded;
                table.mtCache = mt;
                table.mtCacheGen = gen;
                return mt;
            }
        } finally {
            state.exitFast(ts, prevEntered);
        }
        try (LuaState.LuaScope s = state.enter()) {
            LuaJit.pushRegistryRef(s.l, table.ref);
            if (!LuaJit.getMetatable(s.l, -1)) {
                table.mtCache = null;
                table.mtCacheGen = state.mutationGen;
                return null;
            }
            KahluaTable mt = (KahluaTable) s.pop(-1);
            table.mtCache = mt;
            table.mtCacheGen = state.mutationGen;
            return mt;
        }
    }

    public void setMetatable(KahluaTableImpl table, KahluaTable mt) {
        try (LuaState.LuaScope s = state.enter()) {
            LuaJit.pushRegistryRef(s.l, table.ref);
            if (mt == null) LuaJit.pushNil(s.l); else s.push(mt);
            LuaJit.setMetatable(s.l, -2);
            state.bumpMutationGen();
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
            state.bumpMutationGen();
            state.classMetatables.invalidateIf(table);
        }
    }

    /** Returns the pinned native string ref for {@code key}, interning it on first use. Caller holds lock. */
    int pinnedKeyRef(MemorySegment l, String s) {
        int slot = s.hashCode() & KEY_CACHE_MASK;
        String ck = keyCacheStr[slot];
        if (ck == s || (ck != null && ck.equals(s))) {
            return keyCacheRef[slot];
        }
        pinKey(l, slot, s);
        return keyCacheRef[slot];
    }

    private void pinKey(MemorySegment l, int slot, String s) {
        int oldRef = keyCacheRef[slot];
        if (oldRef != 0) {
            LuaJit.unref(l, LuaJit.LUA_REGISTRYINDEX, oldRef);
        }
        keyCacheStr[slot] = s;
        keyCacheRef[slot] = LuaJit.pzInternStrRef(l, s);
    }
}
