package pzluajit.probe;

import pzluajit.vm.LuaState;

/** Child-process probe for WindowsTest: resolves the native lib and runs one chunk. */
public class WineProbe {
    public static void main(String[] args) throws Exception {
        java.nio.file.Path p = pzluajit.ffi.NativeLib.resolve();
        String file = p.getFileName().toString();
        long mtime = java.nio.file.Files.getLastModifiedTime(p).toMillis();
        LuaState s = LuaState.create();
        byte[][] r = s.doStringRaw("v", "return 1+1".getBytes());
        s.close();
        System.out.println("probe=" + file + " mtime=" + mtime + " res=" + new String(r[0]));
    }
}
