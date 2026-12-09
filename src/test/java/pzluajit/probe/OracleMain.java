package pzluajit.probe;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Paths;

/** Proves a non-system loader still gets the stock KahluaTableImpl. No direct
 *  references to se.krka types: the game jar is not on the classpath. */
public final class OracleMain {
    public static void main(String[] args) throws Exception {
        URL jar = Paths.get(System.getProperty("pz.game.jar")).toUri().toURL();
        try (URLClassLoader loader = new URLClassLoader(new URL[]{jar}, null)) {
            Class<?> impl = loader.loadClass("se.krka.kahlua.j2se.KahluaTableImpl");
            boolean has;
            try {
                impl.getField("PZLUAJIT");
                has = true;
            } catch (NoSuchFieldException e) {
                has = false;
            }
            System.out.println("oracle=" + has);
        }
    }
}
