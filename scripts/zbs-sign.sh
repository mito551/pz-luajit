#!/usr/bin/env bash
# ZombieBuddy signature: writes <jar>.zbs beside the jar. Key and SteamID stay outside the repo;
# without them (CI) the jar stays unsigned and this exits 0.
#   zbs-sign.sh JAR
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
JAR="${1:?usage: zbs-sign.sh JAR}"
KEY="${ZBS_KEY:-$HOME/.config/pz-butter/zbs-ed25519.key}"
ID="${ZBS_STEAMID:-$(cat "$HOME/.config/pz-butter/zbs-steamid" 2>/dev/null || true)}"
rm -f "$JAR.zbs"
if [[ ! -f "$KEY" || -z "$ID" ]]; then
  echo "unsigned (no $KEY or SteamID): ZombieBuddy will not preload $(basename "$JAR")"
  exit 0
fi
# shellcheck source=scripts/pz-env.sh
source "$ROOT/scripts/pz-env.sh"
ZB_JAR="${ZB_JAR:-$PZ_GAME/ZombieBuddy.jar}"
[ -f "$ZB_JAR" ] || ZB_JAR="$(dirname "$PZ_GAME")/ZombieBuddy.jar"
java -cp "$ZB_JAR" "$ROOT/tools/ZbsSign.java" sign "$KEY" "$ID" "$JAR"
