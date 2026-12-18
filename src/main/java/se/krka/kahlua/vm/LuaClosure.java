package se.krka.kahlua.vm;

import pzluajit.vm.LuaState;

/** Proxy for a Lua function living in the native LuaJIT state. */
public final class LuaClosure {
    public static final String PZLUAJIT = "1";
    public final LuaState state;
    /** registry reference of the Lua function; invalid once the proxy is released. */
    public final int ref;
    /** proxy id in the state's proxy tables. */
    public final int id;
    public Prototype prototype;
    public String debugName;
    public UpValue[] upvalues = new UpValue[0];

    public LuaClosure(LuaState state, Prototype prototype, int ref, int id) {
        this.state = state;
        this.prototype = prototype;
        this.ref = ref;
        this.id = id;
    }

    /** Stock-shape ctor: unbound closure (no Lua-side function); not callable from Lua. */
    public LuaClosure(Prototype prototype, KahluaTable environment) {
        this.state = null;
        this.prototype = prototype;
        this.ref = -1;
        this.id = -1;
    }

    public KahluaTable env;

    // Stock-consumed members.
    public boolean isBuiltInFunction() { return false; }

    private int lineAt(int level) {
        int idx = Math.max(level - 1, 0);
        int[] lines = prototype.lines;
        return lines != null && idx < lines.length ? lines[idx] : 0;
    }

    public java.lang.StackTraceElement toStackTraceElement(int level) {
        String name = prototype.name != null ? prototype.name : "main chunk";
        ChunkOrigin o = prototype.origin != null ? prototype.origin : ChunkOrigin.NONE;
        String declaring = o.filename() != null ? o.filename() : (o.file() != null ? o.file() : "");
        return new java.lang.StackTraceElement(declaring, name, o.file(), lineAt(level));
    }

    public String toString2(int level) {
        int line = lineAt(level);
        ChunkOrigin o = prototype.origin != null ? prototype.origin : ChunkOrigin.NONE;
        return "function: " + (prototype.name != null ? prototype.name : "?") + " -- file: " + o.file() + " line # " + line;
    }
}
