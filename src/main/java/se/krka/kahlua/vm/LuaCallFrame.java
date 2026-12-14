package se.krka.kahlua.vm;

import pzluajit.ffi.LuaJit;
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
    private final int resultBase; // first result slot (just above the Boolean.TRUE upcall marker)
    public final int nArguments; // public like stock
    private final Platform platform;

    public LuaCallFrame(LuaState state, MemorySegment l, int argBase, int nArguments, Platform platform) {
        this.state = state;
        this.l = l;
        this.argBase = argBase;
        this.resultBase = argBase + nArguments + 1;
        this.localBase = argBase;
        this.nArguments = nArguments;
        this.platform = platform;
        this.coroutine = state != null && state.currentKahluaThread != null
                ? state.currentKahluaThread.currentCoroutine : null;
    }

    private String[] localNames;
    private Object[] localValues;

    /** Snapshot frame for stack traces: no argument window, locals from debug.getlocal. */
    public LuaCallFrame(LuaState state, LuaClosure closure, int pc, String[] localNames, Object[] localValues) {
        this.state = state;
        this.l = null;
        this.argBase = 0;
        this.resultBase = 0;
        this.localBase = 0;
        this.nArguments = 0;
        this.platform = null;
        this.closure = closure;
        this.pc = pc;
        this.localNames = localNames;
        this.localValues = localValues;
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

    /** Stock frames always carry the platform (Java functions build tables with it); the game has one. */
    public Platform getPlatform() {
        return platform != null ? platform : se.krka.kahlua.j2se.J2SEPlatform.getInstance();
    }

    public KahluaTable getEnvironment() {
        return environment;
    }

    // Debugger-mod surface (docs/consumed-kahlua-api.md)
    public int getLocalVarCount() {
        return localNames == null ? 0 : localNames.length;
    }

    public String getLocalVarName(int index) {
        if (localNames == null || index < 0 || index >= localNames.length) {
            return null;
        }
        return localNames[index];
    }

    public Object getLocalValue(int index) {
        if (localValues == null || index < 0 || index >= localValues.length) {
            return null;
        }
        return localValues[index];
    }

    public int getLocalVarStackIndex(int index) {
        return localBase + index;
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
    public KahluaThread getThread() {
        return state == null ? null : state.currentKahluaThread;
    }
    public int getTop() { return nArguments; }
    public void init() { }
    public boolean isLua() { return closure != null; }
    public int pushNil() { return push(null); }
    public void set(int index, Object value) {
        if (l == null || index < 0) {
            return;
        }
        int slot = resultBase + index;
        if (LuaJit.getTop(l) < slot) {
            LuaJit.setTop(l, slot);
        }
        Marshal.push(l, state, value);
        LuaJit.replace(l, slot);
    }

    public void setTop(int top) {
        if (l == null || top < 0) {
            return;
        }
        LuaJit.setTop(l, resultBase + top - 1);
    }
    public java.lang.StackTraceElement toStackTraceElement() {
        return closure == null ? null : closure.toStackTraceElement(pc);
    }

    public String toString2() {
        return closure == null ? null : closure.toString2(pc);
    }

    public String getFilename() {
        return closure == null || closure.prototype == null || closure.prototype.origin == null
                ? null : closure.prototype.origin.filename();
    }
}
