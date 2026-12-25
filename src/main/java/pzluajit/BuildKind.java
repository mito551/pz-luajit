package pzluajit;

/**
 * Which build this is: scripts/build.sh compiles a copy that says false, scripts/build.sh --dev this one.
 *
 * <p>A constant, so that javac leaves out everything behind {@code if (BuildKind.DEV)}. Classes used only there
 * belong in DEV_ONLY in scripts/build.sh, which keeps them out of the player jar.
 */
public final class BuildKind {
    public static final boolean DEV = true;

    private BuildKind() {
    }
}
