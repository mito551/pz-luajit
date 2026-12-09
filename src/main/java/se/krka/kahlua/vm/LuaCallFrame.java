package se.krka.kahlua.vm;

import pzluajit.vm.LuaState;
import pzluajit.vm.Marshal;

import java.lang.foreign.MemorySegment;

/**
 * Shadow of the stock Kahlua call frame, built over the dispatch upcall's
 * argument window: get(i) reads argument i, push appends results.
 */
public class LuaCallFrame {
    public static final String PZLUAJIT = "1";

    public Object closure;
    public int localBase;
    public int pc;

    private final LuaState state;
    private final MemorySegment l; // the thread the upcall runs on; may be a coroutine or the finalizer thread
    private final int argBase;
    private final int nArguments;
    private final Platform platform;

    public LuaCallFrame(LuaState state, MemorySegment l, int argBase, int nArguments, Platform platform) {
        this.state = state;
        this.l = l;
        this.argBase = argBase;
        this.localBase = argBase;
        this.nArguments = nArguments;
        this.platform = platform;
    }

    public Object get(int index) {
        if (index < 0 || index >= nArguments) {
            return null;
        }
        return Marshal.pop(l, state, argBase + index);
    }

    public int push(Object a) {
        Marshal.push(l, state, a);
        return 1;
    }

    public int push(Object a, Object b) {
        Marshal.push(l, state, a);
        Marshal.push(l, state, b);
        return 2;
    }

    public Platform getPlatform() {
        return platform;
    }
}
