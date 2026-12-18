#!/usr/bin/env bash
# Task 12: run the dedicated server with/without the pz-luajit agent.
# Usage: run-server.sh [--stock] [--dir <install dir>] [-- server args]
# Never edits start-server.sh; builds the same java command with the
# -javaagent entry added at the position the stock script uses for agents.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DIR=""
STOCK=0
WINE=0
SERVER_ARGS=()

while [[ $# -gt 0 ]]; do
  case "$1" in
    --stock) STOCK=1; shift ;;
    --wine) WINE=1; shift ;;
    --dir) DIR="$2"; shift 2 ;;
    --) shift; SERVER_ARGS=("$@"); break ;;
    *) echo "unknown option: $1" >&2; exit 2 ;;
  esac
done

if [[ -z "$DIR" ]]; then
  DIR="${PZ_SERVER_DIR:-$HOME/pz-server-linux}"
fi
if [[ ! -d "$DIR" ]]; then
  echo "pz-luajit: server install dir not found: $DIR" >&2
  echo "install it with: ~/steamcmd/steamcmd.sh +force_install_dir $DIR +login anonymous +app_update 380870 -beta 42.21 validate +quit" >&2
  exit 1
fi

mkdir -p "$HOME/Zomboid"
if [[ ! -f "$HOME/Zomboid/pz-luajit.properties" ]]; then
  if [[ "$STOCK" = "1" ]]; then
    echo "enabled=false" > "$HOME/Zomboid/pz-luajit.properties"
  else
    echo "enabled=true" > "$HOME/Zomboid/pz-luajit.properties"
  fi
else
  sed -i "s/^enabled=.*/enabled=$([ $STOCK = 1 ] && echo false || echo true)/" "$HOME/Zomboid/pz-luajit.properties"
fi

# Dedicated-server layout: cwd is java/ (stdlib.lua + projectzomboid.jar live
# there, as in the stock ProjectZomboid64.json); agent paths resolve from cwd.
AGENT_SRC="$ROOT/build/pz-luajit-server.jar"; [[ -f "$AGENT_SRC" ]] || AGENT_SRC="$ROOT/build/pz-luajit.jar"; cp -f "$AGENT_SRC" "$DIR/pz-luajit.jar"
# shellcheck source=scripts/pz-env.sh
source "$ROOT/scripts/pz-env.sh"
ZB="${PZ_ZOMBIE_BUDDY:-$PZ_GAME/ZombieBuddy.jar}"
if [[ -f "$ZB" ]]; then
  cp -f "$ZB" "$DIR/ZombieBuddy.jar"
fi

TS="$(date +%Y%m%d-%H%M%S)"
RUNDIR="$ROOT/build/runs/$TS"
mkdir -p "$RUNDIR"

cd "$DIR"
# Stock ProjectZomboid64.json command (cwd java/, classpath ./ + jar,
# library path ../linux64/) with the pz-luajit agent added first, as the
# client vmArgs order requires (before ZombieBuddy).
if [[ "$WINE" = "1" ]]; then
  # Windows dedicated-server install (StartServer64.bat layout): run the
  # Windows java.exe under Wine as a stand-in for a real Windows host.
  export WINEPREFIX="${WINEPREFIX:-$HOME/.wine-pzluajit}"
  export WINEDEBUG="${WINEDEBUG:--all}"
  CMD=(wine "$DIR/jre64/bin/java.exe")
else
  CMD=("$DIR/jre64/bin/java")
  # Task 12 Linux gate env: jsig preload + the Linux server's library path.
  export LD_PRELOAD="${LD_PRELOAD:-}:libjsig.so"
  export LD_LIBRARY_PATH="$DIR/linux64:$DIR:$DIR/jre64/lib/amd64${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}"
fi

# Layout deltas: the Windows JRE uses ';' classpath separators, natives/ and a
# smaller heap; the Linux server uses ':' separators and linux64/.
if [[ "$WINE" = "1" ]]; then
  CPSEP='java/;java/projectzomboid.jar'
  LIBPATH='natives/'
  HEAPARGS=(-Xmx3072m -XX:+UseZGC -XX:-CreateCoredumpOnCrash)
else
  CPSEP='java/:java/projectzomboid.jar'
  LIBPATH='linux64/'
  HEAPARGS=(-Xmx8g -XX:+UseZGC)
fi

"${CMD[@]}" \
  -cp "$CPSEP" \
  -javaagent:./pz-luajit.jar \
  -javaagent:./ZombieBuddy.jar \
  -Djava.awt.headless=true \
  --enable-native-access=ALL-UNNAMED \
  "${HEAPARGS[@]}" \
  -Dzomboid.steam=0 \
  -Dzomboid.znetlog=1 \
  -Djava.library.path=$LIBPATH \
  -XX:-OmitStackTraceInFastThrow \
  -Djava.security.egd=file:/dev/urandom \
  ${PZ_JVMARGS:-} \
  zombie/network/GameServer \
  -servername pzluajit-test -adminpassword pzluajit \
  "${SERVER_ARGS[@]}" 2>&1 | tee "$RUNDIR/server.log"
