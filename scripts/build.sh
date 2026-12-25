#!/usr/bin/env bash
# Compiles src/main/java to build/classes, copies resources + native libs in, and packs build/pz-luajit.jar.
# Default: the player build, without the developer code (DEV_ONLY below), plus the folder to share.
# --dev: with the Lua profiler (profile=true), the memory statistics (stats=true) and the thread check
# (-Dpzluajit.threadcheck=true), each still off until switched on. Not for sharing, so build/dist is left alone.
set -euo pipefail
DEV=0
case "$*" in
  "") ;;
  --dev) DEV=1 ;;
  *) echo "usage: build.sh [--dev]" >&2; exit 2 ;;
esac
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
# shellcheck source=scripts/pz-env.sh
source "$ROOT/scripts/pz-env.sh"
PZ_JAR="${PZ_JAR:-$PZ_GAME/projectzomboid.jar}"
rm -rf "$ROOT/build/classes"
mkdir -p "$ROOT/build/classes"
find "$ROOT/src/main/java" -name '*.java' > "$ROOT/build/main-sources.txt"
if [ "$DEV" = 0 ]; then
  KIND=pzluajit/BuildKind.java
  mkdir -p "$ROOT/build/player-src/pzluajit"
  sed 's/DEV = true;/DEV = false;/' "$ROOT/src/main/java/$KIND" > "$ROOT/build/player-src/$KIND"
  grep -q 'DEV = false;' "$ROOT/build/player-src/$KIND"
  sed -i "s#^.*/src/main/java/$KIND\$#$ROOT/build/player-src/$KIND#" "$ROOT/build/main-sources.txt"
fi
javac --release 25 -cp "$PZ_JAR" -d "$ROOT/build/classes" @"$ROOT/build/main-sources.txt"
java "$ROOT/tools/ShapeCheck.java" "$PZ_JAR" \
  "$ROOT/build/classes/se/krka/kahlua/j2se/J2SEPlatform.class" \
  "$ROOT/build/classes/se/krka/kahlua/vm/KahluaThread\$Entry.class"
if [ -d "$ROOT/src/main/resources" ]; then
  cp -r "$ROOT/src/main/resources/." "$ROOT/build/classes/"
fi
DEV_ONLY=(LuaProfiler Stats ThreadCheck)
if [ "$DEV" = 0 ]; then
  rm "$ROOT/build/classes/pzluajit/profile.lua"
  for c in "${DEV_ONLY[@]}"; do
    rm "$ROOT/build/classes/pzluajit/vm/$c.class"
    # A use outside if (BuildKind.DEV) would crash the player build when it runs.
    if grep -rl "pzluajit/vm/$c\b" "$ROOT/build/classes"; then
      echo "pz-luajit: the classes above use $c outside if (BuildKind.DEV)" >&2; exit 1
    fi
  done
fi
for target in linux windows; do
  mkdir -p "$ROOT/build/classes/native/$target-x86_64"
  cp "$ROOT/native/$target-x86_64/"* "$ROOT/build/classes/native/$target-x86_64/"
done

# Task 8: the agent jar. Shadow classes are stored under shadow/<internal>.class so no
# class loader can pick them up by accident; /shadow.idx records each stock hash.
STAGE="$ROOT/build/jarstage"
rm -rf "$STAGE"
mkdir -p "$STAGE/shadow"
cp -r "$ROOT/build/classes/pzluajit" "$STAGE/pzluajit"
cp -r "$ROOT/build/classes/native" "$STAGE/native"
SHADOWS=(
  "se/krka/kahlua/vm/KahluaThread"
  "se/krka/kahlua/vm/Coroutine"
  "se/krka/kahlua/vm/LuaCallFrame"
  "se/krka/kahlua/vm/LuaClosure"
  "se/krka/kahlua/vm/Prototype"
  "se/krka/kahlua/j2se/KahluaTableImpl"
  "se/krka/kahlua/j2se/J2SEPlatform"
  "se/krka/kahlua/luaj/compiler/LuaCompiler"
  "se/krka/kahlua/vm/KahluaThread\$Entry"
)
: > "$STAGE/shadow.idx"
for n in "${SHADOWS[@]}"; do
  mkdir -p "$STAGE/shadow/$(dirname "$n")"
  cp "$ROOT/build/classes/$n.class" "$STAGE/shadow/$n.class"
  h=$(unzip -p "$PZ_JAR" "$n.class" | sha256sum | cut -d' ' -f1)
  echo "$n $h" >> "$STAGE/shadow.idx"
done
cat > "$STAGE/manifest.txt" << 'EOF'
Premain-Class: pzluajit.PreMain
Can-Redefine-Classes: true
Can-Retransform-Classes: true
EOF
jar cfm "$ROOT/build/${PZ_OUT:-pz-luajit.jar}" "$STAGE/manifest.txt" -C "$STAGE" .

# Distributable (default client jar only): a ZombieBuddy-optional mod plus the standalone installers.
#   build/dist/pz-luajit/mods/PZLuaJIT/   -> copy into ~/Zomboid/mods/ (or upload as a Workshop item)
#   build/dist/pz-luajit/mods/PZLuaJIT/install-pz-luajit.{bat,sh}   -> for players who skip ZombieBuddy
if [ -z "${PZ_OUT:-}" ] && [ "$DEV" = 0 ]; then
  DIST="$ROOT/build/dist/pz-luajit"
  rm -rf "$DIST"
  mkdir -p "$DIST/mods/PZLuaJIT/42/media/java"
  cp "$ROOT/build/pz-luajit.jar" "$DIST/mods/PZLuaJIT/42/media/java/pz-luajit.jar"
  "$ROOT/scripts/zbs-sign.sh" "$DIST/mods/PZLuaJIT/42/media/java/pz-luajit.jar"
  cp "$ROOT/packaging/mod.info" "$DIST/mods/PZLuaJIT/42/mod.info"
  # Inside the mod folder: the Workshop uploads nothing else.
  cp "$ROOT/scripts/install-pz-luajit.sh" "$ROOT/scripts/install-pz-luajit.bat" "$ROOT/packaging/INSTALL.txt" "$DIST/mods/PZLuaJIT/"
  chmod +x "$DIST/mods/PZLuaJIT/install-pz-luajit.sh"
fi
