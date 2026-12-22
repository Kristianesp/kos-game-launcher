# Playing

[← README](../../README.md) · **English** · [Español](../es/playing.md)

This guide covers what happens once a game is running: the menu over it, the RetroArch shortcuts, resuming where
you left off and how the picture looks.

## In-game menu

**SELECT + START** opens the K'Os menu over the game, which stays paused behind it. With RetroArch and other
emulators you have to [turn it on](#turning-the-menu-on) once; games on [built-in cores](#on-built-in-cores) have it
from the start.

<p align="center"><img src="../menu-juego-2.png" width="620" alt="In-game menu over a paused game, with Turbo selected at ×4 and rows to save and load, set the picture, restart and exit"></p>

What the menu offers depends on what the game is running on.

| Entry | RetroArch | Other emulators | Built-in cores |
| --- | --- | --- | --- |
| Continue | Yes | Yes | Yes |
| Save state | Quick slot | — | Four slots |
| Load state | Quick slot | — | Four slots |
| Turbo or speed | ×1 or ×4 | — | ×1, ×2 or ×3 |
| Disc | — | — | Multi-disc games |
| Screen filter | Yes | — | Yes |
| Framing | Yes | — | — |
| Core options | — | — | If any |
| Restart game | Yes | Yes | Yes |
| Exit to K'Os | Yes | Yes | Yes |

- **Continue**, or **B**, takes you back to the game. **Restart game** starts it again from the beginning.
- **Save state** and **Load state** use the quick-save slot in RetroArch.
- **Turbo** runs the game at four times its speed, to skip waits; the menu shows ×4 while it is on. Every game
  starts at normal speed.
- **← →** change the value of the selected entry.
- **Picture changes** in RetroArch take effect when you go back to the game, without restarting it. Adding or
  removing the bezel or a filter that is a [layer](#filters-and-framing), or changing the framing on arcade and 3D systems, turns **Restart game** into
  **Apply changes**, which reopens the game at the same point in a couple of seconds.
- **Exit to K'Os** returns to the launcher. In RetroArch it closes the game and keeps your spot if
  [resuming](#carrying-on-where-you-left-off) is on; other emulators may [stay suspended](#known-limits).

With RetroArch and other emulators, keep both buttons held for about a second to leave straight away, without
going through the menu. On built-in cores this only opens the menu.

### On built-in cores

Games on [built-in cores](emulators.md#built-in-cores) run inside K'Os and have their own menu, which needs no
permission. It opens in any of these ways:

- **SELECT + START** on the gamepad.
- **SELECT** held for about 0.8 seconds.
- **BACK** on the TV remote.

<p align="center"><img src="../menu-integrado.png" width="620" alt="Menu of a NES game on a built-in core: save state, speed, filter, display, core options, restart and exit"></p>

This is what differs from the RetroArch menu:

- **Four save-state slots**, chosen with **← →**. **Load state** appears once a slot has something in it.
- **Disc** changes disc, in games that have more than one.
- **Screen filter** changes at once, without reopening the game. They are [the same ones](#filters-and-framing) as with RetroArch.
- **Custom bezel**, in the display settings, surrounds the game with a picture of yours: a PNG with a transparent window in
  `RetroArch/kos/marcos/`, named after the system id (`gba.png`, `gbc.png`). K'Os includes none.
- **Core options** are the core's own settings, remembered for each core. When there are many (PlayStation has
  about sixty) they come grouped by category, and holding the d-pad keeps scrolling through the lists.

<p align="center"><img src="../tubo-crt.png" width="620" alt="A NES game with the CRT tube filter on a 1080p TV, next to a magnified detail showing the scanlines"></p>

*The CRT tube filter on a 1080p TV; on the right, a magnified detail.*

On Android 10 or later a second gamepad plays as player 2, up to four players. What the TV remote does during
a game is in the [Android TV guide](android-tv.md#remote-control).

In-game saves are written every 30 seconds while you play. Where saves and states are kept is in
[saves, states and BIOS files](emulators.md#saves-states-and-bios-files).

Leaving also keeps your exact spot, and when you open the game again K'Os asks whether to **Continue where you left off**
or **Start from the beginning**.

## Turning the menu on

Only RetroArch and the other emulators need this. Android lets an app see button presses while another app is in
front only through an accessibility service, and you have to grant that permission by hand.

<p align="center"><img src="../aviso-menu.png" width="620" alt="K'Os asking you to turn on the in-game menu, with A to turn it on and B to leave it for now"></p>

1. Press **A** when K'Os offers it, the first time you open it (it does not on a TV). You can also go to
   **Settings › While playing › In-game menu**. Android's accessibility screen opens.
2. Turn on **K'Os** in the list and accept the warning.
3. If Android says the setting is restricted (Android 13 or later, with an APK installed by hand), open the
   *App info* screen of K'Os, tap **⋮ → Allow restricted settings** and repeat step 2.

### If K'Os is not in the list

This happens on the Retroid Pocket Classic, whose accessibility screen does not show installed apps. You can
play with [RetroArch's own menu](#playing-without-it) without doing anything. If you prefer the K'Os one, turn it
on once from a computer:

1. On the console, turn on *USB debugging* in the developer options and connect it over USB.
2. On the computer, with [ADB](https://developer.android.com/tools/releases/platform-tools), run:

   ```
   adb shell pm grant com.kos.app android.permission.WRITE_SECURE_SETTINGS
   ```

3. In K'Os, open **Settings › While playing › In-game menu** and press **A**: it turns on right away.

With that permission, on Android 11 or later, K'Os also turns the menu back on by itself when Android switches it
off after a force stop. It uses it for nothing else, leaves other accessibility services alone and, if you turn the
menu off by hand, does not turn it back on. Uninstalling K'Os removes the permission.

### What the permission is used for

The service does what K'Os cannot do from outside the emulator:

- **It watches** SELECT, START and which app is in front. The menu only opens over a game you started from K'Os.
- **It draws** the [opening animation](library.md#opening-a-game) over the emulator, on Android 11 or later.
- **It taps the screen** on invisible spots in RetroArch's corners, to save, load, set the turbo, change the
  picture or exit, and to answer WatermelonDS when it asks about opening another game.

It never keeps a button press for itself, does not read the screen and sends nothing anywhere. You can turn it
off whenever you like in Android's accessibility settings.

### Playing without it

If you do not turn it on, or K'Os is not in the list, there is nothing else to set up.

- **In RetroArch**, **SELECT + START** opens RetroArch's own menu to save, load, restart or quit, and
  **SELECT + X** closes the game.
- **In other emulators**, leave the game from their own menu.

## RetroArch shortcuts

These are button combinations that RetroArch handles by itself. K'Os writes them, each time you open a game,
into the configuration it keeps for that games folder in `RetroArch/config`.

| Combo | With the menu on | Without it |
| --- | --- | --- |
| **SELECT + START** | K'Os menu | RetroArch menu |
| **SELECT + R1** | Save state | Save state |
| **SELECT + L1** | Load state | Load state |
| **SELECT + X** | RetroArch quick menu (aspect ratio, shaders, cheats…) | Closes the game |

If you keep your own RetroArch override or shader preset for a games folder, K'Os leaves it alone and the
shortcuts are not added there.

The game's own save is written to disk every few seconds, so exiting from the menu loses nothing. Games opened
from K'Os do not show RetroArch's notices (saved, loaded, configuration…).

## Performance mode

**Settings › While playing › Performance mode** clears everything else out of the way when a game opens: K'Os stops its
downloads and music and frees the images it kept in memory. RetroArch spreads the work and runs smoother, with a little
more input delay, even with **Faster buttons** on. With the heaviest filters, built-in cores draw at 720 lines (full resolution otherwise), and they drop the costliest
extras, except those you chose yourself.

It has three values: Automatic, which leaves it off on a handheld and on on a [television](android-tv.md); On and Off.

## Carrying on where you left off

When you leave a RetroArch game, your exact spot is saved, and opening the game again takes you back there. It is
on by default.

It needs RetroArch to close the game properly, which is what happens when you leave:

- from the K'Os menu (**SELECT + START**);
- with **SELECT + X**, if the menu is not turned on;
- from RetroArch's own menu.

**Restart game**, in the K'Os menu, starts from the beginning. Your own save slots are not touched.

A state older than the game's own save is not loaded, so it never overwrites what you saved afterwards.

The [recent games](library.md#recent-games) show a picture of that moment. Turn all this off in
**Settings › While playing › Resume where you left off**.

## Filters and framing

A filter puts a screen effect over the game, and the framing decides how the picture fits the screen. There is one
filter per system and it works the same with RetroArch and with a [built-in core](#on-built-in-cores): it stays on if
you change emulator. Choose it in the system's options (**Y**) or in the [in-game menu](#in-game-menu). Framing is for
RetroArch only.

<p align="center"><img src="../filtros-2.png" width="620" alt="The Sonic 2 title screen with no filter, with CRT and with LCD, and below a magnified detail of each one"></p>

*The same frame captured on the device with each filter (none, CRT, LCD); below, a magnified detail.*

There are eleven filters:

| Option | What it does |
| --- | --- |
| None | No effect. The default. |
| CRT | Scanlines and phosphor mask. |
| LCD | Pixel grid. |
| Sharp | Clean pixels, with just enough smoothing at the edges. |
| Smooth | A picture without visible pixels. |
| Scanlines | Scanlines and nothing else. *Layer.* |
| zFast CRT, CRT-Pi, CRT EasyMode | Three classic imitations of a tube TV, from lighter to heavier. |
| Light grid | The lines and columns of a tube or, on handhelds, the pixels of their screen. *Layer.* |
| CRT tube | Coloured phosphor, scanlines, rounded corners and shaded edges. *Layer.* |

Those marked as *layer* are a still picture over the game, which costs next to nothing. RetroArch loads that picture
when it opens, so turning it on or off from the in-game menu asks for **Apply changes**.

And four framings:

| Option | What it does |
| --- | --- |
| Original | The system's original shape. The default. |
| Pixel perfect | Exact pixels, at integer scale. |
| Pixel perfect with bezel | Integer scale, with a frame around the picture. |
| Stretched to full screen | Fills the whole screen. |

Not every system takes all of them:

| Systems | Filters | Framing |
| --- | --- | --- |
| Game Boy, Game Boy Color, Game Boy Advance, NES, Super Nintendo, Master System, Mega Drive, Game Gear, 32X, PC Engine / TurboGrafx-16, Neo Geo, Neo Geo Pocket Color | All | All four |
| Arcade, CPS, CPS-1, CPS-2 and CPS-3 | All (CRT tube through a shader) | All but the bezel one |
| Nintendo 64, PlayStation, Dreamcast, Naomi, Naomi 2 and Atomiswave | None, Scanlines, Light grid and CRT tube | Original or Stretched to full screen |
| Other systems on RetroArch (Nintendo DS…) | — | Original or Stretched to full screen |

On built-in cores all eleven are there on every system. Standalone emulators are set in their own menus.

CRT and LCD are two light, single-pass shaders written for K'Os ([what they cost](#how-it-works)). The CRT
scanlines adapt to each screen's resolution, so they come out even on small screens too.

In the same options, **Bezel colour** chooses whether bezels are painted Coloured, the default, or Pure black, which
avoids burn-in on OLED screens. It applies to every system and only shows on those that use a bezel.

K'Os saves your choice as RetroArch content-directory configuration, with versions for OpenGL and Vulkan. It marks
the files it writes and never touches a configuration you made yourself.

## Faster buttons

With this option the game answers your buttons one frame sooner. On 2D consoles and arcade boards (Arcade and
CPS), RetroArch runs one frame ahead of what you press (*preemptive frames*, a single frame).

It only repeats work when you press something, so it costs very little: on an AYN Thor it does not show on SNES or
Mega Drive and adds 12 % CPU use on Game Boy Advance.

It is on by default. Turn it off in **Settings › While playing › Faster buttons**.

## How it works

Android does not let an app press buttons in another one, and RetroArch for Android takes no commands from
outside. What an accessibility service can do is touch the screen, so K'Os gives RetroArch an invisible touch layer
with five tiny zones and taps them for you. Touching exactly there with a finger does the same.

| Corner | What it does |
| --- | --- |
| Top left | Saves the state. |
| Top right | Loads the state. |
| Bottom left | Reloads the picture. |
| Bottom right | Turns the turbo on or off. |
| Bottom left, next to the reload one | Exits. It takes two taps in a row with the menu on, and one without it. |

Filter and framing are a shader: K'Os writes the new one and asks RetroArch to load it, which is why they change
live. On systems with a known resolution the shader itself fits the picture to the screen. It costs very little: on
SNES, the GPU of a Retroid Pocket Classic goes from 9 % with no filter to 12 % with LCD and 17 % with CRT.

**Apply changes** saves the game to a separate state, reopens RetroArch with the new picture and loads it by
itself; your quick save is left as it was. It needs RetroArch to keep its states in the usual folder
(`RetroArch/states`). Otherwise it relies on **Resume where you left off**, and with that off the game restarts
from the beginning.

## Known limits

This is what K'Os cannot do with games that run in other emulators. RetroArch is really closed when you exit from
the menu; standalone emulators are not always.

- **The home button.** If you leave a RetroArch game with it, the game stays behind and your spot is saved when you
  open another RetroArch game. If the console is turned off first, what you saved inside the game is kept.
- **Since Android 14** no ordinary app may close another one, so standalone emulators stay suspended in the
  background, using no CPU, until Android needs the memory or you open another game with them.
- **Up to Android 13** K'Os closes them, except on some consoles (such as the AYN Thor) that do not allow it.
- **Their own menus.** Save states, resuming, turbo and picture options of standalone emulators are handled there:
  they do not let another app trigger them.
