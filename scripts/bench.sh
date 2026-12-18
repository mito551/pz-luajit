#!/usr/bin/env bash
# bench.sh <file.lua> — ns/op (median of 5 runs of the file's loop).
# The chunk must `return <iterations>` (a number) as its last result.
# Prints one line per engine: native LuaJIT, installed game env, stock oracle.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
# shellcheck source=scripts/pz-env.sh
source "$ROOT/scripts/pz-env.sh"
mkdir -p build/tools
[ -f build/tools/pzluajit/Bench.class ] || javac -cp build/classes -d build/tools "$ROOT"/tools/Bench.java
cd "$PZ_GAME" && java --enable-native-access=ALL-UNNAMED -cp "$ROOT/build/classes:$ROOT/build/test-classes:$ROOT/build/game-classes:$ROOT/build/tools" pzluajit.Bench "$ROOT/$1"
