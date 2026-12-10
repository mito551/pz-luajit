package se.krka.kahlua.j2se;

import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.KahluaThread;
import se.krka.kahlua.vm.Platform;

import pzluajit.vm.Libs;
import pzluajit.vm.LuaState;

/**
 * Stock-shaped J2SEPlatform: same field/method set as the game's Kahlua class
 * (checked by tools/ShapeCheck), backed by a native LuaJIT LuaState.
 */
public final class J2SEPlatform implements Platform {

    private static final J2SEPlatform INSTANCE = new J2SEPlatform();

    public J2SEPlatform() {
    }

    public static J2SEPlatform getInstance() {
        return INSTANCE;
    }

    @Override
    public double pow(double x, double y) {
        return Math.pow(x, y);
    }

    @Override
    public KahluaTable newTable() {
        // Game statistics classes call this before LuaManager.init; stock newTable()
        // needs no VM state, so fall back to a shared lazily-created state.
        LuaState s = LuaState.current();
        if (s == null) {
            s = LuaState.sharedFallback();
        }
        return s.newTable();
    }

    @Override
    public KahluaTable newEnvironment() {
        LuaState state = LuaState.create();
        Libs.install(state, this);
        return state.globals();
    }

    @Override
    public void setupEnvironment(KahluaTable env) {
    }

    private KahluaThread setupWorkerThread(KahluaTable env) {
        return new KahluaThread(this, env);
    }
}
