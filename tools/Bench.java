package pzluajit;

import java.nio.file.*;
import java.util.Arrays;
import pzluajit.vm.*;
import se.krka.kahlua.j2se.J2SEPlatform;
import se.krka.kahlua.luaj.compiler.LuaCompiler;
import se.krka.kahlua.vm.LuaClosure;
import se.krka.kahlua.vm.KahluaThread;

public final class Bench {
    public static void main(String[] args) throws Exception {
        byte[] src = Files.readAllBytes(Paths.get(args[0]));
        // engine 1: native LuaJIT, raw state
        double count;
        long ns;
        try (LuaState s = LuaState.create()) {
            LuaClosure c = s.loadAndWrap(src, "bench.lua", s.globals());
            Object[] r = null;
            long[] t = new long[5];
            for (int i = 0; i < 5; i++) { long a = System.nanoTime(); r = s.pcall(c); t[i] = System.nanoTime() - a; }
            Arrays.sort(t);
            count = (Double) r[r.length - 1];
            ns = t[2];
        }
        System.out.printf("native   %,d ns/op (total %,d ns, %,d iters)%n", (long) (ns / count), ns, (long) count);
        // engine 2: installed game environment (shims + stock libs)
        J2SEPlatform p = new J2SEPlatform();
        Object env = p.newEnvironment();
        LuaClosure c2 = LuaCompiler.loadstring(new String(src, "UTF-8"), "bench.lua", (se.krka.kahlua.vm.KahluaTable) env);
        KahluaThread th = new KahluaThread(p, (se.krka.kahlua.vm.KahluaTable) env);
        th.debugOwnerThread = Thread.currentThread();
        Object[] r2 = null;
        long[] t2 = new long[5];
        for (int i = 0; i < 5; i++) { long a = System.nanoTime(); r2 = th.pcall(c2, new Object[0]); t2[i] = System.nanoTime() - a; }
        Arrays.sort(t2);
        count = (Double) r2[r2.length - 1];
        ns = t2[2];
        System.out.printf("game-env %,d ns/op (total %,d ns, %,d iters)%n", (long) (ns / count), ns, (long) count);
        // engine 3: stock Kahlua oracle
        long[] t3 = new long[5];
        Object[] r3 = null;
        for (int i = 0; i < 5; i++) { long a = System.nanoTime(); r3 = pzluajit.oracle.KahluaOracle.run(new String(src, "UTF-8")); t3[i] = System.nanoTime() - a; }
        Arrays.sort(t3);
        count = (Double) r3[r3.length - 1];
        ns = t3[2];
        System.out.printf("oracle   %,d ns/op (total %,d ns, %,d iters)%n", (long) (ns / count), ns, (long) count);
    }
}
