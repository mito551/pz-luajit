package pzluajit.vm;

import se.krka.kahlua.integration.LuaCaller;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.KahluaTable;
import zombie.Lua.Event;
import zombie.debug.DebugOptions;

/**
 * Priority 4 Tier-B hook for {@code zombie.Lua.Event.trigger(KahluaTable, LuaCaller, Object[])}.
 * Dispatches all callbacks in a single native {@code pz_trigger_batch} FFM call when
 * {@code slowLuaEvents} is disabled and arguments are 0 or same-state Lua proxies.
 */
public final class EventFastPath {
    private EventFastPath() {
    }

    /** Returns {@code true} if the batch was dispatched, or {@code false} to run stock {@code Event.trigger}. */
    public static boolean tryTrigger(Event event, KahluaTable env, LuaCaller caller, Object[] params) {
        if (event == null || event.callbacks.isEmpty()) {
            return false;
        }
        if (!(env instanceof KahluaTableImpl t)) {
            return false;
        }
        try {
            if (DebugOptions.instance != null && DebugOptions.instance.checks.slowLuaEvents.getValue()) {
                return false;
            }
        } catch (Throwable ignored) {
            // Headless test without DebugOptions initialized.
        }
        return t.state.triggerBatch(event.callbacks, params);
    }
}
