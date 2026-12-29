#!/usr/bin/env bash
# Task 17 (M6): run the JUnit suite under Wine with the game's Windows JRE,
# which loads native/windows-x86_64/lua51.dll instead of libluajit.so.
# Usage: test-wine.sh [junit args]
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
# shellcheck source=scripts/pz-env.sh
source "$ROOT/scripts/pz-env.sh"
JAVA_EXE="${JAVA_EXE:-$PZ_GAME/jre64/bin/java.exe}"  # the native Linux game has none: set JAVA_EXE to a Windows JRE 25
LIB="$ROOT/lib/junit-platform-console-standalone-1.11.4.jar"

export WINEPREFIX="${WINEPREFIX:-$HOME/.wine-pzluajit}"
export WINEDEBUG=-all

if [[ ! -f "$LIB" ]]; then
  mkdir -p "$ROOT/lib"
  curl -fsSL -o "$LIB" "https://repo1.maven.org/maven2/org/junit/platform/junit-platform-console-standalone/1.11.4/junit-platform-console-standalone-1.11.4.jar"
fi

# Windows paths for the Windows JVM: Z:\ is the drive-mapped Linux root.
ZROOT="Z:${ROOT}"
CP="$ZROOT/build/classes;$ZROOT/build/test-classes;$ZROOT/build/game-classes;$(winepath -w "$LIB" | tr -d '\r');$(winepath -w "$PZ_GAME/projectzomboid.jar" | tr -d '\r')"

cd "$PZ_GAME"

# 1. Sanity: the Windows JRE must be JDK 25.
VER="$(wine "$JAVA_EXE" -version 2>&1 | grep -a "version" | head -1 || true)"
echo "wine java: $VER"
case "$VER" in
  *'"25.'*) ;;
  *) echo "pz-luajit: Windows JRE is not 25: $VER" >&2; exit 1 ;;
esac

# 2. Compile tests on the host (Linux javac), then run under Wine.
javac --release 25 -encoding UTF-8 -cp "$ROOT/build/classes:$ROOT/build/test-classes:$LIB:$PZ_GAME/projectzomboid.jar" -d "$ROOT/build/test-classes" \
  $(find "$ROOT/src/test/java" -name '*.java') 2>/dev/null \
  || javac --release 25 -encoding UTF-8 -cp "$ROOT/build/classes:$ROOT/build/test-classes:$LIB:$PZ_GAME/projectzomboid.jar" -d "$ROOT/build/test-classes" \
       $(find "$ROOT/src/test/java" -name '*.java')

exec wine "$JAVA_EXE" --enable-native-access=ALL-UNNAMED \
  -Dfile.encoding=UTF-8 \
  -cp "$CP" \
  org.junit.platform.console.ConsoleLauncher execute \
  --exclude-classname pzluajit.PreMainTest --exclude-classname pzluajit.ApiParityTest \
  --scan-classpath "Z:${ROOT}/build/test-classes" "$@"
