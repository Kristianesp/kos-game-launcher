<p align="center"><img src="docs/icon.png" width="128" alt="K'Os"></p>

# K'Os Game Launcher

**English** · [Español](README.es.md)

**Your retro game collection, with its box art, in a lightweight app built to be used with a controller.**

K'Os is an Android app for handheld consoles: it sorts your games by system, downloads any missing
covers, applies image filters and opens each game in the right emulator. It is not a home launcher:
you install it and open it like any other app.

![System selector](docs/sistemas-4.png)

## Screenshots

| 3D carousel | Row |
| --- | --- |
| ![3D carousel with reflection](docs/juegos-3d-3.png) | ![Row view](docs/juegos-fila-4.png) |

| Column | Cube |
| --- | --- |
| ![Column view](docs/juegos-columna-4.png) | ![Cube view](docs/juegos-cubo-4.png) |

| System options (Y) | General settings (START) |
| --- | --- |
| ![System options](docs/ajustes-sistema-2.png) | ![General settings](docs/ajustes-6.png) |

![Music player](docs/musica.png)

The screenshots show the app with a personal collection; box art and console images belong to their owners.

## Features

- **Automatic library.** Reads the `Roms/<system>` folders on the SD card and internal storage,
  using ES-DE folder names. Nothing to configure.
- **Three game views**: row, column and rotating cube. Favourites, and sorting by name,
  favourites or recently played.
- **2D or 3D covers**: flat, or in a perspective carousel with reflection. Uses the covers you
  already have (ES-DE, `.media` folders) and downloads the missing ones.
- **Per-system filters and framing.** Light CRT and LCD filters, pixel perfect, bezel or stretched image.
- **OLED-friendly bezels.** Bezels can be coloured or pure black, to avoid burn-in.
- **System cards** with text, logo, controller or console art, your choice.
- **Background music player** with the songs in your `Music` folder.
- **Status bar** with time, battery, Wi-Fi and Bluetooth.
- **4:3 and widescreen displays.** The interface scales itself to any resolution.
- **Button legend** drawn as key caps at the bottom of each screen; it can be hidden in settings.
- **Six languages.** English, Spanish, French, German, Italian and Portuguese; follows the system
  language or the one you pick in settings.
- **Lightweight.** 60 fps menu and about 60 MB of memory on a Retroid Pocket Classic.

## Image filters

![Filter comparison](docs/filtros-2.png)

*The same frame captured on the device with each filter (none, CRT, LCD); below, a magnified detail.*

The filters are two small, single-pass shaders written for this project, designed not to cost
performance on modest hardware. For each system you can choose:

| Filter | Framing |
| --- | --- |
| None | Original |
| CRT: scanlines and phosphor mask | Pixel perfect (integer scale) |
| LCD: pixel grid | Pixel perfect with bezel |
| | Stretched to full screen |

They are saved as RetroArch "content directory" configuration, with OpenGL and Vulkan versions.
K'Os marks the files it writes and **never touches a configuration you made yourself**.

## Systems

| Maker | Systems |
| --- | --- |
| Nintendo | Game Boy, Game Boy Color, Game Boy Advance, NES, Super Nintendo, Nintendo DS, GameCube, Wii |
| Sega | Master System, Mega Drive, Game Gear, 32X, Dreamcast, Naomi, Naomi 2, Atomiswave |
| Sony | PlayStation, PlayStation 2 |
| Others | PC Engine / TurboGrafx-16, Neo Geo, Neo Geo Pocket Color, Arcade, CPS, PICO-8 |

Games open in **RetroArch** (with the right core for each system), **DuckStation**, **AetherSX2**
or **Dolphin**. Emulators are installed separately.

## Controls

| Button | Systems | Games |
| --- | --- | --- |
| **A** | Open system | Play |
| **B** | — | Back |
| **X** | Rescan games | Download covers |
| **Y** | Filter and framing for that system | Change view |
| **L1 / R1** | Jump 3 | Jump 10 |
| **SELECT** | Music | Favourite |
| **START** | General settings | General settings |

## Installation

1. Download the APK from [Releases](https://github.com/Kristianesp/kos-game-launcher/releases)
   (or build it, see below) and install it on the device.
2. On first launch, grant file access so it can read your games.
3. Put your games in `Roms/<system>` using ES-DE folder names (`gb`, `snes`, `psx`…).

### Building

You need the Android SDK and JDK 17.

```
./gradlew assembleRelease
```

The APK is written to `app/build/outputs/apk/release/`. It is signed with the machine's debug key:
fine for sideloading, not for publishing on a store.

## Covers and ScreenScraper

Press **X** in the game list and K'Os looks for the missing covers:

1. First in the [libretro](https://github.com/libretro-thumbnails) thumbnail repositories,
   no account needed.
2. Then, for the ones still missing, on [ScreenScraper](https://www.screenscraper.fr), if you
   have set up your account.

For ScreenScraper, create the file `Android/data/com.kos.app/files/screenscraper.properties` on the device:

```
devid=...
devpassword=...
ssid=...
sspassword=...
```

`devid` and `devpassword` are the developer credentials ScreenScraper grants to each program;
`ssid` and `sspassword` are those of your own account. **This repository contains no
credentials.** Requests are made one at a time, only for games without a cover, and the app stops
as soon as the service reports that the quota has been reached.

## How it is built

- Kotlin and Jetpack Compose, a single activity, no background services.
- No ads, no telemetry and no accounts: it only goes online when you ask it to download covers
  or system images.
- About 2,400 lines of code in `app/src/main/java/com/kos/app/`:

| File | Contents |
| --- | --- |
| `Library.kt` | Supported systems and library scanning |
| `Launcher.kt` | Opening games in each emulator |
| `Scraper.kt`, `ScreenScraper.kt` | Cover downloads |
| `Looks.kt` | Filters, bezels and framing for RetroArch |
| `Logos.kt` | System card images |
| `Music.kt` | Music player |
| `Status.kt` | Status bar |
| `Strings.kt` | Interface translations |
| `Ui.kt`, `MainActivity.kt` | Interface and controller handling |

## Inspiration

The idea of a simple game browser with large covers and controller navigation is inspired by
[TortOS](https://tortos.games/). K'Os is an independent project, written from scratch, and shares
no code or assets with it.

## Third-party content

The code is original and the app ships no games, BIOS files, covers, logos or console images: it
reads them from your device or downloads them, when you ask, from these sources, each under its
own licence:

- Covers: [libretro-thumbnails](https://github.com/libretro-thumbnails) and [ScreenScraper](https://www.screenscraper.fr).
- Logos and controllers: RetroPie's [Carbon](https://github.com/RetroPie/es-theme-carbon) theme and a mirror of the ES-DE Slate theme.
- Consoles: [Recalbox themes](https://github.com/recalbox/recalbox-themes) and Batocera's [Carbon](https://github.com/fabricecaruso/es-theme-carbon) theme.

Console and emulator names are trademarks of their owners and are used only to identify the systems.
