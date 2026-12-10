package pzluajit.vm;

import se.krka.kahlua.vm.LuaCallFrame;

/**
 * Decoded result of a failed Lua call: Kahlua-formatted stack trace, innermost Lua frame
 * metadata, and any originating Java exception.
 */
public record LuaFailure(
        String message,
        String trace,
        String file,
        Integer line,
        LuaCallFrame topFrame,
        Throwable cause) {
}
