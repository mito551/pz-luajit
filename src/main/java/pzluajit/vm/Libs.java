package pzluajit.vm;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;

import se.krka.kahlua.j2se.J2SEPlatform;
import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.j2se.MathLib;
import se.krka.kahlua.luaj.compiler.LuaCompiler;
import se.krka.kahlua.stdlib.BaseLib;
import se.krka.kahlua.stdlib.CoroutineLib;
import se.krka.kahlua.stdlib.OsLib;
import se.krka.kahlua.stdlib.RandomLib;
import se.krka.kahlua.stdlib.StringLib;
import se.krka.kahlua.stdlib.TableLib;
import se.krka.kahlua.test.UserdataArray;
import se.krka.kahlua.vm.KahluaTable;

/** Builds the game environment: stock libraries into a scratch table, then
 * the choice table via bridge.lua rebuild(), then stdlib.lua from the cwd. */
public final class Libs {

    private Libs() {
    }

    public static void install(LuaState state, J2SEPlatform platform) {
        // Stock libs carry static caches (UserdataArray metatable); two envs building
        // at once (agent verifier thread vs game init) would cross states without this.
        synchronized (Libs.class) {
            installInner(state, platform);
        }
    }

    private static void installInner(LuaState state, J2SEPlatform platform) {
        state.lock.lock();
        try {
            KahluaTableImpl scratch = state.newTable();
            BaseLib.register(scratch);
            MathLib.register(platform, scratch);
            RandomLib.register(platform, scratch);
            try {
                // UserdataArray caches its metatable in a static; a table from a
                // previous Lua state cannot be pushed into this one. Reset per env.
                java.lang.reflect.Field f = UserdataArray.class.getDeclaredField("metatable");
                f.setAccessible(true);
                f.set(null, null);
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException("pz-luajit: cannot reset UserdataArray metatable", e);
            }
            UserdataArray.register(platform, scratch);
            StringLib.register(platform, scratch);
            CoroutineLib.register(platform, scratch);
            OsLib.register(platform, scratch);
            TableLib.register(platform, scratch);
            LuaCompiler.register(scratch);

            KahluaTableImpl slot = state.registryTable(state.slotRef);
            slot.rawset("scratch", scratch);
            slot.rawset("string", scratch.rawget("string"));
            slot.rawset("table", scratch.rawget("table"));
            slot.rawset("tostring", scratch.rawget("tostring"));
        slot.rawset("fznext", state.registryFunction(state.fznextRef));

            KahluaTableImpl globals = state.globals();
            globals.wipe();
            state.bridgeCall(state.rebuildRef);
            state.classCmTable = (KahluaTableImpl) globals.rawget("__classmetatables");
            globals.rawset("_G", globals);
            globals.rawset("_VERSION",
                    "Kahlua kahlua.major.kahlua.minor.kahlua.fix for Lua lua.version (J2SE)");

            byte[] stdlib;
            try {
                stdlib = Files.readAllBytes(Paths.get("stdlib.lua").toAbsolutePath());
            } catch (IOException e) {
                // dedicated-server layout: stdlib.lua lives under java/
                try {
                    stdlib = Files.readAllBytes(Paths.get("java/stdlib.lua").toAbsolutePath());
                } catch (IOException e2) {
                    throw new RuntimeException("pz-luajit: stdlib.lua missing", e2);
                }
            }
            KahluaTable env = globals;
            try {
                Object chunk = state.loadAndWrap(stdlib, "stdlib.lua", env);
                state.pcall(chunk);
            } catch (LuaException e) {
                throw new RuntimeException("pz-luajit: stdlib.lua failed: " + e.getMessage(), e);
            }
        } finally {
            state.lock.unlock();
        }
    }
}
