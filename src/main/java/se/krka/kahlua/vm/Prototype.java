package se.krka.kahlua.vm;

public final class Prototype {
    public static final String PZLUAJIT = "1";
    public String name;
    /** 42.23: file/filename/modId of the chunk moved into ChunkOrigin. */
    public ChunkOrigin origin = ChunkOrigin.NONE;
    public int[] lines;
    public String[] locvars;
    public int numParams;
    public Prototype[] prototypes;
    // stock-consumed fields; filled in Task 9
    public int[] code;
    public Object[] constants;
    public boolean isVararg;
    public int[] locvarlines;
    public int maxStacksize;
    public int numUpvalues;

    public Prototype() {
    }

    public Prototype(String name, String file, String filename, int[] lines, int numParams) {
        this.name = name;
        this.origin = new ChunkOrigin(file, filename, null);
        this.lines = lines;
        this.locvars = new String[0];
        this.numParams = numParams;
        this.prototypes = new Prototype[0];
    }

    public Prototype(String name, ChunkOrigin origin, int[] lines, int numParams) {
        this.name = name;
        this.origin = origin != null ? origin : ChunkOrigin.NONE;
        this.lines = lines;
        this.locvars = new String[0];
        this.numParams = numParams;
        this.prototypes = new Prototype[0];
    }

    /** D8: Kahlua bytecode is not supported on LuaJIT (docs/lib-diff.md). */
    public static LuaClosure loadByteCode(java.io.InputStream stream, KahluaTable env) {
        throw new UnsupportedOperationException("pz-luajit: Prototype.loadByteCode: bytecode not supported");
    }
}
