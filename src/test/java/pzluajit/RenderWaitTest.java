package pzluajit;

import java.lang.classfile.ClassFile;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import pzluajit.agent.ClassSwapper;
import pzluajit.vm.RenderWait;
import se.krka.kahlua.j2se.J2SEPlatform;
import se.krka.kahlua.luaj.compiler.LuaCompiler;
import se.krka.kahlua.vm.JavaFunction;
import se.krka.kahlua.vm.KahluaTable;
import se.krka.kahlua.vm.KahluaThread;
import zombie.core.opengl.RenderContextQueueItem;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Lua asks for a new texture and waits for the render thread, which reads a Lua table before it gets to the
 * texture (opening a map with Atmospheric Light active). Both used to wait for each other for good.
 */
class RenderWaitTest {
    private static final BooleanSupplier GO_ON = () -> true;

    /** As the game does it with the agent (AGENT=1); without it the hook is called by hand. */
    private static void waitFor(RenderContextQueueItem item) throws InterruptedException {
        if (!RenderWait.tryWait(item, GO_ON)) {
            item.waitUntilFinished(GO_ON);
        }
    }

    private static Object[] runWithBusyRenderThread(String lua) throws Exception {
        J2SEPlatform platform = new J2SEPlatform();
        KahluaTable env = platform.newEnvironment();
        KahluaThread main = new KahluaThread(platform, env);
        KahluaThread other = new KahluaThread(platform, env);
        KahluaTable climate = platform.newTable();
        climate.rawset("rain", 0.5);
        env.rawset("climate", climate);
        Object nested = LuaCompiler.loadstring("climate.rain = climate.rain + 1; return climate.rain", "r.lua", env);
        Object failing = LuaCompiler.loadstring("error('from the render thread')", "f.lua", env);
        env.rawset("newTexture", (JavaFunction) (frame, n) -> {
            Object name = frame.get(0);
            Object[] seen = new Object[3];
            RenderContextQueueItem item = RenderContextQueueItem.alloc(() -> { });
            Thread render = new Thread(() -> {
                seen[0] = climate.rawget("rain");
                seen[1] = other.pcall(nested, new Object[0])[1];
                seen[2] = other.pcall(failing, new Object[0])[0];
                item.invoke();
                item.notifyWaitingListeners();
            }, "render");
            render.setDaemon(true);
            render.start();
            try {
                waitFor(item);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
            assertEquals(0.5, seen[0]);
            assertEquals(1.5, seen[1]);
            assertEquals(Boolean.FALSE, seen[2]);
            return frame.push(name + "+" + climate.rawget("rain"));
        });
        Object chunk = LuaCompiler.loadstring(lua, "map.lua", env);
        CompletableFuture<Object[]> done = new CompletableFuture<>();
        Thread game = new Thread(() -> {
            try {
                done.complete(main.pcall(chunk, new Object[0]));
            } catch (Throwable t) {
                done.completeExceptionally(t);
            }
        }, "game");
        game.setDaemon(true);
        game.start();
        return done.get(10, TimeUnit.SECONDS);
    }

    @Test
    void renderThreadMayUseLuaWhileLuaWaitsForIt() throws Exception {
        assertEquals(List.of(true, "before", "map.png+1.5", "after"), List.of(runWithBusyRenderThread(
                "local a, b = 'before', 'after' local t = newTexture('map.png') return a, t, b")));
    }

    @Test
    void alsoInsideACoroutine() throws Exception {
        assertEquals(List.of(true, true, "map.png+1.5", "after"), List.of(runWithBusyRenderThread(
                "local co = coroutine.create(function() local b = 'after' local t = newTexture('map.png')"
                        + " coroutine.yield(t, b) end) return coroutine.resume(co)")));
    }

    @Test
    void waitOutsideLuaIsLeftToTheGame() throws Exception {
        assertFalse(RenderWait.tryWait(RenderContextQueueItem.alloc(() -> { }), GO_ON));
    }

    @Test
    void theGamesWaitIsPatched() throws Exception {
        String name = "zombie/core/opengl/RenderContextQueueItem";
        byte[] stock = ClassLoader.getSystemResourceAsStream(name + ".class").readAllBytes();
        byte[] patched = new ClassSwapper(Map.of()).transform(null, name, null, null, stock);
        assertNotNull(patched);
        assertEquals(List.of(), ClassFile.of().verify(patched));
        assertTrue(new String(patched, java.nio.charset.StandardCharsets.ISO_8859_1).contains("pzluajit/vm/RenderWait"));
    }
}
