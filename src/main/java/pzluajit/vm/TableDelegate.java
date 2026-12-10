package pzluajit.vm;

import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.KahluaTable;

import java.util.AbstractMap;
import java.util.Set;

/**
 * Live AbstractMap view of the Lua table. Top-level so the swapped KahluaTableImpl
 * carries no nestmates. Calls {@link LuaState}'s table ops directly so ZombieBuddy
 * patches on {@code KahluaTableImpl.rawget} (such as Viewpoint's {@code Patch_TableGet})
 * that read {@code table.delegate.get(key)} cannot infinitely recurse.
 */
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
        KahluaTable rw = t.getRewriteTable();
        return rw != null ? rw.rawget(key) : t.state.tableRawGet(t, key);
    }

    @Override
    public Object put(Object key, Object value) {
        Object old = get(key);
        KahluaTable rw = t.getRewriteTable();
        if (rw != null) {
            rw.rawset(key, value);
        } else {
            t.state.tableRawSet(t, key, value);
        }
        return old;
    }

    @Override
    public Object remove(Object key) {
        Object old = get(key);
        KahluaTable rw = t.getRewriteTable();
        if (rw != null) {
            rw.rawset(key, null);
        } else {
            t.state.tableRawSet(t, key, null);
        }
        return old;
    }

    @Override
    public void clear() {
        t.state.tableWipe(t);
    }

    @Override
    public boolean containsKey(Object key) {
        return get(key) != null;
    }

    @Override
    public int size() {
        return t.state.tableSize(t);
    }

    @Override
    public boolean isEmpty() {
        return t.state.tableIsEmpty(t);
    }
}
