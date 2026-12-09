#!/bin/bash
# Compiles src/main/java to build/classes and copies resources + native libs in. The jar step comes in Task 8.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PZ_GAME="${PZ_GAME:-/home/mitori/.steam/steam/steamapps/common/ProjectZomboid}"
rm -rf "$ROOT/build/classes"
mkdir -p "$ROOT/build/classes"
find "$ROOT/src/main/java" -name '*.java' > "$ROOT/build/main-sources.txt"
javac --release 25 -cp "$PZ_GAME/projectzomboid.jar" -d "$ROOT/build/classes" @"$ROOT/build/main-sources.txt"
if [ -d "$ROOT/src/main/resources" ]; then
  cp -r "$ROOT/src/main/resources/." "$ROOT/build/classes/"
fi
for target in linux windows; do
  mkdir -p "$ROOT/build/classes/native/$target-x86_64"
  cp "$ROOT/native/$target-x86_64/"* "$ROOT/build/classes/native/$target-x86_64/"
done
