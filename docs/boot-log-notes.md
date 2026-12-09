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
