package pzluajit.vm;

import pzluajit.agent.AgentLog;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Logs the first entry of each distinct thread into Lua when {@code -Dpzluajit.threadcheck=true} is set. */
final class ThreadCheck {
    static final boolean ON = Boolean.getBoolean("pzluajit.threadcheck");
    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();

    static void enter() {
        if (LOGGED.add(Thread.currentThread().getName())) {
            StringBuilder sb = new StringBuilder("pz-luajit: thread takes Lua lock: ").append(Thread.currentThread());
            for (StackTraceElement e : Thread.currentThread().getStackTrace()) {
                sb.append("\n\tat ").append(e);
            }
            AgentLog.log(sb.toString());
        }
    }

    private ThreadCheck() {
    }
}
