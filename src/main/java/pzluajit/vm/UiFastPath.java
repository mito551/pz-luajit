package pzluajit.vm;

import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.KahluaTable;

/**
 * Priority 6 Tier-B hooks for {@code zombie.ui.UIElement} ({@code prerender}/{@code render}/{@code update})
 * and {@code zombie.Lua.LuaBackendClass} ({@code callVoid(String)}).
 * Collapses double {@code tableget} + {@code LuaClosure} proxy wrapping + {@code pcallvoid}
 * into a single native {@code pz_call_method_void} FFM call.
 */
public final class UiFastPath {
    private UiFastPath() {
    }

    /**
     * Fast path for {@code UIElement.render()} ({@code "prerender"}/{@code "render"}) and
     * {@code UIElement.update()} ({@code "update"}).
     * Returns {@code true} if handled (method absent or invoked), {@code false} to fall back to stock bytecode.
     */
    public static boolean tryCallUiMethod(KahluaTable table, String key) {
        if (!(table instanceof KahluaTableImpl t) || key == null) {
            return false;
        }
        return t.state.callTableMethodVoid(t, key, t, true);
    }

    /**
     * Fast path for {@code LuaBackendClass.callVoid(String)}.
     * Returns {@code true} if handled, {@code false} to fall back to stock {@code typeTable.rawget(func)}.
     */
    public static boolean tryCallBackendVoid(KahluaTable typeTable, String func, KahluaTable selfTable) {
        if (!(typeTable instanceof KahluaTableImpl tt) || !(selfTable instanceof KahluaTableImpl st)
                || tt.state != st.state || func == null) {
            return false;
        }
        return tt.state.callTableMethodVoid(tt, func, st, false);
    }
}
