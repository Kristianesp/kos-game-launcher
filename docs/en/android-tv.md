# Android TV

[← README](../../README.md) · **English** · [Español](../es/android-tv.md)

`KOs_tv_android.apk` is K'Os for televisions and TV boxes with Android TV or Google TV. This guide covers what it
includes, how to install it, the remote control and the web panel.

## What the TV version includes

The TV version is the same K'Os with more emulator cores inside, so a television with nothing else installed can
already play.

> [!NOTE]
> It is a preview: so far it has been tested on one television (a TCL with Google TV, Android 14, 32-bit) and with
> its remote.

- **TV home screen.** K'Os shows up there with its own icon and banner, on 32-bit and 64-bit televisions.
- **More cores inside.** Besides mGBA and FCEUmm, it carries Gambatte, PCSX-ReARMed and Beetle PCE Fast, so Game Boy, Game Boy Color, Game Boy Advance, NES, PlayStation and PC Engine games run with no other emulator: see [built-in cores](emulators.md#built-in-cores).
- **Optional cores.** Super Nintendo, Mega Drive, Master System, Game Gear, Neo Geo and arcade (CPS included) can use [cores that you download](emulators.md#optional-cores). All other systems still need their emulator, as on a handheld.
- **Lighter on a TV.** The automatic [visual level](appearance.md#effects) picks Balanced or Fast by the memory of the television. K'Os also keeps fewer images in memory and frees them while a game runs.
- **Performance mode on.** On Automatic, opening a game does [the same as on a handheld](playing.md#performance-mode) and also closes the background apps you are not using.
- **Text and margins for a TV.** K'Os's text never goes below 14 points and stays clear of the 5 % that some televisions crop on each side; the cards do reach the edges. The menu of the built-in cores has its own sizes.
- **Game videos off.** They start switched off (**Settings › Games**). If you turn them on, each one plays once and then the cover comes back.

The built-in engine (mGBA and FCEUmm), its in-game menu, compressed games, the optional cores and the web panel are
in the handheld APK too. None of the TV adjustments changes anything on a handheld.

## Installing and updating

The TV version is a separate APK, `KOs_tv_android.apk`, published in the
[releases](https://github.com/Kristianesp/kos-game-launcher/releases) marked as Android TV. Download it, install it
on the television and follow the same first steps as on a handheld: [installation](../../README.md#installation).

It updates itself only from a release that includes `KOs_tv_android.apk`. When a release does not include it,
install the new version by hand.

The APK is for ARM devices, 32-bit or 64-bit: there is no x86 build.

## Remote control

The TV remote is enough to use K'Os, and while you use it the button legend shows its keys.

| Key | In K'Os | In games on built-in cores |
| --- | --- | --- |
| Arrows | Move | D-pad |
| **OK** | Like **A** | **A** |
| **OK**, held | Like **Y**: the options of a system or, in the game list, the next view. Inside a panel, like a normal **OK** | **A**, held down |
| **BACK** | Like **B**; in the system list, whatever Android does with it | Opens the in-game menu |
| **↓** in the game list (**→** in the column view) | The sheet of the game, with **More**; in an app system, **More** straight away | D-pad |
| **MENU** | Settings, like **START** | **START** |
| **Play/Pause** | — | **START** |

Many remotes have no **MENU** key. On a television, the **Settings**, **Info**, **Guide**, **Bookmark**, red and TV
contents menu keys open the settings too. You can also hold **OK** on a system and go back with **BACK** to
the other sections, or press **OK** when the library is empty.

In games the remote is player 1, and the volume keys are left to Android.

A gamepad works too. The in-game menu and playing with more than one gamepad are explained in
[on built-in cores](playing.md#on-built-in-cores).

## Web panel

The web panel lets you manage the device's games, BIOS files and apps from the browser of a computer or phone on the
same network. It is in both APKs, and its page is in K'Os's language.

1. With the device on Wi-Fi or a cable, open **Settings › K'Os › Web panel**. It shows an address, a PIN and a QR code.
2. On the computer or phone, scan the QR code, which signs you in by itself, or type the address in the browser and then the PIN.
3. When you finish, close the panel with **B**, or with **BACK** on the remote.

| Tab | What you can do |
| --- | --- |
| Systems | Upload games to each system and delete them |
| BIOS | Upload and delete BIOS files |
| Install an app | Send an APK, see the installed apps with their version and size, and uninstall those that did not come with the device |
| Settings | Export and import [K'Os's settings](#moving-your-settings-to-another-device) |

The page also shows the free space in internal storage and on the SD card. Installing and uninstalling have to be
confirmed on the device itself: with the remote, **OK** installs and **BACK** rejects.

The panel has these limits:

- Nothing is overwritten: a file that is already there is left as it is.
- Games go into the folder of one of K'Os's systems, which is created if it is missing. BIOS files go, loose, into `RetroArch/system` in internal storage.
- An APK can be up to 4 GB, has to be made for the device's processor and needs twice its size in free space.

> [!WARNING]
> The panel uses plain HTTP, without encryption: use it only on your own network and close it when you finish.

Access is protected like this:

- The PIN has six digits and is new each time the panel opens, and only one session is open at a time.
- After five wrong PINs there is a new PIN and a five-second wait. A session ends after 30 minutes without use.
- The panel closes when you leave its screen, another app covers K'Os or the screen turns off. While the system installer opened from the panel is in front, it stays open for up to three minutes.

While the panel is open, the screen stays on.

### Moving your settings to another device

The **Settings** tab saves K'Os's look and options in a file, `kos-settings.json`, that you can load on another
device.

1. In the panel of the first device, choose **Export settings**.
2. In the panel of the second one, choose **Import settings** and pick that file. The settings apply when you close the panel on that device.

The file carries the theme, colours, typeface, language, views, sizes, order, equalizer, switches, scraper choices,
hidden systems and, for each system, its filter, framing, label fill and position, and console model.

It leaves out favourites, collections, play history, the emulator chosen for each system, custom cartridges, the
cartridge or disc image chosen for each system, the two-screen mode, the screen each game opens on, and the filter
and core options of built-in cores. It holds no PINs, passwords, accounts or paths.

Importing replaces only the settings that are in the file, and rejects the whole file if one of its values is not
valid.

## PlayStation

The TV APK can play PlayStation with its built-in core, PCSX-ReARMed, without installing an emulator.

- **Higher resolution.** In the in-game menu, **Core options › GPU Plugin › Enhanced Resolution** doubles the resolution of 3D games; on the test TV it holds 60 fps.
- **Vulkan.** To upscale with Vulkan, K'Os also recognises the 32-bit RetroArch (`com.retroarch.ra32`), the one that installs on 32-bit televisions, and offers its cores under **Emulator**.
- **BIOS.** PlayStation plays better with one in `RetroArch/system`, which you can upload from the web panel: see [saves, states and BIOS files](emulators.md#saves-states-and-bios-files).

## Good to know

These are things to bear in mind on a television.

- **32-bit televisions.** An APK made only for 64-bit will not install on them; the web panel says so when you upload one.
- **Background apps.** Up to Android 13, K'Os closes the apps left in the background, not only emulators, each time you open it. From Android 14 it cannot close other apps; the system does that on its own.
- **Compressed games.** Games packed as `.zip` or `.7z` open on built-in cores too, within the limits explained in [compressed games](emulators.md#compressed-games).
