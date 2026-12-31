#!/bin/sh
# game.sh ID TARGET...: a game of the pack by its id, from ports/gba/games/ID/game.toml and roms/ID-*.gba (targets: see module/build.sh)
cd "$(dirname "$0")/../.."; I=$1; shift; G=ports/gba/games/$I/game.toml
exec ports/gba/module/build.sh "$I" "$(sed -n 's/^window_title = "\(.*\)"/\1/p' "$G")" "$G" "${ROM:-$(ls roms/"$I"-*.gba)}" "$@"
