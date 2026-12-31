<div align="center">

<img src="docs/icon.png" alt="Tres cartas doradas" width="128">

# Millennium Deck

Once juegos de Yu-Gi-Oh! de Game Boy Advance como ports nativos de Android, en una sola app

[![Disponible en Recompa](https://recompa.app/badge.svg)](https://recompa.app/port/millennium-deck/)

[English](README.md)

</div>

Millennium Deck es un lanzador que lleva los juegos dentro como código ARM nativo: no hay que configurar ningún emulador. **No trae ROMs.** Tú añades tu copia de
cada juego; la app la comprueba y guarda la suya.

Es gratuito, no comercial y no oficial. No tiene relación con Konami ni con ningún otro dueño de los juegos, que tampoco lo respaldan. Los nombres de abajo solo
indican con qué juegos funciona.

## Juegos

Solo funcionan estas versiones exactas. La app reconoce la ROM por su SHA-1, se llame como se llame el archivo.

| Juego | Versión | Idiomas | SHA-1 |
|---|---|---|---|
| The Sacred Cards | Europa | En, Fr, De, Es, It | `9a23ad34f67ac1f1343b7009f11ac95c77b782ef` |
| World Championship 2006 | Europa | En, Fr, De, Es, It | `0734be2fe17d9ef5ede88e0a14cd194656aa23d8` |
| Destiny Board Traveler | Europa | En, Fr, De, Es, It | `96fd0e583ab49258b194f578e29e9a5d55122b50` |
| Reshef of Destruction | Europa | En, Fr, De, Es, It | `1d33877dcc5ec94cc0d68460163208c7ebfb6ad3` |
| GX Duel Academy | Europa | En | `deb55081c6a567337943d1dddec29b1e6968bccc` |
| 7 Trials to Glory | EE. UU. | En, Ja, Fr, De, Es, It | `e7a2fb1901a691b3fdd0a39fb574e6dd536b165e` |
| World Championship 2004 | Europa | En, Ja, Fr, De, Es, It | `b791ee3241caef0566bca56bb70c6d37ad3b8621` |
| Worldwide Edition | Japón | Ja, En, Fr, De, Es, It | `a6eddd916eff82fa7841366bac1932b88201e548` |
| The Eternal Duelist Soul | EE. UU. | En | `510fbba212aca9bab95ea12f8fd933e62ee34dea` |
| Dungeon Dice Monsters | Europa | En, Fr, De, Es, It | `3ded1227698fbdb2ba47f03025cd1934fc184b99` |
| Duel Monsters 6 Expert 2 | Japón | Ja | `e5ee6fb7a6a4eb0e33197549fd30f8fe402b595f` |

Casi todos preguntan el idioma al empezar. *Worldwide Edition* empieza en japonés: en el mapa de la ciudad pulsa Start y elige una bandera.

## Instalación

1. Necesitas Android 8 o posterior en un dispositivo ARM de 64 bits.
2. Descarga `millennium-deck-<versión>.apk` desde [Releases](https://github.com/kalasyan/millennium-deck/releases/latest) e instálalo.
3. Ábrelo, toca **Añadir ROM** y elige tu archivo (`.gba`, o un `.zip` que lo contenga).

Las versiones nuevas se instalan encima y conservan tus ROMs y tus partidas.

## Qué tiene

- Mando y botones táctiles. El botón de menú (o Atrás) abre el menú de pausa.
- El guardado propio de cada juego, y además cuatro ranuras instantáneas por juego.
- Avance rápido y ajustes de imagen y sonido para cada juego.
- En consolas con dos pantallas, el juego se puede pasar a la otra.

## Tus propias carátulas

La app muestra dibujos propios. Para usar otras imágenes, ponlas en esta carpeta del dispositivo y vuelve a abrir la app:

    Android/data/com.kalasyan.yugiohpack/files/covers/

El nombre indica el juego, y el archivo puede ser `.webp`, `.png` o `.jpg`:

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

La carpeta aparece después de abrir la app una vez. Las versiones recientes de Android ocultan `Android/data` a casi todos los gestores de archivos; desde un
ordenador, usa la transferencia de archivos por USB o `adb push`.

## Probado en

AYN Thor y AYANEO Pocket FIT (KONKR), las dos con procesador ARM de 64 bits. Los once juegos arrancan y van a unos 60 fps en la Thor.

| Probado en consola | Juegos |
|---|---|
| Un duelo entero | The Sacred Cards, World Championship 2006, Reshef of Destruction, World Championship 2004, Worldwide Edition, The Eternal Duelist Soul |
| Solo algunos turnos o rondas | Destiny Board Traveler, Dungeon Dice Monsters, Duel Monsters 6 Expert 2 |
| Solo menús y ciudad, sin duelo todavía | GX Duel Academy, 7 Trials to Glory |

Guardar en el juego, cerrar la app y continuar funciona en todos menos en Dungeon Dice Monsters, donde la partida guardada carga pero no se ha comprobado un
Destiny Board Traveler no guarda una partida a medias. cambio hecho en la consola. No se ha jugado ninguno hasta el final ni se ha probado el cable link.

## Compilar

Hacen falta Linux, el SDK de Android con el NDK 28.2.13676358, JDK 17, Gradle 8.14, CMake, Ninja, Python 3 y tus propias ROMs. Los pasos están en el
[README en inglés](README.md#build-it).

## Créditos y licencia

- [GBARecomp](https://github.com/RetroPortingToolKit/gbarecomp), de Matthew Stanley y colaboradores: el recompilador y el motor que mueven los juegos.
  PolyForm Noncommercial 1.0.0 con [permisos adicionales](licenses/gbarecomp-permissions.txt). Sus propios créditos están en
  [licenses/gbarecomp-third-party.txt](licenses/gbarecomp-third-party.txt) y los avisos de sus bibliotecas en [licenses/gbarecomp-cores.txt](licenses/gbarecomp-cores.txt).
- [Oxanium](https://github.com/sevmeyer/oxanium), la tipografía: SIL Open Font License 1.1.

El lanzador, los dibujos y el resto de este repositorio están bajo la [PolyForm Noncommercial License 1.0.0](LICENSE): puedes usarlos, cambiarlos y compartirlos
gratis, sin fines comerciales. Los juegos son de sus dueños y esta licencia no da ningún derecho sobre ellos.
