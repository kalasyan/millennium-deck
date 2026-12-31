# How it is laid out

- `android/`, `native/`: the launcher and the host. `native/pack.h` is the interface every game implements.
- `pack/yugioh/`: the app's name, id and games (`assets/pack/pack.json`) and our drawings (`art/art.py` makes them).
- `ports/gba/module/`: any GBA game through [GBARecomp](https://github.com/RetroPortingToolKit/gbarecomp), as `libgame_<id>.so`. Nothing in it is about one game.
- `ports/gba/games/<id>/game.toml`: what GBARecomp needs to know of each game. `ports/gba/game.sh ID TARGET...` builds one from `roms/ID-REGION.gba`.
- `covers` in `pack.json` names a picture for each version (start of the ROM's name -> file). The launcher looks for it in the app's folder on the device, then in
  the APK, and shows our drawing if there is none. `COVERS=1 ./build.sh` puts the files of `pack/yugioh/covers/` in the APK, only for your own use: git ignores them
  and an APK with somebody else's covers is not to be published.
- `keystore.properties` (`storeFile`, `password`, `alias`) signs the APK. It is not in git.

# A GBA game

    ports/gba/module/build.sh ID "TITLE" GAME.toml ROM linux arm64-v8a x86_64

`linux` gives a test bench without a window: `build/gba/ID/linux/bench ROM APP_DIR DATA_DIR LANG FRAMES [--keys FILE] [--shots N PREFIX] [--pcm FILE] [--speed N]`,
with absolute paths. The `--keys` file has `FRAME KEYS` lines, KEYS in hexadecimal. `GBARECOMP_ROOT` and `GBA_RECOMPILE` point the module at another checkout. In
`pack.json` the game needs `"lib": "game_ID"`, `"module": "gba"` and its ROM's SHA-1.

The module writes in the game's data folder: `ID.sav` (the cartridge's own save), `state/` (where it was, if the system ends the app in the background),
`runtime.log` and the engine's coverage report. Options for tests, passed as `args`: `measure=1` (speed in the log), `show=N` (one picture of every N), `tap=1` (the
sound in `sound.pcm`), `argv=` (the engine's own).

`ports/gba/module/gbarecomp.patch` is needed: without its CpuSet fix a routine that a game copies to RAM through a Thumb pointer lands one byte off (Destiny Board
Traveler does it with its link cable interrupt). It also makes the BIOS copies refuse a source inside the BIOS, as the real one does: Reshef of Destruction copies
from a null pointer.

For a new game, `tools/new_game.py` writes a first `game.toml`, `tools/m4a_auto.py ROM` the sound engine's commands and `tools/code_range.py` proposes
`aot_scan_start` and `aot_scan_end`, round the game's code; with them `build.sh` finds the functions the recompiler does not reach by itself (`seeds.py`).
`tools/mixer.py` finds the sound mixer that World Championship 2004 runs from RAM with computed jumps. `dispatch_misses=0` in the bench's report means nothing was
interpreted.
