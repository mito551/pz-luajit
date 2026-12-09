package se.krka.kahlua.vm;

import se.krka.kahlua.j2se.KahluaTableImpl;

/** Proxy for a Lua thread (coroutine) living in the native LuaJIT state. */
public class Coroutine {
    public static final String PZLUAJIT = "1";
    public final pzluajit.vm.LuaState state;
    /** registry reference of the Lua thread; invalid once the proxy is released. */
    public final int ref;
    /** proxy id in the state's proxy tables. */
    public final int id;

    public Coroutine(pzluajit.vm.LuaState state, int ref, int id) {
        this.state = state;
        this.ref = ref;
        this.id = id;
    }

    /** Root coroutine for KahluaThread.currentCoroutine: no separate Lua thread object. */
    Coroutine(pzluajit.vm.LuaState state) {
        this.state = state;
        this.ref = -1;
        this.id = -1;
    }

    /** Stock-shape ctors consumed by stock Kahlua classes; unbound (not a Lua thread). */
    public Coroutine() {
        this.state = null;
        this.ref = -1;
        this.id = -1;
    }

    public Coroutine(se.krka.kahlua.vm.Platform platform, KahluaTable environment) {
        this.state = null;
        this.ref = -1;
        this.id = -1;
    }

    public KahluaTable environment;
    public Object[] objectStack;
    public String stackTrace;

    // Consumed members (stack snapshots live on the root coroutine only).
    private boolean isRoot() {
        return state != null && ref == -1;
    }

    public se.krka.kahlua.vm.LuaCallFrame currentCallFrame() {
        if (!isRoot()) {
            return null;
        }
        return getCallFrame(state.snapshotTop() - 1);
    }

    public se.krka.kahlua.vm.LuaCallFrame getCallFrame(int depth) {
        if (!isRoot()) {
            return null;
        }
        KahluaTableImpl snap = state.snapshot(0, true);
        int top = snap.rawget("top") instanceof Double d ? (int) (double) d : 0;
        int idx = top - depth; // Kahlua index 0 = outermost = snapshot index top
        if (idx < 1 || idx > top) {
            return null;
        }
        return state.snapshotFrame(snap, idx);
    }

    public int getCallframeTop() {
        return isRoot() ? state.snapshotTop() : 0;
    }

    public Object getObjectFromStack(int index) { return null; }
    public int getTop() { return getCallframeTop(); }

    // Stock-consumed VM-internal members; minimal stubs until Task 9.
    public LuaCallFrame[] getCallframeStack() { return new LuaCallFrame[0]; }
    public String getCurrentStackTrace(int a, int b, int c) { return null; }
    public LuaCallFrame getParent(int depth) { return null; }
    public Coroutine getParent() { return null; }
    public String getStatus() { return null; }
    public LuaCallFrame pushNewCallFrame(LuaClosure closure, JavaFunction javaFunction,
            int localBase, int top, int varargs, boolean canYield, boolean setLocalVars) {
        return null;
    }
    public void resume(Coroutine parent) { }
    public void yieldHelper(LuaCallFrame from, LuaCallFrame to, int nresults) { }
}
