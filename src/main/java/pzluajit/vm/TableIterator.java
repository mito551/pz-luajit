package pzluajit.vm;

import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.KahluaTableIterator;
import se.krka.kahlua.vm.LuaCallFrame;

import java.util.Objects;

/** Snapshot-keys, live-values iterator over a Lua-backed table. Top-level so the
 *  swapped KahluaTableImpl carries no nestmates (the game jar's stock KahluaTableImpl$1
 *  would otherwise resolve with an incompatible shape). */
public final class TableIterator implements KahluaTableIterator {
    private final KahluaTableImpl t;
    private final Object[] keys;
    private Object curKey;
    private Object curValue;
    private int keyIndex;

    public TableIterator(KahluaTableImpl t, Object[] keys) {
        this.t = Objects.requireNonNull(t);
        this.keys = keys;
    }

    @Override
    public boolean advance() {
        if (keyIndex >= keys.length) {
            curKey = null;
            curValue = null;
            return false;
        }
        curKey = keys[keyIndex];
        curValue = t.delegate.get(curKey);
        keyIndex++;
        return true;
    }

    @Override
    public Object getKey() {
        return curKey;
    }

    @Override
    public Object getValue() {
        return curValue;
    }

    @Override
    public int call(LuaCallFrame frame, int n) {
        if (advance()) {
            return frame.push(getKey(), getValue());
        }
        return 0;
    }
}
