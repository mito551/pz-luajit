#!/bin/bash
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
case "$TARGET" in
  linux)
    DIR="$ROOT/build/luajit-linux"
    rm -rf "$DIR"; mkdir -p "$DIR"
    git -C "$ROOT/LuaJIT" archive HEAD | tar -x -C "$DIR"
    make -C "$DIR" BUILDMODE=dynamic
    mkdir -p "$ROOT/native/linux-x86_64"
    cp "$DIR/src/libluajit.so" "$ROOT/native/linux-x86_64/libluajit.so"
    ;;
  windows)
    DIR="$ROOT/build/luajit-windows"
    rm -rf "$DIR"; mkdir -p "$DIR"
    git -C "$ROOT/LuaJIT" archive HEAD | tar -x -C "$DIR"
    make -C "$DIR" HOST_CC=gcc CROSS=x86_64-w64-mingw32- TARGET_SYS=Windows BUILDMODE=dynamic TARGET_LDFLAGS=-static-libgcc
    mkdir -p "$ROOT/native/windows-x86_64"
    cp "$DIR/src/lua51.dll" "$ROOT/native/windows-x86_64/lua51.dll"
    x86_64-w64-mingw32-objdump -p "$ROOT/native/windows-x86_64/lua51.dll" | grep 'DLL Name' | grep -Ev \
      'KERNEL32\.dll|msvcrt\.dll|api-ms-win-crt|ucrtbase\.dll' && {
      echo "pz-luajit: lua51.dll imports a DLL it must not ship" >&2; exit 1; } || true
    ;;
  *)
    echo "usage: build-luajit.sh <linux|windows>" >&2; exit 1;;
esac
