package se.krka.kahlua.vm;

public final class Prototype {
    public String name;
    public String file;
    public String filename;
    public int[] lines;
    public String[] locvars;
    public int numParams;
    public Prototype[] prototypes;

    public Prototype(String name, String file, String filename, int[] lines, int numParams) {
        this.name = name;
        this.file = file;
        this.filename = filename;
        this.lines = lines;
        this.locvars = new String[0];
        this.numParams = numParams;
        this.prototypes = new Prototype[0];
    }
}
