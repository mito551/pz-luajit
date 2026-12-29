package pzluajit.vm;

import java.util.function.BooleanSupplier;
import zombie.core.opengl.RenderContextQueueItem;

/**
 * Tier-B hook for {@code RenderContextQueueItem.waitUntilFinished}: lets go of Lua while the game waits for the
 * render thread. Lua that needs a new texture (opening a map) waits there; a mod that reads a Lua table on the
 * render thread then waited for Lua, and the game froze for good.
 */
public final class RenderWait {
    /** Does the whole wait and returns true, or returns false when this thread is not in Lua. */
    public static boolean tryWait(RenderContextQueueItem item, BooleanSupplier goOn) throws InterruptedException {
        LuaState.ThreadState ts = LuaState.threadState();
        LuaState state = ts.entered;
        if (state == null) {
            return false;
        }
        LuaState.Released released = state.release(ts);
        try {
            item.waitUntilFinished(goOn); // comes back here, now outside Lua, and gets false
        } finally {
            state.retake(ts, released);
        }
        return true;
    }

    private RenderWait() {
    }
}
