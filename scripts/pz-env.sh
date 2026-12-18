#!/usr/bin/env bash
# Shared Project Zomboid install discovery for repo dev/build/test scripts.
# Honors an explicit PZ_GAME env var; otherwise probes Steam libraries for
# the directory holding projectzomboid.jar.

resolve_pz_game() {
  if [ -n "${PZ_GAME:-}" ]; then
    return 0
  fi

  local steam_roots=(
    "$HOME/.steam/steam"
    "$HOME/.local/share/Steam"
    "$HOME/.var/app/com.valvesoftware.Steam/.local/share/Steam"
    "$HOME/Library/Application Support/Steam"
    "$HOME/Steam"
  )
  local libs=()
  local st vdf path
  for st in "${steam_roots[@]}"; do
    [ -d "$st" ] || continue
    libs+=("$st")
    vdf="$st/steamapps/libraryfolders.vdf"
    if [ -f "$vdf" ]; then
      while IFS= read -r path; do
        [ -n "$path" ] && libs+=("$path")
      done < <(sed -n 's/^[[:space:]]*"path"[[:space:]]*"\([^"]*\)".*/\1/p' "$vdf")
    fi
  done

  local lib cand
  for lib in "${libs[@]}"; do
    for cand in \
      "$lib/steamapps/common/ProjectZomboid/projectzomboid" \
      "$lib/steamapps/common/ProjectZomboid"; do
      if [ -f "$cand/projectzomboid.jar" ]; then
        PZ_GAME="$cand"
        export PZ_GAME
        return 0
      fi
    done
  done

  PZ_GAME="$HOME/.steam/steam/steamapps/common/ProjectZomboid"
  export PZ_GAME
}

resolve_pz_game
