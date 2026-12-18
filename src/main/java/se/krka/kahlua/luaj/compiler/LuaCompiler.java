package se.krka.kahlua.luaj.compiler;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

import pzluajit.vm.LuaException;
import pzluajit.vm.LuaState;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.ChunkOrigin;
import se.krka.kahlua.vm.JavaFunction;
import se.krka.kahlua.vm.KahluaException;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.KahluaUtil;
import se.krka.kahlua.vm.LuaCallFrame;
import se.krka.kahlua.vm.LuaClosure;

/**
 * LuaJIT-backed LuaCompiler: loadstring loads through luaL_loadbuffer and
 * returns the proxy closure. Bytecode chunks (first byte \27) are rejected.
 */
public class LuaCompiler implements JavaFunction {
    public static final String PZLUAJIT = "1";

    public static boolean rewriteEvents;

    private static final int LOADSTREAM = 1;
    private static final String[] NAMES = {"loadstring", "loadstream"};
    private static final LuaCompiler[] FUNCTIONS = new LuaCompiler[NAMES.length];

    static {
        for (int i = 0; i < NAMES.length; i++) {
            FUNCTIONS[i] = new LuaCompiler(i);
        }
    }

    private final int index;

    private LuaCompiler(int index) {
        this.index = index;
    }

    public static void register(KahluaTable env) {
        for (int i = 0; i < NAMES.length; i++) {
            env.rawset(NAMES[i], FUNCTIONS[i]);
        }
    }

    public static LuaClosure loadstring(String src, String name, KahluaTable env) throws IOException {
        return loadstring(src, name, env, ChunkOrigin.NONE);
    }

    public static LuaClosure loadstring(String src, String name, KahluaTable env, ChunkOrigin origin)
            throws IOException {
        byte[] bytes = src.getBytes(StandardCharsets.UTF_8);
        LuaState s = ((KahluaTableImpl) env).state;
        try {
            return s.loadAndWrap(bytes, name, env, origin);
        } catch (LuaException e) {
            // stock LexState.compile throws KahluaException for syntax errors
            throw new KahluaException(e.getMessage());
        }
    }

    public static LuaClosure loadis(Reader reader, String name, KahluaTable env) throws IOException {
        return loadis(reader, name, env, ChunkOrigin.NONE);
    }

    public static LuaClosure loadis(Reader reader, String name, KahluaTable env, ChunkOrigin origin)
            throws IOException {
        StringBuilder sb = new StringBuilder();
        char[] buf = new char[8192];
        int n;
        while ((n = reader.read(buf)) != -1) {
            sb.append(buf, 0, n);
        }
        return loadstring(sb.toString(), name, env, origin);
    }

    public static LuaClosure loadis(InputStream input, String name, KahluaTable env) throws IOException {
        return loadis(new InputStreamReader(input), name, env, ChunkOrigin.NONE);
    }

    public static LuaClosure loadis(InputStream input, String name, KahluaTable env, ChunkOrigin origin)
            throws IOException {
        return loadis(new InputStreamReader(input), name, env, origin);
    }

    /** Stock loadstring/loadstream attribute the chunk to the nearest calling mod chunk. */
    private static ChunkOrigin callerOrigin(LuaCallFrame frame) {
        if (frame.coroutine == null && frame.getThread() != null) {
            frame.coroutine = frame.getThread().currentCoroutine;
        }
        return ChunkOrigin.ofCaller(frame);
    }

    /** Lua-callable loadstream surface; same contract as the call() branch. */
    public static int loadstream(LuaCallFrame frame, int n) {
        try {
            KahluaUtil.luaAssert(n >= 2, "not enough arguments");
            Object input = frame.get(0);
            KahluaUtil.luaAssert(input != null, "No input given");
            String chunkName = (String) frame.get(1);
            LuaClosure closure;
            if (input instanceof Reader reader) {
                closure = loadis(reader, chunkName, frame.getEnvironment(), callerOrigin(frame));
            } else if (input instanceof InputStream is) {
                closure = loadis(new InputStreamReader(is), chunkName, frame.getEnvironment(), callerOrigin(frame));
            } else {
                KahluaUtil.fail("cannot load from " + input.getClass());
                return 0;
            }
            frame.push(closure);
            return 1;
        } catch (RuntimeException | IOException e) {
            frame.push(null, e.getMessage());
            return 2;
        }
    }

    @Override
    public int call(LuaCallFrame frame, int n) {
        if (index == LOADSTREAM) {
            return loadstream(frame, n);
        }
        try {
            KahluaUtil.luaAssert(n >= 1, "not enough arguments");
            String src = (String) frame.get(0);
            String chunkName = n >= 2 ? (String) frame.get(1) : null;
            frame.push(loadstring(src, chunkName, frame.getEnvironment(), callerOrigin(frame)));
            return 1;
        } catch (RuntimeException | IOException e) {
            frame.push(null, e.getMessage());
            return 2;
        }
    }
}
