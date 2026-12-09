package pzluajit.vm;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Java object <-> int handle id. Touched only under {@link LuaState#lock}. */
public final class Handles {
    private final Map<Object, Integer> objectToId = new IdentityHashMap<>();
    private final List<Object> idToObject = new ArrayList<>();
    private final List<Integer> freeIds = new ArrayList<>();
    private final List<Integer> pending = new ArrayList<>();

    /** Returns the current id of o, or a new one. Cancels a queued __gc release for a re-held handle. */
    public synchronized int put(Object o) {
        Integer existing = objectToId.get(o);
        if (existing != null) {
            pending.remove(existing);
            return existing;
        }
        int id;
        if (!freeIds.isEmpty()) {
            id = freeIds.remove(freeIds.size() - 1);
            idToObject.set(id, o);
        } else {
            id = idToObject.size();
            idToObject.add(o);
        }
        objectToId.put(o, id);
        return id;
    }

    public synchronized Object get(int id) {
        return idToObject.get(id);
    }

    /** Removes the id; removes the object-to-id entry only if it still maps to this id. */
    public synchronized void release(int id) {
        if (id < 0 || id >= idToObject.size()) {
            return;
        }
        Object o = idToObject.get(id);
        if (o == null) {
            return;
        }
        Integer current = objectToId.get(o);
        if (current != null && current == id) {
            objectToId.remove(o);
        }
        idToObject.set(id, null);
        freeIds.add(id);
    }

    /** Called from the __gc stub: queues the id, never inside the collector. */
    public synchronized void markReleased(int id) {
        pending.add(id);
    }

    /** Releases every queued id; returns how many were queued. */
    public synchronized int releasePending() {
        int n = pending.size();
        for (int i = 0; i < n; i++) {
            release(pending.get(i));
        }
        pending.clear();
        return n;
    }

    public synchronized int size() {
        return objectToId.size();
    }
}
