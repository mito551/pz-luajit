package pzluajit.vm;

import pzluajit.ffi.LuaJit;
import pzluajit.ffi.LuaJit.UserdataHandle;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.Coroutine;
import se.krka.kahlua.vm.LuaClosure;

import java.lang.foreign.MemorySegment;
import java.lang.ref.Cleaner;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

import static pzluajit.ffi.LuaJit.LUA_REGISTRYINDEX;
import static pzluajit.ffi.LuaJit.LUA_TFUNCTION;
import static pzluajit.ffi.LuaJit.LUA_TTABLE;
import static pzluajit.ffi.LuaJit.LUA_TTHREAD;

/**
 * Bidirectional cross-heap identity for a single {@link LuaState}:
 * <ul>
 *   <li>Java -> Lua handles: Java objects and JavaFunctions mapped to opaque int ids,
 *       with deferred {@code __gc} release and primitive generation/freelist arrays.</li>
 *   <li>Lua -> Java proxies: 1:1 {@link KahluaTableImpl}, {@link LuaClosure}, and
 *       {@link Coroutine} proxies tracked natively via {@code GCobj.pz_proxy} and
 *       {@code PzState.refs}, with Java {@link WeakReference}s and {@link Cleaner} release.</li>
 * </ul>
 * All mutating methods expect {@link LuaState#lock} to be held by the caller.
 */
final class CrossHeapRegistry {
    private static final Cleaner CLEANER = Cleaner.create();

    private final LuaState state;

    // Java -> Lua handles: open-addressed identity hash table (zero Integer boxing)
    private static final int INITIAL_MAP_CAP = 256;
    private Object[] idKeys = new Object[INITIAL_MAP_CAP];
    private int[] idVals = new int[INITIAL_MAP_CAP];
    private int liveHandles;
    private Object[] idToObject = new Object[256];
    /** By handle id, so that a call from Lua finds its compiled form without a lookup by identity. */
    private Object[] compiledCalls = new Object[0];
    private int idCount;
    private int[] handleGenerations = new int[256];
    private int[] handleFreeIds = new int[64];
    private int handleFreeTop;
    private List<Finalized> pendingHandleReleases = new ArrayList<>();
    /** The collection cycle at which {@link #releaseUnreachable} last looked. */
    private int checkedGen;

    /** A userdata whose __gc ran during collection cycle {@code gen}. */
    private record Finalized(UserdataHandle handle, int gen) {
    }

    private record ReleasedProxy(int ref, int id) {
    }

    private static final class ProxyRef extends WeakReference<Object> {
        final int ref;

        ProxyRef(Object referent, int ref) {
            super(referent);
            this.ref = ref;
        }
    }

    // Lua -> Java proxies
    private int proxyCounter;
    private int[] proxyFreeIds = new int[64];
    private int proxyFreeTop;
    private ProxyRef[] proxyById = new ProxyRef[256];
    private int proxyByIdSize;
    private final Queue<ReleasedProxy> proxyReleaseQueue = new ConcurrentLinkedQueue<>();

    CrossHeapRegistry(LuaState state) {
        this.state = state;
    }

    // ---- Java -> Lua handles (caller holds state.lock) ----

    int putHandle(Object o) {
        int existing = findHandleId(o);
        if (existing >= 0) {
            return existing;
        }
        int id;
        if (handleFreeTop > 0) {
            id = handleFreeIds[--handleFreeTop];
            idToObject[id] = o;
            handleGenerations[id]++;
        } else {
            id = idCount++;
            if (id >= idToObject.length) {
                idToObject = Arrays.copyOf(idToObject, idToObject.length * 2);
            }
            idToObject[id] = o;
            if (id >= handleGenerations.length) {
                handleGenerations = Arrays.copyOf(handleGenerations, handleGenerations.length * 2);
            }
            handleGenerations[id] = 1;
        }
        insertHandleId(o, id);
        return id;
    }

    private int findHandleId(Object o) {
        Object[] keys = idKeys;
        int mask = keys.length - 1;
        int idx = identitySlot(o, mask);
        while (true) {
            Object k = keys[idx];
            if (k == o) {
                return idVals[idx];
            }
            if (k == null) {
                return -1;
            }
            idx = (idx + 1) & mask;
        }
    }

    private void insertHandleId(Object o, int id) {
        if ((liveHandles + 1) * 2 >= idKeys.length) {
            rehashHandles();
        }
        Object[] keys = idKeys;
        int mask = keys.length - 1;
        int idx = identitySlot(o, mask);
        while (keys[idx] != null) {
            idx = (idx + 1) & mask;
        }
        keys[idx] = o;
        idVals[idx] = id;
        liveHandles++;
    }

    private void removeHandleId(Object o, int expectedId) {
        Object[] keys = idKeys;
        int[] vals = idVals;
        int mask = keys.length - 1;
        int idx = identitySlot(o, mask);
        while (true) {
            Object k = keys[idx];
            if (k == null) {
                return;
            }
            if (k == o) {
                if (vals[idx] != expectedId) {
                    return;
                }
                liveHandles--;
                // Backward-shift deletion preserves linear-probing invariants with zero tombstones.
                int hole = idx;
                for (int next = (hole + 1) & mask; keys[next] != null; next = (next + 1) & mask) {
                    int natural = identitySlot(keys[next], mask);
                    if (((next - natural) & mask) >= ((next - hole) & mask)) {
                        keys[hole] = keys[next];
                        vals[hole] = vals[next];
                        hole = next;
                    }
                }
                keys[hole] = null;
                return;
            }
            idx = (idx + 1) & mask;
        }
    }

    private void rehashHandles() {
        Object[] oldKeys = idKeys;
        int[] oldVals = idVals;
        int newCap = oldKeys.length << 1;
        Object[] newKeys = new Object[newCap];
        int[] newVals = new int[newCap];
        int mask = newCap - 1;
        for (int i = 0; i < oldKeys.length; i++) {
            Object k = oldKeys[i];
            if (k != null) {
                int idx = identitySlot(k, mask);
                while (newKeys[idx] != null) {
                    idx = (idx + 1) & mask;
                }
                newKeys[idx] = k;
                newVals[idx] = oldVals[i];
            }
        }
        idKeys = newKeys;
        idVals = newVals;
    }

    private static int identitySlot(Object o, int mask) {
        int h = System.identityHashCode(o);
        return (h ^ (h >>> 16)) & mask;
    }

    /** Advances and returns a {@link UserdataHandle} for allocating a new Lua userdata for {@code id}. */
    UserdataHandle nextUserdataHandle(int id) {
        int next = ++handleGenerations[id];
        return new UserdataHandle(id, next);
    }

    /** What {@link FastInvoker} compiled for the JavaFunction behind {@code id}, or null. */
    Object compiledCall(int id) {
        Object[] calls = compiledCalls;
        return id >= 0 && id < calls.length ? calls[id] : null;
    }

    void keepCompiledCall(int id, Object call) {
        if (id >= compiledCalls.length) {
            compiledCalls = Arrays.copyOf(compiledCalls, idToObject.length);
        }
        compiledCalls[id] = call;
    }

    Object getHandle(int id) {
        return (id >= 0 && id < idCount) ? idToObject[id] : null;
    }

    void markHandleReleased(UserdataHandle handle) {
        int id = handle.id();
        if (id < idCount && handleGenerations[id] == handle.gen()) {
            pendingHandleReleases.add(new Finalized(handle, state.gcGen()));
        }
    }

    int liveHandleCount() {
        return liveHandles;
    }

    private void releaseHandle(UserdataHandle handle) {
        int id = handle.id();
        int gen = handle.gen();
        if (id >= idCount || handleGenerations[id] != gen) {
            return;
        }
        Object o = idToObject[id];
        if (o == null) {
            return;
        }
        handleGenerations[id] = gen + 1;
        removeHandleId(o, id);
        idToObject[id] = null;
        if (id < compiledCalls.length) {
            compiledCalls[id] = null;
        }
        if (handleFreeTop == handleFreeIds.length) {
            handleFreeIds = Arrays.copyOf(handleFreeIds, handleFreeIds.length * 2);
        }
        handleFreeIds[handleFreeTop++] = id;
    }

    // ---- Lua -> Java proxies (caller holds state.lock) ----

    /** O(1) zero-FFM lookup of an already-proxied Lua object by its native {@code pz_proxy - 1} id. */
    Object getProxy(int id) {
        if (id < 0 || id >= proxyByIdSize) {
            return null;
        }
        ProxyRef wr = proxyById[id];
        return wr != null ? wr.get() : null;
    }

    /** Wraps the Lua value at idx into its 1:1 Java proxy using native {@code pz_proxy}. Does not pop idx. */
    Object wrapAt(MemorySegment l, int idx) {
        int existing = LuaJit.pzGetProxyAt(l, idx);
        int id;
        int ref;
        if (existing > 0) {
            id = existing - 1;
            Object p = getProxy(id);
            if (p != null) {
                return p;
            }
            // Java proxy was collected while Lua object stayed alive: reuse id with a fresh ref
            ref = LuaJit.pzWrapAt(l, idx, id, true);
        } else {
            id = allocateProxyId();
            ref = LuaJit.pzWrapAt(l, idx, id, false);
            if (ref < 0) {
                // Unexpected existing id
                pushProxyFreeId(id);
                id = (-ref) - 1;
                Object p = getProxy(id);
                if (p != null) {
                    return p;
                }
                ref = LuaJit.pzWrapAt(l, idx, id, true);
            }
        }
        int type = LuaJit.type(l, idx);
        Object proxy = makeProxy(l, type, ref, id);
        proxyByIdSet(id, new ProxyRef(proxy, ref));
        registerCleanable(proxy, ref, id);
        return proxy;
    }

    /** Creates a new Lua table, registers 1:1 proxy identity in a single C call, and binds table. */
    void bindNewTable(MemorySegment l, KahluaTableImpl table) {
        int id = allocateProxyId();
        int ref = LuaJit.pzNewTableProxy(l, id);
        table.ref = ref;
        table.id = id;
        proxyByIdSet(id, new ProxyRef(table, ref));
        registerCleanable(table, ref, id);
    }

    /** Creates a new Lua table and returns its bound proxy in a single C call. */
    KahluaTableImpl createNewTableProxy(MemorySegment l) {
        int id = allocateProxyId();
        int ref = LuaJit.pzNewTableProxy(l, id);
        KahluaTableImpl table = new KahluaTableImpl(state, ref, id);
        proxyByIdSet(id, new ProxyRef(table, ref));
        registerCleanable(table, ref, id);
        return table;
    }

    int liveProxyCount() {
        int live = 0;
        for (int i = 0; i < proxyByIdSize; i++) {
            ProxyRef wr = proxyById[i];
            if (wr != null && wr.get() != null) {
                live++;
            }
        }
        return live;
    }

    boolean hasPendingReleases() {
        return !pendingHandleReleases.isEmpty() && state.gcGen() != checkedGen || !proxyReleaseQueue.isEmpty();
    }

    /** Releases every pending handle and collected proxy since the last drain. */
    int drainReleases(MemorySegment l) {
        return drainReleases(l, Integer.MAX_VALUE);
    }

    /** Releases the handles Lua can no longer reach and up to {@code maxProxies} collected proxies. */
    int drainReleases(MemorySegment l, int maxProxies) {
        int n = releaseUnreachable(l);

        if (maxProxies <= 0 || proxyReleaseQueue.isEmpty()) {
            return n;
        }

        int drainedProxies = 0;
        ReleasedProxy entry;
        while (drainedProxies < maxProxies && (entry = proxyReleaseQueue.poll()) != null) {
            int ref = entry.ref();
            int id = entry.id();
            ProxyRef current = id < proxyByIdSize ? proxyById[id] : null;
            if (current != null && current.ref == ref) {
                // Single critical C call clears obj->pz_proxy (if still matching id+1) and unrefs.
                LuaJit.pzUnrefProxy(l, ref, id);
                proxyById[id] = null;
                pushProxyFreeId(id);
            } else {
                LuaJit.unref(l, LUA_REGISTRYINDEX, ref);
            }
            drainedProxies++;
            n++;
        }
        return n;
    }

    /**
     * __gc is not the end of a userdata: a weak-keyed table keeps returning it until the next cycle, and a script
     * may keep it from there. Released once a later cycle has cleared it from the table of finalized userdata.
     * At most one look per cycle.
     */
    private int releaseUnreachable(MemorySegment l) {
        int now = state.gcGen();
        if (pendingHandleReleases.isEmpty() || now == checkedGen) {
            return 0;
        }
        checkedGen = now;
        BitSet reachable = state.bridge.deadIds(l);
        List<Finalized> keep = new ArrayList<>();
        int released = 0;
        for (Finalized f : pendingHandleReleases) {
            if (f.gen() == now || reachable.get(f.handle().id())) {
                keep.add(f);
            } else {
                releaseHandle(f.handle());
                released++;
            }
        }
        pendingHandleReleases = keep;
        return released;
    }

    private void registerCleanable(Object proxy, int ref, int id) {
        Queue<ReleasedProxy> queue = this.proxyReleaseQueue;
        CLEANER.register(proxy, () -> queue.add(new ReleasedProxy(ref, id)));
    }

    private int allocateProxyId() {
        if (proxyFreeTop > 0) {
            return proxyFreeIds[--proxyFreeTop];
        }
        return proxyCounter++;
    }

    private void pushProxyFreeId(int id) {
        if (proxyFreeTop == proxyFreeIds.length) {
            proxyFreeIds = Arrays.copyOf(proxyFreeIds, proxyFreeIds.length * 2);
        }
        proxyFreeIds[proxyFreeTop++] = id;
    }

    private void proxyByIdSet(int id, ProxyRef wr) {
        if (id >= proxyById.length) {
            int newCap = proxyById.length * 2;
            while (newCap <= id) {
                newCap *= 2;
            }
            proxyById = Arrays.copyOf(proxyById, newCap);
        }
        proxyById[id] = wr;
        if (id >= proxyByIdSize) {
            proxyByIdSize = id + 1;
        }
    }

    private Object makeProxy(MemorySegment l, int type, int ref, int id) {
        switch (type) {
            case LUA_TTABLE:
                return new KahluaTableImpl(state, ref, id);
            case LUA_TFUNCTION:
                return new LuaClosure(state, state.traces.prototypeFor(l, ref), ref, id);
            case LUA_TTHREAD:
                return new Coroutine(state, ref, id);
            default:
                throw new IllegalStateException("pz-luajit: cannot proxy lua type " + type);
        }
    }
}
