#!/bin/bash
# Installs the pz-luajit agent as the first vmArgs entry of the launcher JSON
# via pzluajit.agent.LauncherJson (single source of truth for AOT stripping and
# Windows/Proton -agentpath loader DLL extraction).
# Refuses while the game is running; --remove restores the backup.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PZ_GAME="${PZ_GAME:-/home/mitori/.steam/steam/steamapps/common/ProjectZomboid}"
JSON="${PZ_JSON:-$PZ_GAME/ProjectZomboid64.json}"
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
else
  AGENT_JAR="$JAR"
fi

exec "${JAVA:-java}" -cp "$JAR" pzluajit.agent.LauncherJson install "$JSON" "$AGENT_JAR"
