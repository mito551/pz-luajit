package se.krka.kahlua.vm;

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
        return isRoot() ? state.callFrameAt(state.callFrameCount() - 1) : null;
    }

    public se.krka.kahlua.vm.LuaCallFrame getCallFrame(int depth) {
        if (!isRoot()) {
            return null;
        }
        LuaCallFrame frame = state.callFrameAt(depth);
        if (frame != null) {
            int n = frame.getLocalVarCount();
            Object[] stack = new Object[n];
            for (int i = 0; i < n; i++) {
                stack[i] = frame.getLocalValue(i);
            }
            this.objectStack = stack;
        }
        return frame;
    }

    public int getCallframeTop() {
        return isRoot() ? state.callFrameCount() : 0;
    }

    public Object getObjectFromStack(int index) {
        return (objectStack != null && index >= 0 && index < objectStack.length)
                ? objectStack[index]
                : null;
    }
    public int getTop() {
        return objectStack != null ? objectStack.length : 0;
    }

    public LuaCallFrame[] getCallframeStack() { return isRoot() ? state.callFrames() : new LuaCallFrame[0]; }
    public String getCurrentStackTrace(int level, int count, int maxDepth) {
        return isRoot() ? state.currentStackTrace() : stackTrace;
    }
    public LuaCallFrame getParent(int depth) { return null; }
    public Coroutine getParent() { return null; }
    public String getStatus() {
        if (state == null || state.isClosed()) {
            return "dead";
        }
        return isRoot() ? "running" : "suspended";
    }
    public LuaCallFrame pushNewCallFrame(LuaClosure closure, JavaFunction javaFunction,
            int localBase, int top, int varargs, boolean canYield, boolean setLocalVars) {
        return null;
    }
    public void resume(Coroutine parent) { }
    public void yieldHelper(LuaCallFrame from, LuaCallFrame to, int nresults) { }
}
