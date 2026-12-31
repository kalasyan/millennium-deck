<div align="center">

<img src="docs/icon.png" alt="Three golden cards" width="128">

# Millennium Deck

Eleven Yu-Gi-Oh! games for Game Boy Advance as native Android ports, in one app

[![Available on Recompa](https://recompa.app/badge-en.svg)](https://recompa.app/port/millennium-deck/)

[Español](README.es.md)

</div>

Millennium Deck is a launcher with the games inside as native ARM code: there is no emulator to set up. **It comes with no ROMs.** You add your own copy of each
game; the app checks it and keeps a copy of its own.

It is free, non-commercial and unofficial. It is not affiliated with, endorsed by or supported by Konami or any other owner of the games. The names below only say
which games it works with.

## Games

Only these exact versions work. The app recognises the ROM by its SHA-1, whatever the file is called.

| Game | Version | Languages | SHA-1 |
|---|---|---|---|
| The Sacred Cards | Europe | En, Fr, De, Es, It | `9a23ad34f67ac1f1343b7009f11ac95c77b782ef` |
| World Championship 2006 | Europe | En, Fr, De, Es, It | `0734be2fe17d9ef5ede88e0a14cd194656aa23d8` |
| Destiny Board Traveler | Europe | En, Fr, De, Es, It | `96fd0e583ab49258b194f578e29e9a5d55122b50` |
| Reshef of Destruction | Europe | En, Fr, De, Es, It | `1d33877dcc5ec94cc0d68460163208c7ebfb6ad3` |
| GX Duel Academy | Europe | En | `deb55081c6a567337943d1dddec29b1e6968bccc` |
| 7 Trials to Glory | USA | En, Ja, Fr, De, Es, It | `e7a2fb1901a691b3fdd0a39fb574e6dd536b165e` |
| World Championship 2004 | Europe | En, Ja, Fr, De, Es, It | `b791ee3241caef0566bca56bb70c6d37ad3b8621` |
| Worldwide Edition | Japan | Ja, En, Fr, De, Es, It | `a6eddd916eff82fa7841366bac1932b88201e548` |
| The Eternal Duelist Soul | USA | En | `510fbba212aca9bab95ea12f8fd933e62ee34dea` |
| Dungeon Dice Monsters | Europe | En, Fr, De, Es, It | `3ded1227698fbdb2ba47f03025cd1934fc184b99` |
| Duel Monsters 6 Expert 2 | Japan | Ja | `e5ee6fb7a6a4eb0e33197549fd30f8fe402b595f` |

Most of them ask for the language when they start. *Worldwide Edition* starts in Japanese: on the city map press Start and choose a flag.

## Install

1. You need Android 8 or newer on a 64-bit ARM device.
2. Download `millennium-deck-<version>.apk` from [Releases](https://github.com/kalasyan/millennium-deck/releases/latest) and install it.
3. Open it, tap **Add ROM** and pick your file (`.gba`, or a `.zip` with it inside).

New versions install over the old one and keep your ROMs and saves.

## What it has

- Controller and touch buttons. The menu button (or Back) opens the pause menu.
- The game's own saves, plus four instant save slots for each game.
- Fast forward, picture and sound settings for each game.
- On consoles with two screens, the game can be moved to the other one.

## Your own covers

The app shows its own drawings. To use other pictures, put them in this folder of the device and open the app again:

    Android/data/com.kalasyan.yugiohpack/files/covers/

The name says which game it is, and the file can be `.webp`, `.png` or `.jpg`:

    sacred-cards            The Sacred Cards
    wct2006                 World Championship 2006
    destiny-board-traveler  Destiny Board Traveler
    reshef                  Reshef of Destruction
    gx-duel-academy         GX Duel Academy
    seven-trials            7 Trials to Glory
    wct2004                 World Championship 2004
    worldwide               Worldwide Edition
    eternal-duelist         The Eternal Duelist Soul
    dungeon-dice            Dungeon Dice Monsters
    dm6                     Duel Monsters 6 Expert 2

The folder appears after opening the app once. Recent Android versions hide `Android/data` from most file managers; from a computer, use the USB file transfer or
`adb push`.

## Tested on

AYN Thor and AYANEO Pocket FIT (KONKR), both with a 64-bit ARM processor. The eleven games start and run at about 60 fps on the Thor.

| Tested on a console | Games |
|---|---|
| A whole duel | The Sacred Cards, World Championship 2006, Reshef of Destruction, World Championship 2004, Worldwide Edition, The Eternal Duelist Soul |
| Only some turns or rounds | Destiny Board Traveler, Dungeon Dice Monsters, Duel Monsters 6 Expert 2 |
| Menus and city only, no duel yet | GX Duel Academy, 7 Trials to Glory |

Saving in the game, closing the app and continuing works in all of them except Dungeon Dice Monsters, where its saved game loads but a change made on the console
Destiny Board Traveler does not save a match in progress. has not been checked. No game has been played to the end, and the link cable has not been tested.

## Build it

You need Linux, the Android SDK with NDK 28.2.13676358, JDK 17, Gradle 8.14, CMake, Ninja, Python 3 and your own ROMs.

    git clone https://github.com/RetroPortingToolKit/gbarecomp ext/gbarecomp
    git -C ext/gbarecomp checkout d637d9897f52bfefa9525e0d200229de6e3ee63f
    git -C ext/gbarecomp submodule update --init --recursive
    git -C ext/gbarecomp apply ../../ports/gba/module/gbarecomp.patch

Put each ROM in `roms/` as `<id>-<region>.gba` (`roms/reshef-eur.gba`), build the games and then the APK:

    for g in ports/gba/games/*/; do ports/gba/game.sh "$(basename "$g")" arm64-v8a; done
    ./build.sh

The generated code of the games stays in `build/`, outside git. Without a `keystore.properties` the APK is signed with the debug key. See
[docs/GAMES.md](docs/GAMES.md) for the layout and how to add a game. `recompa.json` goes next to the APK in every release.

## Credits and licence

- [GBARecomp](https://github.com/RetroPortingToolKit/gbarecomp), by Matthew Stanley and contributors: the recompiler and the engine that run the games.
  PolyForm Noncommercial 1.0.0 with [additional permissions](licenses/gbarecomp-permissions.txt). Its own credits are in
  [licenses/gbarecomp-third-party.txt](licenses/gbarecomp-third-party.txt) and the notices of its libraries in [licenses/gbarecomp-cores.txt](licenses/gbarecomp-cores.txt).
- [Oxanium](https://github.com/sevmeyer/oxanium), the typeface: SIL Open Font License 1.1.

The launcher, the drawings and the rest of this repository are under the [PolyForm Noncommercial License 1.0.0](LICENSE): you may use, change and share them for
free, not commercially. The games belong to their owners, and this licence gives no rights over them.
