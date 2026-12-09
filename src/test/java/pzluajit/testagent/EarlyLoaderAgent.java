package pzluajit.testagent;

import java.lang.instrument.Instrumentation;

/** Loads a shadow-set class in its own premain, to prove the listed-later agent refuses to swap. */
public class EarlyLoaderAgent {
    public static void premain(String args, Instrumentation inst) {
        try {
            Class.forName("se.krka.kahlua.vm.KahluaThread");
        } catch (Throwable ignored) {
        }
    }
}
