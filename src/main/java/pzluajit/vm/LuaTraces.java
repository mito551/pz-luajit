package pzluajit.vm;

import pzluajit.ffi.LuaJit;
import se.krka.kahlua.vm.ChunkOrigin;
import se.krka.kahlua.vm.Coroutine;
import se.krka.kahlua.vm.JavaFunction;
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

    /** Number of live frames (Lua, Java, and C) on the coroutine's call stack. */
    int frameCount(Coroutine co) {
        KahluaTable snap = snapshot(co, 0, false);
        if (snap == null) {
            return 0;
        }
        return snap.rawget("top") instanceof Double d ? d.intValue() : 0;
    }

    /** Live snapshot frame at Kahlua depth (0 = outermost, frameCount()-1 = innermost; negative counts from top). */
    LuaCallFrame frameAt(Coroutine co, int kahluaDepth) {
        KahluaTable snap = snapshot(co, 0, true);
        if (snap == null) {
            return null;
        }
        int top = snap.rawget("top") instanceof Double d ? d.intValue() : 0;
        int depth = kahluaDepth < 0 ? kahluaDepth + top : kahluaDepth;
        int idx = top - depth;
        if (idx < 1 || idx > top) {
            return null;
        }
        return snapshotFrame(snap, idx);
    }

    /** All live frames, outermost first (index 0), as Coroutine.getCallframeStack expects. */
    LuaCallFrame[] allFrames(Coroutine co) {
        KahluaTable snap = snapshot(co, 0, false);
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

    /**
     * Formats the coroutine's call stack in Kahlua "at <name>:<line>" format, honouring stock
     * {@code Coroutine.getCurrentStackTrace(level, count, maxDepth)} bounds: walks from
     * {@code top - 1 - level} down to {@code maxDepth}, emitting at most {@code count} frames.
     */
    String currentStackTrace(Coroutine co, int level, int count, int maxDepth) {
        if (level < 0) {
            level = 0;
        }
        if (count < 0) {
            count = 0;
        }
        KahluaTable snap = snapshot(co, 0, false);
        if (snap == null) {
            return "";
        }
        int top = snap.rawget("top") instanceof Double d ? d.intValue() : 0;
        int maxSnap = top - maxDepth;
        StringBuilder sb = new StringBuilder();
        int emitted = 0;
        for (int idx = 1 + level; idx <= maxSnap && emitted < count; idx++, emitted++) {
            Object v = snap.rawget(idx);
            if (!(v instanceof KahluaTable t)) {
                break;
            }
            formatFrame(sb, t);
        }
        return sb.toString();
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
    String formatTrace(KahluaTable frames) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= frames.size(); i++) {
            Object v = frames.rawget(i);
            if (!(v instanceof KahluaTable t)) {
                break;
            }
            formatFrame(sb, t);
        }
        return sb.toString();
    }

    private void formatFrame(StringBuilder sb, KahluaTable t) {
        Object what = t.rawget("what");
        sb.append("at ");
        if ("J".equals(what)) {
            JavaFunction jf = javaFunctionOf(t);
            sb.append(jf != null ? jf.toString() : "Java function");
        } else if ("C".equals(what)) {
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

    private KahluaTable snapshot(Coroutine co, int maxn, boolean keepLocals) {
        Object r = state.bridge.snapshot(co, maxn, keepLocals);
        return r instanceof KahluaTable t ? t : null;
    }

    private LuaCallFrame snapshotFrame(KahluaTable frames, int i) {
        Object v = frames.rawget(i);
        if (!(v instanceof KahluaTable t)) {
            return null;
        }
        Object what = t.rawget("what");
        if ("J".equals(what)) {
            JavaFunction jf = javaFunctionOf(t);
            return new LuaCallFrame(state, jf != null ? jf : namedJavaFunction("Java function"));
        }
        if ("C".equals(what)) {
            Object nm = t.rawget("name");
            String label = nm instanceof String s && !s.isEmpty() ? s : "C function";
            return new LuaCallFrame(state, namedJavaFunction(label));
        }
        Object func = t.rawget("func");
        LuaClosure closure = func instanceof LuaClosure ? snapshotClosure(t) : null;
        String[] names = arrayOfStrings(t.rawget("lnames"));
        Object[] values = arrayOfValues(t.rawget("lvalues"), names.length);
        return new LuaCallFrame(state, closure, 1, names, values);
    }

    private JavaFunction javaFunctionOf(KahluaTable t) {
        Object rawId = t.rawget("jfid");
        if (!(rawId instanceof Double d)) {
            return null;
        }
        int id = d.intValue();
        Object h = id >= 0 ? state.registry.getHandle(id) : null;
        return h instanceof JavaFunction jf ? jf : null;
    }

    private static JavaFunction namedJavaFunction(String name) {
        return new JavaFunction() {
            @Override
            public int call(LuaCallFrame callFrame, int nArguments) {
                return 0;
            }

            @Override
            public String toString() {
                return name;
            }
        };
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
        // Single-element lines array with pc = 1 satisfies both lines[pc - 1] (toStackTraceElement,
        // toString2, LuaManager.describe) and GlobalObject.getLineNumber's clamped lines[pc].
        Object lineObj = t.rawget("line");
        int line = lineObj instanceof Double d && d.intValue() > 0 ? d.intValue() : 0;
        p.lines = new int[]{ line };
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

    private static Object[] arrayOfValues(Object v, int length) {
        Object[] out = new Object[length];
        if (!(v instanceof KahluaTable t)) {
            return out;
        }
        for (int i = 0; i < length; i++) {
            out[i] = t.rawget(i + 1);
        }
        return out;
    }
}
