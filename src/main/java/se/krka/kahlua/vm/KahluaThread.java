package se.krka.kahlua.vm;

import java.io.PrintStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.HashMap;

import pzluajit.vm.LuaFailure;
import pzluajit.vm.LuaState;
import se.krka.kahlua.j2se.KahluaTableImpl;

/**
 * LuaJIT-backed shadow class for the Kahlua VM thread. The real interpreter lives
 * in LuaJIT; this class keeps the Kahlua API surface game code and stock classes
 * consume. Members not listed in src/test/resources/consumed-kahlua-api.md throw UOE.
 */
public class KahluaThread {

    public static final String PZLUAJIT = "1";

    public static LuaCallFrame lastCallFrame;
    public Coroutine currentCoroutine;
    public Thread debugOwnerThread;
    public boolean step;
    public boolean stepInto;
    public boolean reset;
    public String currentfile;
    public int currentLine;
    public int lastLine;
    public int lastCallFrameIdx;
    public final ArrayList<Entry> profileEntries = new ArrayList<>();
    public final HashMap<String, Entry> profileEntryMap = new HashMap<>();
    public static int errorCount;
    public static final ArrayList<String> m_errors_list = new ArrayList<>();

    public static class Entry {
        public String file;
        public double time;

        public Entry() {
        }
    }

    private final LuaState state;
    private final Platform platform;
    private final KahluaTable environment;
    private final PrintStream out;
    private StringBuilder currentError;

    public KahluaThread(Platform platform, KahluaTable environment) {
        this((PrintStream) null, platform, environment);
    }

    public KahluaThread(PrintStream out, Platform platform, KahluaTable environment) {
        this.out = (out != null) ? out : luaLog();
        this.platform = platform;
        this.environment = environment;
        this.state = ((KahluaTableImpl) environment).state;
        this.currentCoroutine = state.rootCoroutine();
        // stock stdlib (BaseLib print/pcall/...) resolves the thread via frame.getThread()
        state.currentKahluaThread = this;
    }

    public Coroutine getCurrentCoroutine() {
        return currentCoroutine;
    }

    public boolean isCurrent(String file, int line) {
        return currentLine == line;
    }

    public static boolean isLuaMainloop(StackTraceElement element) {
        if (element == null) {
            return false;
        }
        String cls = element.getClassName();
        String method = element.getMethodName();
        return (KahluaThread.class.getName().equals(cls) && "luaMainloop".equals(method))
                || ("pzluajit.vm.LuaBridge".equals(cls) && "upcallDispatch".equals(method));
    }

    public StringBuilder startErrorMessage() {
        currentError = new StringBuilder();
        currentError.append("-----\n");
        return currentError;
    }

    /** As stock: print the error (console.txt "ERROR: General"), keep the last 40 for the error UI. */
    public void flushErrorMessage() {
        if (currentError != null) {
            String msg = currentError.toString().stripTrailing();
            currentError = null;
            logAndRecordError(msg);
        }
    }

    private static void logAndRecordError(String msg) {
        try {
            zombie.debug.DebugType.General.error(msg);
        } catch (Throwable noGameLog) {   // unit tests without the game's logging
            System.err.println(msg);
        }
        while (m_errors_list.size() >= 40) {
            m_errors_list.remove(0);
        }
        m_errors_list.add(msg);
        errorCount++;
    }

    public void doStacktraceProper(LuaCallFrame callFrame) {
        doStacktraceProper();
    }

    public void doStacktraceProper() {
        LuaFailure f = state.lastFailure();
        if (currentError == null || f == null) {
            return;
        }
        if (f.message() != null && (f.trace() == null || !f.trace().contains(f.message()))) {
            currentError.append(f.message()).append('\n');
        }
        if (f.trace() != null) {
            currentError.append(f.trace());
        }
    }

    /** Sets currentfile/currentLine/lastCallFrame from the last failed call's trace. */
    private void recordErrorState() {
        LuaFailure f = state.lastFailure();
        if (f == null || f.topFrame() == null) {
            return;
        }
        if (f.file() != null) {
            currentfile = f.file();
        }
        if (f.line() != null) {
            currentLine = f.line();
        }
        lastCallFrame = f.topFrame();
    }

    public void debugException(Throwable t) {
        StringWriter sw = new StringWriter();
        t.printStackTrace(new PrintWriter(sw));
        logAndRecordError(sw.toString().stripTrailing());
    }

    protected Object getMetaOp(Object obj, String op) {
        Object mt = getmetatable(obj, true);
        if (mt == null) {
            return null;
        }
        return ((KahluaTable) mt).rawget(op);
    }

    public Object call(Object function, Object arg1, Object arg2, Object arg3) {
        return call(function, new Object[] {arg1, arg2, arg3});
    }

    public Object call(Object function, Object[] arguments) {
        Object[] r = state.pcall(function, arguments);
        if (r[0] == Boolean.FALSE) {
            throw new RuntimeException((String) r[1]);
        }
        return r.length > 1 ? r[1] : null;
    }

    public Object tableget(Object table, Object key) {
        try {
            return state.tables.get(table, key);
        } catch (RuntimeException e) {
            startErrorMessage();
            doStacktraceProper(lastCallFrame);
            flushErrorMessage();
            throw new RuntimeException("attempted index of " + key + " (" + table + ")");
        }
    }

    public void tableSet(Object table, Object key, Object value) {
        state.tables.set(table, key, value);
    }

    public void setmetatable(Object object, KahluaTable metatable) {
        KahluaUtil.luaAssert(object != null, "Can't set metatable for nil");
        if (object instanceof KahluaTable) {
            ((KahluaTable) object).setMetatable(metatable);
        } else {
            KahluaUtil.fail("Could not set metatable for object");
        }
    }

    public Object getmetatable(Object object, boolean strict) {
        if (object == null) {
            return null;
        }
        KahluaTable mt;
        if (object instanceof KahluaTable) {
            mt = ((KahluaTable) object).getMetatable();
        } else {
            mt = getClassMetatable(object.getClass());
        }
        if (!strict && mt != null) {
            Object r = mt.rawget("__metatable");
            if (r != null) {
                return r;
            }
        }
        return mt;
    }

    public KahluaTable getClassMetatable(Class<?> clazz) {
        return state.classMetatables.forClass(clazz);
    }

    public Object[] pcall(Object function, Object[] arguments) {
        return pcallCounted(function, arguments);
    }

    public Object[] pcall(Object function) {
        return pcallCounted(function, new Object[0]);
    }

    public void pcallvoid(Object function, Object[] arguments) {
        Object err = state.pcallVoid(function, arguments);
        if (err != null) countErrorMsg(function, err);
    }

    public void pcallvoid(Object function) {
        Object err = state.pcallVoid(function);
        if (err != null) countErrorMsg(function, err);
    }

    public void pcallvoid(Object function, Object arg1) {
        Object err = state.pcallVoid(function, arg1);
        if (err != null) countErrorMsg(function, err);
    }

    public void pcallvoid(Object function, Object arg1, Object arg2) {
        Object err = state.pcallVoid(function, arg1, arg2);
        if (err != null) countErrorMsg(function, err);
    }

    public void pcallvoid(Object function, Object arg1, Object arg2, Object arg3) {
        Object err = state.pcallVoid(function, arg1, arg2, arg3);
        if (err != null) countErrorMsg(function, err);
    }

    public Boolean pcallBoolean(Object function, Object arg1) {
        return unwrapPcallBoolean(function, state.pcallBooleanRaw(function, arg1));
    }

    public Boolean pcallBoolean(Object function, Object arg1, Object arg2) {
        return unwrapPcallBoolean(function, state.pcallBooleanRaw(function, arg1, arg2));
    }

    public Boolean pcallBoolean(Object function, Object arg1, Object arg2, Object arg3) {
        return unwrapPcallBoolean(function, state.pcallBooleanRaw(function, arg1, arg2, arg3));
    }

    public Boolean pcallBoolean(Object function, Object[] arguments) {
        return unwrapPcallBoolean(function, state.pcallBooleanRaw(function, arguments));
    }

    private Boolean unwrapPcallBoolean(Object function, Object r) {
        if (r == LuaState.PCALL_ERROR_MARKER) {
            LuaFailure f = state.lastFailure();
            countErrorMsg(function, f != null ? f.message() : null);
            return null;
        }
        return r instanceof Boolean b ? b : null;
    }

    private Object[] pcallCounted(Object function, Object[] arguments) {
        Object[] r = state.pcall(function, arguments);
        if (r[0] == Boolean.FALSE) {
            countErrorMsg(function, r.length > 1 ? r[1] : null);
        }
        return r;
    }

    public void reportLuaError(Object errMsg) {
        countErrorMsg(errMsg);
    }

    /** Stock fails a pcall of nil without logging it, and the game relies on that (LuaTimedActionNew.complete). */
    private void countErrorMsg(Object function, Object errMsg) {
        if (function != null) countErrorMsg(errMsg);
    }

    private void countErrorMsg(Object errMsg) {
        recordErrorState();
        startErrorMessage();
        LuaFailure f = state.lastFailure();
        if (errMsg != null && (f == null || f.message() == null)) {
            currentError.append(errMsg).append('\n');   // the pcall's own error value when no decoded failure carries it
        }
        doStacktraceProper();
        flushErrorMessage();
    }

    public int pcall(int unused) {
        throw new UnsupportedOperationException("pz-luajit: se.krka.kahlua.vm.KahluaThread.pcall:(I)I");
    }

    public int call(int unused) {
        throw new UnsupportedOperationException("pz-luajit: se.krka.kahlua.vm.KahluaThread.call:(I)I");
    }

    public KahluaTable getEnvironment() {
        return environment;
    }

    public PrintStream getOut() {
        return out;
    }

    /** As stock: Lua print() goes to the game's Lua log (console.txt "LOG  : Lua"). */
    private static PrintStream luaLog() {
        try {
            return zombie.debug.DebugType.Lua.getLogStream();
        } catch (Throwable noGameLog) {   // unit tests without the game's logging
            return System.out;
        }
    }

    public Platform getPlatform() {
        return platform;
    }

    public void breakpointToggle(String file, int line) {
    }

    public boolean hasBreakpoint(String file, int line) {
        return false;
    }

    public void toggleBreakOnChange(KahluaTable table, Object key) {
    }

    public void toggleBreakOnRead(KahluaTable table, Object key) {
    }

    public boolean hasDataBreakpoint(KahluaTable table, Object key) {
        return false;
    }

    public boolean hasReadDataBreakpoint(KahluaTable table, Object key) {
        return false;
    }

    protected void setLocalVarToStack(LuaCallFrame callFrame, int index) {
    }
}
