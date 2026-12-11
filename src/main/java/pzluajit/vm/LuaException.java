package pzluajit.vm;

/** A Lua error surfaced to Java. */
public class LuaException extends RuntimeException {
    public LuaException(String message) {
        super(message);
    }
}
