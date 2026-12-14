package pzluajit.vm;

import pzluajit.agent.AgentLog;
import pzluajit.ffi.LuaJit;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.LuaCallFrame;
import se.krka.kahlua.vm.LuaClosure;

import java.lang.foreign.MemorySegment;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Owner of one native lua_State and single external seam for the Kahlua shadow adapters.
 * Every entry acquires {@link #lock} and restores the Lua stack top via {@link #enter()}.
 */
public final class LuaState implements AutoCloseable {
    private static final boolean THREADCHECK = Boolean.getBoolean("pzluajit.threadcheck");
    private static final long CROSS_STATE_WAIT_MS = 5_000;
    private static final Map<Long, LuaState> STATES = new ConcurrentHashMap<>();

    // Thread-local: the verifier thread creates its own environment concurrently with
    // test/game init; a shared CURRENT would hand one thread's table to another state.
    private static final ThreadLocal<LuaState> CURRENT = ThreadLocal.withInitial(() -> null);
    private static LuaState FALLBACK;
    // ponytail: last environment wins; per-thread-group routing if two game environments ever run at once
    private static volatile LuaState PRIMARY;

    public final ReentrantLock lock = new ReentrantLock();
    final CrossHeapRegistry registry = new CrossHeapRegistry(this);
    final LuaTraces traces = new LuaTraces(this);
    final LuaBridge bridge = new LuaBridge(this);

    private MemorySegment L;
    private boolean closed;
    /** Chunk name (without '@') to the ChunkOrigin it was loaded with (42.23 mod attribution). */
    private final ConcurrentHashMap<String, se.krka.kahlua.vm.ChunkOrigin> origins = new ConcurrentHashMap<>();
    private final Set<String> loggedThreads = ConcurrentHashMap.newKeySet();
    Throwable lastJavaThrowable;

    /** The KahluaThread using this state; stock stdlib resolves the thread via frame.getThread(). */
    public se.krka.kahlua.vm.KahluaThread currentKahluaThread;

    /** Scoped entry guard: checks open, logs threadcheck, acquires lock, and always restores Lua stack top. */
    final class LuaFrame implements AutoCloseable {
        final int base;

        LuaFrame(int base) {
            this.base = base;
        }

        @Override
        public void close() {
            try {
                if (!closed) {
                    LuaJit.setTop(L, base);
                }
            } finally {
                lock.unlock();
            }
        }
    }

    LuaFrame enter() {
        checkOpen();
        takeLock();
        acquire();
        try {
            checkOpen();
            return new LuaFrame(LuaJit.getTop(L));
        } catch (Throwable t) {
            lock.unlock();
            throw t;
        }
    }

    static LuaState stateForUpcall(MemorySegment l) {
        return STATES.get(LuaJit.upvalueStateAddress(l));
    }

    /** One shared state for early callers (game statistics) that run before any newEnvironment(). */
    public static synchronized LuaState sharedFallback() {
        if (FALLBACK == null) {
            FALLBACK = create();
        }
        CURRENT.set(FALLBACK);
        return FALLBACK;
    }

    static void bindCurrent(LuaState s) {
        CURRENT.set(s);
    }

    public static LuaState current() {
        return CURRENT.get();
    }

    /** Current thread's LuaState, lazily falling back to {@link #sharedFallback()} when unset. */
    public static LuaState currentOrFallback() {
        LuaState s = CURRENT.get();
        if (s == null || (s == FALLBACK && PRIMARY != null && !PRIMARY.closed)) {
            // Other game threads (world load) must build tables in the game's environment state,
            // not a private fallback, or the table can't be handed back into Lua.
            s = PRIMARY;
            if (s != null && !s.closed) {
                CURRENT.set(s);
                return s;
            }
            return sharedFallback();
        }
        return s;
    }

    /** Marks the state of the most recent newEnvironment() as the one threads without their own use. */
    public static void setPrimary(LuaState s) {
        PRIMARY = s;
    }

    public static LuaState create() {
        LuaState s = new LuaState();
        s.L = LuaJit.newState();
        if (s.L.address() == 0) {
            throw new OutOfMemoryError("pz-luajit: luaL_newstate returned null");
        }
        LuaJit.openLibs(s.L);
        STATES.put(s.L.address(), s);
        Stats.maybeStart();
        s.bridge.install();
        CURRENT.set(s);
        return s;
    }

    public boolean isClosed() {
        return closed;
    }

    public MemorySegment L() {
        checkOpen();
        return L;
    }

    public int liveHandleCount() {
        lock.lock();
        try {
            return registry.liveHandleCount();
        } finally {
            lock.unlock();
        }
    }

    public int liveProxyCount() {
        lock.lock();
        try {
            return registry.liveProxyCount();
        } finally {
            lock.unlock();
        }
    }

    // ---- Environment & bridge operations ----

    void rebuildEnvironment(KahluaTableImpl scratch) {
        bridge.rebuildEnvironment(scratch);
    }

    public Object tableGet(Object table, Object key) {
        return bridge.tableGet(table, key);
    }

    public void tableSet(Object table, Object key, Object value) {
        bridge.tableSet(table, key, value);
    }

    public KahluaTable classMetatableFor(Class<?> clazz) {
        return bridge.classMetatableFor(clazz);
    }

    // ---- Lua table operations ----

    /** New empty Lua table wrapped as its proxy. */
    public KahluaTableImpl newTable() {
        try (LuaFrame ignored = enter()) {
            LuaJit.createTable(L, 0, 0);
            return (KahluaTableImpl) registry.wrapAt(L, -1);
        }
    }

    /** The state's global table wrapped as its proxy. */
    public KahluaTableImpl globals() {
        try (LuaFrame ignored = enter()) {
            LuaJit.pushValue(L, LuaJit.LUA_GLOBALSINDEX);
            return (KahluaTableImpl) registry.wrapAt(L, -1);
        }
    }

    /** Allocates a Lua table for a Map-constructed KahluaTableImpl, registers 1:1 proxy identity, and copies entries. */
    public void initTableFromMap(KahluaTableImpl table, Map<Object, Object> m) {
        try (LuaFrame ignored = enter()) {
            registry.bindNewTable(L, table);
            if (m != null) {
                for (Map.Entry<Object, Object> e : m.entrySet()) {
                    tableRawSet(table, e.getKey(), e.getValue());
                }
            }
        }
    }

    public int tableSize(KahluaTableImpl table) {
        try (LuaFrame ignored = enter()) {
            LuaJit.rawGetI(L, LuaJit.LUA_REGISTRYINDEX, table.ref);
            int n = 0;
            LuaJit.pushNil(L);
            while (LuaJit.next(L, -2)) {
                n++;
                LuaJit.pop(L, 1);
            }
            return n;
        }
    }

    public boolean tableIsEmpty(KahluaTableImpl table) {
        try (LuaFrame ignored = enter()) {
            LuaJit.rawGetI(L, LuaJit.LUA_REGISTRYINDEX, table.ref);
            LuaJit.pushNil(L);
            return !LuaJit.next(L, -2);
        }
    }

    public void tableRawSet(KahluaTableImpl table, Object key, Object value) {
        if (key == null) throw new IllegalArgumentException("pz-luajit: nil key");
        if (key instanceof Double d && d.isNaN()) throw new IllegalArgumentException("pz-luajit: NaN key");
        try (LuaFrame ignored = enter()) {
            LuaJit.rawGetI(L, LuaJit.LUA_REGISTRYINDEX, table.ref);
            Marshal.push(L, this, key);
            Marshal.push(L, this, value);
            LuaJit.rawSet(L, -3);
            bridge.invalidateClassMetatablesIf(table);
        }
    }

    public Object tableRawGet(KahluaTableImpl table, Object key) {
        try (LuaFrame ignored = enter()) {
            LuaJit.rawGetI(L, LuaJit.LUA_REGISTRYINDEX, table.ref);
            Marshal.push(L, this, key);
            LuaJit.rawGet(L, -2);
            return Marshal.pop(L, this, -1);
        }
    }

    /** The table's real Lua metatable (Lua-side setmetatable included), or null. */
    public KahluaTable tableGetMetatable(KahluaTableImpl table) {
        try (LuaFrame ignored = enter()) {
            LuaJit.rawGetI(L, LuaJit.LUA_REGISTRYINDEX, table.ref);
            if (!LuaJit.getMetatable(L, -1)) return null;
            return (KahluaTable) Marshal.pop(L, this, -1);
        }
    }

    public void tableSetMetatable(KahluaTableImpl table, KahluaTable mt) {
        try (LuaFrame ignored = enter()) {
            LuaJit.rawGetI(L, LuaJit.LUA_REGISTRYINDEX, table.ref);
            if (mt == null) LuaJit.pushNil(L); else Marshal.push(L, this, mt);
            LuaJit.setMetatable(L, -2);
        }
    }

    public List<Object> tableKeySnapshot(KahluaTableImpl table) {
        try (LuaFrame ignored = enter()) {
            LuaJit.rawGetI(L, LuaJit.LUA_REGISTRYINDEX, table.ref);
            List<Object> keys = new ArrayList<>();
            LuaJit.pushNil(L);
            while (LuaJit.next(L, -2)) {
                keys.add(Marshal.pop(L, this, -2));
                LuaJit.pop(L, 1);
            }
            return keys;
        }
    }

    public void tableWipe(KahluaTableImpl table) {
        try (LuaFrame ignored = enter()) {
            for (Object k : tableKeySnapshot(table)) {
                tableRawSet(table, k, null);
            }
        }
    }

    // ---- Execution & traces ----

    /** Protected call returning Kahlua's shape: {true, results...} or {false, message, luaTrace, cause}. */
    public Object[] pcall(Object fn, Object... args) {
        if (args == null) {
            args = new Object[0]; // stock LuaCaller passes null varargs for no-arg calls
        }
        try (LuaFrame f = enter()) {
            lastJavaThrowable = null;
            bridge.pushErrcap(L);
            Marshal.push(L, this, fn);
            for (Object a : args) {
                Marshal.push(L, this, a);
            }
            int status = LuaJit.pcall(L, args.length, LuaJit.LUA_MULTRET, f.base + 1);
            if (status != LuaJit.LUA_OK) {
                Object errObj = Marshal.pop(L, this, f.base + 2);
                LuaFailure failure = traces.captureError(errObj, lastJavaThrowable);
                return new Object[]{Boolean.FALSE, failure.message(), failure.trace(), failure.cause()};
            }
            int n = LuaJit.getTop(L) - (f.base + 1);
            Object[] out = new Object[n + 1];
            out[0] = Boolean.TRUE;
            for (int i = 0; i < n; i++) {
                out[i + 1] = Marshal.pop(L, this, f.base + 2 + i);
            }
            return out;
        }
    }

    public LuaFailure lastFailure() {
        return traces.lastFailure();
    }

    public int callFrameCount() {
        checkOpen();
        return traces.frameCount();
    }

    public LuaCallFrame[] callFrames() {
        checkOpen();
        return traces.allFrames();
    }

    public LuaCallFrame callFrameAt(int kahluaDepth) {
        checkOpen();
        return traces.frameAt(kahluaDepth);
    }

    public Object[] doString(String chunkName, byte[] src) throws LuaException {
        try (LuaFrame f = enter()) {
            int n = runChunk(f, chunkName, src);
            Object[] out = new Object[n];
            for (int i = 0; i < n; i++) {
                out[i] = Marshal.pop(L, this, f.base + 2 + i);
            }
            return out;
        }
    }

    public byte[][] doStringRaw(String chunkName, byte[] src) throws LuaException {
        try (LuaFrame f = enter()) {
            int n = runChunk(f, chunkName, src);
            byte[][] results = new byte[n][];
            for (int i = 0; i < n; i++) {
                results[i] = LuaJit.toLStringBytes(L, f.base + 2 + i);
            }
            return results;
        }
    }

    /** Loads and runs src under errcap; returns the result count (results start at f.base + 2). */
    private int runChunk(LuaFrame f, String chunkName, byte[] src) {
        lastJavaThrowable = null;
        bridge.pushErrcap(L);
        int status = LuaJit.loadBuffer(L, src, "@" + chunkName);
        if (status == LuaJit.LUA_OK) {
            status = LuaJit.pcall(L, 0, LuaJit.LUA_MULTRET, f.base + 1);
        }
        if (status != LuaJit.LUA_OK) {
            Object errObj = Marshal.pop(L, this, f.base + 2);
            throw new LuaException(traces.captureError(errObj, lastJavaThrowable).message());
        }
        return LuaJit.getTop(L) - (f.base + 1);
    }

    /** Origin registered for a chunk name, or null. */
    public se.krka.kahlua.vm.ChunkOrigin originOf(String chunkName) {
        return chunkName == null ? null : origins.get(chunkName);
    }

    /**
     * Registers origin under the chunk name and returns the name to load with. Short names
     * collide across mods, so a different origin on a taken name falls back to its full path
     * or a disambiguated key; omitted chunk names (e.g. Lua {@code loadstring(src)}) still
     * carry the caller's origin.
     */
    private String registerOrigin(String chunkName, se.krka.kahlua.vm.ChunkOrigin origin) {
        if (origin == null || origin.equals(se.krka.kahlua.vm.ChunkOrigin.NONE)) {
            return chunkName;
        }
        String key = chunkName;
        if (key == null) {
            key = origin.filename() != null ? origin.filename()
                    : (origin.file() != null ? origin.file() : "stdin");
        }
        se.krka.kahlua.vm.ChunkOrigin prev = origins.putIfAbsent(key, origin);
        if (prev == null || prev.equals(origin)) {
            return key;
        }
        String alt = origin.filename();
        if (alt != null && !alt.equals(key)) {
            se.krka.kahlua.vm.ChunkOrigin prevAlt = origins.putIfAbsent(alt, origin);
            if (prevAlt == null || prevAlt.equals(origin)) {
                return alt;
            }
        }
        String prefix = origin.modId() != null ? origin.modId() + ":" : "";
        for (int n = 1; ; n++) {
            String unique = prefix + key + "#" + n;
            se.krka.kahlua.vm.ChunkOrigin existing = origins.putIfAbsent(unique, origin);
            if (existing == null || existing.equals(origin)) {
                return unique;
            }
        }
    }

    public LuaClosure loadAndWrap(byte[] src, String chunkName, KahluaTable env,
            se.krka.kahlua.vm.ChunkOrigin origin) {
        return loadAndWrap(src, registerOrigin(chunkName, origin), env);
    }

    /** Loads a chunk with lua_setfenv onto env and returns the proxy closure. */
    public LuaClosure loadAndWrap(byte[] src, String chunkName, KahluaTable env) {
        if (src.length > 0 && src[0] == 0x1B) {
            throw new RuntimeException("bytecode not supported");
        }
        try (LuaFrame f = enter()) {
            String name = "@" + chunkName;
            byte[] current = src;
            for (int attempt = 0; attempt < 3; attempt++) {
                int r = LuaJit.loadBuffer(L, current, name);
                if (r == LuaJit.LUA_OK) {
                    Marshal.push(L, this, env);
                    LuaJit.setFenv(L, -2);
                    return (LuaClosure) registry.wrapAt(L, -1);
                }
                String message = LuaJit.toUtf8String(L, -1);
                if (message == null) {
                    message = "pz-luajit: load error";
                }
                LuaJit.setTop(L, f.base);
                // D14/D15: stock Kahlua accepts Java-style float suffixes (0.0f) and
                // Lua 5.1 unknown string escapes (\., \T). Sanitize on demand and retry.
                String text = new String(current, StandardCharsets.UTF_8);
                String sanitized = text;
                if (message.contains("malformed number")) {
                    sanitized = text.replaceAll("(?<=\\d)[fF]\\b", "");
                } else if (message.contains("invalid escape sequence")) {
                    sanitized = stripUnknownLuaEscapes(text);
                }
                if (sanitized.equals(text)) {
                    throw new LuaException(message);
                }
                current = sanitized.getBytes(StandardCharsets.UTF_8);
            }
            throw new LuaException("pz-luajit: load error");
        }
    }

    /**
     * Lua 5.1 / Kahlua silently drops the backslash on unknown escape sequences inside
     * quoted strings (e.g. {@code '\.'} -> {@code '.'}, {@code "\T"} -> {@code "T"}),
     * whereas LuaJIT 2.1 enforces Lua 5.2 strict escape validation.
     * Leaves comments, long strings {@code [[...]]}, and valid LuaJIT escapes untouched.
     */
    static String stripUnknownLuaEscapes(String src) {
        int len = src.length();
        StringBuilder out = new StringBuilder(len);
        int i = 0;
        while (i < len) {
            char c = src.charAt(i);
            // Comments: --[=[...]=] or --...\n
            if (c == '-' && i + 1 < len && src.charAt(i + 1) == '-') {
                int lb = longBracketLevel(src, i + 2);
                if (lb >= 0) {
                    int end = skipLongBracket(src, i + 2, lb);
                    out.append(src, i, end);
                    i = end;
                } else {
                    int nl = src.indexOf('\n', i + 2);
                    int end = nl < 0 ? len : nl + 1;
                    out.append(src, i, end);
                    i = end;
                }
                continue;
            }
            // Long strings: [=[...]=]
            if (c == '[') {
                int lb = longBracketLevel(src, i);
                if (lb >= 0) {
                    int end = skipLongBracket(src, i, lb);
                    out.append(src, i, end);
                    i = end;
                    continue;
                }
            }
            // Short quoted strings: '...' or "..."
            if (c == '"' || c == '\'') {
                char quote = c;
                out.append(quote);
                i++;
                while (i < len) {
                    char sc = src.charAt(i);
                    if (sc == quote) {
                        out.append(sc);
                        i++;
                        break;
                    }
                    if (sc == '\n' || sc == '\r') {
                        out.append(sc);
                        i++;
                        break;
                    }
                    if (sc == '\\' && i + 1 < len) {
                        char next = src.charAt(i + 1);
                        if (isValidLuaJitEscape(src, i + 1, next)) {
                            out.append('\\').append(next);
                            i += 2;
                        } else {
                            // Lua 5.1 drops the unknown backslash and emits the character verbatim
                            out.append(next);
                            i += 2;
                        }
                        continue;
                    }
                    out.append(sc);
                    i++;
                }
                continue;
            }
            out.append(c);
            i++;
        }
        return out.toString();
    }

    private static boolean isValidLuaJitEscape(String s, int nextIdx, char next) {
        return switch (next) {
            case 'a', 'b', 'f', 'n', 'r', 't', 'v', '\\', '"', '\'', 'z', '\n', '\r' -> true;
            case '0', '1', '2', '3', '4', '5', '6', '7', '8', '9' -> true;
            case 'x' -> nextIdx + 2 < s.length()
                    && isHex(s.charAt(nextIdx + 1)) && isHex(s.charAt(nextIdx + 2));
            case 'u' -> nextIdx + 1 < s.length() && s.charAt(nextIdx + 1) == '{';
            default -> false;
        };
    }

    private static boolean isHex(char c) {
        return (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
    }

    private static int longBracketLevel(String s, int pos) {
        if (pos >= s.length() || s.charAt(pos) != '[') {
            return -1;
        }
        int p = pos + 1;
        while (p < s.length() && s.charAt(p) == '=') {
            p++;
        }
        return (p < s.length() && s.charAt(p) == '[') ? (p - pos - 1) : -1;
    }

    private static int skipLongBracket(String s, int pos, int level) {
        int i = pos + level + 2; // past [===[
        int len = s.length();
        while (i < len) {
            if (s.charAt(i) == ']') {
                int p = i + 1;
                int eq = 0;
                while (eq < level && p < len && s.charAt(p) == '=') {
                    eq++;
                    p++;
                }
                if (eq == level && p < len && s.charAt(p) == ']') {
                    return p + 1;
                }
            }
            i++;
        }
        return len;
    }

    public void setGlobal(String name, Object v) {
        try (LuaFrame ignored = enter()) {
            Marshal.push(L, this, v);
            LuaJit.setField(L, LuaJit.LUA_GLOBALSINDEX, name);
        }
    }

    /** Releases every handle whose userdata ran __gc and every dead proxy since the last drain. */
    public int drainReleases() {
        try (LuaFrame ignored = enter()) {
            return registry.drainReleases(L);
        }
    }

    public void close() {
        lock.lock();
        try {
            if (!closed) {
                closed = true;
                STATES.remove(L.address());
                LuaJit.close(L);
            }
        } finally {
            lock.unlock();
        }
    }

    /**
     * Locks this state. A thread already holding another state's lock (a table crossing between
     * states) waits at most CROSS_STATE_WAIT_MS and then throws: two threads crossing in opposite
     * directions get a Lua error instead of a frozen game.
     * ponytail: a fixed wait; a lock holder legitimately busier than that also gets the error.
     */
    private void acquire() {
        if (lock.isHeldByCurrentThread() || !holdsOtherState()) {
            lock.lock();
            return;
        }
        try {
            if (lock.tryLock(CROSS_STATE_WAIT_MS, TimeUnit.MILLISECONDS)) {
                return;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        throw new IllegalStateException("pz-luajit: timed out reaching a table of another Lua state"
                + " (another thread holds that state and may be waiting on this one)");
    }

    private boolean holdsOtherState() {
        for (LuaState o : STATES.values()) {
            if (o != this && o.lock.isHeldByCurrentThread()) {
                return true;
            }
        }
        return false;
    }

    private void takeLock() {
        if (THREADCHECK && loggedThreads.add(Thread.currentThread().getName())) {
            logThreadCheck();
        }
    }

    private void logThreadCheck() {
        StringBuilder sb = new StringBuilder("pz-luajit: thread takes Lua lock: ").append(Thread.currentThread());
        for (StackTraceElement e : Thread.currentThread().getStackTrace()) {
            sb.append("\n\tat ").append(e);
        }
        AgentLog.log(sb.toString());
    }

    private void checkOpen() {
        if (closed) {
            throw new IllegalStateException("pz-luajit: state closed");
        }
    }
}
