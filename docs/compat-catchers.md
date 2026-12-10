# Compatibility catchers still missing (work list, not a plan)

Status 2026-12-10: D1, D2, D11, D13 written (LuaJIT patch series `native/patches/000*.patch`, applied by `scripts/build-luajit.sh`; bridge.lua `pairs` / `tonumber`); D12 checked (served for the main coroutine: `getCoroutineCallframeStack` goes through `Coroutine.getCallFrame`, frames carry local names and values; left: frames inside other coroutines are nil, tail calls drop frames); D3 and D4 approximated (patches 0004, 0005; see lib-diff.md rows for the limits).

Why: PZ Butter will treat pz-luajit as the priority engine, as long as mod and content behaviour does not change. Every difference from Kahlua that a mod can see is therefore either caught here or a known risk. Source of the D numbers: `docs/lib-diff.md`. Checked 2026-12-10 against `bridge.lua`, `Libs.java`, `LuaState.java`, `LuaBridge.java` and the pinned LuaJIT checkout.

## Already handled (verify only)

| D | Where | State |
|---|---|---|
| D5 `tostring(number)` | `bridge.lua` shim | handled for `tostring`; NOT for `..` and `%s` (see D4) |
| D6 string functions on non-ASCII | `bridge.lua` shims route to stock `StringLib` | handled for `string.*` calls; NOT for the `#` operator (D4) |
| D7 error / trace text | `LuaTraces.java` | trace in Kahlua line format; message text stays LuaJIT's. Mods that compare error text with `find` can differ: log only |
| D8 bytecode | `raises` | handled (raises); nothing to add |
| D14 `0.0f` literals | `LuaState.java` retry | handled |
| D9, D10, `-0.0` | none | not divergent |

## Priority from the scanner (full mod list, 4010 Lua files)

Zero uses on the list: D4 (`#` of non-ASCII literals), D6, D8 bytecode, D11 (`tonumber("0x..")`): do these last. Real users: D12 call-frame introspection (StarlitLibrary, SkillRecoveryJournal, zdk, ChadOptimizer: they call `getCurrentCoroutine`, `getCoroutineCallframeStack`, `getCallframeTop`: check `LuaTraces` serves them), 86 negative-`%` candidates in 31 mods (D2), and D1 which the scanner does not detect yet. So order: D1, D2, D12 check, D13, then the rest.

## Not handled: what to change and where

| D | Behaviour | Where | Change |
|---|---|---|---|
| D1 | `pairs` order of non-array keys (Kahlua: insertion order) | `pairs` / `next` in `bridge.lua` choice table; table creation in `LuaBridge.java` | Decide by measurement: an insertion-ordered `pairs` only for tables that are iterated by `pairs` more than once or by mods (e.g. a per-table side list built lazily on first `pairs` of a hash-part table, cleared on write). Default stays hash order until the scanner / parity run names a mod that needs it. Highest mod risk of the list. |
| D2 | `%` with negative operand: Kahlua truncates, LuaJIT floors | LuaJIT VM: `BC_MOD*` in `vm_*.dasc`, `lj_vm_modi`, constant folding `lj_opt_fold.c` | LuaJIT is vendored pristine (`native/LUAJIT_COMMIT`): add a patch series applied by `scripts/build-luajit.sh` (truncating mod: `a - b*trunc(a/b)`), plus the same in the JIT folding. Alternative with no C change: rewrite `%` in a source pre-pass before `loadbuffer` (cost on every load). |
| D3 (approximated: Kahlua's own search for tables of up to 64 slots; larger tables with holes may still differ) | `#` on a table with holes (`#{1,2,nil,4}` = 2 in Kahlua, 4 in LuaJIT) | `lj_tab_len` in LuaJIT; table constructors | Same patch series: border search that matches Kahlua for constructor tables with nil holes; or leave and rely on the scanner (undefined behaviour in Lua 5.1: lowest priority). |
| D4 (approximated: non-ASCII flag + UTF-16 count for `#`; Java number format for `..`; Java may merge a malformed UTF-8 run into one character) | `#"é"` and `..` of numbers (`1.0E15`) | string length in `lj_str.c` / `BC_LEN`; number formatting `lj_strfmt_num` used by `..` | Flag strings that contain a byte >= 0x80 at creation (`lj_str_new` and `Marshal` paths) and make `#` count UTF-16 units for flagged strings; route number `..` through the same formatter as the `tostring` shim. Strings with non-ASCII text are mostly translations: the risk is real but small. |
| D11 | `tonumber("0x10")` is 16, Kahlua gives nil | `tonumber` in `bridge.lua` | Shim: a string argument that matches `^%s*[-+]?0[xX]` returns nil unless a base is given. Cheap, no C change. |
| D12 | tail calls drop frames | LuaJIT VM | Not replicable. Accept; document that `debug` depth and `getCallframeTop`-style mods see shallower stacks. |
| D13 | `#` of a foreign Java `KahluaTable` seen from Lua is 0 | front table in `LuaBridge.java` | Populate the front table's array part from the foreign table's `rawget(1..n)` at wrap time (or answer `#` through the stock `KahluaUtil.len`). Network tables only; small. |

## New, from PZ Butter's side

1. DONE (2026-12-10, `PreMain.mark`; set when the swap is registered, before any Kahlua class loads). A marker that says "active": set `System.setProperty("pzluajit.active", "1")` after a successful swap (and `pzluajit.active=0` plus the reason when a gate aborts). PZ Butter reads it instead of parsing `pz-luajit.log`.
2. Keep the AOT gate message distinct (`AOT argument present`) so PZ Butter's launcher edit can tell the cause: PZ Butter itself will stop writing AOT items when it sees pz-luajit.
3. Tests: one `d*_` diff chunk per catcher added above, so a catcher that is switched on is pinned like D1-D3 are today.
