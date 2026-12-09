package pzluajit;

import se.krka.kahlua.j2se.J2SEPlatform;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.KahluaTable;
import java.util.IdentityHashMap;
import se.krka.kahlua.vm.KahluaTableIterator;

/** Walks a fresh game environment and prints one row per name/member for docs/lib-diff.md. */
public final class LibRows {
    public static void main(String[] args) {
        J2SEPlatform p = new J2SEPlatform();
        KahluaTableImpl env = (KahluaTableImpl) p.newEnvironment();
        walk("", env, new IdentityHashMap<>());
    }
    static void walk(String prefix, KahluaTableImpl t, IdentityHashMap<Object,Boolean> visited) {
        if (visited.put(t, Boolean.TRUE) != null) return;
        KahluaTableIterator it = t.iterator();
        if (it == null) return;
        while (it.advance()) {
            Object k = it.getKey();
            Object v = it.getValue();
            if (!(k instanceof String s)) continue;
            String row = prefix.isEmpty() ? s : prefix + "." + s;
            if (v instanceof KahluaTableImpl sub) { System.out.println(row + "\ttable"); walk(row, sub, visited); }
            else System.out.println(row + "\t" + (v == null ? "nil" : v.getClass().getSimpleName()));
        }
    }
}
