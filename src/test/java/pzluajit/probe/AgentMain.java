package pzluajit.probe;

import se.krka.kahlua.converter.KahluaConverterManager;
import se.krka.kahlua.integration.LuaCaller;
import se.krka.kahlua.j2se.J2SEPlatform;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.KahluaThread;

/** Touches the six LuaManager construction calls (fact 5) and prints the swap marker. */
public final class AgentMain {
    public static void main(String[] args) throws Exception {
        J2SEPlatform platform = new J2SEPlatform();
        KahluaTable env = platform.newEnvironment();
        new KahluaThread(platform, env);
        new KahluaThread(platform, env);
        KahluaConverterManager kcm = new KahluaConverterManager();
        new LuaCaller(kcm);
        new LuaCaller(kcm);
        System.out.println("field=" + hasPzField(se.krka.kahlua.j2se.KahluaTableImpl.class));
        // give the agent's verifier thread time to log "active: 9 classes"
        Thread.sleep(2500);
    }
    static boolean hasPzField(Class<?> c) {
        try { c.getField("PZLUAJIT"); return true; } catch (NoSuchFieldException e) { return false; }
    }
}
