#!/bin/sh
# build.sh ID TITLE GAME.toml ROM [TARGET...]: a GBA game for the pack. TARGET: linux (test bench), arm64-v8a, x86_64
#   build/gba/ID/linux/bench, build/android/<abi>/libgame_ID.so
# Needs ext/gbarecomp with its submodules (or GBARECOMP_ROOT). JOBS: compilers at once.
set -e
ROOT=$(cd "$(dirname "$0")/../../.." && pwd); HERE=$ROOT/ports/gba/module
ID=$1 TITLE=$2 TOML=$(realpath "$3") ROM=$(realpath "$4"); shift 4
G=${GBARECOMP_ROOT:-$ROOT/ext/gbarecomp}; JOBS=${JOBS:-3}; B=$ROOT/build/gba
NDK=${NDK:-$HOME/Android/Sdk/ndk/28.2.13676358}
TOOL=${GBA_RECOMPILE:-$ROOT/build/host/gba_recompile}
if [ ! -x "$TOOL" ]; then
  cmake -S "$G" -B "$ROOT/build/host" -G Ninja -DCMAKE_BUILD_TYPE=Release
  nice -n 15 cmake --build "$ROOT/build/host" --target gba_recompile -j "$JOBS"
fi
S=$B/$ID/seeds.toml; mkdir -p "$B/$ID"; [ -f "$S" ] || : > "$S"
gen() { python3 -I "$G/tools/generate_game.py" --rom "$ROM" --config "$TOML" --config "$S" --producer "$TOOL" --out "$B/$ID/gen" >"$B/$ID/gen.log" 2>&1 || { tail "$B/$ID/gen.log"; exit 1; }; }
gen
if grep -q ^aot_scan_end "$TOML"; then # with the range of the game's code known: the functions the recompiler does not reach by itself
  for pass in 1 2 3 4; do
    N=$(python3 -I "$HERE/seeds.py" "$ROM" "$TOML" "$B/$ID/gen" "$S"); echo "$N"
    case $N in "0 new"*) break;; esac
    gen
  done
fi
[ $# -gt 0 ] || exit 0
SHA=$(sha1sum "$ROM" | cut -d' ' -f1)
for T; do
  O=$B/$ID/$T; X=
  [ "$T" = linux ] || X="-DCMAKE_TOOLCHAIN_FILE=$NDK/build/cmake/android.toolchain.cmake -DANDROID_ABI=$T -DANDROID_PLATFORM=26 -DANDROID_STL=c++_static"
  cmake -S "$HERE" -B "$O" -G Ninja -DCMAKE_BUILD_TYPE=Release $X -DGAME_ID="$ID" -DGAME_TITLE="$TITLE" -DGAME_SHA1="$SHA" \
    -DGAME_TOML="$TOML" -DGAME_GENERATED="$B/$ID/gen" -DGBARECOMP_ROOT="$G" -DPACK_NATIVE="$ROOT/native" >"$B/$ID/$T.cmake.log" 2>&1 || { tail -30 "$B/$ID/$T.cmake.log"; exit 1; }
  nice -n 15 cmake --build "$O" --target game -j "$JOBS"
  [ "$T" = linux ] || { mkdir -p "$ROOT/build/android/$T"; cp "$O/libgame_$ID.so" "$ROOT/build/android/$T/"; ls -la "$ROOT/build/android/$T/libgame_$ID.so"; }
done
