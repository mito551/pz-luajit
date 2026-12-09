#!/bin/bash
# Task 10: boot the real game (M4 gate). Game runs under Proton with the Windows JVM.
# Usage: scripts/run-pz.sh [--stock]
set -u
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PROPS="$HOME/Zomboid/pz-luajit.properties"
MODE="luajit"
[ "${1:-}" = "--stock" ] && MODE="stock"

if [ "$MODE" = "stock" ]; then
  sed -i 's/^enabled=.*/enabled=false/' "$PROPS" 2>/dev/null || echo "enabled=false" > "$PROPS"
else
  sed -i 's/^enabled=.*/enabled=true/' "$PROPS" 2>/dev/null || echo "enabled=true" > "$PROPS"
fi
echo "pz-luajit $MODE ($PROPS)"

"$ROOT/scripts/install-agent.sh" || exit 1

echo "Starting the game with steam -applaunch 108600..."
steam -applaunch 108600 &

# wait for the game process tree to exit
while pgrep -f ProjectZomboid64.exe > /dev/null 2>&1; do
  sleep 5
done

TS="$(date +%Y%m%d-%H%M%S)"
DEST="$ROOT/build/runs/$TS"
mkdir -p "$DEST"
cp ~/Zomboid/console.txt "$DEST/" 2>/dev/null
cp ~/Zomboid/pz-luajit.log "$DEST/" 2>/dev/null
cp ~/Zomboid/Logs/*.txt "$DEST/" 2>/dev/null
echo "logs copied to $DEST"
