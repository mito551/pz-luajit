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
 * ({@code trigger} and the tracked {@code callbacks} list) and {@code LuaCaller} fast paths.
 *
 * <p>Dispatches {@code Event.trigger} in a single native {@code pz_trigger_batch} FFM call
 * when {@code slowLuaEvents} is disabled and {@code GameProfiler} is idle, supporting 0..8
 * primitive, proxy, or Java userdata arguments ({@code OnTick}, {@code OnPlayerUpdate},
 * {@code OnZombieUpdate}, etc.). Tracks every mid-dispatch {@code callbacks} mutation
 * ({@link TrackedCallbacks}) via an off-heap 4-byte generation counter and resumes cleanly in Java with exact vanilla
 * {@code if (!callbacks.contains(closure)) n--} semantics whenever a listener mutates the list.
 */
public final class EventFastPath {
    /** Off-heap 4-byte mutation generation counter read by {@code pz_trigger_batch} after each callback. */
    private static final MemorySegment EVENT_GEN = Arena.global().allocate(ValueLayout.JAVA_INT);

    private EventFastPath() {
    }

    static void onCallbacksMutated() {
        int cur = EVENT_GEN.get(ValueLayout.JAVA_INT, 0L);
        EVENT_GEN.set(ValueLayout.JAVA_INT, 0L, cur + 1);
    }

    /**
     * Tier-B hook in {@code Event.<init>}: swaps the {@code callbacks} list for a {@link TrackedCallbacks}
     * before the field store, so every mutation (Lua {@code Add}/{@code Remove},
     * {@code LuaEventManager} clears, Java/ZombieBuddy mods) bumps the generation read by the batch.
     */
    public static ArrayList<LuaClosure> trackCallbacks(ArrayList<LuaClosure> list) {
        return list instanceof TrackedCallbacks ? list : new TrackedCallbacks(list);
    }

    /**
     * {@code Event.callbacks} list that bumps the mutation generation on every change. Still an
     * {@link ArrayList}, so the public field's binary contract is unchanged.
     * ponytail: {@code subList(...).set/removeIf/replaceAll} write ArrayList internals directly and are
     * not seen; wrap {@code subList} too if a mod ever mutates callbacks that way mid-dispatch.
     */
    public static final class TrackedCallbacks extends ArrayList<LuaClosure> {
        TrackedCallbacks(java.util.Collection<LuaClosure> initial) {
            super(initial);
        }

        @Override public boolean add(LuaClosure e) { onCallbacksMutated(); return super.add(e); }
        @Override public void add(int i, LuaClosure e) { onCallbacksMutated(); super.add(i, e); }
        @Override public boolean addAll(java.util.Collection<? extends LuaClosure> c) { onCallbacksMutated(); return super.addAll(c); }
        @Override public boolean addAll(int i, java.util.Collection<? extends LuaClosure> c) { onCallbacksMutated(); return super.addAll(i, c); }
        @Override public void addFirst(LuaClosure e) { onCallbacksMutated(); super.addFirst(e); }
        @Override public void addLast(LuaClosure e) { onCallbacksMutated(); super.addLast(e); }
        @Override public LuaClosure set(int i, LuaClosure e) { onCallbacksMutated(); return super.set(i, e); }
        @Override public LuaClosure remove(int i) { onCallbacksMutated(); return super.remove(i); }
        @Override public boolean remove(Object o) { onCallbacksMutated(); return super.remove(o); }
        @Override public LuaClosure removeFirst() { onCallbacksMutated(); return super.removeFirst(); }
        @Override public LuaClosure removeLast() { onCallbacksMutated(); return super.removeLast(); }
        @Override public boolean removeAll(java.util.Collection<?> c) { onCallbacksMutated(); return super.removeAll(c); }
        @Override public boolean retainAll(java.util.Collection<?> c) { onCallbacksMutated(); return super.retainAll(c); }
        @Override public boolean removeIf(java.util.function.Predicate<? super LuaClosure> f) { onCallbacksMutated(); return super.removeIf(f); }
        @Override protected void removeRange(int from, int to) { onCallbacksMutated(); super.removeRange(from, to); }
        @Override public void replaceAll(java.util.function.UnaryOperator<LuaClosure> op) { onCallbacksMutated(); super.replaceAll(op); }
        @Override public void sort(java.util.Comparator<? super LuaClosure> c) { onCallbacksMutated(); super.sort(c); }
        @Override public void clear() { onCallbacksMutated(); super.clear(); }
    }

    /** Returns {@code true} if the batch was dispatched, or {@code false} to run stock {@code Event.trigger}. */
    public static boolean tryTrigger(Event event, KahluaTable env, LuaCaller caller, Object[] params) {
        // Untracked lists can't report mid-dispatch mutation: let stock Event.trigger run.
        if (event == null || !(event.callbacks instanceof TrackedCallbacks) || event.callbacks.isEmpty()) {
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

    // ---- Priority 2 (§3.4): LuaCaller converter-bypass fast paths ----

    /** Sentinel: the value needs {@code KahluaConverterManager} (or the hook must fall back to stock). */
    public static final Object FALLBACK = new Object();

    /** Fast path for {@code LuaCaller.protectedCallVoid(KahluaThread, Object, Object)}. */
    public static boolean tryProtectedCallVoid1(KahluaThread thread, Object fn, Object arg) {
        Object a = thread == null ? FALLBACK : toLuaDirect(arg);
        if (a == FALLBACK) {
            return false;
        }
        thread.pcallvoid(fn, a);
        return true;
    }

    /** Fast path for {@code LuaCaller.protectedCallBoolean(KahluaThread, Object, Object)}; {@link #FALLBACK} to run stock. */
    public static Object tryProtectedCallBoolean1(KahluaThread thread, Object fn, Object arg) {
        Object a = thread == null ? FALLBACK : toLuaDirect(arg);
        return a == FALLBACK ? FALLBACK : thread.pcallBoolean(fn, a);
    }

    /** Fast path for {@code LuaCaller.pcallvoid(KahluaThread, Object, Object[])} (converts {@code args} in place, like stock). */
    public static boolean tryPcallVoidArray(KahluaThread thread, Object fn, Object[] args) {
        if (thread == null) {
            return false;
        }
        if (args != null) {
            for (Object a : args) {
                if (toLuaDirect(a) == FALLBACK) {
                    return false;
                }
            }
            for (int i = 0; i < args.length; i++) {
                args[i] = toLuaDirect(args[i]);
            }
        }
        thread.pcallvoid(fn, args);
        return true;
    }

    /**
     * What stock {@code KahluaConverterManager.fromJavaToLua} returns with only PZ's stock converters
     * installed, without the per-class HashMap walk: registered boxed numbers and {@code Character}
     * become {@code Double}; arrays (table conversion) and any custom converter return {@link #FALLBACK};
     * every other value passes through unchanged (the stock Object converter is identity for non-arrays).
     */
    static Object toLuaDirect(Object v) {
        if (v == null) {
            return null;
        }
        if (FastInvoker.hasCustomBaseJavaConverters()) {
            return FALLBACK;
        }
        Class<?> c = v.getClass();
        if (c == Float.class || c == Integer.class || c == Long.class || c == Short.class || c == Byte.class) {
            return ((Number) v).doubleValue();
        }
        if (c == Character.class) {
            return (double) (Character) v;
        }
        return c.isArray() ? FALLBACK : v;
    }
}
