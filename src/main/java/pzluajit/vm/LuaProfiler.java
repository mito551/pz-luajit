package pzluajit.vm;

import pzluajit.agent.AgentConfig;
import pzluajit.agent.AgentLog;

import java.io.IOException;
import java.io.InputStream;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.locks.LockSupport;

import se.krka.kahlua.integration.expose.LuaJavaInvoker;
import se.krka.kahlua.integration.expose.MultiLuaJavaInvoker;

/**
 * profile=true in pz-luajit.properties: which Lua lines take the time, and whether they run compiled.
 *
 * <p>LuaJIT's own profiler takes the samples (profile.lua), but its timer counts the CPU time of the whole
 * process and interrupts any thread. So a thread here sends SIGPROF instead, every {@link #STEP_NS}, only to
 * the thread that is inside a Lua call of the game's state and only during that call.
 *
 * <p>Writes to {@code ~/Zomboid/pz-luajit/}: profile.txt (totals since the Lua state was made),
 * profile.collapsed (every call path per 10 s, readable by flame graph tools) and profile-java.txt (the Java
 * functions Lua called per 10 s).
 * ponytail: Linux only (gettid/tgkill); on Windows LuaJIT's own timer thread would have to do.
 */
final class LuaProfiler {
    private static final long STEP_NS = 5_000_000L;
    private static final long WINDOW_NS = 10_000_000_000L;
    private static final int TOP_LINES = 40;
    private static final int SIGPROF = 27;
    /** LuaJIT's VM states, in the order of the summary's columns. */
    private static final String STATES = "NICGJ";

    /** Not final, so that a test can turn it on. */
    static boolean on = Boolean.getBoolean("pzluajit.profile") || AgentConfig.loadDefault().profile();

    private static MethodHandle gettid;
    private static MethodHandle tgkill;
    private static LuaState target;
    private static Thread sampler;
    /** Samples per Lua line since the state was made, one count per letter of {@link #STATES}. */
    private static Map<String, long[]> lines = new HashMap<>();
    /** One line per window: its end and what LuaJIT's compiler did in it. */
    private static StringBuilder traceEvents = new StringBuilder();
    /** Calls from Lua in this window and the nanoseconds in them, by LuaJavaInvoker etc., or Method for a leaf. */
    private static final Map<Object, long[]> javaCalls = new IdentityHashMap<>();
    private static long ticks;
    private static long ticksInLua;

    private LuaProfiler() {
    }

    /** The start, stop and report functions of a new state; null when profiling is off. */
    static Object[] load(LuaState s) {
        if (!on) {
            return null;
        }
        try (InputStream in = LuaProfiler.class.getResourceAsStream("/pzluajit/profile.lua")) {
            bindSignals();
            return s.doString("pzluajit/profile.lua", in.readAllBytes());
        } catch (Throwable t) {
            on = false;
            AgentLog.log("profile: not available: " + t);
            return null;
        }
    }

    private static synchronized void bindSignals() throws Throwable {
        if (tgkill != null) {
            return;
        }
        Linker linker = Linker.nativeLinker();
        gettid = linker.downcallHandle(linker.defaultLookup().find("gettid").orElseThrow(),
                FunctionDescriptor.of(ValueLayout.JAVA_INT));
        // Without LuaJIT's handler SIGPROF ends the process; ignored, a late signal does no harm.
        MemorySegment ignore = MemorySegment.ofAddress(1);
        MemorySegment unused = (MemorySegment) linker.downcallHandle(linker.defaultLookup().find("signal").orElseThrow(),
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.JAVA_INT, ValueLayout.ADDRESS))
                .invokeExact(SIGPROF, ignore);
        tgkill = linker.downcallHandle(linker.defaultLookup().find("tgkill").orElseThrow(),
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT,
                        ValueLayout.JAVA_INT));
    }

    /** The calling thread's kernel id, looked up once per thread. */
    static int tid(LuaState.ThreadState ts) {
        if (ts.osTid == 0) {
            try {
                ts.osTid = (int) gettid.invokeExact();
            } catch (Throwable t) {
                throw new IllegalStateException(t);
            }
        }
        return ts.osTid;
    }

    /** Profiles this state from now on, and no other: LuaJIT can profile one state at a time. */
    static synchronized void attach(LuaState s) {
        if (!on || s.profile == null || target == s) {
            return;
        }
        if (target != null && !target.isClosed()) {
            target.pcall(target.profile[1]);
        }
        Object[] r = s.pcall(s.profile[0]);
        if (r[0] != Boolean.TRUE) {
            AgentLog.log("profile: start failed: " + r[1]);
            return;
        }
        target = s;
        lines = new HashMap<>();
        traceEvents = new StringBuilder();
        ticks = 0;
        ticksInLua = 0;
        if (sampler == null) {
            sampler = new Thread(LuaProfiler::loop, "pz-luajit-profiler");
            sampler.setDaemon(true);
            sampler.start();
            AgentLog.log("profile: on, writing to " + dir());
        }
    }

    private static Path dir() {
        return Paths.get(System.getProperty("user.home"), "Zomboid", "pz-luajit");
    }

    private static void loop() {
        int pid = (int) ProcessHandle.current().pid();
        long next = System.nanoTime() + WINDOW_NS;
        boolean fresh = true;
        while (true) {
            LockSupport.parkNanos(STEP_NS);
            try {
                tick(pid);
                if (System.nanoTime() - next >= 0) {
                    String raw = take();
                    if (!raw.isEmpty()) {
                        write(raw, fresh);
                        fresh = false;
                    }
                    next = System.nanoTime() + WINDOW_NS;
                }
            } catch (Throwable t) {
                AgentLog.log("profile: stopped: " + t);
                return;
            }
        }
    }

    private static void tick(int pid) throws Throwable {
        LuaState s;
        synchronized (LuaProfiler.class) {
            s = target;
            ticks++;
            if (s.profTid == 0) {
                return;
            }
            ticksInLua++;
        }
        int tid = s.profTid;
        if (tid != 0) {
            int unused = (int) tgkill.invokeExact(pid, tid, SIGPROF);
        }
    }

    /** The samples since the last call, one "state path count" per line, also added to the totals. */
    static String take() {
        LuaState s;
        synchronized (LuaProfiler.class) {
            s = target;
        }
        if (s.isClosed()) {
            return "";
        }
        // Outside the monitor: this waits for the thread that runs Lua, which may be in attach().
        Object[] r = s.pcall(s.profile[2]);
        if (r[0] != Boolean.TRUE) {
            throw new IllegalStateException(String.valueOf(r[1]));
        }
        String raw = (String) r[1];
        synchronized (LuaProfiler.class) {
            if (s == target) {
                raw.lines().forEach(LuaProfiler::add);
                traceEvents.append(System.currentTimeMillis()).append(' ').append(r[2]).append('\n');
            }
        }
        return raw;
    }

    private static void add(String line) {
        int count = line.lastIndexOf(' ');
        String leaf = line.substring(Math.max(line.lastIndexOf(';'), 1) + 1, count);
        lines.computeIfAbsent(leaf, k -> new long[STATES.length()])[STATES.indexOf(line.charAt(0))]
                += (long) Double.parseDouble(line.substring(count + 1));
    }

    /** Has its own lock: attach() waits for the thread that runs Lua while it holds the class's. */
    static void javaCall(Object fn, long ns) {
        synchronized (javaCalls) {
            long[] c = javaCalls.computeIfAbsent(fn, k -> new long[2]);
            c[0]++;
            c[1] += ns;
        }
    }

    /** The Java functions Lua called since the last call, the most time first, one "calls ms name" per line. */
    static String takeJava() {
        Map<String, long[]> byName = new HashMap<>();
        synchronized (javaCalls) {
            javaCalls.forEach((fn, c) -> byName.merge(javaName(fn), c, (a, b) -> new long[]{a[0] + b[0], a[1] + b[1]}));
            javaCalls.clear();
        }
        StringBuilder sb = new StringBuilder();
        byName.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue()[1], a.getValue()[1]))
                .forEach(e -> sb.append(String.format(Locale.ROOT, "%d %.3f %s\n",
                        e.getValue()[0], e.getValue()[1] / 1e6, e.getKey())));
        return sb.toString();
    }

    private static String javaName(Object fn) {
        if (fn instanceof Method m) {
            return m.getDeclaringClass().getSimpleName() + "." + m.getName() + " (leaf)";
        }
        if (fn instanceof MultiLuaJavaInvoker multi && !multi.getInvokers().isEmpty()) {
            return javaName(multi.getInvokers().getFirst());
        }
        if (fn instanceof LuaJavaInvoker) {
            try {
                Field owner = LuaJavaInvoker.class.getDeclaredField("clazz");
                owner.setAccessible(true);
                return ((Class<?>) owner.get(fn)).getSimpleName() + "." + fn;
            } catch (ReflectiveOperationException e) {
                return fn.toString();
            }
        }
        return fn.getClass().getName() + " " + fn;
    }

    private static void write(String raw, boolean fresh) throws IOException {
        Files.createDirectories(dir());
        Files.writeString(dir().resolve("profile.txt"), summary());
        // Flame graph tools want "frame;frame count": the window's time is the root, the VM state the leaf.
        StringBuilder sb = new StringBuilder();
        String root = Long.toString(System.currentTimeMillis());
        raw.lines().forEach(l -> {
            int count = l.lastIndexOf(' ');
            sb.append(root).append(';').append(l, 2, count).append(";[").append(l.charAt(0)).append(']')
                    .append(l, count, l.length()).append('\n');
        });
        StandardOpenOption how = fresh ? StandardOpenOption.TRUNCATE_EXISTING : StandardOpenOption.APPEND;
        Files.writeString(dir().resolve("profile.collapsed"), sb,
                StandardOpenOption.CREATE, how, StandardOpenOption.WRITE);
        Files.writeString(dir().resolve("profile-java.txt"), takeJava().replaceAll("(?m)^(?=.)", root + " "),
                StandardOpenOption.CREATE, how, StandardOpenOption.WRITE);
    }

    static synchronized String summary() {
        long[] sum = new long[STATES.length()];
        lines.values().forEach(c -> {
            for (int i = 0; i < sum.length; i++) {
                sum[i] += c[i];
            }
        });
        long all = Math.max(1, total(sum));
        List<Map.Entry<String, long[]>> top = new ArrayList<>(lines.entrySet());
        top.sort((a, b) -> Long.compare(total(b.getValue()), total(a.getValue())));
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.ROOT, "A Lua call was running %.1f%% of the time; %d samples, %d Lua lines\n",
                100.0 * ticksInLua / Math.max(1, ticks), total(sum), lines.size()));
        sb.append("compiled: machine code; interp: interpreted; java: Java and C functions called from the line; ")
                .append("gc: Lua memory cleanup; jit: compiling\n\n");
        sb.append("  share compiled  interp    java      gc     jit\n");
        row(sb, sum, all, "(all lines)");
        for (Map.Entry<String, long[]> e : top.subList(0, Math.min(TOP_LINES, top.size()))) {
            row(sb, e.getValue(), all, e.getKey());
        }
        sb.append("\nTrace events per window (flush: all compiled code thrown away)\n").append(traceEvents);
        return sb.toString();
    }

    private static void row(StringBuilder sb, long[] c, long all, String name) {
        sb.append(String.format(Locale.ROOT, "%6.1f%%", 100.0 * total(c) / all));
        for (long n : c) {
            sb.append(String.format(Locale.ROOT, " %6.1f%%", 100.0 * n / all));
        }
        sb.append("  ").append(name).append('\n');
    }

    private static long total(long[] c) {
        long n = 0;
        for (long v : c) {
            n += v;
        }
        return n;
    }
}
