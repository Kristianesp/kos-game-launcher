# Development

[← README](../../README.md) · **English** · [Español](../es/development.md)

How to build K'Os from source, sign it and test it, and how the code is organised.

## Requirements

To build K'Os you need the Android SDK and JDK 17. The app needs no NDK; only rebuilding the
[engine](#engine-and-cores) does.

| Tool | Version |
| --- | --- |
| JDK | 17 |
| Android SDK | Compiles against API 35, targets API 34 and runs from API 26 (Android 8.0) |
| Gradle | 8.10.2, through the wrapper in the repository |
| Android Gradle Plugin | 8.7.3 |
| Kotlin and Compose compiler | 2.0.21 |

## Building

Each build variant produces one APK. Run the command from the root of the repository.

| Variant | Command | APK, inside `app/build/outputs/apk/` | What it is for |
| --- | --- | --- | --- |
| release | `./gradlew assembleRelease` | `release/app-release.apk` | The handheld version |
| tv | `./gradlew assembleTv` | `tv/KOs_tv_android.apk` | The TV version |
| debug | `./gradlew assembleDebug` | `debug/app-debug.apk` | Development |
| personal | `./gradlew assemblePersonal` | `personal/KOs_tv_android_personal.apk` | Your own use of the TV version with the non-commercial cores; not published |

Each one installs under a package name and carries a set of cores:

| Variant | Installs as | Cores inside |
| --- | --- | --- |
| release | `com.kos.app` | mGBA and FCEUmm |
| tv | `com.kos.app`, with the same signature as release | mGBA, FCEUmm, Gambatte, PCSX-ReARMed and Beetle PCE Fast |
| debug | `com.kos.app.dev`, next to the official app and signed with the debug key | Those of tv, plus the ones in `app/cores-personal/` if it exists |
| personal | `com.kos.app.dev`, signed with the debug key | The same as debug |

> [!WARNING]
> If you have an `app/cores-personal/` folder, the debug and personal APKs carry cores with a non-commercial
> licence. Do not publish them.

## Signing key

The signing key decides which installations an APK can update: Android only accepts a new version over an old one
if both are signed with the same key.

To sign release and tv with your own key, create `keystore.properties` in the root of the project (git ignores it),
or keep the file wherever you like and point the `KOS_KEYSTORE_PROPERTIES` variable to it. If there are both, the
variable wins.

| Key | Value |
| --- | --- |
| `storeFile` | Path to the keystore file |
| `storePassword` | Password of the keystore |
| `keyAlias` | Name of the key inside it |
| `keyPassword` | Password of that key |

> [!NOTE]
> Without that file, release and tv are signed with your machine's debug key, so they will not install over an
> official release.

## ScreenScraper credentials

K'Os identifies itself to ScreenScraper with a program ID (`devid` and `devpassword`), separate from each user's
account. It is added at build time from a `screenscraper.properties` file kept out of git.

The build uses the first of these files that exists:

1. The one the `KOS_SCREENSCRAPER_PROPERTIES` variable points to.
2. `screenscraper.properties` in the root of the project.
3. `~/.kos-signing/screenscraper.properties`.

```properties
devid=...
devpassword=...
```

Without it, the APK carries no ID. Add those two lines on the device, to
`Android/data/com.kos.app/files/screenscraper.properties` (`com.kos.app.dev` in the debug and personal builds): it
is the same file that holds the [account](scraper.md#your-account). When the file on the device has both lines,
they are used instead of the ones in the APK.

The repository contains no credentials.

## Tests

The tests are unit tests: they run on your computer and need no device or emulator.

```bash
./gradlew testDebugUnitTest
```

They are in `app/src/test/`. `./gradlew test` runs them for every build variant.

## How the app is put together

K'Os is written in Kotlin with Jetpack Compose. Besides the main screen, it has separate activities for the
built-in emulator, the second screen and the menu over a game.

| Component | What it does |
| --- | --- |
| `MainActivity` | The main screen: systems, games, settings and controller handling. It is also the entry on the TV home screen |
| `EmuActivity` | The built-in emulator and its in-game menu, in a process of its own (`:game`) that closes completely when you leave |
| `SecondActivity` | The window on the second screen: showcase or list |
| `MenuActivity` | The [in-game menu](playing.md#in-game-menu) over an external emulator |
| `NudgeActivity` | A black screen of half a second that wakes WatermelonDS after it changes game |
| `GameKeys` | Accessibility service that sees **SELECT + START** with a game in front |

`GameKeys` is the only service, and it is optional: it runs only if you
[turn on the in-game menu](playing.md#turning-the-menu-on). There is no other background service: the web panel
server runs on threads of the main process, and only while its screen is open.

## Source map

All the code is in `app/src/main/java/com/kos/app/`, in a single package, split here by area.

### Interface

Screens, drawing, animations and translations.

| File | Contents |
| --- | --- |
| `MainActivity.kt` | Main activity, interface state and controller handling |
| `Ui.kt` | Screens, themes, carousel and grid, game list and button legend |
| `Settings.kt` | Settings panel: sections, options and their values |
| `Tokens.kt` | Scale of texts, corners, spaces and margins, and the TV minimum and safe margin |
| `Effects.kt` | Visual levels and the effects of each one |
| `ListPanels.kt` | **More** in the game sheet, filters, jump letter, and touch and screen reader support for rows and cards |
| `Dual.kt` | Second screen, showcase, videos, viewer and black screen while downloading |
| `Media.kt` | Cartridges and discs drawn in code, shell colours and finishes |
| `Carton.kt` | Cardboard game boxes in 3D |
| `Insert.kt` | Launch animation: the cartridge or disc going into the slot |
| `CartSounds.kt` | Synthesised clicks of the cartridge going in and out |
| `Curtain.kt` | Curtain: the animation kept on top while the emulator loads |
| `Intro.kt` | Start-up animation |
| `Status.kt` | Status bar |
| `PaintPanel.kt` | Custom background editor and four-corner gradient |
| `Pop.kt` | Colours of the Pop theme and the colour tiles |
| `Fonts.kt` | Typefaces |
| `Strings.kt` | Interface translations (English, Spanish, French, German, Italian and Portuguese) |
| `Licenses.kt` | Licence list and licences screen |

### Library and media

What K'Os reads from the device and what it keeps about your games.

| File | Contents |
| --- | --- |
| `Library.kt` | Supported systems, their emulators and library scanning |
| `LibraryCache.kt` | Copy of the last scan, for an instant start |
| `GameInfo.kt` | Game sheet, from ES-DE's `gamelist.xml` |
| `Filters.kt` | Filters, jumps, random game and hidden games, with no interface |
| `PlayTime.kt` | Time played in each game |
| `Shelves.kt` | Favourites, collections, app systems, recent list, pickers and on-screen keyboard |
| `Recent.kt` | Recent games screen, with a picture of where you left them |
| `Music.kt` | Music player |
| `CartLabels.kt` | Downloaded cartridge labels and title logos |
| `RomHash.kt` | CRC32 of cartridge ROMs |
| `LabelMatch.kt` | Name matching against the No-Intro lists |

### Emulation

How games are opened, inside K'Os or in another app, and what is set up around them.

| File | Contents |
| --- | --- |
| `EmuActivity.kt` | Built-in emulator (LibretroDroid) with its in-game menu, save slots, filters and core options |
| `EmuSaves.kt`, `EmuPad.kt`, `EmuPerf.kt`, `EmuScreen.kt`, `EmuPanel.kt` | Parts of the built-in emulator: saves and resuming, gamepad, performance, screen refresh rate and menu |
| `Perf.kt`, `GameFocus.kt` | Performance mode and the background apps it closes on a television |
| `CoreStore.kt` | Optional cores: download, SHA-256 check and removal |
| `RomArchive.kt` | Unpacking of `.zip` and `.7z` games for the built-in cores |
| `Launcher.kt` | Opening games in external emulators |
| `Recipes.kt` | Your own emulators: `emulators.json` and launch commands from other frontends |
| `Looks.kt` | Filters, bezels and framing for RetroArch |
| `CoreLanguage.kt` | Console language for the RetroArch cores that come fixed to English |
| `GameMenu.kt` | In-game menu over external emulators and the service that sees **SELECT + START**. The built-in emulator has a menu of its own |

### Online services

What goes over the network: pictures of games and systems, lists and updates.

| File | Contents |
| --- | --- |
| `Scrape.kt` | Downloads of game media from ScreenScraper, and their settings |
| `ScreenScraper.kt` | ScreenScraper account and API |
| `Scraper.kt` | Title logos from libretro-thumbnails and K'Os's own covers folder |
| `NoIntroDat.kt` | No-Intro lists from libretro-database |
| `Logos.kt` | Images of the system cards, boxes and name logos, from themes and the Realistic art |
| `Update.kt` | Update check, download and install |

### Android TV and web panel

The web panel and the copy of your settings. What is specific to televisions has no file of its own: it is spread
over the others.

| File | Contents |
| --- | --- |
| `WebPanel.kt` | Web panel actions: uploading games, BIOS files and APKs, uninstalling apps and settings backup |
| `WebServer.kt` | Minimal HTTP server, PIN, session and name sanitising |
| `WebPanelUi.kt` | Web panel screen on the device |
| `WebQr.kt` | QR code of the panel |
| `SettingsBackup.kt` | Settings export and import between devices |

## Engine and cores

The built-in cores run on [LibretroDroid](https://github.com/Swordfish90/LibretroDroid) 0.14.0 (GPL-3.0), which
K'Os ships modified. The compiled library is in `app/libs/`, so building the app does not rebuild it.

What changes:

- It only accepts OpenGL ES contexts: a core that asks for desktop OpenGL or Vulkan falls back to GLES.
- It adds three single-pass CRT filters, zFast CRT, CRT-Pi and CRT EasyMode, whose scanlines stay on with high-resolution games.
- It reads the options of each core with their categories, in the order the core declares them.
- It fixes the picture of cores that render on the GPU.
- It is built for `armeabi-v7a` and `arm64-v8a` only.

The patch and the steps to rebuild the library, which do need the NDK and CMake, are in
[`engine/README.md`](../../engine/README.md) (in Spanish).

The cores are not compiled here: they come already built from
[LemuroidCores](https://github.com/Swordfish90/LemuroidCores) 1.17.0. mGBA and FCEUmm are in
`app/src/main/jniLibs/`, and the three that the TV build adds are in `app/cores-tv/`.

Snes9x, Genesis Plus GX and FinalBurn Neo have non-commercial licences and are never published inside an APK.
Users can [download them from the app](emulators.md#optional-cores). Local copies go in `app/cores-personal/`,
which git ignores.

The images of the Realistic style are K'Os's own and are in [`art/real/`](../../art/real/), with the handheld boxes
in `box/` and the name logos of Favourites and Music in `name/`. They are not inside the APK: the app downloads
them from the main branch of the repository when it needs them.

Each component keeps its own licence. The list is in the
[credits of the README](../../README.md#credits-and-third-party-content) and, in the app, in
**Settings › K'Os › Licences**.
