# lib-diff: game-environment library parity

One row per global/library name of a fresh game environment (walked by `tools/LibRows`,
104 names; the oracle worker-thread key `BlockingKahluaThread` and lazily populated
`__classmetatables` children are not rows). Decisions follow the plan's choice table:
`native` = LuaJIT native, `shim` = native fast path + stock fallback, `stock` = stock
JavaFunction from the scratch registration, `special`/`raises` as noted.

| Name | Kind | Decision | Note |
|---|---|---|---|
| `_G` | table | special | self-reference |
| `assert` | LuaClosure | native |  |
| `string` | table | native |  |
| `string.contains` | LuaClosure | stock |  |
| `string.split` | LuaClosure | stock |  |
| `string.trim` | LuaClosure | stock |  |
| `string.find` | LuaClosure | shim | native ASCII/fast path, stock fallback (D5/D6) |
| `string.match` | LuaClosure | shim | native ASCII/fast path, stock fallback (D5/D6) |
| `string.gmatch` | LuaClosure | native |  |
| `string.gsub` | LuaClosure | shim | native ASCII/fast path, stock fallback (D5/D6) |
| `string.format` | LuaClosure | shim | native ASCII/fast path, stock fallback (D5/D6) |
| `string.len` | LuaClosure | native |  |
| `string.sort` | LuaClosure | stock |  |
| `string.char` | LuaClosure | native |  |
| `string.sub` | LuaClosure | shim | native ASCII/fast path, stock fallback (D5/D6) |
| `string.rep` | LuaClosure | shim | native ASCII/fast path, stock fallback (D5/D6) |
| `string.reverse` | LuaClosure | shim | native ASCII/fast path, stock fallback (D5/D6) |
| `string.lower` | LuaClosure | shim | native ASCII/fast path, stock fallback (D5/D6) |
| `string.upper` | LuaClosure | shim | native ASCII/fast path, stock fallback (D5/D6) |
| `string.__index` | table | stock | self-reference |
| `string.byte` | LuaClosure | shim | native ASCII/fast path, stock fallback (D5/D6) |
| `table` | table | native |  |
| `table.insert` | LuaClosure | native |  |
| `table.remove` | LuaClosure | shim | native ASCII/fast path, stock fallback (D5/D6) |
| `table.concat` | LuaClosure | native |  |
| `table.sort` | LuaClosure | native |  |
| `table.wipe` | LuaClosure | stock |  |
| `table.isempty` | LuaClosure | stock |  |
| `table.newarray` | LuaClosure | stock |  |
| `table.pairs` | LuaClosure | native |  |
| `table.ipairs` | LuaClosure | native |  |
| `type` | LuaClosure | native |  |
| `pairs` | LuaClosure | native |  |
| `ipairs` | LuaClosure | native |  |
| `getmetatable` | LuaClosure | native |  |
| `setmetatable` | LuaClosure | native |  |
| `getfenv` | LuaClosure | native |  |
| `setfenv` | LuaClosure | native |  |
| `rawget` | LuaClosure | native |  |
| `rawset` | LuaClosure | native |  |
| `rawequal` | LuaClosure | native |  |
| `unpack` | LuaClosure | native |  |
| `select` | LuaClosure | native |  |
| `tonumber` | LuaClosure | native |  |
| `tostring` | LuaClosure | shim | native ASCII/fast path, stock fallback (D5/D6) |
| `error` | LuaClosure | native |  |
| `pcall` | LuaClosure | native |  |
| `loadstring` | LuaClosure | native |  |
| `newrandom` | LuaClosure | stock |  |
| `collectgarbage` | LuaClosure | native |  |
| `loadstream` | LuaClosure | stock |  |
| `print` | LuaClosure | stock |  |
| `bytecodeloader` | LuaClosure | raises | D8: bytecode not supported |
| `coroutine` | table | native |  |
| `coroutine.resume` | LuaClosure | native |  |
| `coroutine.wrap` | LuaClosure | native |  |
| `coroutine.__index` | table | stock | self-reference |
| `coroutine.status` | LuaClosure | native |  |
| `coroutine.running` | LuaClosure | native |  |
| `coroutine.create` | LuaClosure | native |  |
| `coroutine.yield` | LuaClosure | native |  |
| `__classmetatables` | table | special | empty table (class metatables registered by game) |
| `_VERSION` | String | special | stock Kahlua string |
| `debugstacktrace` | LuaClosure | stock |  |
| `array` | table | native |  |
| `array.push` | LuaClosure | stock |  |
| `array.__len` | LuaClosure | stock |  |
| `array.new` | LuaClosure | stock |  |
| `array.__metatable` | String | stock |  |
| `array.__index` | LuaClosure | stock |  |
| `array.__newindex` | LuaClosure | stock |  |
| `math` | table | native |  |
| `math.cosh` | LuaClosure | native |  |
| `math.tanh` | LuaClosure | native |  |
| `math.frexp` | LuaClosure | native |  |
| `math.modf` | LuaClosure | native |  |
| `math.log` | LuaClosure | native |  |
| `math.deg` | LuaClosure | native |  |
| `math.rad` | LuaClosure | native |  |
| `math.atan2` | LuaClosure | native |  |
| `math.pow` | LuaClosure | native |  |
| `math.fmod` | LuaClosure | native |  |
| `math.ldexp` | LuaClosure | native |  |
| `math.min` | LuaClosure | native |  |
| `math.max` | LuaClosure | native |  |
| `math.pi` | Double | stock |  |
| `math.huge` | Double | stock |  |
| `math.abs` | LuaClosure | native |  |
| `math.floor` | LuaClosure | native |  |
| `math.ceil` | LuaClosure | native |  |
| `math.sqrt` | LuaClosure | native |  |
| `math.log10` | LuaClosure | native |  |
| `math.exp` | LuaClosure | native |  |
| `math.sin` | LuaClosure | native |  |
| `math.cos` | LuaClosure | native |  |
| `math.tan` | LuaClosure | native |  |
| `math.asin` | LuaClosure | native |  |
| `math.acos` | LuaClosure | native |  |
| `math.atan` | LuaClosure | native |  |
| `math.sinh` | LuaClosure | native |  |
| `os` | table | native |  |
| `os.time` | LuaClosure | stock |  |
| `os.difftime` | LuaClosure | stock |  |
| `os.date` | LuaClosure | stock |  |

## Known divergences (measured, `src/test/lua/diff/`)

| # | Behaviour | Kahlua | LuaJIT | Status |
|---|---|---|---|---|
| D1 | `pairs` order on non-array keys | insertion order | hash order | caught: the patched VM numbers new hash keys (`native/patches/0003`), `pairs` walks the array part ascending, then the hash keys in insertion order (`pzkorder`); left: integer keys in the array part are ascending, not inserted order, and a key set to nil then set again keeps its old place (`d1_pairs_order*` expect same) |
| D2 | `%` with negative operand | truncates (7%-3==1) | floors (-2) | caught: `native/patches/0001` truncates in the interpreter, constant folding, the JIT and the parser (`x - trunc(x/y)*y`); `d2_mod*` expect same |
| D3 | `#` on table with holes | 2 for {1,2,nil,4} | 4 | approximated: `native/patches/0004` runs Kahlua's own search (binary search over [0, 2*entries], then a walk) for tables of up to 64 slots, interpreter and JIT; larger tables keep LuaJIT's border, which agrees when 1..n has no holes (`d3_len*` expect same) |
| D4 | `#"é"`, `1e15 .. ""` | 1; "1.0E15" | 2; "1e+15" | approximated: `native/patches/0005` flags non-ASCII strings at creation and `#` counts their UTF-16 units (a malformed byte counts 1); every default number-to-string (`..`, `tostring`, `table.concat`) follows KahluaUtil.numberToString (long below 1e14, else Java's Double.toString via the shortest round-trip digits); `string.len` shimmed alike (`d4_*` expect same) |
| D5 | `tostring(number)` non-integers | Java format | LuaJIT format | shimmed (integer \|x\|<=2^31-1 fast path, stock fallback) |
| D6 | string fns on non-ASCII | UTF-16 units, Java upper/lower | bytes, ASCII | shimmed: ASCII fast path, non-ASCII -> stock StringLib |
| D7 | error message/trace text | Kahlua format incl. Java class names | LuaJIT format | message stays LuaJIT; Kahlua line-format trace in Task 9 |
| D8 | `bytecodeloader` / bytecode chunks | loads Kahlua bytecode | raises | raises "bytecode not supported" (pinned by `LibTest.bytecodeRejected`) |
| D11 | `tonumber("0x10")` | nil | 16 | shimmed: a string starting with `0x` and no base returns nil (`tonumbershim` in bridge.lua; `d11_tonumber_hex` now expects same) |
| D12 | call-stack depth with tail calls | tail-called frame stays visible | LuaJIT eliminates tail-called frames | operators, not replicable — stacks are shallower; found in Task 9 (`getCallframeTop`) |

## Investigated, NOT divergent

- `__eq` on tables: honored by BOTH when both operands share the same metatable object
  (game's Kahlua fork has 5.2-style same-mt `__eq`; measured probe P7d). Pinned by `d9_metamethod_eq` (`same`).
- `#` ignores `__len`: both ignore (no LUA52COMPAT). Pinned by `d10_len` (`same`).
- `-0.0` vs `0.0`: stock `BoxedStaticValues.toDouble` caches integer-valued doubles,
  so Kahlua never delivers -0.0 across the boundary; my `Marshal.pop` normalises the same way.

## Notes

- stdlib.lua is run from the working directory after registration, as stock does; it
  redefines `assert`, `ipairs`, `pairs`, `table.sort` (Lua quicksort), `string.len`,
  `string.rep`, `string.gmatch`, `math.max`, `math.min`, `coroutine.wrap`.
- `string_nonascii` shims route non-ASCII arguments to stock StringLib (UTF-16 semantics).
- `tostring(table)` slow path (stock) measured ~13 us/call vs 1.8 us stock oracle and
  0.17 us native — stock fallback cost, accepted for exactness (scripts/bench.sh, tostring.lua).
- DiffTest: oracle chunks hitting the unit-test loader-island rig (LinkageError
  "loader constraint violation" on coroutine metamethods) are treated as oracle-unavailable;
  only the mine side is asserted. Single-loader real game unaffected.

| D13 | `#` on a foreign `KahluaTable` (PZNetKahluaTableImpl etc.) reaching Lua | `KahluaUtil.len` binary search over rawget can be nonzero | front table is empty → `0` | caught: `native/patches/0002` honours `__len` on tables whose metatable has `__pzforeign` (plain tables still ignore it, `d13_len_plain_mt`); the front table's `__len` is the object's `len()` (`ForeignTableTest.lengthIsJavaLen`) |

| D14 | Numeric f-suffix literals (`0.0f`, `1F`) | accepted (lexer tolerates Java-style float suffix) | `malformed number near '0.0f'` | shim: on loadbuffer failure with "malformed number", strip `(?<=\d)[fF]\b` once and retry (LibTest.fSuffixNumbersLoad; found via server ISFluidEmptyAction.lua:48) |
