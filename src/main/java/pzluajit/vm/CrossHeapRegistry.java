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
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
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

    // Java -> Lua handles (primitive arrays for zero Integer boxing on generation/freelist)
    private final Map<Object, Integer> objectToId = new IdentityHashMap<>();
    private final List<Object> idToObject = new ArrayList<>();
    private int[] handleGenerations = new int[256];
    private int[] handleFreeIds = new int[64];
    private int handleFreeTop;
    private final List<UserdataHandle> pendingHandleReleases = new ArrayList<>();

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
    private final ArrayList<ProxyRef> proxyById = new ArrayList<>();
    private final Queue<ReleasedProxy> proxyReleaseQueue = new ConcurrentLinkedQueue<>();

    CrossHeapRegistry(LuaState state) {
        this.state = state;
    }

    // ---- Java -> Lua handles (caller holds state.lock) ----

    int putHandle(Object o) {
        Integer existing = objectToId.get(o);
        if (existing != null) {
            return existing;
        }
        int id;
        if (handleFreeTop > 0) {
            id = handleFreeIds[--handleFreeTop];
            idToObject.set(id, o);
            handleGenerations[id]++;
        } else {
            id = idToObject.size();
            idToObject.add(o);
            if (id >= handleGenerations.length) {
                handleGenerations = Arrays.copyOf(handleGenerations, handleGenerations.length * 2);
            }
            handleGenerations[id] = 1;
        }
        objectToId.put(o, id);
        return id;
    }

    /** Advances and returns a {@link UserdataHandle} for allocating a new Lua userdata for {@code id}. */
    UserdataHandle nextUserdataHandle(int id) {
        int next = ++handleGenerations[id];
        return new UserdataHandle(id, next);
    }

    Object getHandle(int id) {
        if (id < 0 || id >= idToObject.size()) {
            return null;
        }
        return idToObject.get(id);
    }

    void markHandleReleased(UserdataHandle handle) {
        int id = handle.id();
        if (id < idToObject.size() && handleGenerations[id] == handle.gen()) {
            pendingHandleReleases.add(handle);
        }
    }

    int liveHandleCount() {
        return objectToId.size();
    }

    private void releaseHandle(UserdataHandle handle) {
        int id = handle.id();
        int gen = handle.gen();
        if (id >= idToObject.size() || handleGenerations[id] != gen) {
            return;
        }
        Object o = idToObject.get(id);
        if (o == null) {
            return;
        }
        handleGenerations[id] = gen + 1;
        Integer current = objectToId.get(o);
        if (current != null && current == id) {
            objectToId.remove(o);
        }
        idToObject.set(id, null);
        if (handleFreeTop == handleFreeIds.length) {
            handleFreeIds = Arrays.copyOf(handleFreeIds, handleFreeIds.length * 2);
        }
        handleFreeIds[handleFreeTop++] = id;
    }

    // ---- Lua -> Java proxies (caller holds state.lock) ----

    /** O(1) zero-FFM lookup of an already-proxied Lua object by its native {@code pz_proxy - 1} id. */
    Object getProxy(int id) {
        if (id < 0 || id >= proxyById.size()) {
            return null;
        }
        ProxyRef wr = proxyById.get(id);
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
        for (int i = 0; i < proxyById.size(); i++) {
            ProxyRef wr = proxyById.get(i);
            if (wr != null && wr.get() != null) {
                live++;
            }
        }
        return live;
    }

    boolean hasPendingReleases() {
        return !pendingHandleReleases.isEmpty() || !proxyReleaseQueue.isEmpty();
    }

    /** Releases every pending handle and collected proxy since the last drain. */
    int drainReleases(MemorySegment l) {
        return drainReleases(l, Integer.MAX_VALUE);
    }

    /** Releases all pending handles (pure Java) and up to {@code maxProxies} collected proxies. */
    int drainReleases(MemorySegment l, int maxProxies) {
        int n = pendingHandleReleases.size();
        if (n > 0) {
            for (int i = 0; i < n; i++) {
                releaseHandle(pendingHandleReleases.get(i));
            }
            pendingHandleReleases.clear();
        }

        if (maxProxies <= 0 || proxyReleaseQueue.isEmpty()) {
            return n;
        }

        int drainedProxies = 0;
        ReleasedProxy entry;
        while (drainedProxies < maxProxies && (entry = proxyReleaseQueue.poll()) != null) {
            int ref = entry.ref();
            int id = entry.id();
            ProxyRef current = id < proxyById.size() ? proxyById.get(id) : null;
            if (current != null && current.ref == ref) {
                // Single critical C call clears obj->pz_proxy (if still matching id+1) and unrefs.
                LuaJit.pzUnrefProxy(l, ref, id);
                proxyById.set(id, null);
                pushProxyFreeId(id);
            } else {
                LuaJit.unref(l, LUA_REGISTRYINDEX, ref);
            }
            drainedProxies++;
            n++;
        }
        return n;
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
        while (proxyById.size() <= id) {
            proxyById.add(null);
        }
        proxyById.set(id, wr);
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
