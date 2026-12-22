#!/usr/bin/env bash
# install-pz-luajit.sh: wire pz-luajit into Project Zomboid's launcher JSON without ZombieBuddy.
#
#   ./install-pz-luajit.sh [--target proton|native|server] [--remove] [--game-dir DIR] [--jar PATH]
#
# Asks which install to change unless --target (or PZ_TARGET) says it:
#   proton  the Windows game run by Steam Proton (Linux, Steam Deck)
#   native  the native Linux/macOS game
#   server  a dedicated server (the folder with start-server.sh)
# Install: copies pz-luajit.jar into that folder and inserts, as the FIRST vmArgs entry of its
# ProjectZomboid64.json (ahead of -agentlib:zbNative / ZombieBuddy):
#   proton:          -agentpath:Z:<game>/pz-luajit-agent.dll=Z:<game>/pz-luajit.jar
#                    (the DLL is extracted from the jar; it loads instrument.dll from jre64\bin,
#                    which a first -javaagent cannot; see native/loader/pz-luajit-agent.c)
#   native, server:  -javaagent:<folder>/pz-luajit.jar
# It also removes the AOT flags that conflict with agents. The original JSON is kept once as
# ProjectZomboid64.json.bak-pzluajit. Needs python3. Close the game first.
#
# Remove: deletes only the pz-luajit entry (-javaagent or -agentpath; other edits stay; the backup is kept).
#
# Kill switch without touching the JSON: put  enabled=false  in Zomboid/pz-luajit.properties (the script
# prints where that folder is: under the Proton prefix for proton, ~/Zomboid otherwise).
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
MODE=install
GAME="${PZ_GAME:-}"
JAR="${PZ_LUAJIT_JAR:-}"
TARGET="${PZ_TARGET:-}"

while [ $# -gt 0 ]; do
  case "$1" in
    --remove) MODE=remove ;;
    --target) TARGET="${2:?--target needs proton, native or server}"; shift ;;
    --game-dir) GAME="${2:?--game-dir needs a directory}"; shift ;;
    --jar) JAR="${2:?--jar needs a path}"; shift ;;
    -h|--help) sed -n '2,23p' "$0"; exit 0 ;;
    *) echo "pz-luajit: unknown argument: $1" >&2; exit 2 ;;
  esac
  shift
done

die() { echo "pz-luajit: $*" >&2; exit 1; }

command -v python3 >/dev/null 2>&1 || die "python3 is required"

# --- which install -----------------------------------------------------------
if [ -z "$TARGET" ]; then
  [ -t 0 ] || die "no terminal to ask on: pass --target proton, native or server"
  echo "Which Project Zomboid install should pz-luajit go into?"
  echo "  1) proton  - the Windows game run by Steam Proton (Linux, Steam Deck)"
  echo "  2) native  - the native Linux/macOS game"
  echo "  3) server  - a dedicated server"
  read -r -p "1, 2 or 3: " answer
  case "$answer" in
    1|proton) TARGET=proton ;; 2|native) TARGET=native ;; 3|server) TARGET=server ;;
    *) die "no install chosen" ;;
  esac
fi
case "$TARGET" in proton|native|server) ;; *) die "--target must be proton, native or server, not '$TARGET'" ;; esac

# --- locate its folder ----------------------------------------------------------
STEAMS=("$HOME/.steam/steam" "$HOME/.local/share/Steam" "$HOME/.var/app/com.valvesoftware.Steam/.local/share/Steam"
        "$HOME/Library/Application Support/Steam" "$HOME/Steam")
if [ -z "$GAME" ] && [ -z "${PZ_JSON:-}" ]; then
  if [ "$TARGET" = server ]; then
    CANDIDATES=("$PWD" "$HERE" "$HOME/pz-server-linux" "$HOME/pzserver")
    for st in "${STEAMS[@]}"; do CANDIDATES+=("$st/steamapps/common/Project Zomboid Dedicated Server"); done
  else
    CANDIDATES=("$PWD" "$HERE")
    for st in "${STEAMS[@]}"; do CANDIDATES+=("$st/steamapps/common/ProjectZomboid"); done
  fi
  for d in "${CANDIDATES[@]}"; do
    if [ -f "$d/ProjectZomboid64.json" ]; then GAME="$d"; break; fi
  done
fi
JSON="${PZ_JSON:-$GAME/ProjectZomboid64.json}"
[ -f "$JSON" ] || die "ProjectZomboid64.json not found for '$TARGET' (looked in '${GAME:-the Steam libraries}'); pass --game-dir DIR"
GAME_DIR="$(cd "$(dirname "$JSON")" && pwd)"

# A wrong answer would write an agent the game cannot load: check the folder matches it.
WINDOWS_BUILD=0
if [ -f "$GAME_DIR/ProjectZomboid64.exe" ] && [ ! -f "$GAME_DIR/ProjectZomboid64" ]; then WINDOWS_BUILD=1; fi
case "$TARGET" in
  proton) [ "$WINDOWS_BUILD" = 1 ] || die "$GAME_DIR has no ProjectZomboid64.exe: that is not the Proton (Windows) game; choose native" ;;
  native) [ "$WINDOWS_BUILD" = 0 ] || die "$GAME_DIR is the Windows build of the game: choose proton" ;;
  server) [ "$WINDOWS_BUILD" = 0 ] || die "$GAME_DIR is a Windows server: run install-pz-luajit.bat there" ;;
esac
if [ "$TARGET" = proton ]; then
  ZDIR="$(cd "$GAME_DIR/../.." && pwd)/compatdata/108600/pfx/drive_c/users/steamuser/Zomboid"
else
  ZDIR="$HOME/Zomboid"
fi

if pgrep -f 'ProjectZomboid64' >/dev/null 2>&1 && [ -z "${PZ_LUAJIT_ALLOW_RUNNING:-}" ]; then
  die "the game is running, refusing to touch $JSON"
fi

# --- remove -----------------------------------------------------------------
if [ "$MODE" = remove ]; then
python3 - "$JSON" remove "" <<'PY'
import json, sys
path = sys.argv[1]
with open(path, encoding="utf-8") as f:
    doc = json.load(f)
vm = doc.get("vmArgs", [])
keep = [a for a in vm if not (a.startswith(("-javaagent:", "-agentpath:")) and "pz-luajit" in a.lower())]
if keep == vm:
    print("pz-luajit: nothing to remove")
else:
    doc["vmArgs"] = keep
    with open(path, "w", encoding="utf-8") as f:
        json.dump(doc, f, indent="\t")
    print("pz-luajit: removed the pz-luajit agent from " + path + " (backup .bak-pzluajit kept for the AOT flags)")
PY
  exit 0
fi

# --- install ----------------------------------------------------------------
if [ -z "$JAR" ]; then
  for c in "$HERE/pz-luajit.jar" "$HERE/42/media/java/pz-luajit.jar" "$HERE/../build/pz-luajit.jar"; do
    if [ -f "$c" ]; then JAR="$c"; break; fi
  done
fi
[ -n "$JAR" ] && [ -f "$JAR" ] || die "pz-luajit.jar not found next to this script; pass --jar PATH"

TARGET_JAR="$GAME_DIR/pz-luajit.jar"
if [ ! -f "$TARGET_JAR" ] || ! cmp -s "$JAR" "$TARGET_JAR"; then
  cp "$JAR" "$TARGET_JAR"
  echo "pz-luajit: copied jar to $TARGET_JAR"
fi
# A launcher that preloads the mod's jar puts it ahead of the agent's on the classpath: both must be one build.
MOD_JAR="$ZDIR/mods/PZLuaJIT/42/media/java/pz-luajit.jar"
if [ -f "$MOD_JAR" ] && ! cmp -s "$JAR" "$MOD_JAR"; then
  cp "$JAR" "$MOD_JAR"
  echo "pz-luajit: updated the mod copy $MOD_JAR"
fi

# The Proton game wants Windows paths (Z: is the Linux root); native and server want plain ones.
if [ "$TARGET" = proton ]; then
  # A -javaagent ahead of ZombieBuddy cannot resolve instrument.dll's java.dll/jli.dll from the game root;
  # pz-luajit-agent.dll (inside the jar) loads it from jre64\bin instead. See native/loader/pz-luajit-agent.c.
  python3 -c 'import sys, zipfile; open(sys.argv[2], "wb").write(zipfile.ZipFile(sys.argv[1]).read("native/windows-x86_64/pz-luajit-agent.dll"))' \
    "$TARGET_JAR" "$GAME_DIR/pz-luajit-agent.dll" || die "pz-luajit-agent.dll missing from $TARGET_JAR"
  AGENT_ARG="-agentpath:Z:${GAME_DIR}/pz-luajit-agent.dll=Z:${TARGET_JAR}"
else
  AGENT_ARG="-javaagent:$TARGET_JAR"
fi

BACKUP="$JSON.bak-pzluajit"
if [ ! -f "$BACKUP" ]; then
  cp "$JSON" "$BACKUP"
  echo "pz-luajit: backed up $JSON to $BACKUP"
fi

python3 - "$JSON" "$AGENT_ARG" <<'PY'
import json, re, sys
path, agent_arg = sys.argv[1], sys.argv[2]
with open(path, encoding="utf-8") as f:
    doc = json.load(f)
aot = re.compile(r"^-XX:AOTCache=|^-XX:AOTCacheOutput=|^-Dpzoptpreloader\.aotManaged=|^-Xlog:aot|^-XX:-AOTClassLinking$")
vm = [a for a in doc.get("vmArgs", []) if not aot.match(a)]
vm = [a for a in vm if not (a.startswith(("-javaagent:", "-agentpath:")) and "pz-luajit" in a.lower())]
doc["vmArgs"] = [agent_arg] + vm
with open(path, "w", encoding="utf-8") as f:
    json.dump(doc, f, indent="\t")
print("pz-luajit: " + agent_arg + " installed as the first vmArgs entry")
PY
if [ "$TARGET" = server ]; then WHAT="Start the server (start-server.sh)"; else WHAT="Start the game"; fi
echo "pz-luajit: done ($TARGET). $WHAT; $ZDIR/pz-luajit.log shows 'active: 9 classes, LuaJIT ...'."
echo "pz-luajit: to switch it off without uninstalling, put  enabled=false  in $ZDIR/pz-luajit.properties"
