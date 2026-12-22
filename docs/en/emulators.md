# Emulators

[← README](../../README.md) · **English** · [Español](../es/emulators.md)

Which emulator opens each system, which games run inside K'Os and how to add any other app. Most systems use an
emulator you install yourself, but several can also run with a core built into K'Os.

## The emulator of each system

Every system opens its games with one emulator, and many let you choose another. Press **Y** on a system (hold **OK**
on a TV remote) and change **Emulator**; the choice is saved per system. **Test with a game**, in the same options,
opens the selected game so that you can check it.

If the chosen emulator is not installed, the **Emulator** row shows it as *not installed*, and K'Os warns you instead
of failing silently.

In the table, a name with no prefix is a standalone app. Names starting with K'Os · are
[built-in cores](#built-in-cores): *(TV)* means that only the TV APK includes it, and *(download)* that you have to
download it first.

| System | Default | Alternatives |
| --- | --- | --- |
| Game Boy / Game Boy Color | RetroArch · mGBA | RetroArch · Gambatte, RetroArch · SameBoy, K'Os · mGBA, K'Os · Gambatte *(TV)* |
| Game Boy Advance | RetroArch · mGBA | RetroArch · VBA-M, K'Os · mGBA |
| NES | RetroArch · FCEUmm | RetroArch · Nestopia, RetroArch · Mesen, K'Os · FCEUmm |
| Super Nintendo | RetroArch · Snes9x | RetroArch · Snes9x 2010, RetroArch · bsnes, K'Os · Snes9x *(download)* |
| Nintendo 64 | RetroArch · Mupen64Plus-Next | RetroArch · ParaLLEl N64, M64Plus FZ |
| Nintendo DS | RetroArch · melonDS DS | RetroArch · melonDS, RetroArch · DeSmuME, melonDS, WatermelonDS |
| Nintendo 3DS | Azahar | — |
| Nintendo Switch | Eden | Eden Nightly |
| Nintendo Switch 2 | nx2arm | — |
| GameCube / Wii | Dolphin | RetroArch · Dolphin |
| Master System / Mega Drive | RetroArch · Genesis Plus GX | RetroArch · PicoDrive, K'Os · Genesis Plus GX *(download)* |
| Game Gear | RetroArch · Genesis Plus GX | K'Os · Genesis Plus GX *(download)* |
| Sega 32X | RetroArch · PicoDrive | — |
| Dreamcast | RetroArch · Flycast | Flycast, Redream |
| Naomi / Naomi 2 / Atomiswave | RetroArch · Flycast | Flycast |
| PlayStation | DuckStation | RetroArch · SwanStation, RetroArch · PCSX-ReARMed, RetroArch · Beetle PSX HW, K'Os · PCSX-ReARMed *(TV)* |
| PlayStation 2 | AetherSX2 / NetherSX2 | — |
| PSP | PPSSPP | PPSSPP Gold, RetroArch · PPSSPP |
| PC Engine / TurboGrafx-16 | RetroArch · Beetle PCE Fast | RetroArch · Beetle PCE, K'Os · Beetle PCE Fast *(TV)* |
| Neo Geo Pocket Color | RetroArch · Beetle NeoPop | RetroArch · RACE |
| Neo Geo / Arcade / CPS | RetroArch · FinalBurn Neo | RetroArch · MAME 2003-Plus, K'Os · FinalBurn Neo *(download)* |
| PICO-8 | RetroArch · Retro8 | — |

- K'Os works with any of the three RetroArch packages: `com.retroarch.aarch64`, `com.retroarch` and the 32-bit
  `com.retroarch.ra32`.
- With a standalone emulator, K'Os asks you for access to the games folder the first time.
- Nintendo Switch 2 opens the nx2arm app, and you pick the game there.

## Built-in cores

A built-in core is an emulator inside K'Os: the game runs with nothing else installed. Both APKs have them, and the
[TV one](android-tv.md) has more.

They are in the **Emulator** row, so you can choose them like any other. K'Os uses one by itself only if you have not
chosen an emulator for the system and its default is not installed. Your own choice is always kept.

On PlayStation the default is DuckStation, so with the TV APK and no DuckStation you play on K'Os · PCSX-ReARMed even
if RetroArch is installed.

Where the default is a RetroArch core, having RetroArch installed is enough for K'Os to keep it: K'Os cannot see
whether the core is there.

| Core | Systems | Where it is |
| --- | --- | --- |
| mGBA | Game Boy, Game Boy Color, Game Boy Advance | Both APKs |
| FCEUmm | NES | Both APKs |
| Gambatte | Game Boy, Game Boy Color | TV APK |
| PCSX-ReARMed | PlayStation | TV APK |
| Beetle PCE Fast | PC Engine / TurboGrafx-16 | TV APK |
| Snes9x | Super Nintendo | Optional download |
| Genesis Plus GX | Master System, Mega Drive, Game Gear | Optional download |
| FinalBurn Neo | Neo Geo, Arcade, CPS, CPS-1, CPS-2, CPS-3 | Optional download |

Games on a built-in core have their own [in-game menu](playing.md#on-built-in-cores).

### Optional cores

Optional cores are built-in cores that you download from K'Os, on handhelds and on TVs. They have non-commercial
licences, so no published APK includes them.

1. Press **Y** on one of their systems. While the core is missing there is a row with its name, such as K'Os · Snes9x.
2. Select it and press **A** (**OK** on a TV remote). K'Os shows the licence notice.
3. Press it again to accept and download. Moving to another row before that cancels.

| Core | Systems | Size (64-bit / 32-bit) |
| --- | --- | --- |
| Snes9x | Super Nintendo | 3 MB / 2 MB |
| Genesis Plus GX | Master System, Mega Drive, Game Gear | 13 MB / 7 MB |
| FinalBurn Neo | Neo Geo, Arcade, CPS, CPS-1, CPS-2, CPS-3 | 64 MB / 46 MB |

The core comes from LemuroidCores 1.17.0 on GitHub, and K'Os only accepts it if its size and SHA-256 match. It is
stored in K'Os's private folder, so uninstalling K'Os removes it too.

Once downloaded, the row reads Core downloaded · N MB · Delete: press **A** twice on it (**OK** on a TV remote) to
delete the core. The systems that had it chosen go back to their default emulator.

### Compressed games

The built-in cores also open games packed as `.zip` or `.7z`: K'Os unpacks the game first.

- There has to be a single game inside, of up to 256 MB unpacked.
- Arcade sets are passed to the core as they are.
- A disc split into several files, such as `.cue` and `.bin`, has to be unpacked by you.

### Saves, states and BIOS files

The built-in cores keep their files in the RetroArch folders of internal storage.

| What | Folder |
| --- | --- |
| In-game saves | `RetroArch/saves`, or `RetroArch/saves/<core>` if the save of that game is already there |
| Save states | `RetroArch/kos/states/<core>` |
| BIOS files | `RetroArch/system` |

In-game saves are the same files that RetroArch uses. PlayStation plays better with a BIOS, and PC Engine CD games
need `syscard3.pce`. K'Os includes no BIOS files.

## Using any other app

**Add another app** makes any installed app the emulator of a system, for emulators that K'Os does not know. It is all done
with the controller, without typing.

1. Press **Y** on the system, select **Add another app** and pick the app from the list of installed apps.
2. Pick how K'Os hands it the game. Recipes for that app found in `emulators.json` are listed first.
3. K'Os saves the choice in `emulators.json`, makes it the system's emulator and takes you to **Test with a game**.
   If the game does not start, go back to **Add another app**, pick the same app and try another way.

| How K'Os hands over the game | What it does |
| --- | --- |
| Open the game | The usual way: the game as a document from the folder you gave access to |
| Shared file | A read-only link that K'Os makes for that game alone. No folder permission needed; single-file games only |
| File path | The path of the game in a `ROM` extra, for apps with access to all files |
| Only open the app | You pick the game inside the app |

K'Os looks for the screen of the app that opens documents and uses it when there is one. With Open the game or Shared
file, if the app cannot take the game, K'Os opens it without one and tells you.

**Remove the added app**, just below, removes the one added there; it asks for **A** twice. Entries you wrote yourself in
`emulators.json` are never deleted from K'Os.

## Your own emulators: emulators.json

`emulators.json` holds your own recipes for opening games, for example a command published for ES-DE, Daijishō,
Pegasus or Beacon.

### The file

It is a plain text file, `Android/data/com.kos.app/files/emulators.json`, which you can edit and share. K'Os reads it
on start, and again when you come back to the app if the file has changed.

- **A mistake in the file.** K'Os does not use it and never overwrites it: it renames it to
  `emulators-broken-<number>.json` and tells you. Fix it and rename it back.
- **An entry K'Os cannot understand.** It is skipped and the rest still work; a message names the first one skipped
  and why (something not supported, or no package).
- **Comments.** `//` and `#` are accepted.

> [!WARNING]
> When K'Os saves or removes a choice made with the controller, it rewrites the file without your comments or layout.
> Before that it keeps your version in `emulators.json.bak`, replacing the previous copy.

Entries and keys that K'Os does not know stay in the file.

### Fields

The file is an object with an `emulators` list, and each entry is one way of opening games. An entry has a `name`, the
`systems` it is offered for, the `package`, and either loose fields or a single `command`.

| Field | What it is |
| --- | --- |
| `name` | The name shown in K'Os. By default, the package, or else the core |
| `id` | Optional. K'Os remembers your choice by it, so you can rename the entry. By default, the name, or else the package |
| `systems` | A list of folder names of the [supported systems](../../README.md#supported-systems), such as `["psp"]` |
| `system` | A single folder name, instead of `systems` |
| `package` | The app's package. In a `command`, `-n` can give it |
| `activity` | The screen to open, full or relative (`.Main`). Empty lets Android choose |
| `action` | By default, `android.intent.action.VIEW` when there is `data` |
| `data` | The data handed to the app |
| `mime` | The MIME type of the data |
| `categories` | A list of categories |
| `extras` | An object whose values can be text, `true` or `false`, whole numbers or lists of text; anything else is sent as text |
| `clearTask` | Clears the app's task when opening. `true` by default |
| `clearTop` | `false` by default |
| `noHistory` | `false` by default |
| `command` | A [command](#commands) instead of the loose fields |
| `core` | The name of a RetroArch core: letters, digits and `_` |

Give each entry its own `name` or `id`: a second one with the same id is ignored without a message. The file cannot
add new systems.

`core` with no `package` adds a RetroArch core to the systems listed. It shows like the others, for example
RetroArch · Mesen, not with the name of the entry. Write the core as its file is called: `mesen` for
`mesen_libretro_android.so`.

Save states, filters and framing from K'Os's menu work only with the RetroArch cores in
[the table above](#the-emulator-of-each-system). With any other core the game opens, but those options do not work.

### Commands

A `command` is a line copied from another frontend that says how to start the emulator. Two styles work.

- **`am start` style**, with or without `am start`: `-n package/activity`, `-a`, `-d`, `-t`, `-c`, `-e` or `--es`,
  `--ez`, `--ei`, `--el`, `--eu`, `--esa`, `--activity-clear-task`, `--activity-clear-top` and
  `--activity-no-history`. Quotes group words; `--user`, `-W` and `--grant-read-uri-permission` are ignored.
- **ES-DE style**: `%ACTION%=`, `%DATA%=`, `%CATEGORY%=`, `%MIMETYPE%=`, `%EXTRA_name%=`, `%EXTRABOOL_name%=`,
  `%EXTRAINTEGER_name%=`, `%EXTRAARRAY_name%=`, `%ACTIVITY_CLEAR_TASK%`, `%ACTIVITY_CLEAR_TOP%` and
  `%ACTIVITY_NO_HISTORY%`. `%EMULATOR_...%` is skipped, so give `package` and `activity` as fields.

`--ez` takes `true`, `false`, `1` or `0`; `--esa` takes a list separated by commas, with `\,` for a comma inside a
value (`\\,` in the file).

With a `command`, the fields `action`, `data`, `mime`, `categories`, `extras`, `clearTask`, `clearTop` and `noHistory`
are ignored, and the app's task is only cleared if the command asks for it. `name`, `id`, `systems`, `package`,
`activity` and `core` still count, but `-n` overrides `package` and `activity`.

### Markers

A marker stands for something about the game, which K'Os fills in when it opens it. Markers work in `data` and
`extras`, not in `action`, `mime`, `categories`, `package` or `activity`.

| Marker | Also written as | Becomes |
| --- | --- | --- |
| `{rom}` | `%ROM%`, `{file.path}`, `{file_path}` | Full path of the game (only for apps with access to all files) |
| `{romsaf}` | `%ROMSAF%`, `{file.uri}`, `{file_uri}` | The game as a document from the folder you gave K'Os access to; asks for that folder the first time |
| `{romprovider}` | `%ROMPROVIDER%` | A read-only link made by K'Os for that game only; no folder needed, single-file games |
| `{name}` / `{basename}` / `{romdir}` | `%FILENAME%`, `{file.name}` / `%BASENAME%`, `{file.basename}` / `%GAMEDIR%`, `{file.dir}` | File name, name without extension, folder |
| `{pkg}` | `%ANDROIDPACKAGE%` | The emulator's package |

`%INTERNALDATA%` and `%EXTERNALDATA%` become `/data/user/0` and `/storage/emulated/0`.

### What is not supported

K'Os skips an entry that has any of these:

- `%INJECT%`, `%FILEINJECT%`, `%ANDROIDAPP%`, `%ROMPATH%`, the `...RAW` variables, and any other variable or `{word}`
  in `data` or `extras` that is not one of the markers above.
- Daijishō tags (`{tags....}`) and Pegasus `{env....}`.
- `am` options not listed above, such as `-S` or `-f`.
- `file://` links as `data` or as an `--eu` extra, which Android does not let one app pass to another.
- No package and no core, or a package, activity or core name with characters that are not allowed.

Only the game itself is ever shared with the emulator, read-only. A recipe with any other `content://` link in `data`,
or one that points at K'Os, does not open anything.

### Example

Three entries: one with loose fields, one with an ES-DE command and one with an `am start` command. K'Os accepts all
three as they are; the apps have to be installed.

```json
{
  "version": 1,
  "emulators": [
    {
      "id": "my-ppsspp",
      "name": "PPSSPP (my build)",
      "systems": ["psp"],
      "package": "org.ppsspp.ppsspp",
      "activity": ".PpssppActivity",
      "action": "android.intent.action.VIEW",
      "data": "{romsaf}",
      "clearTask": true
    },
    {
      "name": "DuckStation (ES-DE command)",
      "systems": ["psx"],
      "package": "com.github.stenzek.duckstation",
      "activity": ".EmulationActivity",
      "command": "%ACTIVITY_CLEAR_TASK% %ACTIVITY_CLEAR_TOP% %EXTRABOOL_resumeState%=false %EXTRA_bootPath%=%ROMSAF%"
    },
    {
      "name": "NES on Nestopia (am start command)",
      "systems": ["nes"],
      "command": "-n com.retroarch.aarch64/com.retroarch.browser.retroactivity.RetroActivityFuture -e ROM {file.path} -e LIBRETRO /data/data/com.retroarch.aarch64/cores/nestopia_libretro_android.so --activity-clear-task"
    }
  ]
}
```

The third one opens RetroArch like any other app, so it gets none of K'Os's save states, filters or framing. For
those, choose the RetroArch core in **Emulator** or use a `core` entry.

## Game language

Some games take their language from the console's. The first time you open a game with one of the RetroArch cores that
come fixed to English (Flycast, Dolphin and melonDS), K'Os sets that core to its own language.

It does so again if you change K'Os's language, and it leaves alone a different language that you picked in RetroArch.
Those three have no Portuguese, so nothing is changed there. melonDS DS, DeSmuME and PPSSPP already follow RetroArch's
language.

Standalone emulators keep their settings where no other app can write, so you choose the language in each one:

- Flycast, Dolphin, Azahar, Eden, melonDS and WatermelonDS come in English.
- PPSSPP follows Android's language.
- On PlayStation 2 it is chosen inside the BIOS.

Game Boy, NES, Super Nintendo, Nintendo 64, Mega Drive and PlayStation have no system language: the version of the
game or its own menu decides.

## If a game does not open

These are the usual reasons.

- **The emulator is not installed.** The **Emulator** row shows it as *not installed*. Install it or choose another
  one.
- **The RetroArch core is missing.** Download it in RetroArch, with *Load Core → Download a Core*. If you are back in
  K'Os within 10 seconds of opening a game (it closed, or you left a black screen), K'Os tells you which core or BIOS
  is probably missing.
- **A BIOS file is missing.** K'Os includes none; the built-in cores read them from `RetroArch/system`.
- **The app does not take the game that way.** If you added it with **Add another app**, pick it again and try another way
  of handing over the game.
