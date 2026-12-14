package pzluajit.vm;

/** A Lua error surfaced to Java, with the captured Kahlua-format trace when available. */
public class LuaException extends RuntimeException {
    public final String luaTrace;

    public LuaException(String message) {
        this(message, null);
    }

    public LuaException(String message, String luaTrace) {
        super(message);
        this.luaTrace = luaTrace;
    }
}
