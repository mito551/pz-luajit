# pz-luajit

Replaces Project Zomboid's Kahlua Lua interpreter with native LuaJIT while preserving the game's and mods' consumed Kahlua interface.

## Language

### Delivery & Shadow Seam

**Shadow Class**:
A class compiled under a `se.krka.kahlua.*` name and substituted at classload time in place of stock Kahlua while keeping Project Zomboid's and mods' binary contract intact.
_Avoid_: override class, shim class, replacement class

**Safety Gate**:
A pre-swap verification run by the delivery agent (kill switch, AOT flags, stock bytecode hashes, early class loads) that aborts substitution rather than leaving the VM half-swapped.
_Avoid_: preflight check, startup guard

### Cross-Heap Identity & Bridge

**Lua Proxy**:
A Java object (`KahluaTableImpl`, `LuaClosure`, or `Coroutine`) that maintains 1:1 identity with a live table, function, or thread inside a LuaJIT state.
_Avoid_: wrapper, mirror

**Java Handle**:
An opaque integer identity assigned to a Java object or Java function exposed to LuaJIT, keeping it reachable until Lua garbage-collects it.
_Avoid_: object ref, userdata id

**Cross-Heap Registry**:
The bidirectional mapping of **Lua Proxies** and **Java Handles** for a single VM state, enforcing 1:1 identity and deferred garbage-collection release.
_Avoid_: handle table, proxy cache

**Foreign Table**:
A Java `KahluaTable` implementation not backed by LuaJIT (such as a mod-supplied table) that crosses into Lua via a **Front Table**.
_Avoid_: external table, custom table

**Front Table**:
A real LuaJIT table paired 1:1 with a **Foreign Table** so Lua primitives like `pairs`, `ipairs`, and indexing delegate transparently to Java.
_Avoid_: proxy table, bridge table

**Lua Bridge**:
The paired Lua script and Java dispatch protocol mediating Java↔Lua upcalls, **Foreign Table** operations, and class-metatable resolution.
_Avoid_: bridge layer, glue code

### Diagnostics & Serialization

**Lua Traces**:
The capture and formatting of LuaJIT call stacks and error frames into Kahlua-compatible stack traces and call-frame snapshots.
_Avoid_: debug info, stack dumper

**Table Wire Codec**:
The binary serialization format shared with Project Zomboid for saving and loading Lua tables across byte buffers and data streams.
_Avoid_: serializer, save format
