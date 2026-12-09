package pzluajit.vm;

import java.lang.ref.WeakReference;
import java.nio.file.Path;

/** Task 10 Step 4 leak gate: periodic handle/proxy/Lua-heap stats when pzluajit.stats=true. */
final class Stats {
    private static volatile boolean started;
    private static boolean enabled() {
        try {
            Path p = Path.of(System.getProperty("user.home"), "Zomboid", "pz-luajit.properties");
            return java.nio.file.Files.readString(p).matches("(?s).*\\bstats=true\\b.*");
        } catch (Throwable t) {
            return false;
        }
    }

    static void maybeStart() {
        if (started) {
            return;
        }
        synchronized (Stats.class) {
            if (started) {
                return;
            }
            started = true;
            Thread t = new Thread(Stats::loop, "pz-luajit-stats");
            t.setDaemon(true);
            t.start();
        }
    }

    private static void loop() {
        while (true) {
            try {
                Thread.sleep(10_000);
                LuaState s = LuaState.current();
                if (s == null || s.isClosed()) {
                    continue;
                }
                int live = 0;
                for (WeakReference<Object> wr : s.proxyById) {
                    if (wr != null && wr.get() != null) {
                        live++;
                    }
                }
                long luaKB = 0;
                s.lock.lock();
                try {
                    byte[][] r = s.doStringRaw("stats", "return collectgarbage('count')".getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    if (r.length > 0 && r[0] != null) {
                        luaKB = Long.parseLong(new String(r[0]).trim());
                    }
                } finally {
                    s.lock.unlock();
                }
                pzluajit.PreMain.log("stats: handles=" + s.handles().size()
                        + " proxies=" + live + " luaKB=" + luaKB);
            } catch (InterruptedException e) {
                return;
            } catch (Throwable t) {
                // stats must never break the game
            }
        }
    }

    private Stats() {
    }
}
