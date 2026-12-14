package pzluajit.vm;

import pzluajit.agent.AgentConfig;
import pzluajit.agent.AgentLog;

import java.nio.charset.StandardCharsets;

/** Task 10 Step 4 leak gate: periodic handle/proxy/Lua-heap stats when stats=true in pz-luajit.properties. */
final class Stats {
    private static volatile boolean started;

    static void maybeStart() {
        if (started || !AgentConfig.loadDefault().statsEnabled()) {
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

    static String sample(LuaState s) {
        int live = s.liveProxyCount();
        int handles = s.liveHandleCount();
        long luaKB = 0;
        byte[][] r = s.doStringRaw("stats", "return collectgarbage('count')".getBytes(StandardCharsets.UTF_8));
        if (r.length > 0 && r[0] != null) {
            luaKB = Math.round(Double.parseDouble(new String(r[0], StandardCharsets.UTF_8).trim()));
        }
        return "stats: handles=" + handles + " proxies=" + live + " luaKB=" + luaKB;
    }

    private static void loop() {
        while (true) {
            try {
                Thread.sleep(10_000);
                LuaState s = LuaState.activeStateForStats();
                if (s == null || s.isClosed()) {
                    continue;
                }
                AgentLog.log(sample(s));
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
