# pz-luajit

Runs all Project Zomboid Build 42 game and mod Lua on LuaJIT 2.1 instead of
Kahlua, with no edit to any game file: a small `-javaagent` jar swaps the nine
Kahlua VM-core classes at load time and drives one native LuaJIT `lua_State`
per Kahlua environment through Panama FFM.

Ported to Build 42.23 (Kahlua now carries a `ChunkOrigin` per chunk; see `src/test/resources/consumed-kahlua-api.md`). Last full in-game verification: Build 42.21, single-player and dedicated server, Windows client
under Proton and Linux dedicated server.

## How fast is it?

Synthetic benchmarks of single operations, ns per operation, lower is better. They measure the cost of
that operation, not frame rate. Lua execution, exposed getters/setters and table save/load are faster;
plain `JavaFunction` calls are on par; single Java-side table reads and writes are slower.

| Operation | Stock Kahlua | pz-luajit | |
|---|---:|---:|---|
| `pairs` loop (Lua) | 1064 | 51 | 21x faster |
| `tostring` (Lua) | 1170 | 136 | 8.6x faster |
| `entity:sum4(4 nums)` (exposed method) | 240 | 36 | 6.7x faster |
| `entity:getX()` (exposed getter) | 164 | 32 | 5.1x faster |
| Table wire save (50 entries, nested) | 3054 | 735 | 4.2x faster |
| Table wire load (50 entries, nested) | 4117 | 1572 | 2.6x faster |
| `entity:overload(1, 2)` (overloaded method) | 254 | 165 | 1.5x faster |
| Lua calls `JavaFunction`, two numbers | 88 | 89 | ~1.0x (on par) |
| Java `rawget`, string key hit (cached / cold) | 11 | 25 / ~45 | 2.2x / ~4x slower |
| Java `rawset`, string key | 10 | 48 | 4.8x slower |

Measured 2026-12-22 on a quiet machine (load average about 1.1 on 12 threads), best of two runs; treat the
figures as approximate. `scripts/bench.sh` covers the first two rows, `tools/BoundaryBench.java` the rest.

## Install (client)

`./scripts/build.sh` produces `build/pz-luajit.jar` and a ready-to-share
bundle under `build/dist/pz-luajit/`. This is the player build; see
[Developer build](#developer-build) for the one with the profiler.

`pz-luajit` must be the **first** agent in `ProjectZomboid64.json`'s `vmArgs`
(ahead of ZombieBuddy's `-agentlib:zbNative` entry) because ZombieBuddy triggers
Kahlua class loading before running any mod. On the Windows game (also under
Proton) the entry is `-agentpath:<game>\pz-luajit-agent.dll=<game>\pz-luajit.jar`,
not `-javaagent`: `ProjectZomboid64.exe` sits in the game root, so a first
`-javaagent` cannot find `instrument.dll`'s `java.dll`/`jli.dll`, and copying
those two into the game root loads `java.dll` twice, which breaks ZombieBuddy
("platform encoding not initialized", PZ Butter rejected as invalid ZBS). The
loader DLL (`native/loader/pz-luajit-agent.c`, shipped inside the jar) loads
`instrument.dll` from `jre64\bin` instead. Both installers write this entry.
Do not copy `java.dll`/`jli.dll` into the game folder. Conflicting AOT flags (`-XX:AOTCacheOutput=`, `-Dpzoptpreloader.aotManaged`,
`-Xlog:aot`, `-XX:-AOTClassLinking`) are removed, and the original JSON is
backed up once as `ProjectZomboid64.json.bak-pzluajit`.

Two ways to install it:

### Option A — With ZombieBuddy (optional)

1. Copy `build/dist/pz-luajit/mods/PZLuaJIT` into your Zomboid `mods/` folder
   (`~/Zomboid/mods/` on Linux/Proton, `%UserProfile%\Zomboid\mods\` on
   Windows).
2. Enable **pz-luajit** in the mod list and approve its jar in ZombieBuddy
   (2.3.0 or newer). `PZLuaJIT` declares `loadModAfter=\ZombieBuddy` with no
   hard `require=`, so it remains optional.
3. On that first launch, `pzluajit.zb.Main` copies `pz-luajit.jar` next to
   `ProjectZomboid64.json` and installs the `-javaagent` entry as the first
   `vmArgs` item. Restart the game once: LuaJIT is active.

### Option B — Without ZombieBuddy (standalone installer)

Close the game, then run the script from the mod folder, `build/dist/pz-luajit/mods/PZLuaJIT/` (or `scripts/`):

- **Windows**: `install-pz-luajit.bat [game-dir]` (uses the game's bundled
  `jre64\bin\java.exe` — no extra runtime needed).
- **Linux / Proton / macOS**: `./install-pz-luajit.sh [--game-dir DIR] [--jar PATH]`
  (needs `python3`; auto-detects Proton vs native path format).

Both auto-detect the Steam install, copy `pz-luajit.jar` into the game folder,
back up `ProjectZomboid64.json` once, and insert `-javaagent` first in `vmArgs`.
To undo, pass `/remove` (`.bat`) or `--remove` (`.sh`): only the `pz-luajit`
entry is removed; other mods' edits stay intact.

Clients connecting to a dedicated server do not need `pz-luajit` installed.

## Install (dedicated server)

Add two lines to the server's start script (or its `vmArgs`), **pz-luajit first**:

```
-javaagent:<path>/pz-luajit.jar
-javaagent:<path>/ZombieBuddy.jar
```

`scripts/run-server.sh` builds this command from the stock
`start-server.sh`/`ProjectZomboid64.json` for a Linux dedicated server
(`~/pz-server-linux`): working directory = install root, classpath
`java/:java/projectzomboid.jar`, natives `linux64/`, both agent jars copied
next to the game jar. Clients do not need any mod.

Hosted co-op (the host's `ProcessBuilder`-spawned server child): verified;
whether `-javaagent` is forwarded to that child depends on the game's argument
capture.

### Windows

Use `install-pz-luajit.bat` (or Option A with ZombieBuddy), or manually put
`-agentpath:<path>\\pz-luajit-agent.dll=<path>\\pz-luajit.jar` as the **first**
entry of `vmArgs` in `ProjectZomboid64.json` (before ZombieBuddy's
`-agentlib:zbNative`; take the DLL from the jar's `native/windows-x86_64/`). Logs land
in `%UserProfile%\Zomboid\pz-luajit.log`; the agent extracts `lua51.dll` (the
mingw build under `native/windows-x86_64/`) into
`%UserProfile%\Zomboid\pz-luajit\native\...` on first boot — the JVM needs
`--enable-native-access=ALL-UNNAMED`, which the launcher JSON already passes.

What was verified: the Windows dedicated server boots the full LuaJIT VM with
all 9 shadow classes active (`*** SERVER STARTED ****`, `active: 9 classes,
LuaJIT 2.1.1793383622`, error count at or below the stock baseline, clean
stdin-quit, no hs_err). That gate ran on Linux under Wine 11.0 with the
anonymous Steam Windows depot as a stand-in for real Windows, not on native
Windows; a real-Windows boot is the same JVM, JRE 25, and `lua51.dll`.

## Turning it off

Put `enabled=false` in `~/Zomboid/pz-luajit.properties` (or
`%UserProfile%\Zomboid\pz-luajit.properties`) and restart: the agent logs
`disabled by pz-luajit.properties` and the game runs stock (the ZombieBuddy
entry point also respects this switch and will not edit `ProjectZomboid64.json`
while `enabled=false`). Any other safety gate (changed stock class, agent listed
after ZombieBuddy, AOT cache arguments) also logs its reason and leaves the game
stock. Run `install-pz-luajit.bat /remove` or `install-pz-luajit.sh --remove` to
remove the `-javaagent` line from `ProjectZomboid64.json`.

## Developer build

`./scripts/build.sh --dev` builds the same jar with three more tools, each off until you switch it on:

- the Lua profiler (`profile=true`), below
- memory statistics (`stats=true` in `~/Zomboid/pz-luajit.properties`): Java handles, table proxies
  and the size of the Lua heap in `~/Zomboid/pz-luajit.log`, every 10 s
- the thread check (`-Dpzluajit.threadcheck=true`): logs where each thread first enters Lua

The player build leaves their code out. It logs a line if `profile` or `stats` is set. The developer
build says `developer build` in the `active: 9 classes` log line and leaves `build/dist/` alone.

Code for developers only goes behind `if (BuildKind.DEV)`; list its classes under `DEV_ONLY` in
`scripts/build.sh`, which fails if the player build still uses them. `scripts/test.sh` tests whichever
build was made last.

### Profiling Lua (Linux)

Put `profile=true` in `~/Zomboid/pz-luajit.properties` (or start with
`-Dpzluajit.profile=true`) and restart. While Lua runs, LuaJIT's own profiler
takes a sample every 5 ms; every 10 s three files in `~/Zomboid/pz-luajit/` are
updated:

- `profile.txt`: how much of the time a Lua call was running, and the 40 Lua lines
  with the most samples, split into compiled, interpreted, Java functions called
  from that line, Lua garbage collection and JIT compiling. Totals since the Lua
  state was made, so loading is included. Below them, what LuaJIT's compiler did in
  each 10 s: `flush` counts how often it threw away all compiled code, which should
  not happen while playing.
- `profile.collapsed`: every call path, for flame graph tools. The root frame is
  the time (epoch ms) the 10 s window ended, the leaf the state: `[N]` compiled,
  `[I]` interpreted, `[C]` Java or C function, `[G]` garbage collection, `[J]` JIT.
- `profile-java.txt`: the Java functions Lua called in each 10 s window, as window
  end, calls, milliseconds and name. The time includes Lua that the function calls
  back, but not the way from Lua to Java. `(leaf)` marks simple getters and setters
  on the direct path: only their calls are counted, not their time.

Turning it on recompiles all traces with a check per line, so compare its shares,
not its frame times. It uses SIGPROF: don't combine it with another profiler that
does, such as async-profiler or JFR's CPU-time sampling.

## Known differences from Kahlua

Most VM-level differences (D1–D6, D11, D13–D18) are caught or approximated by the
LuaJIT patch series (`native/patches/0001–0008`) and `bridge.lua` shims (test
corpus: `src/test/lua/diff/`). The remaining visible
differences or approximation limits are:

- `pairs` order on non-array keys (D1, caught with limits): the patched VM
  numbers new hash keys so `pairs` walks the array part ascending and then hash
  keys in insertion order; integer keys in the array part remain ascending rather
  than insertion-ordered, and a key set to `nil` then re-inserted keeps its
  original slot.
- `#` on tables with holes (D3, approximated): the patched VM runs Kahlua's
  border search for tables up to 64 slots; larger tables with holes fall back to
  LuaJIT's binary search (which still matches whenever `1..n` has no holes).
- Non-ASCII `#s` and number-to-string `..` (D4, approximated): non-ASCII strings
  are flagged at creation so `#` and `string.len` count UTF-16 units (a
  malformed UTF-8 byte counts as 1 rather than merging runs), and default number
  formatting matches `KahluaUtil.numberToString`.
- String functions on non-ASCII text (D6): native by bytes for ASCII; any string
  argument with bytes >= 0x80 routes to the stock Kahlua string library
  (UTF-16 semantics, Java upper/lower).
- Error text and stack traces (D7): LuaJIT's message text, with traces built in
  Kahlua's `at <name>:<line>` line format.
- `bytecodeloader` (D8): raises `bytecode not supported` (never loads Kahlua
  bytecode).
- Tail-call elimination (D12): LuaJIT removes frames Kahlua keeps, so stack
  traces and debug depth (`getCallframeTop` / `getCallframeStack`) can be
  shorter after a tail call.

Caught to match Kahlua: `%` with negative operands truncates (D2), `tonumber`
rejects unbased `0x` hex strings (D11), `#` on foreign Java `KahluaTable`s calls
`len()` via `__pzforeign` (D13), Java-style float suffixes (`0.0f`) and Lua 5.1
unknown string escapes (`'\.'`, `"\T"`) are accepted on retry (D14/D15),
metamethods inherit through a metatable's own metatable (D16), writes to a
`nil` key are silently dropped (D17), and 1-result `pairs(t)` returns a
Kahlua-style stateful 0-arg snapshot iterator while `for ... in pairs(t)` stays
on native `BC_ITERN` (D18).

A table from another Lua state (for example one built before the game
environment existed) can be passed into Lua and used as a metatable from Java:
it crosses as a live view of the same object. Lua functions and coroutines
cannot cross between states.

Not different: `__eq` with a shared metatable, `#` ignoring `__len` on plain
tables, `-0.0` round-tripping as `0.0`, and the sandbox (no `io`, `ffi`, `jit`,
`bit`, `debug`, `require`, `load`/`loadfile`/`dofile`, `os.execute`, bytecode in
`loadstring`).
