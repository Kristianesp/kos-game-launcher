<div align="center">

<img src="docs/icon-2.png" width="112" alt="K'Os icon">

# K'Os Game Launcher

**Your retro game collection, with its box art, in a lightweight app built to be used with a controller.**

[![Latest release](https://img.shields.io/github/v/release/Kristianesp/kos-game-launcher?display_name=release&label=release&color=2F7BEA)](https://github.com/Kristianesp/kos-game-launcher/releases/latest)
[![Android 8.0 or later](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](#requirements)
[![Kotlin and Jetpack Compose](https://img.shields.io/badge/Kotlin-Jetpack_Compose-7F52FF?logo=kotlin&logoColor=white)](docs/en/development.md)
[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-D9A91A)](LICENSE)

**English** · [Español](README.es.md)

[Features](#features) · [Screenshots](#screenshots) · [Getting started](#getting-started) · [Systems](#supported-systems) · [Controls](#controls) · [Android TV](#android-tv) · [Documentation](#documentation) · [Privacy](#privacy) · [Credits](#credits-and-third-party-content)

<p><img src="docs/sistemas-11.png" width="620" alt="System selector with the Game Boy Color in the centre, its logo above and the button legend below"></p>

</div>

K'Os is an Android app for retro game collections, made for handheld consoles and, as a preview, for Android TV. It
sorts your games by system, downloads the artwork you are missing and opens each game in the right emulator. It is not
a home launcher: you install it and open it like any other app.

## Features

**Your collection**

- **Nothing to set up.** Reads the `Roms/<system>` folders of the SD card and internal storage, and the artwork you already have from ES-DE.
- **Missing artwork, downloaded.** Covers, 3D boxes, cartridge labels, logos and, if you want them, videos, from ScreenScraper with your own account.
- **Cartridges, discs and boxes.** Each system has its own, drawn after the real thing, with the game's cover or its real label.
- **Three views and ten kinds of picture**, switched on the fly from the game list.
- **Everything within reach.** Favourites, collections, recent games, search by name and a sheet with the details of each game.
- **Music player** with an equalizer, for the songs in your `Music` folder.

**Playing**

- **Your emulators.** Each of the 32 systems starts with a suitable one, and you can switch to another or to any app you have installed.
- **Built-in cores** for Game Boy, Game Boy Color, Game Boy Advance and NES, to play without installing an emulator. More can be downloaded.
- **A menu on top of the game.** SELECT + START to restart or leave and, in RetroArch, to save, load, speed up or change the picture.
- **Carry on where you left off.** Leaving a RetroArch game keeps the exact spot, and opening it again takes you back there.
- **Ten screen filters**, CRT tube, LCD and others, the same ones in RetroArch and in the built-in cores. You choose one for each system and it stays on if you switch emulator. RetroArch also gets pixel-perfect framing and bezels.

**Your device**

- **Any screen**, from nearly square to 16:9, and both screens of a dual-screen handheld.
- **Your own look.** Four themes, twelve backgrounds or one you mix yourself, ten typefaces and six styles of system card.
- **Settings that are easy to find.** Each option lives in one place, with a sample of what it changes beside it, and the panel opens on what is in front of you: the console or its games.
- **Controller first.** Everything works without touching the screen, in English, Spanish, French, German, Italian and Portuguese.
- **Lightweight.** 60 fps menus and about 60 MB of memory on a Retroid Pocket Classic.
- **Updates itself** from this repository's releases, always asking first.

## Screenshots

<table>
  <tr>
    <th width="56%">Retroid Pocket Classic</th>
    <th width="44%">AYN Thor (two screens)</th>
  </tr>
  <tr>
    <td><img src="docs/teaser-retroid.webp" width="100%" alt="Animation of K'Os on the Retroid Pocket Classic: systems, game list and its views"></td>
    <td><img src="docs/teaser-thor.webp" width="100%" alt="Animation of K'Os on the AYN Thor: systems on top and the box or cartridge below"></td>
  </tr>
</table>

<table>
  <tr>
    <th width="25%">3D carousel</th>
    <th width="25%">Row</th>
    <th width="25%">Column</th>
    <th width="25%">Cube</th>
  </tr>
  <tr>
    <td><img src="docs/juegos-3d-6.png" width="100%" alt="Game Boy Advance boxes in the 3D carousel, with their reflection"></td>
    <td><img src="docs/juegos-fila-6.png" width="100%" alt="Game Boy Advance covers in the row view"></td>
    <td><img src="docs/juegos-columna-6.png" width="100%" alt="Game Boy Advance covers in the column view"></td>
    <td><img src="docs/juegos-cubo-6.png" width="100%" alt="Game Boy Advance cover on the rotating cube"></td>
  </tr>
</table>

<table>
  <tr>
    <th width="25%">Game Boy</th>
    <th width="25%">Super Nintendo</th>
    <th width="25%">PlayStation</th>
    <th width="25%">Arcade</th>
  </tr>
  <tr>
    <td><img src="docs/soporte-cartucho-4.png" width="100%" alt="Game Boy cartridges with their real labels"></td>
    <td><img src="docs/soporte-snes-2.png" width="100%" alt="Super Nintendo cartridge with its real label"></td>
    <td><img src="docs/soporte-disco.png" width="100%" alt="PlayStation discs"></td>
    <td><img src="docs/soporte-arcade-2.png" width="100%" alt="Arcade cabinets with the game on their screen"></td>
  </tr>
</table>

<details>
<summary><b>More screenshots</b></summary>
<br>

<table>
  <tr>
    <th width="25%">Systems in a grid</th>
    <th width="25%">Recent games</th>
    <th width="25%">System options</th>
    <th width="25%">Settings</th>
  </tr>
  <tr>
    <td><img src="docs/realista-cuadricula.png" width="100%" alt="Grid of systems in the Realistic style, with Favourites first"></td>
    <td><img src="docs/recientes.png" width="100%" alt="Recent games, each with a picture of where it was left"></td>
    <td><img src="docs/ajustes-sistema-8.png" width="100%" alt="Options of the NES system"></td>
    <td><img src="docs/ajustes-13.png" width="100%" alt="Settings, open on the Games section, with the cartridge of the chosen game as a sample"></td>
  </tr>
</table>

<table>
  <tr>
    <th width="25%">Systems on two screens</th>
    <th width="25%">Game Boy Color</th>
    <th width="25%">Mega Drive, with video</th>
    <th width="25%">PlayStation 2</th>
  </tr>
  <tr>
    <td><img src="docs/dual-sistemas-3.png" width="100%" alt="AYN Thor: system list on top and the box of the console below"></td>
    <td><img src="docs/thor-gbc.png" width="100%" alt="AYN Thor: Game Boy Color boxes on top and the Wario Land 3 cartridge below"></td>
    <td><img src="docs/dual-juegos-3.png" width="100%" alt="AYN Thor: Mega Drive boxes on top and the cartridge playing its video below"></td>
    <td><img src="docs/thor-ps2.png" width="100%" alt="AYN Thor: PlayStation 2 boxes on top and the disc below"></td>
  </tr>
</table>

</details>

The screenshots show a personal collection, with the app in Spanish. Box art and console images belong to their owners.

## Getting started

### Requirements

- **Android 8.0 or later** on an ARM device, 32-bit or 64-bit.
- **A controller**: the one in your handheld, a gamepad or, on a television, the remote.
- **Your emulators**, installed separately, except for the systems with a [built-in core](docs/en/emulators.md#built-in-cores).
- **Your own games.** K'Os includes no games and no BIOS files.

Every release is tested on an AYN Thor (two 1080p screens), a Retroid Pocket Classic (1240 × 1080) and an AYN Pocket
Micro (960 × 640).

### Installation

1. Download the APK from [Releases](https://github.com/Kristianesp/kos-game-launcher/releases) and install it:
   `KOs-<version>.apk` for handhelds, `KOs_tv_android.apk` for televisions.
2. Open K'Os and press **A** to let it read your games. Android asks for *Allow access to all files* or, on Android 8 to
   10, for access to storage.
3. Put your games in a `Roms` folder, on the SD card or in internal storage, with one folder for each
   [system](#supported-systems):

   ```text
   Roms
   ├── gb
   ├── psx
   └── snes
   ```

4. Press **X** in the system list to look for games again.

Three things worth doing the first time:

- **Turn on the in-game menu** when K'Os offers it. Android asks for a permission that is only given once:
  [how to do it](docs/en/playing.md#turning-the-menu-on).
- **Add your ScreenScraper account** in **Settings › Downloads**, and K'Os finds the missing artwork by itself:
  [covers and ScreenScraper](docs/en/scraper.md).
- **Check the emulator of each system**: press **Y** on it, choose one and use **Test with a game**.

### Updates

K'Os looks for a newer release when it starts and offers to install it; you can also check by hand in
**Settings › K'Os › Update**. Android always asks before installing. The TV version is published as a separate
pre-release and is installed by hand.

If Android refuses to install a new version over the one you have, the old one was signed with a different key (the 0.1
beta, or an APK you built yourself). Uninstall it first; favourites and settings then start from scratch.

## Supported systems

Next to each system, the name of its folder inside `Roms`. They are the ES-DE names, and capital letters do not matter.

| Maker | Systems |
| --- | --- |
| Nintendo | Game Boy `gb` · Game Boy Color `gbc` · Game Boy Advance `gba` · NES `nes` · Super Nintendo `snes` · Nintendo 64 `n64` · Nintendo DS `nds` · Nintendo 3DS `n3ds` · GameCube `gc` · Wii `wii` · Switch `switch` · Switch 2 `switch2` |
| Sega | Master System `mastersystem` · Mega Drive `megadrive` · Game Gear `gamegear` · 32X `sega32x` · Dreamcast `dreamcast` |
| Sony | PlayStation `psx` · PlayStation 2 `ps2` · PSP `psp` |
| SNK | Neo Geo `neogeo` · Neo Geo Pocket Color `ngpc` |
| Arcade boards | Arcade `arcade` · Capcom Play System `cps`, or split into CPS-1 `cps1`, CPS-2 `cps2` and CPS-3 `cps3` · Naomi `naomi` · Naomi 2 `naomi2` · Atomiswave `atomiswave` |
| Others | PC Engine / TurboGrafx-16 `tg16` · PICO-8 `pico8` |

The default emulator of each system, its alternatives and how to add your own are in the
[emulators guide](docs/en/emulators.md).

## Controls

| Button | In the system list | In the game list |
| --- | --- | --- |
| **A** | Open the system | Play · *hold, with two screens:* play on the other one |
| **B** | — | Back |
| **X** | Look for games again | Game sheet · *hold:* download its artwork |
| **Y** | Options of the system | Change the view · *hold:* edit its cartridge |
| **L1 / R1** | Jump three systems | Previous or next letter |
| **L2 / R2** | — | Previous or next kind of picture |
| **SELECT** | Recent games · *hold:* find a game | Favourite · *hold:* find a game |
| **START** | Settings | Settings, on the Games section |
| **R3** | Swap the two screens | Swap the two screens |

Inside a game, **SELECT + START** opens the [in-game menu](docs/en/playing.md#in-game-menu); with an external emulator,
holding them for a second goes straight back to K'Os. The letters follow the Xbox layout, with A below:
**Settings › Look › Button letters** changes them to Nintendo's.

## Android TV

`KOs_tv_android.apk` is K'Os for televisions and TV boxes with Android TV or Google TV. It carries more emulator cores
inside, so Game Boy, Game Boy Color, Game Boy Advance, NES, PlayStation and PC Engine games run with nothing else
installed. It works with the TV remote or with a gamepad, and its [web panel](docs/en/android-tv.md#web-panel) lets you
send games from a computer or phone on the same network.

> [!NOTE]
> The TV version is a preview: so far it has been tested on one television (a TCL with Google TV, Android 14, 32-bit).

## Documentation

| Guide | What it covers |
| --- | --- |
| [Appearance and layout](docs/en/appearance.md) | Themes, backgrounds, typefaces, system cards, carousel and grid, two screens |
| [Games and library](docs/en/library.md) | Folders, views and pictures, cartridges and boxes, videos, collections, recent games, music |
| [Emulators](docs/en/emulators.md) | The emulators of each system, built-in cores, any other app and `emulators.json` |
| [Playing](docs/en/playing.md) | In-game menu, RetroArch shortcuts, resuming a game, filters and framing, known limits |
| [Covers and ScreenScraper](docs/en/scraper.md) | Downloading artwork, your account, real cartridge labels |
| [Android TV](docs/en/android-tv.md) | What the TV version includes, remote control, web panel |
| [Development](docs/en/development.md) | Building, signing, tests, source map and emulation engine |

## Building from source

You need the Android SDK and JDK 17.

```bash
./gradlew assembleRelease   # handhelds: app/build/outputs/apk/release/
./gradlew assembleTv        # televisions: app/build/outputs/apk/tv/
```

Without a signing key, the APK is signed with your machine's debug key and will not install over an official release.
The [development guide](docs/en/development.md) explains how to use your own, how to run the tests and how the code is
organised.

## Privacy

K'Os has no ads, no telemetry and no account of its own. It only goes online for this:

| What | Where from | When |
| --- | --- | --- |
| New releases | GitHub | K'Os checks when it starts, and when you come back to it after more than ten minutes. It downloads one only if you accept |
| System artwork | GitHub and GitLab | The first time each image is needed, on any network |
| Game artwork | ScreenScraper, with your account | By itself on Wi-Fi, or only when you ask: **Settings › Downloads › When to download** |
| Title logos and game lists | GitHub (libretro) | Along with the game artwork, also without an account |
| Optional cores | GitHub | Only when you ask |

To identify a game, ScreenScraper receives its system, file name, size and checksum, together with your user and
password, over HTTPS. The [web panel](docs/en/android-tv.md#web-panel) only listens on your own network, while its screen
is open, and asks for a PIN.

<details>
<summary><b>Permissions and what they are for</b></summary>
<br>

| Permission | What it is for |
| --- | --- |
| Access to all files (storage, on Android 8 to 10) | Reading your games and artwork, and writing downloads, saved games and RetroArch's configuration |
| Accessibility service, optional | The in-game menu. It watches SELECT, START and which app is in front, and taps the screen for you. It cannot read what is on it |
| Installing and uninstalling apps | K'Os updates and the web panel. Android always asks you to confirm |
| Network, Wi-Fi and Bluetooth state | Knowing when it can download, the web panel and the icons in the status bar |
| Closing background apps | Closing the emulator when you leave a game |

</details>

## Credits and third-party content

K'Os's own code is original. The app includes no games, BIOS files, covers or console images: the games are yours, and the
artwork is read from your device or downloaded. What the app does include or download keeps its own licence; the full
list of components is in **Settings › K'Os › Licences**.

**Included in the app**

| Component | Source and licence |
| --- | --- |
| Emulation engine | [LibretroDroid](https://github.com/Swordfish90/LibretroDroid) 0.14.0 (GPL-3.0), [modified](engine/), with [Oboe](https://github.com/google/oboe) (Apache-2.0) |
| Cores, in both APKs | [mGBA](https://github.com/mgba-emu/mgba) (MPL-2.0) and [FCEUmm](https://github.com/libretro/libretro-fceumm) (GPL-2.0) |
| Cores, in the TV APK | [Gambatte](https://github.com/libretro/gambatte-libretro), [PCSX-ReARMed](https://github.com/libretro/pcsx_rearmed) and [Beetle PCE Fast](https://github.com/libretro/beetle-pce-fast-libretro) (GPL-2.0) |
| CRT filters of the engine | zFast CRT (SoltanGris42) and CRT-Pi (davej), GPL-2.0 or later, and CRT EasyMode (EasyMode), GPL, from [glsl-shaders](https://github.com/libretro/glsl-shaders) |
| Typefaces | Poppins, Russo One, Lilita One, Righteous, Titan One, Bungee, Audiowide, Baloo 2, Orbitron and Press Start 2P, under the [SIL Open Font License 1.1](https://openfontlicense.org) ([texts](licenses/fonts/)) |
| Libraries | AndroidX, Jetpack Compose, Kotlin, Coil, OkHttp, Okio, AndroidSVG, Accompanist, Guava, [ZXing](https://github.com/zxing/zxing) and Apache Commons (Apache-2.0), and XZ for Java (0BSD) |

The cores come already built from [LemuroidCores](https://github.com/Swordfish90/LemuroidCores) 1.17.0.

**Downloaded by the app**

| Content | Source |
| --- | --- |
| Game artwork | [ScreenScraper](https://www.screenscraper.fr) |
| Title logos | [libretro-thumbnails](https://github.com/libretro-thumbnails) |
| Game lists (No-Intro) | [libretro-database](https://github.com/libretro/libretro-database) |
| System logos and controllers | RetroPie's [Carbon](https://github.com/RetroPie/es-theme-carbon) theme and a [mirror](https://github.com/GeekRhapsody/slate-grid-remix-es-de) of the ES-DE Slate theme |
| Console images | [Recalbox themes](https://github.com/recalbox/recalbox-themes) and Batocera's [Carbon](https://github.com/fabricecaruso/es-theme-carbon) theme |
| Realistic style | K'Os's own images ([`art/real`](art/real/)), generated with Qwen Image from reference photos, for non-commercial use |
| Optional cores | [Snes9x](https://github.com/libretro/snes9x), [Genesis Plus GX](https://github.com/libretro/Genesis-Plus-GX) and [FinalBurn Neo](https://github.com/libretro/FBNeo), each under its own non-commercial licence |

**Inspiration.** The idea of a simple game browser with large covers and controller navigation comes from
[TortOS](https://tortos.games/), and the cartridge-first shelf and the label matching from
[slot. for Android](https://github.com/Baggio94/slot-for-android). K'Os is an independent project, written from scratch,
and shares no code or assets with them.

Console and emulator names and logos are trademarks of their owners and are used only to identify the systems.

## License

K'Os is free software under the [GNU General Public License v3.0](LICENSE): you can use, study, share and modify it;
any modified version you distribute must keep the same licence and publish its source. The licence covers K'Os's own
code only, not the images, lists or services listed above.
