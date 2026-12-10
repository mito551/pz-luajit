# Boot log notes

## Task 11 Step 1: where foreign KahluaTable implementations reach Lua

Classes in the game jar that are `KahluaTable` but not `KahluaTableImpl` (fact 7):

- `zombie.network.PZNetKahluaTableImpl` — constructed in `zombie.core.NetTimedAction`,
  `zombie.core.BuildAction` and `zombie.network.packets.actions.StatePacket`.
- `zombie.Lua.LuaBackendClass` — zero references outside its own class file
  (binary grep over the game jar); never constructed by a consumer. The front
  table is still built: the interface allows it.

Real uses of `PZNetKahluaTableImpl`, by owner (javap -c):

| Owner | Use | Reaches Lua? |
|---|---|---|
| `zombie.Lua.LuaManager$GlobalObject` | `convertToPZNetTable(KahluaTable) -> KahluaTable` (public static; only reference to that method in the jar is its defining class) + a `instanceof PZNetKahluaTableImpl` / `String.equals("PZNetKahluaTableImpl")` type guard | Yes — the returned table can flow back into Lua |
| `zombie.core.NetTimedAction` | field `KahluaTable action` (arrives FROM Lua); `set(IsoPlayer, KahluaTable)` reads `action.getMetatable().getString("Type"/"name")` and builds `actionArgs = new PZNetKahluaTableImpl(...)` as a Java-side network copy | No — Java-side copy |
| `zombie.core.BuildAction` | constructs `PZNetKahluaTableImpl`, `load(ByteBufferReader, IConnection)`, `getString("Type")`, `rawget("Arguments")`, `rawset` | No — Java-side packet handling |
| `zombie.network.packets.actions.StatePacket` | field `PZNetKahluaTableImpl params`, `new` per packet + `params.wipe()` reuse | Not proven — Java-side |
| `zombie.ai.states.ClimbThroughWindowPositioningParams` | only static helpers `saveIsoGameCharacter`/`saveIsoObject`/`loadIsoGameCharacter`/`loadIsoObject` | No — static helpers only |

The front table (Task 11) covers every path where such an object could appear in
Lua, whether or not a path is proven above.

## Task 12: dedicated server boot (42.21, ~/pz-server-linux, agent-first jar pz-luajit-server.jar)

- Server layout differs from the client: projectzomboid.jar + stdlib.lua under java/, natives at linux64/, ProjectZomboid64.json classpath "java/." relative → run from the install ROOT (cwd=java/ made DebugFileWatcher.init NPE at UnixPath.register inside GameServer.doMinimumInit:1452; main continued, worldgen then NPE'd on LuaManager.env == null — cascade, not a port bug).
- Kill switch: run-server.sh creates ~/Zomboid/pz-luajit.properties when missing (enabled=false for --stock); earlier enabled=0 from a stale 0/1 writer was ignored by PreMain (only "false" disables).
- Statistic.<clinit> (zombie.network.statistics.data) calls platform.newTable() before any LuaManager.init → J2SEPlatform.newTable() fell back to LuaState.sharedFallback() (global fallback state).
- Stock LuaCaller.protectedCallVoid passes a null varargs array → LuaState.pcall normalizes args==null to an empty array.
- Server jar KahluaTableImpl is an older revision (no MAX_NESTING/NESTING_EXCEEDED_MESSAGE; 3-arg Object load(ByteBuffer/DataInputStream,int,byte) variants) → union shadow (extra load overloads) + server-targeted shadow.idx built by PZ_JAR=… PZ_OUT=pz-luajit-server.jar build.sh (user-approved).
- Stock BaseLib print/pcall/getfenv resolve the KahluaThread via frame.getThread(); my dispatch frames returned null → NPE inside BaseLib.print during world-load RunLua events → fixed: LuaState.currentKahluaThread set by the KahluaThread ctor, LuaCallFrame.getThread() returns it.
- Game Lua files accept Java-style float suffixes (ISFluidEmptyAction.lua:48 `0.0f`): stock Kahlua lexes them, LuaJIT rejects → D14 shim (malformed-number retry).
- Baseline (stock) vs LuaJIT runs: Loading=1 both; error multiset identical except 4× "invalid room metaID in cell while reading map_meta.bin" (IsoMetaGrid.load is pure Java binary reading — data written by earlier crashed runs, self-healing on each quit-save) and the same Mannequin-zone game error logged through LuaLoadGate.callJava (stock) vs LuaState.upcallDispatch (port frame naming). Lua-error delta = 0. ZipBackup "Is a directory" + WorldGen lookupOrDefaultStr + ThumpSound lines are stock noise present in both.
- Server boots to SERVER STARTED in 75-120 s (stock 75 s, LuaJIT 90-120 s), `quit` on stdin exits clean (exit 0, world saved), no hs_err.
- pz-luajit.log threadcheck evidence: exactly one main-thread lock group (Libs.install ← J2SEPlatform.newEnvironment ← LuaManager.init:1098 ← GameServer.doMinimumInit:1455 ← main:804) + the verifier thread.

## Task 13: network wire paths

Binary sweep over `build/game-classes/zombie/network` (the plan's 43 consumers referencing `se/krka/kahlua` or `PZNetKahluaTableImpl`):

- **TableNetworkUtils** (network table wire hub; tags String→0, Double→1, Table→2, Boolean→3, Item→4, Direction→5, DeadBody→6; iterator-driven save `putInt(count)` then per entry `[keyTag][key][valueTag][value]`, strings via `GameWindow.WriteString` short-prefixed UTF-8 — 70k strings truncate >32767, stock behavior; nested tables at load tag-2 via `LuaManager.platform.newTable()`): called ONLY by `zombie.network.GameClient` and `zombie.network.GameServer` (generic packet/mod-data paths). The other ~40 consumers do not touch it.
- **KahluaTableImpl.save/load direct**: `zombie.network.PZNetKahluaTableImpl` (+$1), `zombie.core.BuildAction`, `zombie.core.NetTimedAction` (set() builds its `actionArgs` PZNet table from the Lua action table through the interface + `new PZNetKahluaTableImpl(new LinkedHashMap())`).
- **Field-by-field ByteBuffer writes**: `packets/actions/StatePacket.params` (ctor news `PZNetKahluaTableImpl(LinkedHashMap)`, `wipe()` reuse per packet), `packets/BuildActionPacket`, `packets/Sync{HandWeaponFields,ItemFields,ItemModData,Thumpable}Packet`, `packets/service/*` via their own fields.
- **Tables received via LuaCaller/LuaEventManager (not wire-serialized by these classes)**: ObjectChangePacket, RemoveItemFromSquarePacket, CreatePlayerPacket, AnimalCommandPacket, FishingActionPacket, ForagePoolPacket, GlobalModData/PlayerInventory/ReceiveContainerModData/ReceiveModData/RequestUserLog/StatisticsPacket, VehiclePartModData, ServerSettings, SpawnRegions, statistics/{StatusManager,data.Statistic}, CoopMaster.
- **Not instantiable outside a running game**: SBYT_ITEM (`InventoryItem.loadItem`), SBYT_DIRECTION, SBYT_DEADBODY, and packets needing a live connection → covered by the Task 14 real-game matrix.
- **Test rig facts**: `zombie.Lua.LuaManager.<clinit>` is light (Set.of + KCM + J2SEPlatform + LuaCaller ×2 + lists — no Exposer), so NetTableTest reflectively sets `LuaManager.platform` to my J2SEPlatform for the tag-2 nested-table path; `zombie.GameWindow` is shadowed by the byte-identical test replica (test-classes first) for putUTF.
