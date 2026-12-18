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
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

import static pzluajit.ffi.LuaJit.LUA_REGISTRYINDEX;
import static pzluajit.ffi.LuaJit.LUA_TFUNCTION;
import static pzluajit.ffi.LuaJit.LUA_TNUMBER;
import static pzluajit.ffi.LuaJit.LUA_TTABLE;
import static pzluajit.ffi.LuaJit.LUA_TTHREAD;

/**
 * Bidirectional cross-heap identity for a single {@link LuaState}:
 * <ul>
 *   <li>Java -> Lua handles: Java objects and JavaFunctions mapped to opaque int ids,
 *       with deferred {@code __gc} release.</li>
 *   <li>Lua -> Java proxies: 1:1 {@link KahluaTableImpl}, {@link LuaClosure}, and
 *       {@link Coroutine} proxies tracked by Lua's weak-keyed {@code fwd} table, Java
 *       {@link WeakReference}s, and a {@link Cleaner} release queue.</li>
 * </ul>
 * All mutating methods expect {@link LuaState#lock} to be held by the caller.
 */
final class CrossHeapRegistry {
    private static final Cleaner CLEANER = Cleaner.create();

    private final LuaState state;

    // Java -> Lua handles
    private final Map<Object, Integer> objectToId = new IdentityHashMap<>();
    private final List<Object> idToObject = new ArrayList<>();
    private final List<Integer> handleGenerations = new ArrayList<>();
    private final List<Integer> handleFreeIds = new ArrayList<>();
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
    private final ArrayList<Integer> proxyFreeIds = new ArrayList<>();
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
        if (!handleFreeIds.isEmpty()) {
            id = handleFreeIds.remove(handleFreeIds.size() - 1);
            idToObject.set(id, o);
            handleGenerations.set(id, handleGenerations.get(id) + 1);
        } else {
            id = idToObject.size();
            idToObject.add(o);
            handleGenerations.add(1);
        }
        objectToId.put(o, id);
        return id;
    }

    /** Advances and returns a {@link UserdataHandle} for allocating a new Lua userdata for {@code id}. */
    UserdataHandle nextUserdataHandle(int id) {
        int next = handleGenerations.get(id) + 1;
        handleGenerations.set(id, next);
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
        if (id < handleGenerations.size() && handleGenerations.get(id) == handle.gen()) {
            pendingHandleReleases.add(handle);
        }
    }

    int liveHandleCount() {
        return objectToId.size();
    }

    private void releaseHandle(UserdataHandle handle) {
        int id = handle.id();
        int gen = handle.gen();
        if (id >= idToObject.size() || handleGenerations.get(id) != gen) {
            return;
        }
        Object o = idToObject.get(id);
        if (o == null) {
            return;
        }
        handleGenerations.set(id, gen + 1);
        Integer current = objectToId.get(o);
        if (current != null && current == id) {
            objectToId.remove(o);
        }
        idToObject.set(id, null);
        handleFreeIds.add(id);
    }

    // ---- Lua -> Java proxies (caller holds state.lock) ----

    /** Wraps the Lua value at idx into its 1:1 Java proxy. Does not pop idx. */
    Object wrapAt(MemorySegment l, int idx) {
        int base = LuaJit.getTop(l);
        try {
            LuaJit.pushValue(l, idx);                                 // [.., O]
            state.bridge.pushForwardTable(l);                         // [.., O, fwd]
            LuaJit.pushValue(l, -2);                                  // [.., O, fwd, O]
            LuaJit.rawGet(l, -2);                                     // [.., O, fwd, id?]
            int id;
            if (LuaJit.type(l, -1) == LUA_TNUMBER) {
                id = (int) LuaJit.toNumber(l, -1);
                LuaJit.setTop(l, base + 1);                           // [.., O]
                ProxyRef wr = proxyByIdGet(id);
                Object p = wr != null ? wr.get() : null;
                if (p != null) {
                    return p;
                }
                // proxy was collected while the Lua object stayed alive: reuse id
            } else {
                LuaJit.setTop(l, base + 1);                           // [.., O]
                id = allocateProxyId();
            }
            int type = LuaJit.type(l, -1);
            int ref = LuaJit.ref(l, LUA_REGISTRYINDEX);               // refs and pops O
            recordForward(l, ref, id);
            LuaJit.setTop(l, base);
            Object proxy = makeProxy(l, type, ref, id);
            proxyByIdSet(id, new ProxyRef(proxy, ref));
            registerCleanable(proxy, ref, id);
            return proxy;
        } finally {
            LuaJit.setTop(l, base);
        }
    }

    /** Creates a new Lua table, registers 1:1 proxy identity (including fwd[t] = id), and binds table. */
    void bindNewTable(MemorySegment l, KahluaTableImpl table) {
        int base = LuaJit.getTop(l);
        try {
            LuaJit.createTable(l, 0, 0);
            int ref = LuaJit.ref(l, LUA_REGISTRYINDEX);
            int id = allocateProxyId();
            recordForward(l, ref, id);
            table.ref = ref;
            table.id = id;
            proxyByIdSet(id, new ProxyRef(table, ref));
            registerCleanable(table, ref, id);
        } finally {
            LuaJit.setTop(l, base);
        }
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

        int base = LuaJit.getTop(l);
        try {
            int drainedProxies = 0;
            ReleasedProxy entry;
            while (drainedProxies < maxProxies && (entry = proxyReleaseQueue.poll()) != null) {
                int ref = entry.ref();
                int id = entry.id();
                ProxyRef current = id < proxyById.size() ? proxyById.get(id) : null;
                if (current != null && current.ref == ref) {
                    // Remove forwardProxyIds[O] before recycling id so a still-live Lua object
                    // cannot alias a future proxy that reuses this id.
                    LuaJit.pushRegistryRef(l, ref);
                    if (LuaJit.type(l, -1) != LuaJit.LUA_TNIL) {
                        state.bridge.pushForwardTable(l);
                        LuaJit.pushValue(l, -2);
                        LuaJit.pushNil(l);
                        LuaJit.rawSet(l, -3);
                    }
                    LuaJit.setTop(l, base);
                    proxyById.set(id, null);
                    proxyFreeIds.add(id);
                }
                LuaJit.unref(l, LUA_REGISTRYINDEX, ref);
                drainedProxies++;
                n++;
            }
        } finally {
            LuaJit.setTop(l, base);
        }
        return n;
    }

    private void recordForward(MemorySegment l, int ref, int id) {
        LuaJit.pushRegistryRef(l, ref);                               // [.., O]
        state.bridge.pushForwardTable(l);                             // [.., O, fwd]
        LuaJit.pushValue(l, -2);                                      // [.., O, fwd, O]
        LuaJit.pushNumber(l, (double) id);
        LuaJit.rawSet(l, -3);
    }

    private void registerCleanable(Object proxy, int ref, int id) {
        Queue<ReleasedProxy> queue = this.proxyReleaseQueue;
        CLEANER.register(proxy, () -> queue.add(new ReleasedProxy(ref, id)));
    }

    private int allocateProxyId() {
        if (!proxyFreeIds.isEmpty()) {
            return proxyFreeIds.remove(proxyFreeIds.size() - 1);
        }
        return proxyCounter++;
    }

    private ProxyRef proxyByIdGet(int id) {
        return id < proxyById.size() ? proxyById.get(id) : null;
    }

    private void proxyByIdSet(int id, ProxyRef wr) {
        padProxyList(id);
        proxyById.set(id, wr);
    }

    private void padProxyList(int id) {
        while (proxyById.size() <= id) {
            proxyById.add(null);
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
