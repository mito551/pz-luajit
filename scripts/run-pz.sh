#!/usr/bin/env bash
# Task 10: boot the real game (M4 gate). Game runs under Proton with the Windows JVM.
# Usage: scripts/run-pz.sh [--stock]
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PROPS="$HOME/Zomboid/pz-luajit.properties"
MODE="luajit"
if [ "${1:-}" = "--stock" ]; then
  MODE="stock"
fi

if [ "$MODE" = "stock" ]; then
  sed -i 's/^enabled=.*/enabled=false/' "$PROPS" 2>/dev/null || echo "enabled=false" > "$PROPS"
else
  sed -i 's/^enabled=.*/enabled=true/' "$PROPS" 2>/dev/null || echo "enabled=true" > "$PROPS"
fi
echo "pz-luajit $MODE ($PROPS)"

"$ROOT/scripts/install-agent.sh"

echo "Starting the game with steam -applaunch 108600..."
steam -applaunch 108600 &

# wait for the game process tree to exit
while pgrep -f ProjectZomboid64.exe > /dev/null 2>&1; do
  sleep 5
done

TS="$(date +%Y%m%d-%H%M%S)"
DEST="$ROOT/build/runs/$TS"
mkdir -p "$DEST"
cp ~/Zomboid/console.txt "$DEST/" 2>/dev/null || true
cp ~/Zomboid/pz-luajit.log "$DEST/" 2>/dev/null || true
cp ~/Zomboid/Logs/*.txt "$DEST/" 2>/dev/null || true
echo "logs copied to $DEST"
