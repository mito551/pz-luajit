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

    public LuaClosure closure;
    public JavaFunction javaFunction;
    public Coroutine coroutine;
    public int localBase;
    public int pc;
    public KahluaTable environment;

    private final LuaState state;
    private final MemorySegment l; // the thread the upcall runs on; may be a coroutine or the finalizer thread
    private final int argBase;
    public final int nArguments; // public like stock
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

    public KahluaTable getEnvironment() {
        return environment;
    }

    // Debugger-mod surface (docs/consumed-kahlua-api.md); finished in Task 9.
    public int getLocalVarCount() {
        return 0;
    }

    public String getLocalVarName(int index) {
        return null;
    }

    public int getLocalVarStackIndex(int index) {
        return -1;
    }

    public void clearFromIndex(int index) {
    }

    public void closeUpvalues(int index) {
    }

    public UpValue findUpvalue(int index) {
        return null;
    }

    public void pushVarargs(int from, int to) {
    }

    public void setPrototypeStacksize() {
    }

    public void stackClear(int from, int to) {
    }

    public void stackCopy(int from, int to, int len) {
    }

    // Stock-consumed members; minimal stubs until Task 9.
    public KahluaThread getThread() { return null; }
    public int getTop() { return nArguments; }
    public void init() { }
    public boolean isLua() { return false; }
    public int pushNil() { return 0; }
    public void set(int index, Object value) { }
    public void setTop(int top) { }
    public java.lang.StackTraceElement toStackTraceElement() { return null; }
    public String toString2() { return null; }
}
