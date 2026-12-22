#!/usr/bin/env bash
# Fresh export of LuaJIT/ and make into native/<target>/. Usage: build-luajit.sh <linux|windows>
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TARGET="${1:?usage: build-luajit.sh <linux|windows>}"
WANT="$(cat "$ROOT/native/LUAJIT_COMMIT")"
HAVE="$(git -C "$ROOT/LuaJIT" rev-parse HEAD)"
if [ "$HAVE" != "$WANT" ]; then
  echo "pz-luajit: LuaJIT checkout is $HAVE, expected $WANT (see native/LUAJIT_COMMIT)" >&2
  exit 1
fi
# Kahlua compatibility patches (docs/compat-catchers.md) + native bridge, applied in order.
apply_patches() {
  cp "$ROOT"/native/bridge/lj_pzbridge.h "$ROOT"/native/bridge/lj_pzbridge.c "$1/src/"
  for p in "$ROOT"/native/patches/*.patch; do
    patch -s -d "$1" -p1 < "$p" || { echo "pz-luajit: $p does not apply" >&2; exit 1; }
  done
}
case "$TARGET" in
  linux)
    DIR="$ROOT/build/luajit-linux"
    rm -rf "$DIR"; mkdir -p "$DIR"
    git -C "$ROOT/LuaJIT" archive HEAD | tar -x -C "$DIR"
    apply_patches "$DIR"
    # Built against an old glibc: dedicated servers (Debian/Ubuntu containers) cannot load a host build.
    ENGINE="$(command -v podman || command -v docker)" || { echo "pz-luajit: podman or docker required" >&2; exit 1; }
    "$ENGINE" run --rm -v "$DIR":/src:Z -w /src docker.io/library/gcc:11-bullseye make BUILDMODE=dynamic
    NEWEST="$(objdump -T "$DIR/src/libluajit.so" | grep -oE 'GLIBC_[0-9.]+' | cut -d_ -f2 | sort -V | tail -1)"
    [ "$(printf '%s\n2.31\n' "$NEWEST" | sort -V | tail -1)" = 2.31 ] || {
      echo "pz-luajit: libluajit.so needs glibc $NEWEST, max is 2.31" >&2; exit 1; }
    mkdir -p "$ROOT/native/linux-x86_64"
    cp "$DIR/src/libluajit.so" "$ROOT/native/linux-x86_64/libluajit.so"
    ;;
  windows)
    DIR="$ROOT/build/luajit-windows"
    rm -rf "$DIR"; mkdir -p "$DIR"
    git -C "$ROOT/LuaJIT" archive HEAD | tar -x -C "$DIR"
    apply_patches "$DIR"
    make -C "$DIR" HOST_CC=gcc CROSS=x86_64-w64-mingw32- TARGET_SYS=Windows BUILDMODE=dynamic TARGET_LDFLAGS=-static-libgcc
    mkdir -p "$ROOT/native/windows-x86_64"
    cp "$DIR/src/lua51.dll" "$ROOT/native/windows-x86_64/lua51.dll"
    x86_64-w64-mingw32-objdump -p "$ROOT/native/windows-x86_64/lua51.dll" | grep 'DLL Name' | grep -Ev \
      'KERNEL32\.dll|msvcrt\.dll|api-ms-win-crt|ucrtbase\.dll' && {
      echo "pz-luajit: lua51.dll imports a DLL it must not ship" >&2; exit 1; } || true
    # Loader that puts pz-luajit ahead of ZombieBuddy without a second java.dll (see the .c header).
    x86_64-w64-mingw32-gcc -O2 -shared -s -static-libgcc -o "$ROOT/native/windows-x86_64/pz-luajit-agent.dll" \
      "$ROOT/native/loader/pz-luajit-agent.c"
    ;;
  *)
    echo "usage: build-luajit.sh <linux|windows>" >&2; exit 1;;
esac
