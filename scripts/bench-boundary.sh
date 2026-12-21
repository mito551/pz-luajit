#!/usr/bin/env bash
# Compiles and runs tools/BoundaryBench.java against build/classes.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
# shellcheck source=scripts/pz-env.sh
source "$ROOT/scripts/pz-env.sh"
mkdir -p "$ROOT/build/tools"
javac --release 25 -cp "$ROOT/build/classes:$ROOT/build/game-classes" -d "$ROOT/build/tools" "$ROOT/tools/BoundaryBench.java"
cd "$PZ_GAME"
exec "${JAVA:-/usr/bin/java}" --enable-native-access=ALL-UNNAMED \
  -cp "$ROOT/build/classes:$ROOT/build/game-classes:$ROOT/build/tools" \
  pzluajit.BoundaryBench "$@"
