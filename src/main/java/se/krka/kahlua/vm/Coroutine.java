package se.krka.kahlua.vm;

/** Proxy for a Lua thread (coroutine) living in the native LuaJIT state. */
public class Coroutine {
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

    // Consumed members, implemented in Task 9.
    public Object currentCallFrame() { return null; }
    public Object getCallFrame(int depth) { return null; }
    public int getCallframeTop() { return 0; }
    public Object getObjectFromStack(int index) { return null; }
    public int getTop() { return 0; }
}
