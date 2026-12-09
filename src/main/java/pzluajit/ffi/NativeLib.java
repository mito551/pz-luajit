package pzluajit.ffi;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;

/** Picks, extracts and loads the native library for the running platform. */
public final class NativeLib {
    private NativeLib() {}

    public static Path resolve() {
        String prop = System.getProperty("pzluajit.lib");
        if (prop != null && !prop.isEmpty()) {
            return Path.of(prop);
        }
        String os = System.getProperty("os.name", "");
        String arch = System.getProperty("os.arch", "");
        String resource;
        if (os.contains("Linux") && (arch.equals("amd64") || arch.equals("x86_64"))) {
            resource = "/native/linux-x86_64/libluajit.so";
        } else if (os.contains("Windows") && (arch.equals("amd64") || arch.equals("x86_64"))) {
            resource = "/native/windows-x86_64/lua51.dll";
        } else {
            throw new UnsupportedOperationException("pz-luajit: unsupported platform " + os + "/" + arch);
        }
        String fileName = resource.substring(resource.lastIndexOf('/') + 1);
        try (var in = NativeLib.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("pz-luajit: native library missing from classpath: " + resource);
            }
            byte[] bytes = in.readAllBytes();
            String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
            Path dir = Path.of(System.getProperty("user.home"), "Zomboid", "pz-luajit", "native", hash.substring(0, 16));
            Files.createDirectories(dir);
            Path out = dir.resolve(fileName);
            if (!Files.exists(out) || Files.size(out) != bytes.length) {
                Files.write(out, bytes);
            }
            return out;
        } catch (UnsupportedOperationException | IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("pz-luajit: cannot extract native library", e);
        }
    }
}
