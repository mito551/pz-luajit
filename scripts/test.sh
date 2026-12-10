#!/bin/bash
# Runs the JUnit suite. cwd inside the JVM is $PZ_GAME (the Kahlua oracle and stdlib.lua need it).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PZ_GAME="${PZ_GAME:-/home/mitori/.steam/steam/steamapps/common/ProjectZomboid}"
JAVA="${JAVA:-/usr/bin/java}"
JUNIT_VERSION=1.11.4
LIB="$ROOT/lib/junit-platform-console-standalone-$JUNIT_VERSION.jar"
if [ ! -f "$LIB" ]; then
  mkdir -p "$ROOT/lib"
  curl -fL -o "$LIB" "https://repo1.maven.org/maven2/org/junit/platform/junit-platform-console-standalone/$JUNIT_VERSION/junit-platform-console-standalone-$JUNIT_VERSION.jar"
fi
# The game jar is signed; unsigned shadow classes (build/classes) in the same
# packages get rejected against its signed classes. Tests use a local,
# signature-stripped class extraction; it is refreshed when the jar changes.
GAME_CLASSES="$ROOT/build/game-classes"
STAMP="$GAME_CLASSES/.stamp"
if [ ! -f "$STAMP" ] || [ "$STAMP" -ot "$PZ_GAME/projectzomboid.jar" ]; then
  rm -rf "$GAME_CLASSES"
  mkdir -p "$GAME_CLASSES"
  unzip -o -q "$PZ_GAME/projectzomboid.jar" '*.class' -x 'META-INF/*' -d "$GAME_CLASSES"
  touch "$STAMP"
fi
mkdir -p "$ROOT/build/test-classes"
find "$ROOT/src/test/java" -name '*.java' > "$ROOT/build/test-sources.txt"
javac --release 25 -cp "$ROOT/build/classes:$LIB:$PZ_GAME/projectzomboid.jar" \
  -d "$ROOT/build/test-classes" @"$ROOT/build/test-sources.txt"

MAIN_CP="$ROOT/build/classes"
JVM_ARGS=()
# AGENT=1 runs the whole suite through the delivery agent: shadows come from the
# agent jar's shadow/ store via the transformer, build/classes keeps only pzluajit.
if [ "${AGENT:-}" = "1" ]; then
  rm -rf "$ROOT/build/agent-classes" "$ROOT/build/agent-home"
  cp -r "$ROOT/build/classes" "$ROOT/build/agent-classes"
  rm -rf "$ROOT/build/agent-classes/se"
  mkdir -p "$ROOT/build/agent-home"
  MAIN_CP="$ROOT/build/agent-classes"
  JVM_ARGS=(-Duser.home="$ROOT/build/agent-home" -javaagent:"$ROOT/build/pz-luajit.jar")
fi
cd "$PZ_GAME"
exec "$JAVA" --enable-native-access=ALL-UNNAMED "${JVM_ARGS[@]}" \
  -cp "$MAIN_CP:$ROOT/build/test-classes:$LIB:$GAME_CLASSES" \
  org.junit.platform.console.ConsoleLauncher execute --scan-classpath "$ROOT/build/test-classes" "$@"
