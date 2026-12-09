package pzluajit.vm;

import pzluajit.ffi.LuaJit;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

/** Owner of one native lua_State. Every entry takes {@link #lock}; one thread at a time. */
public final class LuaState implements AutoCloseable {
    private static final boolean THREADCHECK = Boolean.getBoolean("pzluajit.threadcheck");

    public final ReentrantLock lock = new ReentrantLock();
    private MemorySegment L;
    private boolean closed;
    private final Set<String> loggedThreads = ConcurrentHashMap.newKeySet();

    public static LuaState create() {
        LuaState s = new LuaState();
        s.L = LuaJit.callPtr(LuaJit.luaL_newstate);
        if (s.L.address() == 0) {
            throw new OutOfMemoryError("pz-luajit: luaL_newstate returned null");
        }
        LuaJit.callVoid(LuaJit.luaL_openlibs, s.L);
        return s;
    }

    public MemorySegment L() {
        checkOpen();
        return L;
    }

    public byte[][] doStringRaw(String chunkName, byte[] src) throws LuaException {
        checkOpen();
        takeLock();
        lock.lock();
        try {
            try (Arena arena = Arena.ofConfined()) {
                MemorySegment name = cstr(arena, ("@" + chunkName).getBytes(StandardCharsets.UTF_8));
                MemorySegment source = cstr(arena, src);
                int status = LuaJit.callInt(LuaJit.luaL_loadbuffer, L, source, (long) src.length, name);
                if (status != LuaJit.LUA_OK) {
                    throw errorFromStack(arena, null);
                }
                status = LuaJit.callInt(LuaJit.lua_pcall, L, 0, LuaJit.LUA_MULTRET, 0);
                if (status != LuaJit.LUA_OK) {
                    throw errorFromStack(arena, null);
                }
                int top = LuaJit.callInt(LuaJit.lua_gettop, L);
                byte[][] results = new byte[top][];
                for (int i = 1; i <= top; i++) {
                    results[i - 1] = tolstringBytes(arena, i);
                }
                return results;
            } finally {
                settop(0);
            }
        } finally {
            lock.unlock();
        }
    }

    public void close() {
        lock.lock();
        try {
            if (!closed) {
                closed = true;
                LuaJit.callVoid(LuaJit.lua_close, L);
            }
        } finally {
            lock.unlock();
        }
    }

    private void takeLock() {
        if (THREADCHECK && loggedThreads.add(Thread.currentThread().getName())) {
            logThreadCheck();
        }
    }

    private void logThreadCheck() {
        try {
            Path dir = Path.of(System.getProperty("user.home"), "Zomboid");
            Files.createDirectories(dir);
            StringBuilder sb = new StringBuilder("pz-luajit: thread takes Lua lock: ").append(Thread.currentThread()).append('\n');
            for (StackTraceElement e : Thread.currentThread().getStackTrace()) {
                sb.append("\tat ").append(e).append('\n');
            }
            Files.writeString(dir.resolve("pz-luajit.log"), sb.toString(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception e) {
            // logging must never break Lua calls
        }
    }

    private void checkOpen() {
        if (closed) {
            throw new IllegalStateException("pz-luajit: state closed");
        }
    }

    private LuaException errorFromStack(Arena arena, String luaTrace) {
        byte[] msg = tolstringBytes(arena, -1);
        String message = msg != null ? new String(msg, StandardCharsets.UTF_8) : "pz-luajit: error value is not a string";
        return new LuaException(message, luaTrace);
    }

    /** Reads the value at idx as Lua string bytes; null if it is not a string or number. Converts numbers in place. */
    private byte[] tolstringBytes(Arena arena, int idx) {
        MemorySegment sizePtr = arena.allocate(ValueLayout.JAVA_LONG);
        MemorySegment p = LuaJit.callPtr(LuaJit.lua_tolstring, L, idx, sizePtr);
        if (p.address() == 0) {
            return null;
        }
        long size = sizePtr.get(ValueLayout.JAVA_LONG, 0);
        return p.reinterpret(size, arena, null).toArray(ValueLayout.JAVA_BYTE);
    }

    private void settop(int n) {
        LuaJit.callVoid(LuaJit.lua_settop, L, n);
    }

    /** Copies bytes as a NUL-terminated C string. */
    private static MemorySegment cstr(Arena arena, byte[] bytes) {
        return arena.allocateFrom(ValueLayout.JAVA_BYTE, Arrays.copyOf(bytes, bytes.length + 1));
    }
}
