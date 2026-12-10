# pz-luajit

Runs all Project Zomboid Build 42 game and mod Lua on LuaJIT 2.1 instead of
Kahlua, with no edit to any game file: a small `-javaagent` jar swaps the nine
Kahlua VM-core classes at load time and drives one native LuaJIT `lua_State`
per Kahlua environment through Panama FFM.

Verified on Build 42.21, single-player and dedicated server, Windows client
under Proton and Linux dedicated server.

## Install (client)

1. Install [ZombieBuddy](https://github.com/zed-0xff/zombie-buddy) (2.3.4 or
   newer) into the game folder, as you already do today.
2. Build the agent: `./scripts/build.sh` produces `build/pz-luajit.jar`.
3. Run `scripts/install-agent.sh` (game not running). It inserts
   `-javaagent:Z:\...\pz-luajit.jar` as the **first** `vmArgs` entry of
   `ProjectZomboid64.json` — it must be listed **before** ZombieBuddy's own
   `-agentlib:zbNative` entry — and removes the AOT arguments that conflict
   with agents (`-XX:AOTCacheOutput=`, `-Dpzoptpreloader.aotManaged`,
   `-Xlog:aot`, `-XX:-AOTClassLinking`). A backup is kept as
   `ProjectZomboid64.json.bak-pzluajit`.

No mod folder, no `mod.info`, no Workshop item: clients do not need the mod.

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

## Turning it off

Put `enabled=false` in `~/Zomboid/pz-luajit.properties` and restart: the agent
logs `disabled by pz-luajit.properties` and the game runs stock. Any other
safety gate (changed stock class, agent listed after ZombieBuddy, AOT cache
arguments) also logs its reason and leaves the game stock. `--remove` of
`install-agent.sh` restores the original launcher JSON.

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

Java-style numeric suffixes (D14): `0.0f` is accepted (stock Kahlua parses it;
the port strips the suffix and re-parses once).

Not different: `__eq` with a shared metatable, `#` ignoring `__len`, `-0.0`
round-tripping as `0.0`, and the sandbox (no `io`, `ffi`, `jit`, `bit`,
`debug`, `require`, `load`/`loadfile`/`dofile`, `os.execute`, bytecode in
`loadstring`).
