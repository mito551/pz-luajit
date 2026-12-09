package pzluajit.vm;

/** A Lua error surfaced to Java. {@link #luaTrace} is the Kahlua-format stack trace, or null. */
public class LuaException extends RuntimeException {
    public final String luaTrace;

    public LuaException(String message, String luaTrace) {
        super(message);
        this.luaTrace = luaTrace;
    }
}
