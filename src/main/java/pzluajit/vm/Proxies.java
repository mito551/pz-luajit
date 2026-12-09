package pzluajit.vm;

import java.lang.ref.Cleaner;
import java.lang.ref.WeakReference;
import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.nio.charset.StandardCharsets;

import se.krka.kahlua.j2se.KahluaTableImpl;
import se.krka.kahlua.vm.Coroutine;
import se.krka.kahlua.vm.LuaClosure;
import se.krka.kahlua.vm.Prototype;

import pzluajit.ffi.LuaJit;

import static pzluajit.ffi.LuaJit.LUA_OK;
import static pzluajit.ffi.LuaJit.LUA_REGISTRYINDEX;
import static pzluajit.ffi.LuaJit.LUA_TFUNCTION;
import static pzluajit.ffi.LuaJit.LUA_TNUMBER;
import static pzluajit.ffi.LuaJit.LUA_TTABLE;
import static pzluajit.ffi.LuaJit.LUA_TTHREAD;

/**
 * One Java proxy per Lua table/function/thread while the proxy is alive.
 * Lua side: fwd (weak-keyed table) maps the Lua object to a proxy id.
 * Java side: proxyById holds WeakReferences; a Cleaner queues (ref, id) for
 * drainReleases() to unref from the registry.
 */
public final class Proxies {
    private static final Cleaner CLEANER = Cleaner.create();

    private Proxies() {}

    /** Wrap the Lua value at idx into its proxy. Does not pop idx. */
    static Object wrapAt(MemorySegment l, LuaState s, int idx) {
        s.lock.lock();
        try {
            int base = LuaJit.lua_gettop_ptr(l);
            LuaJit.lua_pushvalue_ptr(l, idx);                 // [.., O]
            LuaJit.lua_rawgeti_ptr(l, LUA_REGISTRYINDEX, s.fwdRef); // [.., O, fwd]
            LuaJit.lua_pushvalue_ptr(l, -2);                  // [.., O, fwd, O]
            LuaJit.lua_rawget_ptr(l, -2);                     // [.., O, fwd, id?]
            int id;
            if (LuaJit.lua_type_ptr(l, -1) == LUA_TNUMBER) {
                id = (int) LuaJit.lua_tonumber_ptr(l, -1);
                LuaJit.lua_settop_ptr(l, base + 1);           // [.., O]
                WeakReference<Object> wr = s.proxyByIdGet(id);
                Object p = wr != null ? wr.get() : null;
                if (p != null) {
                    LuaJit.lua_settop_ptr(l, base);
                    return p;
                }
                // proxy was collected but the Lua object is still alive: reuse the id
            } else {
                LuaJit.lua_settop_ptr(l, base + 1);           // [.., O]
                id = s.proxyNewId();
            }
            int type = LuaJit.lua_type_ptr(l, -1);
            int ref = LuaJit.luaL_ref_ptr(l, LUA_REGISTRYINDEX); // refs and pops O
            // fwd[O] = id
            LuaJit.lua_rawgeti_ptr(l, LUA_REGISTRYINDEX, ref); // [.., O]
            LuaJit.lua_rawgeti_ptr(l, LUA_REGISTRYINDEX, s.fwdRef); // [.., O, fwd]
            LuaJit.lua_pushvalue_ptr(l, -2);                  // [.., O, fwd, O]
            LuaJit.lua_pushnumber_ptr(l, (double) id);
            LuaJit.lua_rawset_ptr(l, -3);
            LuaJit.lua_settop_ptr(l, base);
            Object proxy = makeProxy(s, type, ref, id);
            s.proxyByIdSet(id, new WeakReference<>(proxy));
            registerCleanable(proxy, s, ref, id);
            return proxy;
        } finally {
            s.lock.unlock();
        }
    }

    public static void registerCleanable(Object proxy, LuaState s, int ref, int id) {
        CLEANER.register(proxy, () -> s.proxyReleaseQueue.add(new int[]{ref, id}));
    }

    private static Object makeProxy(LuaState s, int type, int ref, int id) {
        switch (type) {
            case LUA_TTABLE: return new KahluaTableImpl(s, ref, id);
            case LUA_TFUNCTION: return new LuaClosure(s, prototypeFor(s, ref), ref, id);
            case LUA_TTHREAD: return new Coroutine(s, ref, id);
            default: throw new IllegalStateException("pz-luajit: cannot proxy lua type " + type);
        }
    }

    /** Fill a Prototype via the bridge protofn (debug.getinfo "Su"). */
    static Prototype prototypeFor(LuaState s, int ref) {
        MemorySegment l = s.L();
        s.lock.lock();
        try {
            int base = LuaJit.lua_gettop_ptr(l);
            // lua_pcall expects [function, args...]: protofn first, the closure as its argument.
            LuaJit.lua_rawgeti_ptr(l, LUA_REGISTRYINDEX, s.protofnRef); // [protofn]
            LuaJit.lua_rawgeti_ptr(l, LUA_REGISTRYINDEX, ref);          // [protofn, fn]
            int status = LuaJit.lua_pcall_ptr(l, 1, 3, 0);
            if (status != LUA_OK) {
                byte[] msg;
                try (Arena arena = Arena.ofConfined()) {
                    msg = s.tolstringBytes(arena, -1);
                }
                LuaJit.lua_settop_ptr(l, base);
                throw new IllegalStateException("pz-luajit: protofn failed: "
                        + (msg != null ? new String(msg, StandardCharsets.UTF_8) : "?"));
            }
            byte[] source;
            int linedefined;
            int numParams;
            try (Arena arena = Arena.ofConfined()) {
                source = s.tolstringBytes(arena, -3);
                linedefined = (int) LuaJit.lua_tonumber_ptr(l, -2);
                numParams = (int) LuaJit.lua_tonumber_ptr(l, -1);
            }
            String srcStr = source != null ? new String(source, StandardCharsets.UTF_8) : "";
            String filename = srcStr.startsWith("@") ? srcStr.substring(1) : srcStr;
            String file = filename;
            int slash = filename.lastIndexOf('/');
            if (slash >= 0) file = filename.substring(slash + 1);
            LuaJit.lua_settop_ptr(l, base);
            return new Prototype(filename, file, filename, new int[]{linedefined}, numParams);
        } finally {
            s.lock.unlock();
        }
    }
}
