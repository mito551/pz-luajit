package se.krka.kahlua.vm;

/** Proxy for a Lua function living in the native LuaJIT state. */
public final class LuaClosure {
    public final pzluajit.vm.LuaState state;
    /** registry reference of the Lua function; invalid once the proxy is released. */
    public final int ref;
    /** proxy id in the state's proxy tables. */
    public final int id;
    public Prototype prototype;

    public LuaClosure(pzluajit.vm.LuaState state, Prototype prototype, int ref, int id) {
        this.state = state;
        this.prototype = prototype;
        this.ref = ref;
        this.id = id;
    }
}
