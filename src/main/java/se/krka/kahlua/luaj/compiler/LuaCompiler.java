package se.krka.kahlua.luaj.compiler;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;

import se.krka.kahlua.vm.JavaFunction;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.LuaCallFrame;
import se.krka.kahlua.vm.LuaClosure;
import se.krka.kahlua.vm.KahluaUtil;

import pzluajit.vm.LuaState;

/**
 * LuaJIT-backed LuaCompiler: loadstring loads through luaL_loadbuffer and
 * returns the proxy closure. Bytecode chunks (first byte \27) are rejected.
 */
public class LuaCompiler implements JavaFunction {
    public static final String PZLUAJIT = "1";

    public static boolean rewriteEvents;

    private static final int LOADSTRING = 0;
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
        byte[] bytes = src.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        if (bytes.length > 0 && bytes[0] == 0x1B) {
            throw new RuntimeException("bytecode not supported");
        }
        LuaState s = ((se.krka.kahlua.j2se.KahluaTableImpl) env).state;
        try {
            return s.loadAndWrap(bytes, name, env);
        } catch (pzluajit.vm.LuaException e) {
            // stock LexState.compile throws KahluaException for syntax errors
            throw new se.krka.kahlua.vm.KahluaException(e.getMessage());
        }
    }

    public static LuaClosure loadis(Reader reader, String name, KahluaTable env) throws IOException {
        StringBuilder sb = new StringBuilder();
        char[] buf = new char[8192];
        int n;
        while ((n = reader.read(buf)) != -1) {
            sb.append(buf, 0, n);
        }
        return loadstring(sb.toString(), name, env);
    }

    public static LuaClosure loadis(InputStream input, String name, KahluaTable env) throws IOException {
        return loadis(new InputStreamReader(input), name, env);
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
                closure = loadis(reader, chunkName, frame.getEnvironment());
            } else if (input instanceof java.io.InputStream is) {
                closure = loadis(new InputStreamReader(is), chunkName, frame.getEnvironment());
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
        try {
            if (index == LOADSTRING) {
                KahluaUtil.luaAssert(n >= 1, "not enough arguments");
                String src = (String) frame.get(0);
                String chunkName = n >= 2 ? (String) frame.get(1) : null;
                LuaClosure closure = loadstring(src, chunkName, frame.getEnvironment());
                frame.push(closure);
                return 1;
            }
            KahluaUtil.luaAssert(n >= 2, "not enough arguments");
            Object input = frame.get(0);
            KahluaUtil.luaAssert(input != null, "No input given");
            String chunkName = (String) frame.get(1);
            LuaClosure closure;
            if (input instanceof Reader reader) {
                closure = loadis(reader, chunkName, frame.getEnvironment());
            } else if (input instanceof InputStream is) {
                closure = loadis(new InputStreamReader(is), chunkName, frame.getEnvironment());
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
}
