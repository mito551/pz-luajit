package pzluajit.vm;

import se.krka.kahlua.j2se.KahluaTableImpl;

import java.util.AbstractMap;
import java.util.Set;

/** Live AbstractMap view of the Lua table. Top-level so the swapped KahluaTableImpl
 *  carries no nestmates. */
public final class TableDelegate extends AbstractMap<Object, Object> {
    private final KahluaTableImpl t;

    public TableDelegate(KahluaTableImpl t) {
        this.t = t;
    }

    @Override
    public Set<Entry<Object, Object>> entrySet() {
        return t.entrySet();
    }

    @Override
    public Object get(Object key) {
        return t.rawget(key);
    }

    @Override
    public Object put(Object key, Object value) {
        Object old = t.rawget(key);
        t.rawset(key, value);
        return old;
    }

    @Override
    public Object remove(Object key) {
        Object old = t.rawget(key);
        t.rawset(key, null);
        return old;
    }

    @Override
    public void clear() {
        t.wipe();
    }

    @Override
    public boolean containsKey(Object key) {
        return t.rawget(key) != null;
    }

    @Override
    public int size() {
        return t.size();
    }

    @Override
    public boolean isEmpty() {
        return t.isEmpty();
    }
}
