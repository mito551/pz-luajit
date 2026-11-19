# LuaJIT port spike results

Date: 2026-11-19. These are disposable Task 0 findings, not implementation APIs.

## Environment

- Host JVM used for Steps 2-4: OpenJDK 25.0.4.1 (`/usr/bin/java`), with the user's explicit approval.
- LuaJIT commit: `ea9eb7edb5eac4a9d175d74523db34fac0fa5180`.
- Current game files are a Windows/Proton installation at `~/.steam/steam/steamapps/common/ProjectZomboid`; the originally assumed Linux installation was absent.

## Step 2: Panama arithmetic

Built a dynamic `libluajit.so` and loaded it with Java's Panama FFM API. `return 1+1` returned `2.0`: **PASS**.

Java 25 uses `Arena.allocateFrom` and typed `MemorySegment.copy` calls for the string/buffer operations used by the spike.

## Step 3: upcalls and stress

One Panama upcall dispatched protected Lua calls with JIT enabled. Of 1,000,000 calls, exactly 500,000 returned the expected protected-call failure. A separate run performed 1,000,000 Java-to-Lua callback crossings nested to Lua depth 3. The JVM survived both runs; no `jit.off` fallback was used: **PASS**.

## Step 4: crossing cost

Five runs of 1,000,000 operations; values below are medians in nanoseconds per operation.

| Crossing | LuaJIT/Panama | Kahlua |
| --- | ---: | ---: |
| Java -> Lua | 130.0 | 157.3 |
| Lua -> Java | 134.7 | 121.1 |
| rawget | 73.6 | 3.8 |

Lua-to-Java ratio: **1.112x**, below the plan's 3x stop condition: **PASS**.

Kahlua's protected-call benchmark requires a fresh `Object[]{1.0, 2.0}` argument array for every iteration. Its two-element result array may be reused; reusing the argument array lets the prior `{true, result}` result leak into the next addition.

## Step 5: ZombieBuddy integration

Inspected `ZombieBuddy.jar` from the game installation with `javap`.

### Preload contract

- Entry point: `public static void premain(String[] args)` on `<javaPkgName>.PreMain`; ZombieBuddy invokes it with an empty argument array.
- Required main-manifest attribute: `ZB-Preload: true` (trimmed, case-insensitive value).
- Approval: `preload_mods` in `~/.zombie_buddy/config.json`, keyed by mod ID, with `infPath` and `jarPath` values.
- Initial preload does not require the mod to appear in the active-mod list. `Agent.premain` calls `Loader.initConfig()` and `Loader.preloadMods()` before normal mod loading.
- `Loader.addJarToClasspath` uses `Instrumentation.appendToSystemClassLoaderSearch`. Preload classes therefore use the system class loader, whose parent is the platform class loader.
- `Loader.g_instrumentation` is assigned before preload and is non-null when the probe entry point runs.

### Experimental HTTP execution

`experimental` is an agent argument, not a `config.json` key. The inspected host config and planned launch options do not enable it, so HTTP execution is off.

Enable it with agent arguments such as:

```text
-javaagent:ZombieBuddy.jar=experimental,lua_server_port=8000
```

Arguments are comma-separated `key=value` pairs. `lua_server_port` must be nonblank to start HTTP; it accepts a numeric port or `random`/0. `lua_server_host` defaults to `127.0.0.1`. There is no default port while the option is unconfigured.

Endpoint: `POST /lua`, with a UTF-8 Lua body (multipart is also supported). Query parameters:

- `depth=1`
- `chunkname=http_exec`
- `thread=false`
- `sandbox=true`

Successful execution returns JSON with HTTP 200; errors return JSON with HTTP 500.

## Step 6: What is loaded at preload (result: preload delivery FAILS, Plan B adopted)

Probe log: `docs/probe-step6.log`. All 9 shadow-set classes (not just `J2SEPlatform`) are already loaded when a preload mod's `premain` runs.

Cause, from the earlier `pzopt-zb` class-load-cause diagnostic (`/home/mitori/Projects/coding/pzopt-zb/progress.md`): `ZombieBuddy Agent.premain:87 -> Exposer.exposeClass -> zombie.Lua.LuaManager.<clinit>` runs before `Loader.preloadMods` and loads the Kahlua VM core. Fact 6 of the plan was too narrow.

Decision (user, 2026-11-19): Plan B. Deliver as a separate `-javaagent:pz-luajit.jar` listed **before** `-javaagent:ZombieBuddy.jar` in the launch options. `pzopt-zb` already proved this order on this machine (agent first, 0 early classes, ZB retransforms later classes). Hazards recorded there: the JVM skips an agent's transformers for classes loaded during one of that agent's own transforms (never load game classes or write to `System.out` inside the transformer; log to a file); and `pzopt` / PZButter AOT args (`-XX:AOTCacheOutput`, `-Dpzoptpreloader.aotManaged`) in the launcher JSON interact with class swapping and must be off while testing.
