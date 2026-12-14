# pz-luajit

Runs all Project Zomboid Build 42 game and mod Lua on LuaJIT 2.1 instead of
Kahlua, with no edit to any game file: a small `-javaagent` jar swaps the nine
Kahlua VM-core classes at load time and drives one native LuaJIT `lua_State`
per Kahlua environment through Panama FFM.

Ported to Build 42.23 (Kahlua now carries a `ChunkOrigin` per chunk; see `docs/consumed-kahlua-api.md`). Last full in-game verification: Build 42.21, single-player and dedicated server, Windows client
under Proton and Linux dedicated server.

## Install (client)

`./scripts/build.sh` produces `build/pz-luajit.jar` and a ready-to-share
bundle under `build/dist/pz-luajit/`.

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

Close the game, then run the script from `build/dist/pz-luajit/` (or `scripts/`):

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

Hosted co-op (the host's `ProcessBuilder`-spawned server child): verified in
Task 14; whether `-javaagent` is forwarded to that child depends on the game's
argument capture, see `docs/boot-log-notes.md`.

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

## Known differences from Kahlua

`pairs` order on non-array keys (D1, performance):

```lua
-- Kahlua: insertion order; pz-luajit: hash order
for k in pairs({x=1, a=2, m=3}) do io.write(k) end
```

`%` with a negative operand (D2):

```lua
-- Kahlua: -1 (truncates); pz-luajit: 2 (floors)
return -7 % 3
```

`#` on a table with holes (D3):

```lua
-- Kahlua: 2; pz-luajit: 4
return #{1, 2, nil, 4}
```

String bytes vs UTF-16 units; number-to-string formats (D4; tostring of
non-integer numbers is shimmed back to Kahlua's format, D5):

```lua
-- Kahlua: 1, "1.0E15"; pz-luajit: 2, "1e+15"
return #"é", 1e15 .. ""
```

String functions on non-ASCII text (D6): native by bytes/ASCII; any string
argument with bytes >= 0x80 routes to the stock Kahlua string library
(UTF-16 semantics, Java upper/lower).

Error text and stack traces (D7): LuaJIT's message text, but traces are built
in Kahlua's `at <name>:<line>` line format.

`bytecodeloader` (D8): raises `bytecode not supported` (never loads Kahlua
bytecode).

`tonumber` of hex strings (D11):

```lua
-- Kahlua: nil; pz-luajit: 16
return tonumber("0x10")
```

Tail-call elimination (D12): LuaJIT removes frames Kahlua keeps, so stack
traces and debug depth can be shorter after a tail call.

`#` on a foreign Java `KahluaTable` (D13, network/mod tables): the front table
is empty, so `#t` is 0 where Kahlua's binary search could return more.

Java-style numeric suffixes (D14) and unknown string escapes (D15): `0.0f` and
Lua 5.1 unknown escapes inside string literals (e.g. `'\.'`, `"\T"`) are
accepted (stock Kahlua accepts both; on syntax error the port sanitizes them and
re-parses once).

Metamethods are inherited through a metatable's own metatable (D16), as in the
game's Kahlua: `setmetatable(o, setmetatable({}, Base))` finds `Base.__index`,
`Base.__tostring`, ... (plain Lua only looks at `o`'s direct metatable).

Writing to a `nil` key (D17) is silently dropped, not an error: stock Kahlua
accepts `{[SomeEnum.MISSING] = 1}` and reads `t[nil]` back as `nil`.

A table from another Lua state (for example one built before the game
environment existed) can be passed into Lua and used as a metatable from Java:
it crosses as a live view of the same object. Lua functions and coroutines
cannot cross between states.

Not different: `__eq` with a shared metatable, `#` ignoring `__len`, `-0.0`
round-tripping as `0.0`, and the sandbox (no `io`, `ffi`, `jit`, `bit`,
`debug`, `require`, `load`/`loadfile`/`dofile`, `os.execute`, bytecode in
`loadstring`).
