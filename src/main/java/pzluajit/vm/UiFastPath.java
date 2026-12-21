package pzluajit.vm;

import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.KahluaTable;

/**
 * Priority 6 Tier-B hooks for {@code zombie.ui.UIElement} ({@code prerender}/{@code render}/{@code update})
 * and {@code zombie.Lua.LuaBackendClass} ({@code callVoid(String)}).
 * Collapses double {@code tableget} + {@code LuaClosure} proxy wrapping + {@code pcallvoid}
 * into a single native {@code pz_call_method_void} / {@code pz_call_raw_method_void} FFM call.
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
        if (!(table instanceof KahluaTableImpl t) || t.getRewriteTable() != null || key == null) {
            return false;
        }
        return t.state.callTableMethodVoid(t, key, t, true);
    }

    /**
     * Fast path for {@code LuaBackendClass.callVoid(String)}.
     * Uses exact {@code rawget} metatable-chain semantics ({@code pz_call_raw_method_void}),
     * respecting {@code reloadReplace} and falling back cleanly on non-{@link KahluaTableImpl} tables.
     */
    public static boolean tryCallBackendVoid(KahluaTable typeTable, String func, KahluaTable selfTable) {
        if (!(typeTable instanceof KahluaTableImpl tt) || !(selfTable instanceof KahluaTableImpl st)
                || tt.state != st.state || tt.getRewriteTable() != null || st.getRewriteTable() != null
                || func == null) {
            return false;
        }
        return tt.state.callRawMethodVoid(tt, func, st);
    }
}
