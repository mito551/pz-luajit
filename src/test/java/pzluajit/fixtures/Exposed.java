package pzluajit.fixtures;

import java.util.ArrayList;
import java.util.List;
import zombie.UsedFromLua;

public class Exposed extends SimpleBase {
    public static int pubField = 7;

    public Exposed(int v) { value = v; }

    @UsedFromLua public static int f(int x) { return x + 1; }
    @UsedFromLua public static int f(String s) { return s.length(); }
    @UsedFromLua public static int f(Object o) { return 99; }
    @UsedFromLua public static double f(double a, double b) { return a * b; }
    @UsedFromLua public static int overloadByArity(int x) { return x; }
    @UsedFromLua public static int overloadByArity(int x, int y) { return x + y; }
    @UsedFromLua public static int g(int... xs) { int s = 0; for (int x : xs) s += x; return s; }
    @UsedFromLua public static int retInt() { return 3; }
    @UsedFromLua public static float retFloat() { return 1.5f; }
    @UsedFromLua public static long retLong() { return 7L; }
    @UsedFromLua public static boolean retBool() { return true; }
    @UsedFromLua public static String retStr() { return "ok"; }
    @UsedFromLua public static Object retNull() { return null; }
    @UsedFromLua public static int[] retArray() { return new int[]{4, 5}; }
    @UsedFromLua public static List<String> retList() { return new ArrayList<>(List.of("a", "b")); }
    @UsedFromLua public static int boom() { throw new IllegalStateException("kaboom"); }
    @UsedFromLua public static void sink(Object o) { }
}
