package pzluajit.fixtures;

import zombie.UsedFromLua;

public class SimpleBase {
    protected int value;
    @UsedFromLua public int sup() { return 11; }
    @UsedFromLua public int finc(int x) { return value + x; }
}
