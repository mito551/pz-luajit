#!/bin/bash
# Installs the pz-luajit agent as the first vmArgs entry of the launcher JSON.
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

WINPATH="Z:/${JAR#/}"

if [ ! -f "$BACKUP" ]; then
  cp "$JSON" "$BACKUP"
  echo "pz-luajit: backed up $JSON to $BACKUP"
fi

python3 - "$JSON" "$WINPATH" << 'EOF'
import json, re, sys
path, winpath = sys.argv[1], sys.argv[2]
with open(path) as f:
    doc = json.load(f)
vm = doc.get("vmArgs", [])
aot = re.compile(r"^-XX:AOTCache=|^-XX:AOTCacheOutput=|^-Dpzoptpreloader\.aotManaged=|^-Xlog:aot|^-XX:-AOTClassLinking$")
vm = [a for a in vm if not aot.match(a)]
agent = "-javaagent:" + winpath
vm = [a for a in vm if not a.startswith("-javaagent:") or not "pz-luajit" in a]
doc["vmArgs"] = [agent] + vm
with open(path, "w") as f:
    json.dump(doc, f, indent=2)
print("pz-luajit: agent installed as first vmArgs entry")
EOF
