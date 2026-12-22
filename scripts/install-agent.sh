#!/usr/bin/env bash
# Developer/test wrapper around pzluajit.agent.LauncherJson (used by scripts/run-pz.sh
# and PreMainTest). For the standalone player distributable, see scripts/install-pz-luajit.sh.
# Refuses while the game is running; --remove restores the .bak-pzluajit backup byte-for-byte.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
# shellcheck source=scripts/pz-env.sh
source "$ROOT/scripts/pz-env.sh"
JSON="${PZ_JSON:-$PZ_GAME/ProjectZomboid64.json}"
if [ -z "${PZ_JSON:-}" ] && [ ! -f "$JSON" ] && [ -f "$PZ_GAME/../ProjectZomboid64.json" ]; then
  JSON="$PZ_GAME/../ProjectZomboid64.json"
fi
JAR="$ROOT/build/pz-luajit.jar"
BACKUP="$JSON.bak-pzluajit"

if pgrep -f ProjectZomboid64 > /dev/null 2>&1; then
  echo "pz-luajit: game is running, refusing to touch $JSON" >&2
  exit 1
fi

if [ "${1:-}" = "--remove" ]; then
  if [ -f "$BACKUP" ]; then
    cp "$BACKUP" "$JSON"
    echo "pz-luajit: restored $JSON from backup"
  else
    echo "pz-luajit: no backup to restore" >&2
    exit 1
  fi
  exit 0
fi

if [ ! -f "$JAR" ]; then
  echo "pz-luajit: $JAR missing, run scripts/build.sh first" >&2
  exit 1
fi

GAME_DIR="$(cd "$(dirname "$JSON")" && pwd)"
if [ -f "$GAME_DIR/jre64/bin/instrument.dll" ]; then
  # Windows/Proton build: jar sits beside the JSON so LauncherJson writes
  # -agentpath:Z:<dir>/pz-luajit-agent.dll=Z:<dir>/pz-luajit.jar
  cp "$JAR" "$GAME_DIR/pz-luajit.jar"
  AGENT_JAR="Z:${GAME_DIR}/pz-luajit.jar"
  ZDIR="$GAME_DIR/../../compatdata/108600/pfx/drive_c/users/steamuser/Zomboid"
else
  AGENT_JAR="$JAR"
  ZDIR="$HOME/Zomboid"
fi

# A launcher that preloads the mod's jar puts it ahead of the agent's on the classpath: both must be one build.
MOD_JAR="$ZDIR/mods/PZLuaJIT/42/media/java/pz-luajit.jar"
if [ -f "$MOD_JAR" ]; then
  cp "$JAR" "$MOD_JAR"
fi

exec "${JAVA:-java}" -cp "$JAR" pzluajit.agent.LauncherJson install "$JSON" "$AGENT_JAR"
