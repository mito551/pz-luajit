package pzluajit.vm;

import pzluajit.ffi.LuaJit;
import se.krka.kahlua.vm.ChunkOrigin;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.LuaCallFrame;
import se.krka.kahlua.vm.LuaClosure;
import se.krka.kahlua.vm.Prototype;

import java.lang.foreign.MemorySegment;

import static pzluajit.ffi.LuaJit.LUA_OK;
import static pzluajit.ffi.LuaJit.LUA_REGISTRYINDEX;

/**
 * Sole Java reader of {@code bridge.lua}'s {@code errcap}, {@code snapshot}, and {@code protofn}
 * debug-metadata tables. Owns Kahlua stack-trace formatting, frame-depth inversion, synthetic
 * snapshot frames, and last-failure state.
 */
final class LuaTraces {
    private final LuaState state;
    private LuaFailure lastFailure;

    LuaTraces(LuaState state) {
        this.state = state;
    }

    LuaFailure lastFailure() {
        return lastFailure;
    }

    /** Decodes a failed pcall/doString/doStringRaw error value and records lastFailure when frames exist. */
    LuaFailure captureError(Object errObj, Throwable cause) {
        if (errObj instanceof KahluaTable frames) {
            LuaCallFrame topFrame = snapshotFrame(frames, 1);
            String trace = formatTrace(frames);
            String message = extractMessage(frames);
            String file = null;
            Integer line = null;
            Object first = frames.rawget(1);
            if (first instanceof KahluaTable t && !"C".equals(t.rawget("what"))) {
                Object shortSrc = t.rawget("short");
                if (shortSrc instanceof String s) {
                    file = stripAt(s);
                }
                if (t.rawget("line") instanceof Double d) {
                    line = (int) (double) d;
                }
            }
            LuaFailure failure = new LuaFailure(message, trace, file, line, topFrame, cause);
            this.lastFailure = failure;
            return failure;
        }
        String message = errObj instanceof String s ? s : String.valueOf(errObj);
        return new LuaFailure(message, null, null, null, null, cause);
    }

    /** Number of live Lua frames on the current call stack. */
    int frameCount() {
        KahluaTable snap = snapshot(0, false);
        if (snap == null) {
            return 0;
        }
        return snap.rawget("top") instanceof Double d ? d.intValue() : 0;
    }

    /** Live snapshot frame at Kahlua depth (0 = outermost, frameCount()-1 = innermost). */
    LuaCallFrame frameAt(int kahluaDepth) {
        KahluaTable snap = snapshot(0, true);
        if (snap == null) {
            return null;
        }
        int top = snap.rawget("top") instanceof Double d ? (int) (double) d : 0;
        int idx = top - kahluaDepth;
        if (idx < 1 || idx > top) {
            return null;
        }
        return snapshotFrame(snap, idx);
    }

    /** All live Lua frames, outermost first (index 0), as Coroutine.getCallframeStack expects. */
    LuaCallFrame[] allFrames() {
        KahluaTable snap = snapshot(0, false);
        if (snap == null) {
            return new LuaCallFrame[0];
        }
        int top = snap.rawget("top") instanceof Double d ? d.intValue() : 0;
        LuaCallFrame[] out = new LuaCallFrame[top];
        for (int depth = 0; depth < top; depth++) {
            out[depth] = snapshotFrame(snap, top - depth);
        }
        return out;
    }

    /** Formats the live Lua call stack in Kahlua "at <name>:<line>" format. */
    String currentStackTrace() {
        KahluaTable snap = snapshot(0, false);
        return snap != null ? formatTrace(snap) : "";
    }

    /** Populates a stock-shape Prototype via bridge.lua's protofn (debug.getinfo "Su"). Caller holds lock. */
    Prototype prototypeFor(MemorySegment l, int closureRef) {
        int base = LuaJit.getTop(l);
        try {
            state.bridge.pushProtofn(l);
            LuaJit.rawGetI(l, LUA_REGISTRYINDEX, closureRef);
            int status = LuaJit.pcall(l, 1, 3, 0);
            if (status != LUA_OK) {
                String msg = LuaJit.toUtf8String(l, -1);
                throw new IllegalStateException("pz-luajit: protofn failed: " + (msg != null ? msg : "?"));
            }
            String srcStr = LuaJit.toUtf8String(l, -3);
            String filename = stripAt(srcStr != null ? srcStr : "");
            int linedefined = (int) LuaJit.toNumber(l, -2);
            int numParams = (int) LuaJit.toNumber(l, -1);
            ChunkOrigin origin = state.originOf(filename);
            if (origin == null) {
                String file = filename;
                int slash = filename.lastIndexOf('/');
                if (slash >= 0) {
                    file = filename.substring(slash + 1);
                }
                origin = new ChunkOrigin(file, filename, null);
            }
            return new Prototype(filename, origin, new int[]{linedefined}, numParams);
        } finally {
            LuaJit.setTop(l, base);
        }
    }

    /** Kahlua line-format trace: "at <name>:<line>" per frame, innermost first. */
    static String formatTrace(KahluaTable frames) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= frames.size(); i++) {
            Object v = frames.rawget(i);
            if (!(v instanceof KahluaTable t)) {
                break;
            }
            Object what = t.rawget("what");
            sb.append("at ");
            if ("C".equals(what)) {
                Object name = t.rawget("name");
                sb.append(name instanceof String s && !s.isEmpty() ? s : "C function");
            } else {
                Object name = t.rawget("name");
                Object shortSrc = t.rawget("short");
                String file = shortSrc instanceof String s ? stripAt(s) : "?";
                Object line = t.rawget("line");
                int lineNum = line instanceof Double d ? d.intValue() : 0;
                if (name instanceof String s && !s.isEmpty()) {
                    sb.append(s).append(':').append(lineNum);
                } else {
                    sb.append(file).append(':').append(lineNum);
                }
            }
            sb.append('\n');
        }
        return sb.toString();
    }

    static String stripAt(String src) {
        return src != null && src.startsWith("@") ? src.substring(1) : src;
    }

    private String extractMessage(KahluaTable frames) {
        Object msgObj = frames.rawget("msg");
        if (msgObj instanceof String s) {
            return s;
        }
        return state.bridge.toLuaString(msgObj);
    }

    private KahluaTable snapshot(int maxn, boolean keepLocals) {
        Object r = state.bridge.snapshot(maxn, keepLocals);
        return r instanceof KahluaTable t ? t : null;
    }

    private LuaCallFrame snapshotFrame(KahluaTable frames, int i) {
        Object v = frames.rawget(i);
        if (!(v instanceof KahluaTable t)) {
            return null;
        }
        if ("C".equals(t.rawget("what"))) {
            return null;
        }
        Object func = t.rawget("func");
        LuaClosure closure = func instanceof LuaClosure ? snapshotClosure(t) : null;
        String[] names = arrayOfStrings(t.rawget("lnames"));
        Object[] values = arrayOfValues(t.rawget("lvalues"));
        Object pcv = t.rawget("pc");
        int pc = pcv instanceof Double d ? (int) (double) d : 0;
        return new LuaCallFrame(state, closure, pc, names, values);
    }

    private LuaClosure snapshotClosure(KahluaTable t) {
        Prototype p = new Prototype();
        Object src = t.rawget("src");
        String filename = src instanceof String s ? stripAt(s) : null;
        ChunkOrigin origin = state.originOf(filename);
        if (origin == null) {
            // stack-trace prototypes keep the full path: toStackTraceElement uses file as fileName
            origin = new ChunkOrigin(filename, filename, null);
        }
        p.origin = origin;
        Object name = t.rawget("name");
        p.name = name instanceof String s && !s.isEmpty() ? s : filename;
        p.lines = intArrayOf(t.rawget("lines"));
        p.numParams = 0;
        p.locvars = new String[0];
        p.prototypes = new Prototype[0];
        return new LuaClosure(p, null);
    }

    private static Object[] tableElements(Object v) {
        if (!(v instanceof KahluaTable t)) {
            return new Object[0];
        }
        int n = t.size();
        Object[] out = new Object[n];
        for (int i = 0; i < n; i++) {
            out[i] = t.rawget(i + 1);
        }
        return out;
    }

    private static String[] arrayOfStrings(Object v) {
        Object[] elems = tableElements(v);
        String[] out = new String[elems.length];
        for (int i = 0; i < elems.length; i++) {
            out[i] = elems[i] instanceof String s ? s : String.valueOf(elems[i]);
        }
        return out;
    }

    private static Object[] arrayOfValues(Object v) {
        return tableElements(v);
    }

    private static int[] intArrayOf(Object v) {
        Object[] elems = tableElements(v);
        int[] out = new int[elems.length];
        for (int i = 0; i < elems.length; i++) {
            out[i] = elems[i] instanceof Double d ? d.intValue() : 0;
        }
        return out;
    }
}
