package pzluajit.vm;

import se.krka.kahlua.integration.LuaCaller;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.KahluaThread;
import se.krka.kahlua.vm.LuaClosure;
import zombie.GameProfiler;
import zombie.Lua.Event;
import zombie.Lua.LuaManager;
import zombie.core.logger.ExceptionLogger;
import zombie.debug.DebugOptions;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.util.ArrayList;

/**
 * Priority 4 &amp; Priority 2 Tier-B hooks for {@code zombie.Lua.Event}
 * ({@code trigger}/{@code Add}/{@code Remove}) and {@code LuaCaller} fast paths.
 *
 * <p>Dispatches {@code Event.trigger} in a single native {@code pz_trigger_batch} FFM call
 * when {@code slowLuaEvents} is disabled and {@code GameProfiler} is idle, supporting 0..8
 * primitive, proxy, or Java userdata arguments ({@code OnTick}, {@code OnPlayerUpdate},
 * {@code OnZombieUpdate}, etc.). Tracks mid-dispatch {@code Add}/{@code Remove} mutations
 * via an off-heap 4-byte generation counter and resumes cleanly in Java with exact vanilla
 * {@code if (!callbacks.contains(closure)) n--} semantics whenever a listener mutates the list.
 */
public final class EventFastPath {
    /** Off-heap 4-byte mutation generation counter read by {@code pz_trigger_batch} after each callback. */
    private static final MemorySegment EVENT_GEN = Arena.global().allocate(ValueLayout.JAVA_INT);

    private EventFastPath() {
    }

    /** Hook invoked by Tier-B at entry to {@code Event$Add.call} and {@code Event$Remove.call}. */
    public static void onCallbacksMutated() {
        int cur = EVENT_GEN.get(ValueLayout.JAVA_INT, 0L);
        EVENT_GEN.set(ValueLayout.JAVA_INT, 0L, cur + 1);
    }

    static MemorySegment eventGenSegment() {
        return EVENT_GEN;
    }

    static int currentEventGen() {
        return EVENT_GEN.get(ValueLayout.JAVA_INT, 0L);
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
        try {
            if (GameProfiler.isRunning()) {
                return false;
            }
        } catch (Throwable ignored) {
            // Headless test without GameProfiler initialized.
        }
        // Only bypass converter conversion for params when no custom JavaToLua converter overrides them.
        if (FastInvoker.hasCustomBaseJavaConverters()) {
            return false;
        }
        int resumeIdx = t.state.triggerBatch(event.callbacks, params, EVENT_GEN);
        if (resumeIdx == 0) {
            return true; // All callbacks completed cleanly in C!
        }
        if (resumeIdx < 0) {
            return false; // Unsupported arg shape or batch > 256: fall back to stock Event.trigger.
        }
        // Mid-dispatch Add/Remove mutation occurred: resume remaining callbacks at (resumeIdx - 1)
        // in Java with exact vanilla semantics.
        ArrayList<LuaClosure> callbacks = event.callbacks;
        int startN = resumeIdx - 1;
        KahluaThread thread = LuaManager.thread != null ? LuaManager.thread : t.state.currentKahluaThread;
        for (int n = startN; n < callbacks.size(); n++) {
            LuaClosure closure = callbacks.get(n);
            try {
                caller.protectedCallVoid(thread, closure, params);
            } catch (Exception ex) {
                try {
                    ExceptionLogger.logException(ex);
                } catch (Throwable ignored) {
                }
            }
            if (!callbacks.contains(closure)) {
                n--;
            }
        }
        return true;
    }

    // ---- Priority 2 (§3.2.2): LuaCaller converter-bypass fast paths ----

    /** Fast path for {@code LuaCaller.protectedCallVoid(KahluaThread, Object, Object)}. */
    public static boolean tryProtectedCallVoid1(KahluaThread thread, Object fn, Object arg) {
        if (thread == null || !isDirectLuaValue(arg)) {
            return false;
        }
        thread.pcallvoid(fn, arg);
        return true;
    }

    /** Fast path for {@code LuaCaller.pcallvoid(KahluaThread, Object, Object[])}. */
    public static boolean tryPcallVoidArray(KahluaThread thread, Object fn, Object[] args) {
        if (thread == null) {
            return false;
        }
        if (args != null) {
            for (int i = 0; i < args.length; i++) {
                if (!isDirectLuaValue(args[i])) {
                    return false;
                }
            }
        }
        thread.pcallvoid(fn, args);
        return true;
    }

    /** Fast path for {@code LuaCaller.protectedCallBoolean(KahluaThread, Object, Object)}. */
    public static boolean canSkipConvert(Object arg) {
        return isDirectLuaValue(arg);
    }

    private static boolean isDirectLuaValue(Object v) {
        if (v == null) {
            return true;
        }
        if (FastInvoker.hasCustomBaseJavaConverters()) {
            return false;
        }
        return v instanceof Double || v instanceof Boolean || v instanceof String || v instanceof KahluaTable;
    }
}
