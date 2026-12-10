package pzluajit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pzluajit.vm.LuaState;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.KahluaTableIterator;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Task 13: the stock network wire hub (zombie.network.TableNetworkUtils, the
 * one class the real game uses, app-loaded) must round-trip shadow tables.
 * Port-only per the Task 11 loader ruling: the two-loader rig cannot island
 * an app-loaded class whose instanceof checks target KahluaTableImpl.
 */
class NetTableTest {
    private LuaState state;
    private KahluaTableImpl env;

    @BeforeEach
    void setUp() throws Exception {
        se.krka.kahlua.j2se.J2SEPlatform platform = new se.krka.kahlua.j2se.J2SEPlatform();
        env = (KahluaTableImpl) platform.newEnvironment();
        state = env.state; // newEnvironment creates its own state; use it, not a second one
        // load() tag-2 creates nested tables via LuaManager.platform.newTable()
        java.lang.reflect.Field f = Class.forName("zombie.Lua.LuaManager").getDeclaredField("platform");
        f.setAccessible(true);
        f.set(null, platform);
    }

    private KahluaTableImpl luaTable(String lua) throws Exception {
        se.krka.kahlua.vm.LuaClosure c = se.krka.kahlua.luaj.compiler.LuaCompiler.loadstring(
                "return " + lua, "n.lua", env);
        Object[] r = thread().pcall(c);
        assertEquals(Boolean.TRUE, r[0], "r=" + java.util.Arrays.toString(r) + " for " + lua);
        return (KahluaTableImpl) r[1];
    }

    private se.krka.kahlua.vm.KahluaThread thread() {
        return new se.krka.kahlua.vm.KahluaThread(new se.krka.kahlua.j2se.J2SEPlatform(), env);
    }

    private KahluaTableImpl roundTrip(KahluaTableImpl t) throws Exception {
        ByteBuffer bb = ByteBuffer.allocate(2 * 1024 * 1024);
        zombie.network.TableNetworkUtils.save(t, new zombie.core.network.ByteBufferWriter(bb));
        bb.flip();
        KahluaTableImpl out = state.newTable();
        zombie.network.TableNetworkUtils.load(out, new zombie.core.network.ByteBufferReader(bb));
        return out;
    }

    private List<String> content(KahluaTableImpl t) {
        TreeSet<String> out = new TreeSet<>();
        KahluaTableIterator it = t.iterator();
        if (it != null) {
            while (it.advance()) {
                out.add(pzluajit.DiffTest.norm(it.getKey()) + "=" + pzluajit.DiffTest.norm(it.getValue()));
            }
        }
        return new ArrayList<>(out);
    }

    @Test
    void portRoundTripFull() throws Exception {
        state.setGlobal("zombieBoilerplate", (se.krka.kahlua.vm.JavaFunction) (frame, nargs) -> {
            frame.push(new Object());
            return 1;
        });
        StringBuilder array = new StringBuilder();
        for (int i = 1; i <= 1000; i++) {
            array.append((array.length() == 0 ? "" : ",")).append('[').append(i).append("]=").append(i).append(".5");
        }
        String deep = "{a={b={c={d={e=42.0}}}}}";
        KahluaTableImpl t = luaTable("{" + array + ", e='', n=1/0, ['é']='中', neg=-1.0, half=0.5, b=true, deep=" + deep + ", skip=zombieBoilerplate()}");
        List<String> expected = content(t);
        expected.removeIf(s -> s.startsWith("s:skip=")); // non-saveable value dropped by canSave
        KahluaTableImpl loaded = roundTrip(t);
        assertEquals(expected, content(loaded));
    }

    @Test
    void portSkipsNonSaveable() throws Exception {
        KahluaTableImpl t = luaTable("{a=1.0, b='x'}");
        t.rawset("skip", new Object());
        KahluaTableImpl loaded = roundTrip(t);
        assertEquals(2, loaded.size());
        assertEquals(1.0, loaded.rawget("a"));
        assertEquals("x", loaded.rawget("b"));
    }

    @Test
    void byteIdentitySingleEntry() throws Exception {
        KahluaTableImpl viaLua = luaTable("{a=1.0}");
        KahluaTableImpl viaJava = state.newTable();
        viaJava.rawset("a", 1.0);
        byte[] a = saveBytes(viaLua);
        byte[] b = saveBytes(viaJava);
        assertArrayEquals(a, b, "same single entry must save byte-identically");
        ByteBuffer bb = ByteBuffer.wrap(a);
        assertEquals(1, bb.getInt(0)); // count
        assertEquals(0, bb.get(4)); // key tag: String
        assertEquals(1, bb.get(8)); // value tag: Double ("a" = 1+1 tag byte + 3 UTF bytes)
    }

    private byte[] saveBytes(KahluaTableImpl t) throws Exception {
        ByteBuffer bb = ByteBuffer.allocate(64);
        zombie.network.TableNetworkUtils.save(t, new zombie.core.network.ByteBufferWriter(bb));
        bb.flip();
        byte[] out = new byte[bb.remaining()];
        bb.get(out);
        return out;
    }
}
