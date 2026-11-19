# PZ LuaJIT Port Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Run all Project Zomboid Build 42 game and mod Lua on LuaJIT instead of Kahlua, 1:1 compatible with Kahlua, on Linux and Windows, in single-player, on dedicated servers and in multiplayer, with no edit to any game class file on disk.

**Architecture:** A separate `-javaagent:pz-luajit.jar`, listed **before** `-javaagent:ZombieBuddy.jar` (or the equivalent `vmArgs` entry), registers a `ClassFileTransformer` that swaps the bytes of all 9 Kahlua VM-core classes at load time, before ZombieBuddy's own premain loads any of them (Task 0 Step 6 proved a ZombieBuddy preload mod is too late). The other 87 Kahlua classes (exposer, converters, `LuaCaller`, standard-library classes) and all game classes stay stock and run unchanged on top of the 9 replacements. The replacements are backed by one native LuaJIT `lua_State` driven through Panama FFM. Lua tables and functions live in LuaJIT; Java sees them as proxies.

**Tech Stack:** Java 25 (`java.lang.foreign`, `java.lang.instrument`, `java.lang.classfile`), LuaJIT 2.1 built from `LuaJIT/` (commit `ea9eb7edb5eac4a9d175d74523db34fac0fa5180`), plain `javac` + shell scripts, JUnit 5 console launcher, mingw-w64 for the Windows DLL, Wine and Proton for Windows verification. No Gradle, no ByteBuddy, no JNI.

**Spec:** `docs/kahlua-dependency-map.md` (sections 1-8 are the summary; Appendix A = `LuaManager`, B = `GlobalObject`, C = Kahlua signatures, D = exposed classes, E = consumers).

**Prior art to read before Task 8:** `/home/mitori/Projects/coding/pzopt-zb/src/pzoptzb/{PreMain,ClassSwapper}.java` and `/home/mitori/Projects/coding/pzopt-zb/SPEC.md` sections 2.1-2.3 and its `progress.md` entries of 2026-10-14 to 2026-10-19. It is a working agent-first class swapper on this machine. Its hazards apply here: the JVM skips an agent's transformers for classes loaded while one of that agent's transformers runs, so the transformer must never load a game class and never write to `System.out`.

**Platform (user decision, 2026-11-19, "Windows first"):** the only installed game is the Windows build running under Proton. The game JVM is Windows, so it loads `lua51.dll`, not `libluajit.so`. Unit tests run on the Linux host JVM (`/usr/bin/java`) against `libluajit.so` and the game jar. The M4 game gate runs under Proton. The Linux game build is not used.

## Paths

| Name | Value |
|---|---|
| `$PZ_GAME` | `/home/mitori/.steam/steam/steamapps/common/ProjectZomboid` (Windows build under Proton) |
| Game jar | `$PZ_GAME/projectzomboid.jar` (read-only input, never copied into this repo) |
| Game JVM | `$PZ_GAME/jre64/bin/java.exe` (Windows, runs under Proton only). Host tests use `/usr/bin/java` (OpenJDK 25). |
| Build JDK | `/usr/bin/javac`, `/usr/bin/javap` (OpenJDK 25.0.4) |
| Client launcher | Steam starts `ProjectZomboid64.exe`, which reads `$PZ_GAME/ProjectZomboid64.json` (`vmArgs`). Game-side paths in `vmArgs` are Windows paths: `Z:\` is the Linux root, `S:\` is `~/.local/share/Steam`. |
| Steam launch options today | `-Xmx7680m -XX:-UseZGC -XX:+UseG1GC -XX:MaxGCPauseMillis=5`. ZombieBuddy is loaded by `-agentlib:zbNative` in `ProjectZomboid64.json`, not by a launch option. |
| ZombieBuddy | `$PZ_GAME/ZombieBuddy.jar` (2.3.4), config in `~/.zombie_buddy/config.json` |
| User dir | `~/Zomboid` is a symlink to `~/.steam/steam/steamapps/compatdata/108600/pfx/drive_c/users/steamuser/Zomboid` (Windows `user.home` = `C:\users\steamuser`). Mods in `~/Zomboid/mods`, logs in `~/Zomboid/Logs`. |
| Steam branch | `42.21` (`BetaKey` in `appmanifest_108600.acf`) |

## Verified Facts

These were measured on 2026-11-10 against the installed game. Do not re-derive them; re-run the command only if a game update changes the jar.

1. **Bootstrap shadowing cannot work.** 19 stock Kahlua classes link to `zombie.*` classes (`KahluaThread` to `zombie.core.Core`, `zombie.Lua.LuaManager`, `zombie.ui.UIManager`; `KahluaTableImpl` to `zombie.GameWindow`; and so on). Classes on the bootstrap path cannot see the application classpath. Replacement classes must be defined by the system class loader, which a load-time `ClassFileTransformer` does.
2. **Kahlua is 96 classes** in the game jar: `vm` 17, `integration` 31, `converter` 6, `j2se` 4, `stdlib` 10, `profiler` 9, `org/luaj/kahluafork` 8, `require` 5, `threading` 3, and 3 singles.
3. **Game classes call only 137 Kahlua members in 20 classes** (computed with `javap -v` over the 305 consumers; the command is Task 5 Step 1). The stock `integration` and `converter` classes need 22 more members of the VM core. Nothing else has to be real.
4. **Consumers cast tables to `KahluaTableImpl` 190 times** and read its public field `delegate` (`java.util.Map`). The table proxy must therefore be the class `se.krka.kahlua.j2se.KahluaTableImpl` itself.
5. **`LuaManager.init()` builds the VM only through constructors and `J2SEPlatform.newEnvironment()`**: `new J2SEPlatform()`, `platform.newEnvironment()`, `new KahluaThread(platform, env)` twice, `new LuaCaller(converterManager)` twice, `new LuaManager$Exposer(...)`. If the replacements keep those signatures, `LuaManager` needs no patch.
6. **`LuaManager.<clinit>` runs before any ZombieBuddy preload mod.** ZombieBuddy `Agent.premain:87 -> Exposer.exposeClass -> zombie.Lua.LuaManager.<clinit>:1047` runs before `Loader.preloadMods` and loads the whole Kahlua VM core. Task 0 Step 6 measured it: all 9 shadow classes are loaded when a preload mod starts (`docs/probe-step6.log`). A preload mod cannot swap them. The transformer must be a separate `-javaagent` that is listed before ZombieBuddy; then no Kahlua class is loaded when it starts (0 of them in the Task 0 Step 7 run). `J2SEPlatform` shape, for `ShapeCheck`: field `private static final J2SEPlatform INSTANCE`; methods `<init>()`, `getInstance()`, `pow(double,double)`, `newTable()`, `newEnvironment()`, `setupEnvironment(KahluaTable)`, `private setupWorkerThread(KahluaTable)`, `<clinit>`.
7. **The game has two own `KahluaTable` implementations**: `zombie.network.PZNetKahluaTableImpl` (constructed in `zombie.core.NetTimedAction`) and `zombie.Lua.LuaBackendClass` (never constructed by a consumer).
8. **Stock Kahlua runs standalone as a test oracle.** With only the game jar on the classpath and the working directory set to `$PZ_GAME`, `new J2SEPlatform().newEnvironment()` plus `LuaCompiler.loadstring` plus `KahluaThread.pcall` works, provided `thread.debugOwnerThread = Thread.currentThread()` is set first. `pcall` returns `{true, results...}` or `{false, message, luaStackTrace, Throwable}`.
9. **A fresh stock environment has 135 names** (globals plus library members). Absent in Kahlua: `next`, `xpcall`, `io`, `debug`, `bit`, `newproxy`, `require`, `load`, `dofile`, `loadfile`, `os.clock`, `math.random`. Present and Kahlua-only: `table.pairs`, `table.ipairs`, `table.wipe`, `table.isempty`, `table.newarray`, `string.split`, `string.trim`, `string.contains`, `string.sort`, `newrandom`, `array.*`, `loadstream`, `bytecodeloader`, `debugstacktrace`, `__classmetatables`.
10. **Kahlua runs the file `stdlib.lua` from the working directory** after registering its Java libraries. That file redefines `assert`, `ipairs`, `pairs`, `table.sort` (a quicksort in Lua), `string.len`, `string.rep`, `string.gmatch`, `math.max`, `math.min`, `coroutine.wrap`.
11. **Kahlua tables are `LinkedHashMap`s**, so `pairs` iterates in insertion order.
12. **The co-op host starts its server child** with `ProcessBuilder` in `zombie.network.CoopMaster`, building the command from `java.home`, `java.class.path` and `RuntimeMXBean.getInputArguments()`. Whether `-javaagent` is forwarded is not known (Task 14).
13. **LuaJIT in this checkout defaults to GC64** on x64 (`LJ_GC64` is on unless `LUAJIT_DISABLE_GC64`), so it does not need memory below 2 GB.
14. **Tools on this machine:** `x86_64-w64-mingw32-gcc`, `wine`, Proton 11.0 are installed. `gradle`, `steamcmd`, `wine64` are not. The dedicated server app (380870) is not installed. The repo is not a git repository; `LuaJIT/` has its own `.git`.
15. **The game launch config already passes `--enable-native-access=ALL-UNNAMED`** (client JSON and `start-server.sh`).

## Decisions (made by the user on 2026-11-10)

- **Delivery:** a separate `-javaagent:pz-luajit.jar` placed before ZombieBuddy (Task 0 Step 6 ruled out a ZombieBuddy preload mod). On this machine the entry goes first in `vmArgs` of `ProjectZomboid64.json`. No `mod.info`, no `preload_mods` entry. The launcher JSON's AOT arguments (`-XX:AOTCacheOutput`, `-Dpzoptpreloader.aotManaged`, `-Xlog:aot`, `-XX:-AOTClassLinking`) and any `pzopt` class swapper conflict and are removed while testing.
- **Compatibility:** Kahlua-exact wherever it does not cost performance. Rule used in this plan: a shim or fallback is allowed when its fast path is at most 5 % slower than the unshimmed native function in `scripts/bench.sh`. Otherwise the native behaviour stays and the difference becomes a row in `docs/lib-diff.md`.
- **Multiplayer:** mixed peers must work. A LuaJIT client joins a stock server, and a stock client joins a LuaJIT server.
- **Windows verification:** the game gate runs under Proton (Task 10); unit tests run on the Linux host, and again under Wine against the Windows JRE (Task 17).

## Known Divergences

Measured with the oracle. Each one is a row in `docs/lib-diff.md` with its test file. Rows D1-D4 are VM-level and stay different. D1 is the one most likely to break mods; see "Open decision" at the end.

| # | Behaviour | Kahlua | LuaJIT | Plan |
|---|---|---|---|---|
| D1 | `pairs` order on non-array keys | insertion order | hash order | not shimmed (performance) |
| D2 | `%` with a negative operand | truncates: `7 % -3 == 1`, `-7 % 3 == -1` | floors: `-2`, `2` | not changed |
| D3 | `#` on a table with holes | `#{1,2,nil,4} == 2` | `4` | not changed |
| D4 | `#s` and `..` on strings and numbers | `#"é" == 1`; `1e15 .. ""` is `"1.0E15"` | `2`; `"1e+15"` | not changed (operators cannot be shimmed) |
| D5 | `tostring(number)` for non-integers | `0.30000000000000004`, `1.0E15`, `9.007199254740992E15` | `0.3`, `1e+15`, `9.007199254741e+15` | shim (Task 6) |
| D6 | String functions on non-ASCII text | index by UTF-16 unit, `upper`/`lower` use Java rules | bytes, ASCII only | ASCII native, non-ASCII falls back to stock `StringLib` (Task 6) |
| D7 | Error message and stack trace text | Kahlua format | LuaJIT format | message text kept LuaJIT; trace built to Kahlua's line format (Task 9) |
| D8 | `bytecodeloader` | loads Kahlua bytecode | raises `bytecode not supported` | not supported |

## Global Constraints

- No file inside `$PZ_GAME` is created, edited or deleted, except by the game itself. The only game-side change is the `ProjectZomboid64.json` edit made by `scripts/install-agent.sh` (backup kept, `--remove` restores it); the agent jar lives in this repo's `build/`.
- The 87 stock Kahlua classes outside the shadow set and all 305 consumers (Appendix E) keep their stock bytes.
- Shadow set, exactly these 9 internal names: `se/krka/kahlua/vm/KahluaThread`, `se/krka/kahlua/vm/Coroutine`, `se/krka/kahlua/vm/LuaCallFrame`, `se/krka/kahlua/vm/LuaClosure`, `se/krka/kahlua/vm/Prototype`, `se/krka/kahlua/j2se/KahluaTableImpl`, `se/krka/kahlua/j2se/J2SEPlatform`, `se/krka/kahlua/luaj/compiler/LuaCompiler`, and `se/krka/kahlua/vm/KahluaThread$Entry` (kept identical in shape to stock, because `KahluaThread.profileEntries` names it). Adding a class to the set needs a note in `docs/consumed-kahlua-api.md` saying which stock caller forced it.
- `J2SEPlatform` is stock-shape: the field and method set of fact 6, no lambdas, no nested classes. It is applied with `Instrumentation.redefineClasses`.
- Panama FFM only: no JNI, no C shim, no third-party Lua binding. No variadic C function is bound (`lua_pushfstring`, `luaL_error`). No C `long` appears in a function descriptor (it is 32-bit on Windows).
- A `lua_State` is used by one thread at a time. Every entry takes `LuaState.lock`, a `ReentrantLock`.
- No Java exception unwinds through a native frame. No Lua error unwinds through a Java frame. Inside an upcall, Java calls only C API functions that cannot raise a Lua error: the `lua_raw*` accessors, `lua_push*`, `lua_to*`, `lua_type`, `lua_settop`, `lua_pcall`. Anything that can run a metamethod goes through `lua_pcall`.
- Only `java.lang.Double` crosses as a Lua number, as in Kahlua. Any other `Number` or a `Character` crosses as a userdata handle. The stock converters do the conversion.
- Lua strings become Java `String`s by UTF-8 decoding with malformed input replaced by U+FFFD. Embedded NUL bytes are kept. No path truncates at NUL or throws on malformed bytes.
- The Lua global environment contains exactly the Kahlua names of fact 9 plus what stock game code registers. `io`, `os.execute`, `os.remove`, `os.rename`, `os.exit`, `os.getenv`, `os.tmpname`, `package`, `require` (native), `debug`, `ffi`, `jit`, `bit`, `dofile`, `loadfile`, `load`, `string.dump`, `newproxy`, `next`, `xpcall`, `module`, `gcinfo` are not reachable from game Lua. `loadstring` rejects any chunk whose first byte is `\27`.
- The transformer and everything it calls log to `~/Zomboid/pz-luajit.log` only, never to `System.out` or `System.err`.
- Global function names, table layouts, `LuaManager.loaded` / `loadedReturn` / `RunLua` semantics are those of the stock classes, which are not replaced.
- Do not write mods that work around redundant game entries. Ask first. (The `-javaagent` entry is the delivery vehicle of this project, not a workaround.)
- System packages are installed with `dnf`.
- When a stock game method cannot work on top of the shadow classes, stop, write the finding to `docs/boot-log-notes.md`, and ask the user. Do not add a bytecode patch on your own.

## Review Focus

- **Cross-heap cycles leak.** A Java object holds a table proxy (`UIElement.table`), and that Lua table holds the Java object back (`self.javaObject`). Neither collector can free the pair. A person opening and closing the inventory for an hour expects memory to stay flat. Pinned by `BridgeTest.crossHeapCycleIsCounted` (Task 3) and the leak gate in Task 10 Step 4.
- **Sandbox escape.** A Workshop mod calling `loadstring` with LuaJIT bytecode, or reaching `ffi`, must get an error, not native code execution. Pinned by `LibTest.bytecodeRejected` and `LibTest.forbiddenNamesAbsent` (Task 6).
- **Java exception inside a Java function called from Lua** must become a Lua error that `pcall` catches, and the JVM must stay alive. Pinned by `BridgeTest.javaExceptionBecomesLuaError` (Task 3).
- **A handle reused after its userdata became garbage** but before `__gc` ran must not release the live object. Pinned by `BridgeTest.resurrectionKeepsLiveHandle` (Task 3).
- **A game update changes a stock class** in the shadow set. The person expects the game to start stock with a clear log line, not crash at the main menu. Pinned by `PreMainTest.stockHashMismatchLeavesGameStock` (Task 8).

## Milestones

| | Content | Tasks |
|---|---|---|
| M0 | Spike: the mechanisms work on this machine | 0 |
| M1 | VM core: state, bridge, proxies | 1-4 |
| M2 | Shadow classes, library parity, stock exposer runs | 5-7 |
| M3 | Delivery through ZombieBuddy | 8-9 |
| M4 | Single-player game boots and plays on Linux | 10 |
| M5 | Dedicated server and multiplayer | 11-15 |
| M6 | Windows | 16-19 |

Stop after each milestone and report to the user.

---

## File Structure

```
.gitignore                         LuaJIT/, build/, lib/, native/
native/LUAJIT_COMMIT               the commit hash the build script checks
scripts/build-luajit.sh            <linux|windows>: clean export of LuaJIT/, make, copy to native/<target>/
scripts/build.sh                   javac everything, run ShapeCheck, write build/pz-luajit.jar (the agent jar)
scripts/test.sh                    [junit args]: compile tests, run JUnit console launcher, cwd = $PZ_GAME
scripts/bench.sh                   <file.lua>: ns/op on LuaJIT and on the stock oracle
scripts/api-diff.sh                writes docs/consumed-kahlua-api.md
scripts/install-agent.sh           [--remove] backs up ProjectZomboid64.json, inserts/removes the -javaagent entry first in vmArgs and strips the AOT args
scripts/run-pz.sh                  [--stock] sets enabled in pz-luajit.properties, starts the game with `steam -applaunch 108600`, waits for the log, copies logs to build/runs/
scripts/run-server.sh              starts zombie.network.GameServer with ZombieBuddy
scripts/test-wine.sh               runs the same JUnit launcher under Wine
src/main/java/pzluajit/PreMain.java            the `premain(String, Instrumentation)` agent entry; no reference to pzluajit.vm or pzluajit.ffi
src/main/java/pzluajit/agent/ClassSwapper.java the transformer
src/main/java/pzluajit/agent/ShadowIndex.java  reads /shadow.idx (internal name + stock SHA-256)
src/main/java/pzluajit/ffi/NativeLib.java      picks, extracts and loads the native library
src/main/java/pzluajit/ffi/LuaJit.java         downcall MethodHandles
src/main/java/pzluajit/vm/LuaState.java        lua_State owner, lock, dispatch upcall, pcall
src/main/java/pzluajit/vm/Handles.java         Java object <-> int id
src/main/java/pzluajit/vm/Marshal.java         Java value <-> Lua stack slot
src/main/java/pzluajit/vm/Proxies.java         Lua table/function/thread <-> Java proxy, by id
src/main/java/pzluajit/vm/Libs.java            builds the game environment (Task 6)
src/main/java/se/krka/kahlua/...               the 9 shadow classes
src/main/resources/pzluajit/bridge.lua         Lua side of the bridge and the library shims
src/test/java/pzluajit/...                     JUnit tests, one class per task
src/test/java/pzluajit/oracle/KahluaOracle.java   stock Kahlua in an isolated class loader
src/test/lua/diff/*.lua            differential corpus
src/test/lua/bench/*.lua           benchmarks
tools/ShapeCheck.java              compares a shadow class file's member set with the stock one
docs/spike-results.md, docs/consumed-kahlua-api.md, docs/lib-diff.md, docs/boot-log-notes.md
```

In the jar, the 9 shadow class files are stored as `shadow/<internal name>.class`, not at their normal path, so no class loader can pick them up by accident. In `build/classes` they sit at their normal path, and `scripts/test.sh` puts `build/classes` before the game jar on the classpath, so unit tests before Task 8 get the shadows by classpath order with no agent.

---

# Part 1: Single-player on Windows (Proton), unit tests on the Linux host

### Task 0: Spike

Proves the mechanisms that the rest of the plan depends on. Each step has a pass rule and a rule for what to do on failure. Code goes in `spike/` and is deleted at the end; only `docs/spike-results.md` is kept.

**Files:**
- Create: `docs/spike-results.md`, `.gitignore`, `native/LUAJIT_COMMIT`

- [x] **Step 1: `git init`**, write `.gitignore` (`LuaJIT/`, `build/`, `lib/`, `native/*/`, `spike/`) and `native/LUAJIT_COMMIT` containing `ea9eb7edb5eac4a9d175d74523db34fac0fa5180`. Commit the existing `docs/`.
- [x] **Step 2: Panama + LuaJIT.** Build `libluajit.so` by hand (`make -C <copy of LuaJIT> BUILDMODE=dynamic`). A Java `main` on `$PZ_GAME/jre64/bin/java --enable-native-access=ALL-UNNAMED` loads it with `SymbolLookup.libraryLookup(Path, Arena.global())`, runs `luaL_loadbuffer` + `lua_pcall` on `return 1+1`, and reads `2.0` with `lua_tonumber`. Pass: prints `2.0`. On failure: stop and report.
- [x] **Step 3: Upcall as `lua_CFunction`.** Register one Panama upcall stub with `lua_pushcclosure` as global `dispatch`. The Java side catches every `Throwable` and returns results as `false, message` or `true, value`. Lua wrapper: `local function finish(ok, ...) if ok then return ... end error((...), 0) end` and `function f(...) return finish(dispatch(...)) end`. Run `for i = 1, 1e6 do local ok = pcall(f, i % 2 == 0) end` where the Java side throws when the argument is true, with the JIT on. Pass: the loop completes, 500,000 calls returned `false`, the JVM is alive. Then run the same loop where the Java side calls back into Lua with `lua_pcall` (nesting depth 3). Pass: completes. On failure: retry with `jit.off()` on the wrapper only and record the cost; if that also fails, stop and report.
- [x] **Step 4: Crossing cost.** With the Step 3 setup, measure ns/op over 1e6 iterations, median of 5 runs, for: (a) Java calls a Lua function with 2 number arguments; (b) Lua calls the Java upcall with 2 number arguments and gets a number back; (c) Java reads a string key from a Lua table with `lua_pushlstring` + `lua_rawget`. Measure the same three on stock Kahlua (fact 8): `thread.pcall(closure, args)`, a `JavaFunction` in the environment, `table.rawget("key")`. Record all six numbers. Rule: if (b) on LuaJIT is more than 3 times slower than on Kahlua, stop and report before continuing.
- [x] **Step 5: ZombieBuddy preload contract.** Run `javap -cp $PZ_GAME/ZombieBuddy.jar -p -c me.zed_0xff.zombie_buddy.Loader` and read `preloadMods`. Record in `spike-results.md`: the exact entry method name and descriptor it invokes on `<javaPkgName>.PreMain`; the manifest attribute it requires (`ZB-Preload`); the `config.json` key that approves a preload mod (`preload_mods`); whether the mod must also be in the active mod list; which class loader loads the mod jar and what its parent is; whether `me.zed_0xff.zombie_buddy.Loader.g_instrumentation` is non-null at that point. Also record whether ZombieBuddy's `experimental` option is on in `~/.zombie_buddy/config.json`, and the port and request format of its Lua HTTP endpoint (`patches/experimental/http/LuaHandler`), which Task 10 uses.
- [x] **Step 6: What is loaded at preload.** Done 2026-11-19, result in `docs/spike-results.md` and `docs/probe-step6.log`: all 9 shadow classes are loaded when a preload mod starts, so the preload delivery is dropped and Plan B (separate `-javaagent` before ZombieBuddy) is used.
- [ ] **Step 7: Swap by agent (Plan B).** `spike/pz-luajit-spike.jar` is a `Premain-Class` agent whose transformer adds the static field `PZLUAJIT` (type `pzluajitspike.Helper`) to `se/krka/kahlua/vm/Prototype` and makes `J2SEPlatform.pow` return `-1.0`. Back up `$PZ_GAME/ProjectZomboid64.json`, put `-javaagent:Z:\...\pz-luajit-spike.jar` first in `vmArgs`, remove the AOT args, ask the user to start the game to the main menu and quit, then restore the JSON from the backup. Pass, read from `~/Zomboid/pz-luajit-probe-agent.log`: 0 Kahlua classes loaded at agent `premain`; `Prototype.PZLUAJIT` present with the helper type loaded by the system class loader; `J2SEPlatform.pow(2,2)=-1.0`; the game reaches the main menu. Passed on the host JVM against the game jar (2026-11-19). On failure: stop and report with the log.
- [ ] **Step 8: Clean up.** The preload probe mod is out of `~/Zomboid/mods`. Restore the launcher JSON, delete `spike/`, commit `docs/spike-results.md`.

---

### Task 1: Build scripts and native library

**Files:**
- Create: `scripts/build-luajit.sh`, `scripts/build.sh`, `scripts/test.sh`, `src/main/java/pzluajit/ffi/NativeLib.java`
- Test: `src/test/java/pzluajit/NativeLibTest.java`

**Interfaces:**
- Produces:
  - `scripts/build-luajit.sh linux` writes `native/linux-x86_64/libluajit.so`. It fails if `git -C LuaJIT rev-parse HEAD` differs from `native/LUAJIT_COMMIT`. It builds in `build/luajit-linux/`, a fresh `git -C LuaJIT archive HEAD` export, with `make BUILDMODE=dynamic`. `LUAJIT_ENABLE_LUA52COMPAT` stays off.
  - `scripts/build-luajit.sh windows` (Windows first: this is the DLL the game loads) builds in `build/luajit-windows/`, a fresh export, with `make HOST_CC=gcc CROSS=x86_64-w64-mingw32- TARGET_SYS=Windows BUILDMODE=dynamic TARGET_LDFLAGS=-static-libgcc`, and copies `src/lua51.dll` to `native/windows-x86_64/lua51.dll`. `x86_64-w64-mingw32-objdump -p` must list only `KERNEL32.dll` and `msvcrt.dll` (or `api-ms-win-crt-*`/`ucrtbase.dll`); if `libgcc_s_seh-1.dll` or `libwinpthread-1.dll` appears, fix the link flags and do not ship extra DLLs.
  - `scripts/build.sh` compiles `src/main/java` to `build/classes` with `javac --release 25 -cp $PZ_GAME/projectzomboid.jar`, copies `src/main/resources` and `native/*/` (as `native/<target>/<file>`) into it. The jar step is added in Task 8.
  - `scripts/test.sh [args]` downloads `junit-platform-console-standalone-1.11.4.jar` from Maven Central into `lib/` if missing, compiles `src/test/java`, then runs from the directory `$PZ_GAME`: `java --enable-native-access=ALL-UNNAMED -cp build/classes:build/test-classes:lib/junit...jar:$PZ_GAME/projectzomboid.jar org.junit.platform.console.ConsoleLauncher execute --scan-classpath build/test-classes "$@"` with absolute paths. `JAVA` defaults to `/usr/bin/java`; `JAVA=$PZ_GAME/jre64/bin/java` must also work.
  - `final class NativeLib { static Path resolve(); }` returns the path in system property `pzluajit.lib` if set. Otherwise it picks `native/linux-x86_64/libluajit.so` or `native/windows-x86_64/lua51.dll` from `os.name`/`os.arch`, extracts that resource to `~/Zomboid/pz-luajit/native/<first 16 hex of SHA-256>/<file>` unless a file of the same length is already there, and returns it. Any other OS or architecture throws `UnsupportedOperationException("pz-luajit: unsupported platform <os.name>/<os.arch>")`.

- [ ] **Step 1: Write tests.** `resolveReturnsExistingFile` (the returned path exists and its size is over 300,000 bytes); `resolveTwiceReturnsSamePath`; `unsupportedPlatformThrows` (set `os.name` to `Mac OS X` for the call; expect the message above); `windowsLibraryIsPackaged` (the resource `/native/windows-x86_64/lua51.dll` exists in `build/classes` and starts with bytes `4D 5A`).
- [ ] **Step 2: Run `scripts/test.sh`.** Expected: FAIL, `NativeLib` missing.
- [ ] **Step 3: Write the three scripts and `NativeLib`.** Run `scripts/build-luajit.sh linux && scripts/build-luajit.sh windows && scripts/build.sh`, then the `objdump` check.
- [ ] **Step 4: Run `scripts/test.sh`.** Expected: 4 tests pass.
- [ ] **Step 5: Commit.**

---

### Task 2: Binding layer and `LuaState`

**Files:**
- Create: `src/main/java/pzluajit/ffi/LuaJit.java`, `src/main/java/pzluajit/vm/LuaState.java`, `src/main/java/pzluajit/vm/LuaException.java`
- Test: `src/test/java/pzluajit/LuaStateTest.java`

**Interfaces:**
- Consumes: `NativeLib.resolve()`.
- Produces:
  - `final class LuaJit` with one `static final MethodHandle` per bound C function, named as in C (`lua_pcall`, `luaL_loadbuffer`, ...). Bind only what a task needs.
  - `public final class LuaState implements AutoCloseable`:
    - `public static LuaState create()`: `luaL_newstate`, `luaL_openlibs`. No game libraries yet (Task 6).
    - `public final ReentrantLock lock`
    - `public MemorySegment L()`
    - `public byte[][] doStringRaw(String chunkName, byte[] src) throws LuaException`: loads with chunk name `"@" + chunkName`, calls, returns each result as the bytes of `lua_tolstring` (null for a non-string, non-number result). Used by tests in this task only.
    - `public void close()`: `lua_close`; idempotent; any later call on the state throws `IllegalStateException("pz-luajit: state closed")`.
  - `public class LuaException extends RuntimeException` with `public final String luaTrace` (may be null).
  - System property `pzluajit.threadcheck=true` makes `LuaState` log to `~/Zomboid/pz-luajit.log` the name and Java stack of each distinct thread that takes the lock, once per thread.

- [ ] **Step 1: Write tests.** `evalArithmetic` (`return 1+1` gives bytes `"2"`); `syntaxErrorThrows` (`LuaException` message contains `chunk1:1:` for chunk name `chunk1`); `nulBytesKept` (`return "a\0b"` gives 3 bytes `61 00 62`); `invalidUtf8Kept` (`return "\255\254"` gives bytes `FF FE`); `lockSerializesThreads` (two threads each run `x = (x or 0) + 1` 1000 times; `return x` gives `"2000"`); `useAfterCloseThrows`; `gc64Enabled` (`return tostring(jit.arch)` gives `x64`, and allocating 3 GB of Java heap first does not make `create()` fail).
- [ ] **Step 2: Run, expect FAIL** (classes missing).
- [ ] **Step 3: Implement.** All native strings are passed as `byte[]` copied into a confined arena per call.
- [ ] **Step 4: Run, expect 7 tests pass.**
- [ ] **Step 5: Commit.**

---

### Task 3: Bridge: handles, marshalling, Java functions

How a Java value appears in Lua, and how Lua calls Java.

- A **Java function** (`se.krka.kahlua.vm.JavaFunction`) appears as a Lua closure made by `wrap(id)` in `bridge.lua`: `function(...) return finish(dispatch(id, ...)) end`. `dispatch` is the single Panama upcall stub. It builds a `LuaCallFrame` over the arguments, calls `JavaFunction.call(frame, nargs)`, and returns `true, results...` or `false, message`. `finish` raises with `error(message, 0)`.
- A **Java object** that is none of `Double`, `Boolean`, `String`, `null`, `JavaFunction`, a proxy (Task 4) appears as a full userdata holding its 4-byte handle id. There is at most one live userdata per Java object (a weak-valued Lua table id to userdata), so `==` and use as a table key behave as in Kahlua. Its metatable is found the way stock `KahluaThread.getmetatable(Object, boolean)` finds it: read that method with `javap -c` and reproduce the class and superclass walk over the `__classmetatables` table. Objects with no class metatable share one default metatable.
- **Release.** `__gc` on a userdata only appends the id to a queue. The queue is drained on the next lock acquisition from Java, never inside the collector.

**Files:**
- Create: `src/main/java/pzluajit/vm/Handles.java`, `src/main/java/pzluajit/vm/Marshal.java`, `src/main/java/se/krka/kahlua/vm/LuaCallFrame.java`, `src/main/resources/pzluajit/bridge.lua`
- Modify: `src/main/java/pzluajit/vm/LuaState.java`
- Test: `src/test/java/pzluajit/BridgeTest.java`

**Interfaces:**
- Consumes: `LuaState`, `LuaJit` from Task 2.
- Produces:
  - `final class Handles`: `int put(Object o)` (returns the current id of `o`, or a new one); `Object get(int id)`; `void release(int id)` (removes the id; removes the object-to-id entry only if it still maps to this id); `int size()`.
  - `final class Marshal`: `static void push(LuaState s, Object v)`; `static Object pop(LuaState s, int idx)` (reads, does not remove). Mapping: `Double` to number and back (always `Double`); `Boolean`; `String` to and from UTF-8 bytes; `null` to and from nil; `JavaFunction` to its wrapper closure and back to the same `JavaFunction`; every other object to and from its userdata. Tables, Lua functions and threads are added in Task 4; until then `pop` throws `UnsupportedOperationException` for them.
  - `LuaState`: `public Object[] pcall(Object fn, Object... args)` returning Kahlua's shape, `{Boolean.TRUE, results...}` or `{Boolean.FALSE, String message, String luaStackTrace, Throwable javaCauseOrNull}`; `public Object[] doString(String chunkName, byte[] src) throws LuaException` (marshalled results); `public void setGlobal(String name, Object v)`; `public int drainReleases()`.
  - `public class LuaCallFrame` (shadow) with the consumed members: `public Object get(int index)`, `public int push(Object a)`, `public int push(Object a, Object b)`, `public Platform getPlatform()`, and the public fields `closure`, `localBase`, `pc` (filled in Task 9). `push` returns the count pushed, as stock does.

- [ ] **Step 1: Write tests.**
  - `javaFunctionCallable`: a `JavaFunction` that pushes `arg0 + 1`; Lua `return f(41)` gives `42.0`.
  - `javaFunctionIdentity`: `setGlobal("f", fn)` then `doString("return f")` returns the same `JavaFunction` instance.
  - `javaObjectIdentity`: the same `Object` set as globals `a` and `b`; `return a == b, ({[a]=1})[b]` gives `true, 1.0`.
  - `javaExceptionBecomesLuaError`: the function throws `IllegalStateException("boom")`; `return pcall(f)` gives `false` and a message containing `IllegalStateException` and `boom`; a following `doString("return 1")` still works.
  - `numberIsDouble`: Lua `1` arrives in Java as `Double` `1.0`. An `Integer` set as a global has `type(x) == "userdata"`.
  - `stringConversion`: Java `"a\0b"` arrives in Lua with `#s == 3`; Lua `"\255"` arrives in Java as `"\uFFFD"`.
  - `handleReleasedAfterGc`: push 10,000 fresh objects, drop them, `collectgarbage()` twice, `drainReleases()`; `Handles.size()` is below 100.
  - `resurrectionKeepsLiveHandle`: push object `o` as a local in a chunk that returns nothing, `collectgarbage("collect")` without draining, `setGlobal("o", o)`, then `drainReleases()`; `return o` still returns `o`.
  - `crossHeapCycleIsCounted`: a Java object holds a table proxy (use `setGlobal` plus a Lua table until Task 4 lands; finish this test in Task 4) and the table holds the object; after dropping all other references and collecting on both sides 3 times, `Handles.size()` did not drop. The test asserts that the leak exists and logs the count, so a later change that fixes it turns the test red and the docs get updated.
  - `nestedCallbackDepth`: Lua calls Java calls Lua, nested 150 deep; completes.
- [ ] **Step 2: Run, expect FAIL.**
- [ ] **Step 3: Implement.** `Handles` uses an `IdentityHashMap<Object,Integer>` and an `Int2Object` array list; both are touched only under `LuaState.lock`. The dispatch upcall catches `Throwable`, pushes `false` and `t.toString()`, and stores `t` in a field of `LuaState` so `pcall` can return it as the fourth element.
- [ ] **Step 4: Run, expect PASS.**
- [ ] **Step 5: Commit.**

---

### Task 4: Proxies: `KahluaTableImpl`, `LuaClosure`, `Prototype`, `Coroutine`

A Lua table, function or thread that reaches Java becomes a Java proxy. One proxy per Lua object while the proxy is alive: Lua keeps a weak-keyed table object to id, Java keeps id to `WeakReference<proxy>`. The proxy holds a `luaL_ref` registry reference. A `java.lang.ref.Cleaner` queues `(ref, id)` when the proxy is collected; `drainReleases` clears the Lua-side id if it still matches, then calls `luaL_unref`.

**Files:**
- Create: `src/main/java/pzluajit/vm/Proxies.java`, `src/main/java/se/krka/kahlua/j2se/KahluaTableImpl.java`, `src/main/java/se/krka/kahlua/vm/LuaClosure.java`, `src/main/java/se/krka/kahlua/vm/Prototype.java`, `src/main/java/se/krka/kahlua/vm/Coroutine.java`, `src/test/java/pzluajit/oracle/KahluaOracle.java`
- Modify: `Marshal.java`, `LuaState.java`
- Test: `src/test/java/pzluajit/TableTest.java`, `src/test/java/pzluajit/TableWireTest.java`

**Interfaces:**
- Consumes: Task 3.
- Produces:
  - `public final class KahluaTableImpl implements KahluaTable` with every method of the stock interface (`setMetatable`, `getMetatable`, `rawset(Object,Object)`, `rawget(Object)`, `rawset(int,Object)`, `rawget(int)`, `len`, `iterator`, `isEmpty`, `wipe`, `size`, `save(ByteBuffer)`, `load(ByteBuffer,int)`, `save(DataOutputStream)`, `load(DataInputStream,int)`, `getString(String)`), the stock extras consumers call (`rawgetBool(Object)`, `rawgetFloat(Object)`, `rawgetInt(Object)`, `rawgetStr(Object)`, `rawgetTable(Object)`, `tryGetFloat(Object,float)`; copy their defaults for a missing key from the stock bytecode), the stock constructor `KahluaTableImpl(Map)` (creates a new Lua table in the current state and copies the map in), and `public Map<Object,Object> delegate`, a live `AbstractMap` view of the Lua table (`get`, `put`, `remove`, `containsKey`, `size`, `entrySet` over `iterator()`).
  - `public final class LuaClosure` with `public Prototype prototype`, filled at proxy creation from `lua_getinfo(">S")`.
  - `public final class Prototype` with public fields `name`, `file`, `filename` (`String`), `lines` (`int[]`), `locvars` (`String[]`), `numParams` (`int`), `prototypes` (`Prototype[]`). For a Lua function: `filename` is the chunk name without the leading `@`, `file` is its last path segment, `name` is `filename`, `lines` is `{linedefined}`, `locvars` is empty, `prototypes` is empty.
  - `public class Coroutine`: a proxy for a Lua thread. Its consumed methods (`currentCallFrame`, `getCallFrame(int)`, `getCallframeTop`, `getObjectFromStack(int)`, `getTop`) are implemented in Task 9; here they return `null`/`0`.
  - `LuaState`: `public KahluaTableImpl newTable()`, `public KahluaTableImpl globals()`, `public static LuaState current()` (the state made by the most recent `J2SEPlatform.newEnvironment()`; before Task 5, the most recent `create()`).
  - `Marshal`: table, Lua function and thread now map to and from their proxies. A proxy of a different or closed `LuaState` makes `push` throw `IllegalStateException("pz-luajit: value belongs to another Lua state")`. A `KahluaTable` that is not a `KahluaTableImpl` makes `push` throw `UnsupportedOperationException("pz-luajit: foreign KahluaTable <class name>")` until Task 11.
  - `public final class KahluaOracle` (test code): `static Object[] run(String lua)` compiles and `pcall`s the chunk on stock Kahlua loaded by a `URLClassLoader` over the game jar whose parent is the platform class loader, and returns the result array with each value normalised: `Double`, `Boolean`, `String`, `null` as they are; anything else as the string `"<" + KahluaUtil.type(v) + ">"`. `static Object stock(String className)` gives tests reflective access to a stock class. It sets `debugOwnerThread` (fact 8).
  - `KahluaTableIterator` returned by `iterator()` iterates a snapshot of the keys taken when it is created, and reads each value live.

- [ ] **Step 1: Write `TableTest`.** `rawgetRawset` (string, `Double`, `Boolean`, Java object keys); `rawsetNullRemoves`; `intOverloads` (`rawset(1, "a")` is visible in Lua as `t[1]`); `lenOfSequence` (3 for `{1,2,3}`); `sizeCountsAllKeys`; `iteratorSeesAllKeys` (5 keys in, 5 distinct keys out); `wipeDuringIterationDoesNotThrow`; `metatableRoundTrip`; `sameLuaTableSameProxy` (`return t, t` gives two references to one Java object, and a later `return t` gives the same one); `sameFunctionSameProxy`; `proxyReleasedAfterJavaGc` (create 1000 tables from Java, drop, `System.gc()` until the Cleaner ran, `drainReleases()` returns at least 900); `delegateViewIsLive` (`delegate.put("k", 1.0)` is visible in Lua; `delegate.size()` follows Lua writes); `closurePrototypeFilled` (for a function defined on line 3 of chunk `media/lua/x.lua`: `filename` `media/lua/x.lua`, `file` `x.lua`, `lines[0] == 3`); `otherStateRejected`; finish `BridgeTest.crossHeapCycleIsCounted`.
- [ ] **Step 2: Write `TableWireTest`.** The wire format is whatever stock `KahluaTableImpl.save`/`load` do; read both with `javap -c` and reproduce them, including which value types are skipped and how the `int` version argument of `load` changes parsing. Entry order on the wire may differ from stock (D1). For each table in the corpus below, three tests: `shadowSaveStockLoad` (bytes written by the shadow, read by stock through `KahluaOracle.stock`, compared key by key), `stockSaveShadowLoad`, and `streamVariantsMatchBufferVariants`. Corpus: empty table; `{a=1, b="x", c=true}`; numeric keys `1..5` and `-1`, `0.5`; values `0/0`, `1/0`, `-1/0`, `-0.0`, `1e308`; strings `""`, `"\0"`, `"é"`, `"中"`, a 70,000-character string; nesting 5 deep; a table holding a function and a Java object (both must be handled as stock handles them); the `load` version argument at the current world version and at `1`. Take the current world version from `zombie.core.Core` or `IsoWorld` through `javap -constants`.
- [ ] **Step 3: Run both, expect FAIL.**
- [ ] **Step 4: Implement.**
- [ ] **Step 5: Run, expect PASS.** Run `KahluaOracle.run("return 1+1")` in a test of its own (`OracleTest.oracleWorks`, expects `{true, 2.0}`).
- [ ] **Step 6: Commit.**

---

### Task 5: Remaining shadow classes and the API surface

**Files:**
- Create: `scripts/api-diff.sh`, `docs/consumed-kahlua-api.md`, `src/main/java/se/krka/kahlua/vm/KahluaThread.java`, `src/main/java/se/krka/kahlua/vm/KahluaThread$Entry` (as a nested class with the stock shape), `src/main/java/se/krka/kahlua/j2se/J2SEPlatform.java`, `src/main/java/se/krka/kahlua/luaj/compiler/LuaCompiler.java`, `tools/ShapeCheck.java`
- Test: `src/test/java/pzluajit/ApiParityTest.java`, `src/test/java/pzluajit/ThreadTest.java`

**Interfaces:**
- Consumes: Tasks 2-4.
- Produces:
  - `scripts/api-diff.sh` writes `docs/consumed-kahlua-api.md`: every field and method of a shadow-set class that is referenced from outside the shadow set. Inputs: all non-Kahlua classes of the game jar that reference `se/krka/kahlua` or `org/luaj` (Appendix E), the 87 stock Kahlua classes outside the shadow set, `$PZ_GAME/ZombieBuddy.jar`, and every `*.jar` under `~/Zomboid/mods/*/` and `$PZ_GAME/../../../workshop/content/108600/*/` in a `media/java` folder. Method: `javap -cp <jar> -c -p -v <classes>`, then keep constant-pool lines matching `= (Methodref|Fieldref|InterfaceMethodref) .* // (se/krka/kahlua|org/luaj)`, then filter owners to the shadow set. Also resolve members referenced through a game subclass (owner is a game class that extends or implements a Kahlua type). Each row: kind, owner, name, descriptor, source group (`game`, `kahlua-stock`, `zombiebuddy`, `mod:<jar>`), and a status column `real` / `inert`.
  - Status rule: a member is `inert` if its name is one of the debugger members `step`, `stepInto`, `reset`, `lastLine`, `lastCallFrameIdx`, `debugOwnerThread`, `breakpointToggle`, `hasBreakpoint`, `toggleBreakOnChange`, `toggleBreakOnRead`, `hasDataBreakpoint`, `hasReadDataBreakpoint`, `profileEntries`, `profileEntryMap`. Inert fields exist and are never read by the port; inert methods return `false` or do nothing. Everything else in the file is `real`. A member of the stock class that is not in the file is still declared, and throws `UnsupportedOperationException("pz-luajit: <owner>.<name><descriptor>")`.
  - `public class KahluaThread` with the stock public fields and both stock constructors. Real methods map as follows: the `pcall`, `pcallvoid`, `pcallBoolean` families call `LuaState.pcall` and reproduce the stock result and error-reporting behaviour (read the stock bytecode: which variants log through `debugException`, which increment `errorCount` and append to `m_errors_list`); `call(Object, Object, Object, Object)` and `call(Object, Object[])` throw on a Lua error with the exception class stock throws; `tableget(Object, Object)` and `tableSet` honour metamethods through a protected call of a helper in `bridge.lua`; `getmetatable(Object, boolean)`, `setmetatable`, `getEnvironment`, `getPlatform`, `getCurrentCoroutine`, `isLuaMainloop(StackTraceElement)`. `startErrorMessage`, `flushErrorMessage`, `doStacktraceProper`, `debugException` are finished in Task 9.
  - `public class J2SEPlatform implements Platform`, stock-shape. `newTable()` returns `LuaState.current().newTable()`. `newEnvironment()` creates a new `LuaState`, makes it current, calls `Libs.install(state, this)` (Task 6; until then a no-op), and returns `state.globals()`. `setupEnvironment(KahluaTable)` does nothing. `pow` is `Math.pow`. The previous state is not closed explicitly; it closes through its own `Cleaner` when no proxy refers to it.
  - `public class LuaCompiler` with `public static boolean rewriteEvents`, `static LuaClosure loadis(Reader, String, KahluaTable)`, `static LuaClosure loadstring(String, String, KahluaTable)` (both: load the source as chunk `"@" + name`, `lua_setfenv` to the given environment, return the proxy; a syntax error throws the exception class stock throws, with the LuaJIT message), and `static void register(KahluaTable)`.
  - `tools/ShapeCheck <stock jar> <class file>...`: exits non-zero unless each class file has exactly the fields and methods (name, descriptor, access flags) of the same-named class in the stock jar and no `NestMembers` or `BootstrapMethods` attribute. Uses `java.lang.classfile`. `scripts/build.sh` runs it on `J2SEPlatform` and `KahluaThread$Entry`.

- [ ] **Step 1: Write and run `scripts/api-diff.sh`.** Expected: the `game` group has 137 rows over 20 owners before filtering to the shadow set, and the rows from `kahlua-stock` `integration`/`converter` classes include `KahluaThread.pcall:(Ljava/lang/Object;[Ljava/lang/Object;)[Ljava/lang/Object;` and `LuaCallFrame.push:(Ljava/lang/Object;)I`. Commit the generated file.
- [ ] **Step 2: Write `ApiParityTest`.** `everyConsumedMemberExists` parses `docs/consumed-kahlua-api.md` and asserts each row resolves by reflection on the classes in `build/classes` with the same descriptor and with at least the stock access. `shapeCheckPasses` runs `ShapeCheck` on the two stock-shape classes.
- [ ] **Step 3: Write `ThreadTest`.** `initSequenceWorks` runs the six constructor calls of fact 5 (with the stock `KahluaConverterManager` and `LuaCaller`) and then `LuaManager.caller.pcall`-style calls through a stock `LuaCaller` instance: `caller.pcall(thread, closure, 1.0)` returns `{true, 2.0}` for `function(x) return x + 1 end`. `pcallErrorShape` (a Lua `error("x")` gives a 4-element array, `[0] == false`, `[1]` ends with `x`). `pcallErrorCountsLikeStock` (compare the `errorCount` delta with the same call on `KahluaOracle`). `protectedCallReturnsLuaFail` (stock `LuaCaller.protectedCall` returns a `LuaReturn` with `isSuccess() == false` and a non-empty `getErrorString()`). `loadstringSetsEnv`. `syntaxErrorClassMatchesStock`. `secondEnvironmentIsIndependent` (a global set in the first environment is nil in the second; a table proxy of the first is rejected by the second). `tablegetHonoursIndexMetamethod`.
- [ ] **Step 4: Run, expect FAIL. Implement. Run, expect PASS.**
- [ ] **Step 5: Commit.**

---

### Task 6: Library parity

Builds the game environment so that it has exactly Kahlua's names and, within the performance rule, Kahlua's behaviour.

**Files:**
- Create: `src/main/java/pzluajit/vm/Libs.java`, `docs/lib-diff.md`, `scripts/bench.sh`, `src/test/lua/diff/*.lua`, `src/test/lua/bench/*.lua`
- Modify: `src/main/resources/pzluajit/bridge.lua`
- Test: `src/test/java/pzluajit/LibTest.java`, `src/test/java/pzluajit/DiffTest.java`

**Interfaces:**
- Consumes: Tasks 3-5, `KahluaOracle`.
- Produces:
  - `final class Libs { static void install(LuaState s, J2SEPlatform p); }`. Order: (1) run `bridge.lua`, which captures the natives it needs as locals; (2) register the stock libraries into a scratch `KahluaTableImpl` by calling the stock `BaseLib.register`, `StringLib.register`, `TableLib.register`, `MathLib.register`, `OsLib.register`, `RandomLib.register`, `se.krka.kahlua.test.UserdataArray.register`, `LuaCompiler.register` with the signatures seen in fact 6's `setupEnvironment`; (3) build the game globals table from the choice table below; (4) set `_G` and `_VERSION` (the stock string, taken from the oracle); (5) run the file `stdlib.lua` from the working directory as chunk `stdlib.lua`, as stock does.
  - Choice per name, recorded as one row per name in `docs/lib-diff.md` (135 rows):
    - **VM-bound, always native:** `pcall`, `error`, `setmetatable`, `getmetatable`, `rawget`, `rawset`, `rawequal`, `select`, `unpack`, `type`, `getfenv`, `setfenv`, `collectgarbage`, `coroutine.*`, `ipairs`, `pairs`, `table.ipairs`, `table.pairs` (both aliases of the native ones), `table.insert`, `table.remove`, `table.concat`, `assert`, `tonumber`. `loadstring` is native behind a wrapper that raises `bytecode not supported` when the first byte is `\27`.
    - **Always stock** (not performance-relevant, exactness is free): `print`, `os.*`, `newrandom`, `array.*`, `loadstream`, `debugstacktrace`, `string.split`, `string.trim`, `string.contains`, `string.sort`, `table.wipe`, `table.isempty`, `table.newarray`. `bytecodeloader` raises (D8).
    - **Decided by test:** every other name (`tostring`, `string.*` natives, `math.*`). Start native. If its `diff` files pass, it stays native. If they fail, add a shim in `bridge.lua` whose fast path is plain Lua (for a string function: all string arguments are ASCII, checked with one native `find(s, "[\128-\255]")`; for `tostring`: the value is not a number, or is an integer below 2^53 in magnitude) and whose slow path calls the stock function from the scratch table. Then run `scripts/bench.sh` on that function's bench file: shimmed at most 1.05 times the native time keeps the shim; otherwise the function goes back to native and its row says `diverges` with the measured ratio.
  - `scripts/bench.sh <bench.lua>` prints `ns/op` (median of 5 runs of the file's loop) for native LuaJIT, for the installed game environment, and for the oracle.
  - `DiffTest`: each `src/test/lua/diff/<name>.lua` is a chunk returning values. Its first line is `-- expect: same` or `-- expect: diverge D<n>`. The test runs it on the oracle and on a fresh game environment and compares the normalised arrays (Doubles by bit pattern). `same` files must match. `diverge` files must not match, so the documentation cannot go stale.

- [ ] **Step 1: Write `LibTest`.** `namesMatchOracle` (the set of globals and library members of a fresh environment equals the oracle's 135, ignoring the internal worker-thread key that prints as `java.lang.Object@...`); `forbiddenNamesAbsent` (each name in the Global Constraints list is nil, and `("").dump`, `getmetatable("").__index.dump` are nil); `bytecodeRejected` (a chunk made with the unsandboxed `string.dump` is refused by game `loadstring` with `bytecode not supported`); `stdlibLuaWasRun` (`tostring(table.sort)` does not contain `builtin`, which is how LuaJIT prints its native functions, so `table.sort` is the Lua quicksort from `stdlib.lua`); `sortMatchesOracle` (20 elements with a comparator that has ties).
- [ ] **Step 2: Write the diff corpus.** At least these files, each with 5 to 20 return values: `number_tostring` (D5 values from the table above plus `1`, `-1`, `0.5`, `100`, `1e100`, `2^63`); `string_ascii` (`len`, `sub` with negative indices, `byte`, `char`, `rep`, `reverse`, `upper`, `lower`, `find` plain and pattern, `match`, `gmatch`, `gsub` with string, table and function replacements); `string_nonascii` (the same calls on `"é"`, `"жж"`, `"中文"`); `string_format` (`%d` with `3.7`, `%5.2f`, `%s` with nil, number, boolean and table arguments, `%q`, `%x`, `%c`, too few arguments); `tonumber` (`"0x10"`, `" 10 "`, `"1e2"`, `"abc"`, base 2 and 16); `math` (every `math.*` name on `0`, `-0.5`, `2`, `1/0`, `0/0`); `table_lib`; `os_lib` (`os.time` with a fixed table, `os.date` with fixed formats and time `0`); `coroutine` (`create`, `resume`, `yield`, `status`, `wrap`, error inside a coroutine); `metamethods` (`__index`, `__newindex`, `__call`, `__eq`, `__lt`, `__le`, `__concat`, `__len`, `__unm`, `__tostring`, arithmetic); `select_unpack`; `pcall_error` (error with a table value, nested `pcall`, level argument); `setfenv_getfenv`; and one `diverge` file for each of D1-D4.
- [ ] **Step 3: Run, expect FAIL** (`Libs` missing).
- [ ] **Step 4: Implement `Libs`, the wrappers, and `scripts/bench.sh`.** Work through the "decided by test" names as described and fill `docs/lib-diff.md`. A `same` file that cannot be made to pass within the rule is split: the failing return values move to a new `diverge` file with a new D-number and a new row in "Known Divergences" above.
- [ ] **Step 5: Run `scripts/test.sh`, expect PASS.** Report the list of names that ended as `diverges` to the user.
- [ ] **Step 6: Commit.**

---

### Task 7: The stock exposer on the shadow VM

No exposer is written. The stock `LuaJavaClassExposer`, `MethodArguments`, `ReturnValues` and converters run unchanged; this task proves they work on the shadows and fixes the bridge where they do not.

**Files:**
- Test: `src/test/java/pzluajit/ExposerTest.java`, fixtures in `src/test/java/pzluajit/fixtures/`
- Modify: whatever in `pzluajit.vm` or the shadow classes the tests show to be wrong

**Interfaces:**
- Consumes: Tasks 3-6; stock `se.krka.kahlua.integration.expose.LuaJavaClassExposer(KahluaConverterManager, Platform, KahluaTable)`, stock `zombie.Lua.KahluaNumberConverter.install(KahluaConverterManager)`.
- Produces: nothing new. Every test runs once on the port and once on the oracle with the same fixture classes and asserts equal results (`ExposerTest` has a helper `both(String lua)`).

- [ ] **Step 1: Write fixtures and tests.** Fixtures annotated with `zombie.UsedFromLua` as the stock exposer requires (check its `shouldExpose` logic with `javap -c`): a class with static methods, instance methods, overloads by arity and by type (`f(int)`, `f(String)`, `f(Object)`, `f(double, double)`), a varargs method, a public field, a superclass method, a constructor, an enum, a method returning `int`, `float`, `long`, `boolean`, `String`, `null`, an array, a `List`, and a method that throws. Tests: `staticCall`, `instanceCall`, `constructorCall`, `overloadByArity`, `overloadByType`, `nilForObjectParam`, `varargs`, `inheritedMethod`, `enumValuesReachable`, `returnTypesConvert` (each return type above; `int 3` arrives as `3.0`), `wrongArgumentTypeErrorIsCatchable`, `throwingMethodIsCatchable`, `objectReturnedTwiceIsSameUserdata`, `unexposedClassObjectHasNoMethods`, `exposeGlobalFunctions` (a fixture object's annotated methods become globals).
- [ ] **Step 2: Run, expect failures. Fix. Run, expect PASS.**
- [ ] **Step 3: Measure exposure time.** In a test `exposeManyClasses`, expose 971 synthetic distinct classes (generate them with `java.lang.classfile` from one fixture) on both VMs and log both times. Rule: if the port takes more than 3 times as long as the oracle, profile and report before Task 10.
- [ ] **Step 4: Commit.**

---

### Task 8: Delivery as an agent before ZombieBuddy

**Files:**
- Create: `src/main/java/pzluajit/PreMain.java`, `src/main/java/pzluajit/agent/ClassSwapper.java`, `src/main/java/pzluajit/agent/ShadowIndex.java`, `scripts/install-agent.sh`
- Modify: `scripts/build.sh`
- Test: `src/test/java/pzluajit/PreMainTest.java`

**Interfaces:**
- Consumes: `docs/spike-results.md` Steps 6-7 (Plan B, hazards) and `/home/mitori/Projects/coding/pzopt-zb/src/pzoptzb/{PreMain,ClassSwapper}.java`.
- Produces:
  - `scripts/build.sh` now also writes `build/pz-luajit.jar`: `pzluajit/**` and `native/**` at their normal paths; the 9 shadow class files under `shadow/`; `/shadow.idx` with one line per shadow class, `<internal name> <SHA-256 of the stock class bytes in the game jar>`; manifest `Premain-Class: pzluajit.PreMain`, `Can-Redefine-Classes: true`, `Can-Retransform-Classes: true`.
  - `public final class PreMain` with `public static void premain(String args, Instrumentation inst)`, which calls `static void install(Instrumentation inst)`:
    1. If `~/Zomboid/pz-luajit.properties` has `enabled=false`, log `disabled by pz-luajit.properties` and return.
    2. If any JVM argument starts with `-XX:AOTCache=` or `-XX:AOTCacheOutput=`, log and return.
    3. For each `shadow.idx` line, read the stock bytes with `ClassLoader.getSystemResourceAsStream` and compare the hash. On any mismatch log `stock class changed: <name>, game runs stock` and return. (Reading resources loads no game class.)
    4. Collect the loaded shadow-set classes from `inst.getAllLoadedClasses()`. If any is loaded, log `loaded too early: <names>, game runs stock` and return. With the agent listed first this never happens; it fires if the user lists it after ZombieBuddy.
    5. Register `ClassSwapper` with `inst.addTransformer(swapper, false)`. The jar is already on the system class path as the agent jar, so helper classes resolve from the system class loader.
    6. Log `registered: 9 classes`. Nothing else happens in `premain`: no class is loaded, nothing is written to `System.out`/`System.err`.
    7. A daemon thread waits (up to 10 minutes) for `se.krka.kahlua.vm.KahluaThread` to appear in `inst.getAllLoadedClasses()`, then verifies the swap outside any transform: the 7 non-stock-shape classes have the static field `PZLUAJIT`; `new J2SEPlatform().newTable()` returns a `KahluaTableImpl` whose class has that field. It logs `active: 9 classes, LuaJIT <version>`. On failure it logs the reason and calls `Runtime.getRuntime().halt(70)`: a partly swapped VM must not run.
    Steps 1-4 never throw; any `Throwable` there is logged and the game runs stock.
  - `final class ClassSwapper implements ClassFileTransformer`: returns the stored bytes when `loader == ClassLoader.getSystemClassLoader()` (or `null` while the application loader is still being set up, as the pzopt-zb swapper handles it), `classBeingRedefined == null`, and the name is in the index; otherwise `null`. It catches `Throwable` and returns `null`. It logs to the file log only, and never loads a class that is not already needed.
  - Every shadow class except the two stock-shape ones (`J2SEPlatform`, `KahluaThread$Entry`) declares `public static final String PZLUAJIT = "1";`. `J2SEPlatform` is stock-shape and is swapped at load like the rest (no redefinition, because the agent runs first).
  - `scripts/install-agent.sh` backs up `$PZ_GAME/ProjectZomboid64.json` to `ProjectZomboid64.json.bak-pzluajit` if that backup does not exist, inserts `-javaagent:<Windows path of build/pz-luajit.jar>` (`Z:\...`) as the first `vmArgs` entry, and removes the four AOT args listed in the Decisions section. `scripts/install-agent.sh --remove` restores the backup. The script refuses to run if the game is running (`pgrep -f ProjectZomboid64`).

- [ ] **Step 1: Write `PreMainTest`.** Each test starts a child JVM on the host with `-javaagent:build/pz-luajit.jar`, classpath `$PZ_GAME/projectzomboid.jar`, working directory `$PZ_GAME`, `user.home` pointed at a temp directory, and a small main class.
  - `swapsAllNine`: the main touches `LuaManager`'s six constructor calls (fact 5) and prints whether `KahluaTableImpl` has field `PZLUAJIT`; expect `true` and a log line starting `active: 9 classes`.
  - `agentAfterEarlyLoaderLeavesGameStock`: a 10-line test agent listed first loads `KahluaThread`; expect `loaded too early: se/krka/kahlua/vm/KahluaThread` and no swap.
  - `stockHashMismatchLeavesGameStock`: a jar built with one wrong hash in `shadow.idx`; expect the log line `stock class changed` and `KahluaTableImpl` without the field.
  - `killSwitch`: `enabled=false`; expect `disabled by pz-luajit.properties`.
  - `oracleLoaderIsNotSwapped`: a `URLClassLoader` over the game jar still gets the stock `KahluaTableImpl`.
  - `nothingOnStdout`: the child's stdout and stderr contain no line with `pz-luajit`.
  - `installAgentRoundTrip`: `install-agent.sh` and `--remove` run against a temp copy of `ProjectZomboid64.json` (path through `PZ_JSON`) give back the original bytes; the `-javaagent` entry is first after install and the AOT args are gone.
- [ ] **Step 2: Run, expect FAIL. Implement. Run, expect PASS.**
- [ ] **Step 3: Run the whole suite through the agent.** `AGENT=1 scripts/test.sh` adds `-javaagent:build/pz-luajit.jar` and removes `build/classes/se` from the classpath (it keeps `pzluajit` test helpers). Expected: every earlier test passes, which proves the jar layout.
- [ ] **Step 4: Commit.**

---

### Task 9: Error reporting and stack traces

Stock `LuaManager` builds Lua stack traces by walking `Coroutine`, `LuaCallFrame`, `LuaClosure.prototype`. The shadows present a snapshot of the LuaJIT stack in that shape so the stock code needs no patch.

**Files:**
- Modify: `Coroutine.java`, `LuaCallFrame.java`, `KahluaThread.java`, `LuaState.java`
- Test: `src/test/java/pzluajit/TraceTest.java`

**Interfaces:**
- Consumes: Tasks 3-5.
- Produces:
  - `Coroutine.getCallframeTop()` returns the Lua call depth from `lua_getstack`. `getCallFrame(int i)` returns a `LuaCallFrame` snapshot for Kahlua index `i` (0 is the outermost frame, as in stock). `currentCallFrame()` is the innermost. Each snapshot has `closure` (the `LuaClosure` proxy, or null for a C function), and `pc` set so that the expression stock code uses for the current line yields `currentline`. Read `LuaManager.getLuaStackTraceCallFrames`, `getLuaStackTraceStrings`, `getLuaStackStrace`, `insertAnyLuaTraceElements` and `KahluaUtil.rawToStackTraceElement` with `javap -c` to find that expression (it indexes `closure.prototype.lines`), and build `prototype.lines` and `pc` to satisfy it. Record the expression in `docs/consumed-kahlua-api.md`.
  - `LuaCallFrame.getLocalVarCount()`, `getLocalVarName(int)`, `getLocalVarStackIndex(int)` come from `lua_getlocal`. `Coroutine.getTop()` and `getObjectFromStack(int)` are consistent with those indices.
  - `KahluaThread.startErrorMessage`, `flushErrorMessage`, `doStacktraceProper`, `debugException` call the same `zombie.*` logging methods as stock, in the same order. `pcall`'s third result element is a trace with one line per Lua frame in Kahlua's line format (take the format from an oracle run: `at <function> \nat <file>:<line>`).
  - `KahluaThread.currentfile`, `currentLine`, `lastCallFrame` are updated when an error is reported.

- [ ] **Step 1: Write tests.** `callFrameTopCountsLuaFrames` (a `JavaFunction` called 3 Lua functions deep sees `getCallframeTop() >= 3`); `frameReportsFileAndLine` (chunk `media/lua/a.lua`, call on line 7: the innermost Lua frame's stock-style line expression gives `7`, `closure.prototype.filename` is `media/lua/a.lua`); `rawToStackTraceElementWorks` (stock `KahluaUtil.rawToStackTraceElement(frame)` returns an element with that file and line); `localsVisible` (`local a, b = 1, "x"` then a call into Java: names `a`, `b` and values `1.0`, `"x"`); `traceLineFormatMatchesOracle` (same erroring chunk on both; equal number of trace lines, and each line matches `^at .+:\d+$` or the oracle's function-line form); `errorInCallbackIsLoggedNotThrown` (stock `LuaCaller.pcallvoid` on an erroring function returns normally and `KahluaThread.errorCount` rises by the same amount as on the oracle).
- [ ] **Step 2: Try `LuaManager` headless.** In a child JVM with the agent, call `zombie.Lua.LuaManager.init()` with a 60-second timeout. If it completes, add `TraceTest.luaManagerStackTraceStrings`: inside a `JavaFunction` called from chunk `media/lua/a.lua`, the stock `LuaManager` stack-trace method (take its exact name and descriptor from Appendix A) returns a list with an entry naming `media/lua/a.lua` and note in `docs/boot-log-notes.md` that `LuaManager.init()` is usable in tests. If it does not complete, note that, and these checks move to Task 10 Step 2.
- [ ] **Step 3: Run, expect FAIL. Implement. Run, expect PASS.**
- [ ] **Step 4: Commit.**

---

### Task 10: Boot the real game (M4 gate)

**Files:**
- Create: `scripts/run-pz.sh`, `docs/boot-log-notes.md`

**Interfaces:**
- `scripts/run-pz.sh [--stock]` sets `enabled=true` or `enabled=false` in `~/Zomboid/pz-luajit.properties`, runs `scripts/install-agent.sh`, starts the game with `steam -applaunch 108600` (the user may start it from Steam instead), waits until the game process has exited, and copies `~/Zomboid/console.txt` and `~/Zomboid/pz-luajit.log` to `build/runs/<timestamp>/`. The game runs under Proton with the Windows JVM and `lua51.dll`.

Steps that need a person at the game window are marked **(user)**: ask the user to do the action, then read the logs yourself.

- [ ] **Step 1: Stock baseline.** `scripts/install-agent.sh`, then `scripts/run-pz.sh --stock`. **(user)** reach the main menu, quit. Through the ZombieBuddy Lua endpoint recorded in Task 0 (if it is not available, ask the user to paste the output of the same snippet from the debug console) record: the number of entries in `LuaManager.loaded`, the sorted list of global names, the count of keys of `__classmetatables`. Save to `build/runs/baseline/`.
- [ ] **Step 2: LuaJIT boot.** `scripts/run-pz.sh`. **(user)** reach the main menu. Pass: `pz-luajit.log` ends with `active: 9 classes`; the game log has no `NoSuchMethodError`, `NoSuchFieldError`, `UnsupportedOperationException: pz-luajit`, `IncompatibleClassChangeError`; the three recorded values equal the baseline (global names compared as sets); the count of Lua error lines in the game log is not higher than in the baseline run. For each failure: reproduce it in a unit test in the owning task's test class, fix, re-run.
- [ ] **Step 3: Play.** **(user)** start a new sandbox game with no mods, play 10 minutes: walk, open the inventory and a container, transfer items, craft one item, enter a vehicle, sleep, save, quit, load the save. Pass: no new error class in the log; the save made on LuaJIT loads on LuaJIT and with `--stock`; a save made with `--stock` loads on LuaJIT. Record average frame time for both from the game's own FPS display in `docs/boot-log-notes.md`.
- [ ] **Step 4: Leak gate.** Add a debug hook: when `~/Zomboid/pz-luajit.properties` has `stats=true`, `LuaState` appends `Handles.size()`, the live proxy count and `collectgarbage("count")` to `pz-luajit.log` every 10 seconds. **(user)** in a running game, open and close the inventory window 200 times (or hold the key for 2 minutes), then stand still 1 minute. Record the three numbers before and after. Rule: if `Handles.size()` after is more than 1.5 times the value before, stop and report the numbers to the user with the retaining path of one leaked object (from a heap dump with `jcmd <pid> GC.heap_dump`). This is the cross-heap cycle of the Review Focus; its fix is a design decision.
- [ ] **Step 5: Mods.** Ask the user which 5 installed Workshop mods to test. Enable them, repeat Steps 2 and 3. Every failure that traces to D1-D4 is listed in `docs/boot-log-notes.md` with the mod name and the Lua line.
- [ ] **Step 6: Commit. Report M4 to the user** with the frame times, the leak numbers and the divergence hits.

---

# Part 2: Dedicated server and multiplayer

Start only after M4 passes. The server runs the same 9 shadow classes; what is new is Java-implemented tables coming from the network layer, the server process itself, and proof that mixed peers interoperate.

### Task 11: Foreign `KahluaTable` implementations

Stock Kahlua treats any `KahluaTable` as a table: `type()` is `"table"`, indexing calls `rawget`/`rawset`, `pairs` uses `iterator()`. `PZNetKahluaTableImpl` and `LuaBackendClass` (fact 7) reach Lua this way.

**Files:**
- Modify: `Marshal.java`, `bridge.lua`, `Libs.java`
- Test: `src/test/java/pzluajit/ForeignTableTest.java`

**Interfaces:**
- Consumes: Tasks 3, 4, 6.
- Produces: `Marshal.push` of a `KahluaTable` that is not a `KahluaTableImpl` pushes a **front table**: an empty Lua table, one per Java object (same canonical map as userdata), whose metatable has `__index` and `__newindex` calling the object's `rawget`/`rawset` through `dispatch`, `__len` (unused by 5.1 for tables, kept for the shims), and a marker field `__pzforeign` holding the handle id. `Marshal.pop` of a front table returns the original Java object. `pairs` and `ipairs` in the game environment become Lua wrappers: if `getmetatable(t)` has `__pzforeign`, iterate through the Java `iterator()`; otherwise return the native iterator triple. `table.pairs`/`table.ipairs` alias the wrappers. `#t` on a front table is `0` (new divergence row; `table.getn` does not exist in Kahlua).

- [ ] **Step 1: Find the real uses.** With `javap -c` list every place a `PZNetKahluaTableImpl` or `LuaBackendClass` instance is passed to `LuaCaller`, `LuaEventManager.triggerEvent`, a `rawset`, or returned from an exposed method. Write the list to `docs/boot-log-notes.md`. If there is none for a class, say so; the front table is still built, because the interface allows it.
- [ ] **Step 2: Write tests** with a small Java `KahluaTable` fixture backed by a `LinkedHashMap`, each run on the port and on the oracle (`both`): `typeIsTable`; `indexReadsThrough`; `newindexWritesThrough` (visible to Java); `pairsIteratesJavaEntries` (3 entries, in insertion order); `ipairsStopsAtFirstNil`; `sameObjectSameFrontTable`; `roundTripReturnsOriginalObject`; `nativeTablesStillUseNativePairs` (`pairs({})` returns a function equal to the native `next` captured by the test harness); and a bench file `pairs_native.lua` for the 5 % rule on the `pairs` wrapper. If the wrapper misses the rule, stop and report: the alternatives are to copy foreign tables into real tables on push (loses write-through) or to accept the cost.
- [ ] **Step 3: Run, expect FAIL. Implement. Run, expect PASS.**
- [ ] **Step 4: Commit.**

---

### Task 12: Server boot gate

**Files:**
- Create: `scripts/run-server.sh`
- Modify: `docs/boot-log-notes.md`

**Interfaces:**
- `scripts/run-server.sh [--stock] [--dir <install dir>] [-- server args]` runs, from the install directory (default `$PZ_GAME`), the command of the stock `start-server.sh` with `-javaagent:ZombieBuddy.jar` added after `-cp ...`: `LD_PRELOAD=libjsig.so jre64/bin/java -cp ./:./projectzomboid.jar -javaagent:ZombieBuddy.jar -Djava.awt.headless=true --enable-native-access=ALL-UNNAMED --add-exports=java.base/jdk.internal.misc=ALL-UNNAMED -Xms2048m -Xmx2048m -XX:+UseZGC -Dzomboid.steam=0 -Dzomboid.znetlog=1 -Djava.library.path=./:./natives/ -XX:-OmitStackTraceInFastThrow -Djava.security.egd=file:/dev/urandom zombie/network/GameServer -servername pzluajit-test -adminpassword pzluajit "$@"`, with `LD_LIBRARY_PATH` as in the stock script. `--stock` sets `enabled=false` first. Server stdout goes to `build/runs/<timestamp>/server.log`. The script never edits `start-server.sh`.

- [ ] **Step 1: Stock server baseline.** `scripts/run-server.sh --stock`. Wait for the log line containing `SERVER STARTED`. Send `quit` on stdin. Record the count of `LuaManager.loaded` entries the server logs (or the count of `Loading: ` lines for Lua files) and the count of Lua error lines.
- [ ] **Step 2: LuaJIT server.** `scripts/run-server.sh`. Pass: `pz-luajit.log` ends with `active: 9 classes`; `SERVER STARTED` appears; both counts equal the baseline; `quit` exits with a saved world and no `hs_err_pid*.log`. If ZombieBuddy does not preload the mod on a server (Task 0 Step 5 recorded whether it needs the active mod list), stop and report: adding the mod to the server's `Mods=` line would force every client to have it, which breaks the mixed-peer decision.
- [ ] **Step 3: Thread check.** Run the server once with `-Dpzluajit.threadcheck=true` for 5 minutes. Pass: `pz-luajit.log` lists exactly one thread that takes the Lua lock after startup. If more, record each stack in `docs/boot-log-notes.md`; they are correct (the lock serialises them) but each is a contention point to report.
- [ ] **Step 4: Dedicated server app.** Install `steamcmd` from `https://steamcdn-a.akamaihd.net/client/installer/steamcmd_linux.tar.gz` into `~/steamcmd`. Run `~/steamcmd/steamcmd.sh +force_install_dir ~/pz-server-linux +login anonymous +app_update 380870 -beta 42.21 validate +quit`. Compare the SHA-256 of the 9 stock classes in `~/pz-server-linux/java/projectzomboid.jar` (find the jar; the layout differs from the client) with `shadow.idx`. If they differ, or the branch is not available anonymously, stop and ask the user. Otherwise copy `ZombieBuddy.jar` next to that jar and repeat Step 2 with `--dir`.
- [ ] **Step 5: Commit.**

---

### Task 13: Network tables and commands

**Files:**
- Test: `src/test/java/pzluajit/NetTableTest.java`
- Modify: whatever the tests show to be wrong

**Interfaces:**
- Consumes: Tasks 4, 11.

- [ ] **Step 1: Find the wire paths.** With `javap -c` on the 43 `zombie.network` consumers (Appendix E) list every call to `KahluaTable.save`, `KahluaTable.load`, `KahluaTableImpl.save`, `KahluaTableImpl.load`, and every other place a table is written to a `ByteBuffer` field by field (for example in `PZNetKahluaTableImpl` and in the client/server command packets). Write the list to `docs/boot-log-notes.md` with the packet class for each.
- [ ] **Step 2: Write tests.** For each path in the list that does not go through `save`/`load` (those are covered by `TableWireTest`), one test in the style of `TableWireTest`: bytes written by the stock packet code reading a shadow table are decoded by stock code into an oracle table and compared, and the reverse. Include a table with 1,000 entries, a table nested 5 deep, and the corpus strings of Task 4. If a packet class cannot be instantiated outside a running game, record that and cover it in Task 14 instead.
- [ ] **Step 3: Run, fix, expect PASS. Commit.**

---

### Task 14: Mixed-peer matrix

Three runs on localhost with `-Dzomboid.steam=0`, no mods. The agent starts the server; the user drives the client. For each run the agent reads both logs.

| Run | Server | Client |
|---|---|---|
| A | LuaJIT (`scripts/run-server.sh`) | LuaJIT (`scripts/run-pz.sh`) |
| B | LuaJIT | stock (`scripts/run-pz.sh --stock`) |
| C | stock (`scripts/run-server.sh --stock`) | LuaJIT |

- [ ] **Step 1: Run A, B, C.** **(user)** for each: connect to `127.0.0.1` with the account `pzluajit` / `pzluajit`, create a character, then do this checklist: say a line in chat; pick up an item from the ground; move 5 items between inventory and a container; do one timed action that takes over 2 seconds (for example barricade or read); open the crafting window and craft one item; get in and out of a vehicle; as admin run `/additem Base.Axe` from chat; disconnect; reconnect.
  Pass per run: the client log has no `checksum` failure line and no disconnect reason; both logs have no error class from the Task 10 Step 2 list; the Lua error line count on each side is not higher than in a stock-server, stock-client run of the same checklist (do that run once as the baseline, run 0); after reconnect the character still holds the crafted item and the axe.
- [ ] **Step 2: Co-op host.** `scripts/run-pz.sh`, **(user)** Host a game from the main menu. While it runs: `ps -eo args | grep zombie.network.GameServer`. Record whether the child's command line contains `-javaagent`. If it does, check that the child's `pz-luajit.log` section ends with `active: 9 classes` and repeat the checklist. If it does not, the hosted server runs stock Kahlua, which is run C and already passes; record this in `docs/boot-log-notes.md` as the expected behaviour for hosted co-op.
- [ ] **Step 3: Soak.** Run A again; **(user)** stay connected and idle for 30 minutes with `stats=true` on both sides. Pass: on the server, `Handles.size()` at minute 30 is at most 1.5 times its value at minute 5, and resident memory (`ps -o rss`) grew by less than 300 MB between those points.
- [ ] **Step 4: Commit the notes. Report M5 to the user.**

---

### Task 15: Server documentation

**Files:**
- Create: `README.md` sections "Install (client)", "Install (dedicated server)", "Turning it off", "Known differences from Kahlua"

- [ ] **Step 1: Write the sections** for technical users and mod developers. Client: install ZombieBuddy, then run `scripts/install-agent.sh` (or put `-javaagent:<path>\\pz-luajit.jar` before ZombieBuddy's entry yourself). Server: the `-javaagent:ZombieBuddy.jar` line to add to the start script, with the exact position used in `scripts/run-server.sh`; that clients do not need the mod; that hosted co-op behaves as found in Task 14 Step 2. Turning it off: `enabled=false` in `~/Zomboid/pz-luajit.properties`. Known differences: the divergence table, copied from `docs/lib-diff.md`, each with a two-line Lua example.
- [ ] **Step 2: Commit.**

---

# Part 3: Windows hardening (Wine tests, Windows server)

The DLL is built in Task 1 and the client gate runs under Proton in Task 10 (Windows first). What is left here: the Wine unit tests, the Windows dedicated server, and the final README. Start after M4; it does not depend on Part 2 except Task 18.

### Task 16: Build `lua51.dll`

Moved into Task 1 (Windows first): `scripts/build-luajit.sh windows`, the `objdump` import check and `NativeLibTest.windowsLibraryIsPackaged` are Task 1 deliverables. Nothing is left here.

---

### Task 17: Unit tests under Wine

**Files:**
- Create: `scripts/test-wine.sh`
- Test: `src/test/java/pzluajit/WindowsTest.java` (tests guarded by `os.name` starting with `Windows`)

**Interfaces:**
- Consumes: the Windows game install at `$PZ_GAME`, which supplies both a Windows JRE (`jre64/bin/java.exe`) and the Windows game jar (it is the same install the Task 10 gate runs). The Wine tests never write inside it.
- Produces: `scripts/test-wine.sh [args]` runs the JUnit console launcher with `wine $PZ_GAME/jre64/bin/java.exe`, working directory the folder of the Windows `projectzomboid.jar`, classpath entries converted with `winepath -w` and joined with `;`, `WINEDEBUG=-all`, and a dedicated `WINEPREFIX=~/.wine-pzluajit`.

- [ ] **Step 1: Check the Windows install.** The stock hashes of its jar already match `shadow.idx` (Task 8 builds the index from this jar). Check `wine $PZ_GAME/jre64/bin/java.exe -version` prints `25`. If Wine cannot run a 64-bit executable, `sudo dnf install wine` and retry; if it still fails, stop and report.
- [ ] **Step 2: Write `WindowsTest`.** `loadsDll` (`NativeLib.resolve()` ends with `lua51.dll` and `LuaState.create()` works); `extractDirWithNonAsciiHome` (`user.home` set to a temp directory named `Имя 名`; `create()` works); `secondProcessReusesExtractedDll` (a child JVM starts while this one holds the DLL loaded); `errorUnwindLoop` (the Task 0 Step 3 loop, 1e6 iterations: Lua `error` inside `pcall` reached from Java, and the Java-throws variant; completes, JVM alive); `nestedCallbackDepth150`; `luaStackOverflowIsCatchable` (`local function f() return 1 + f() end return pcall(f)` gives `false`); `crlfSource` (a chunk with `\r\n` line ends reports the right line in an error on line 3); `bomSource` (a chunk starting with `EF BB BF` behaves as on the oracle).
- [ ] **Step 3: Run `scripts/test-wine.sh`.** Expected: every test of Parts 1-2 passes, plus `WindowsTest`. `errorUnwindLoop` failing or crashing means LuaJIT's Windows unwinding conflicts with the JVM's exception handlers: stop and report with the crash log; do not work around it by disabling tests.
- [ ] **Step 4: Run `crlfSource` and `bomSource` on Linux too** (remove their guard); expected PASS. Commit.

---

### Task 18: Windows dedicated server under Wine

**Files:**
- Modify: `scripts/run-server.sh` (add `--wine`)

- [ ] **Step 1: Read the stock `StartServer64.bat`** in `~/pz-server-win` and make `scripts/run-server.sh --wine --dir ~/pz-server-win` run the same `java.exe` command under Wine with `-javaagent:ZombieBuddy.jar` added in the same position as on Linux, `ZombieBuddy.jar` copied next to the jar, and `-Dzomboid.steam=0`. The mod folder is read from the Wine user's `Zomboid\mods`; install it there (`scripts/install-mod.sh --home "$(winepath -u 'C:\users\'"$USER")"`; add the `--home` option).
- [ ] **Step 2: Boot.** Pass: the same rule as Task 12 Step 2, and `pz-luajit.log` shows the library path ending in `lua51.dll`.
- [ ] **Step 3: Join.** `scripts/run-pz.sh` on Linux; **(user)** connect to `127.0.0.1` and run the Task 14 checklist. Pass: the Task 14 rule.
- [ ] **Step 4: Commit the notes.**

---

### Task 19: Windows client under Proton (M6 gate)

Task 10 already is the Proton run (Windows first), so no Steam compatibility setting is changed and nothing needs restoring. What is left:

- [ ] **Step 1: Re-run Task 10 Steps 2 and 4** with the final agent jar and `lua51.dll` built by Task 1, from a clean `scripts/install-agent.sh`. Pass: the same rules.
- [ ] **Step 2: Add a "Windows" paragraph to `README.md`**: the agent entry goes first in the launcher's `vmArgs` (`%UserProfile%\Zomboid` for logs), ZombieBuddy's Windows install, and that the gate was run under Proton 11.0, not on native Windows. Commit. **Report M6 to the user.**

---

## Out of scope

- The Lua debugger and profiler (`debugthread` stepping, breakpoints, `se.krka.kahlua.profiler.*`). Their members are inert (Task 5).
- macOS, and Linux or Windows on ARM.
- Exposing LuaJIT's `ffi`, `jit` or `bit` libraries to game Lua.
- A Workshop release and its description.
- Fixing cross-heap cycle leaks, if the Task 10 gate shows them to be a problem. That needs its own design.

## Open decision

**D1, `pairs` order.** Kahlua iterates in insertion order; LuaJIT does not, and making it do so costs performance on every table, which the compatibility decision rules out. Mods that build a list with `pairs` and expect the order they wrote will show a different order. Task 10 Step 5 counts how often this happens with real mods. If it is common, the choice is between an ordered-table mode (slower, exact) and documenting it; that choice is the user's and is not made in this plan.

## Self-review

- **Spec coverage.** Section 1-2 (`LuaManager`): unpatched, verified by Task 5 `initSequenceWorks` and Task 10. Section 3 (`GlobalObject`): exposed by the stock exposer, Task 7 and the Task 10 global-name comparison. Section 4 and Appendix D (971 classes): Task 7 Step 3 and Task 10. Section 5 and Appendix C: Task 5's generated surface. Section 6 and Appendix E: input of `scripts/api-diff.sh`; the 43 `zombie.network` classes again in Task 13. Section 7 (annotations): stock classes, untouched. Section 8 rows: VM core Tasks 2-5, tables Task 4, converters stock, exposure Task 7, compiler Task 5, standard libraries Task 6, require stock (`LuaManager`), profiler out of scope, checksum Task 14.
- **Changes from the previous version of this plan.** Bootstrap shadowing replaced by a load-time swap (fact 1). The Kahlua API re-implementation shrank from "Appendix C" to 9 classes (facts 3-5). The custom exposer was dropped. ByteBuddy patches of `LuaManager` were dropped. `LuaCallFrame` is a real class, not a stub, because it is how every `JavaFunction` receives arguments. Table `save`/`load` moved into Part 1 because save games use it. Gradle replaced by scripts (not installed, and the same launcher has to run under Wine).
- **Names used across tasks.** `LuaState.create/current/pcall/doString/newTable/globals/drainReleases/lock`; `Handles.put/get/release/size`; `Marshal.push/pop`; `Libs.install`; `PreMain.install`; `ClassSwapper`; `ShadowIndex`; `KahluaOracle.run/stock`; field `PZLUAJIT`; property file `~/Zomboid/pz-luajit.properties` with keys `enabled`, `stats`; log `~/Zomboid/pz-luajit.log`.
- **Still unverified, each with the task that settles it:** that an agent listed before ZombieBuddy swaps all 9 classes in the real game (Task 0 Step 7); upcalls under the JIT (Task 0 Step 3); crossing cost against Kahlua (Task 0 Step 4); whether the co-op child gets the agent (Task 14 Step 2); whether branch `42.21` of app 380870 can be downloaded anonymously (Task 12 Step 4); LuaJIT error unwinding inside a Windows JVM (Task 17 Step 3).
