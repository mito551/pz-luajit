#!/usr/bin/env bash
# Lays a released build out for the game's Workshop uploader.
#   workshop-package.sh [--zip FILE] [TAG]
# Without --zip, downloads the zip of TAG (default: newest release, pre-releases included) with gh.
# PZ_WORKSHOP overrides the target folder.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
DEST="${PZ_WORKSHOP:-$HOME/Zomboid/Workshop/pz-luajit}"
TITLE='Light as Lightning (Optimization mod: Replace Kahlua with LuaJIT)'
ZIP="" TAG=""
while [ $# -gt 0 ]; do
  case "$1" in
    --zip) ZIP="${2:?--zip needs a file}"; shift ;;
    -*) echo "usage: workshop-package.sh [--zip FILE] [TAG]" >&2; exit 2 ;;
    *) TAG="$1" ;;
  esac
  shift
done

WORK="$(mktemp -d)"; trap 'rm -rf "$WORK"' EXIT
if [ -z "$ZIP" ]; then
  REPO=mito551/pz-luajit
  TAG="${TAG:-$(gh release list -R "$REPO" --limit 1 --json tagName -q '.[0].tagName')}"
  [ -n "$TAG" ] || { echo "pz-luajit: no release found" >&2; exit 1; }
  gh release download "$TAG" -R "$REPO" -p '*.zip' -D "$WORK"
  ZIP="$(echo "$WORK"/*.zip)"
fi
mkdir "$WORK/x"
unzip -q "$ZIP" -d "$WORK/x"
[ -f "$WORK/x/mods/PZLuaJIT/42/media/java/pz-luajit.jar" ] && [ -f "$WORK/x/mods/PZLuaJIT/42/mod.info" ] \
  || { echo "pz-luajit: $ZIP is not a pz-luajit build" >&2; exit 1; }

mkdir -p "$DEST/Contents"
ID="" VISIBILITY=""
if [ -f "$DEST/workshop.txt" ]; then
  ID="$(sed -n 's/^id=//p' "$DEST/workshop.txt" | tr -d '\r')"
  VISIBILITY="$(sed -n 's/^visibility=//p' "$DEST/workshop.txt" | tr -d '\r')"
fi
rm -rf "$DEST/Contents/mods"
cp -r "$WORK/x/mods" "$DEST/Contents/mods"
"$ROOT/scripts/zbs-sign.sh" "$DEST/Contents/mods/PZLuaJIT/42/media/java/pz-luajit.jar"   # release zips come from CI, which has no key
cp "$ROOT/packaging/workshop/preview.png" "$DEST/preview.png"
{
  echo "version=1"
  if [ -n "$ID" ]; then echo "id=$ID"; fi
  echo "title=$TITLE"
  sed 's/^/description=/' "$ROOT/packaging/workshop/description.bbcode"
  echo "tags=Build 42;Misc"
  echo "visibility=${VISIBILITY:-private}"
} > "$DEST/workshop.txt"

echo "pz-luajit: $DEST ready ($(sed -n 's/^modversion=//p' "$DEST/Contents/mods/PZLuaJIT/42/mod.info" | tr -d '\r'))"
cat "$WORK/x/BUILD.txt" 2>/dev/null || true
echo "pz-luajit: upload it from the game's main menu: Workshop, Create and update items."
