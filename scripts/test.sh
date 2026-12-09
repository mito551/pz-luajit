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
mkdir -p "$ROOT/build/test-classes"
find "$ROOT/src/test/java" -name '*.java' > "$ROOT/build/test-sources.txt"
javac --release 25 -cp "$LIB:$PZ_GAME/projectzomboid.jar:$ROOT/build/classes" \
  -d "$ROOT/build/test-classes" @"$ROOT/build/test-sources.txt"
cd "$PZ_GAME"
exec "$JAVA" --enable-native-access=ALL-UNNAMED \
  -cp "$ROOT/build/classes:$ROOT/build/test-classes:$LIB:$PZ_GAME/projectzomboid.jar" \
  org.junit.platform.console.ConsoleLauncher execute --scan-classpath "$ROOT/build/test-classes" "$@"
