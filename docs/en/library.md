# Games and library

[← README](../../README.md) · **English** · [Español](../es/library.md)

Where K'Os looks for your games and how the game list shows them, plus videos, game sheets, search, recent games,
collections and the music player.

## Where K'Os looks for games

K'Os looks for a `Roms` folder at the root of the internal storage, the SD card or a USB drive, with one folder per
system inside. The names are in the [table of supported systems](../../README.md#supported-systems); capital letters
do not matter.

> [!NOTE]
> Each system has a single folder name, the ES-DE one. Other names, such as `genesis`, `pcengine`, `sfc` or `mame`,
> are not read.

Games go directly inside the folder of their system, and only the systems with at least one game appear.

- **Switch and Switch 2.** Each game can have its own subfolder. Updates and DLC are hidden: only the base game is listed.
- **Disc dumps.** When the folder has a `.cue`, `.gdi` or `.m3u` file, the loose `.bin`, `.img` and `.raw` tracks are hidden.
- **Titles.** They come from ES-DE's `gamelist.xml`; without it, from the file name, without tags such as `(USA)` or `[!]` and with underscores turned into spaces.

The library is ready as soon as you open K'Os: it shows a saved copy of the last scan while it checks the storage
behind. If something has changed, the list updates by itself and stays on the system and game you had selected.

If the copy no longer matches (another SD card, no access or a damaged file), K'Os scans as usual. It never touches
your games or media. Press **X** in the system list to look for games again.

## Views and order

The game list can be seen in three ways. Switch between them with **Y** in the list, or in
**Settings › Games › View**.

| View | What it looks like |
| --- | --- |
| Row | The games side by side, with the selected one in the centre. It is the default. |
| Column | The games from top to bottom, with the title beside them. You move with **↑ ↓**. |
| Cube | The games on the faces of a cube that turns as you go from one to the next. |

Cartridges and discs are not a view but one of the [pictures](#pictures), and show in all three.

**Settings › Games › Order** offers A–Z (the default), Favourites first, Recent and Most played.
**Settings › Games › Game size** makes cartridges, discs and covers small, medium or large (the default) in every view.

In A–Z order, **L1 / R1** go to the previous or next letter; in the other orders they jump ten games. The
letter, or the position in the list, shows large for a moment.

## Filtering the list

Open a game's sheet with **X**, press **Y** for **More** and choose **Filter the list**; it is also in
**Settings › Games**, if you open them from the list. You can keep only the games of one genre, of one decade or those
you have not opened yet, and combine the three. Genre and decade come from ES-DE's `gamelist.xml`; without data, it says
so.

While a filter is on, the list shows it below the title. **B** removes it, and **B** again goes back to the systems. Each
system has its own, and it lasts until K'Os is closed.

**Random game** picks one of those in view, never the same one twice in a row. It is also the first row of the
[search](#finding-a-game); from the system list, it picks from all of them.

## Pictures

The picture is what each game shows in the list. There are ten kinds, chosen in **Settings › Games ›
Image of each game**. The folders in the table are those of ES-DE, inside `ES-DE/downloaded_media/<system>/`, and each picture has the same
name as the game's file, apart from the extension.

| Picture | Where it comes from |
| --- | --- |
| Cover (default) | `covers`, the system's `.media` folder or K'Os's own downloads |
| 3D box | `3dboxes`: the downloaded box, with its real spine |
| 3D carousel | A box with depth that K'Os builds from the cover |
| Cartridge or disc | The one K'Os draws, or your photo of it in `physicalmedia` |
| Mix image | `miximages` |
| Screenshot | `screenshots` |
| Title screen | `titlescreens` |
| Marquee | `marquees` |
| Fan art | `fanart` |
| Back cover | `backcovers` |

Cover, 3D carousel and Cartridge or disc are always offered; the others only if you have pictures of that kind. They
work in the row, column and cube views, although the perspective of the 3D carousel only shows in the row view. A
game without the chosen picture shows its cover and, if it has none or it cannot be read, a card with the colour of its
system, the logo and the title.

When a game has a cover in more than one place, the ES-DE one wins, then the one in `Roms/<system>/.media`, then the
one in K'Os's own folder.

<p align="center"><img src="../cajas-3d-reales.png" width="620" alt="Downloaded 3D boxes of PlayStation games in the game list, each with its spine"></p>

Pressing **START** in the list goes straight to that option. In the list itself, **L2 / R2** step from one kind of
picture to the next without opening the settings, and a notice says which one is on.

<p align="center"><img src="../imagenes-juego.png" width="620" alt="The same Mega Drive game as a mix image, a screenshot and a marquee, each with its notice"></p>

K'Os can download the pictures you are missing from ScreenScraper, with your own account; hold **X** on a game to
search for that one alone. See [covers and ScreenScraper](scraper.md).

## Boxes

In the row and column views, covers are boxes with the real proportions of each system: the cardboard of Game Boy,
NES or Super Nintendo (landscape), DVD and CD cases, the boxes of Mega Drive, Master System, Nintendo DS or PSP…
Arcade boards (Arcade, CPS, Naomi, Atomiswave) and PICO-8, which never had a box, get one of their own.

When a cover does not have the shape of its system's box, the cover wins. The selected box shows its thickness and,
on a touch screen, you can turn it with a finger. In the cube the cover is flat.

In the 3D carousel, the boxes at the sides show their edge, tinted with the main colour of each cover, and get
smaller the further away they are. Their reflection on the floor can be turned off: see
[appearance and layout](appearance.md#effects).

| Game Boy Color | Super Nintendo |
| :---: | :---: |
| ![The Game Boy Color box of Aladdin with its side panel, in the game list](../retroid-gbc.png) | ![The Super Nintendo box of Fatal Fury 2 in the centre of the 3D carousel, reflected on the floor](../retroid-snes.png) |

## Cartridges and discs

The Cartridge or disc picture shows each game as its physical medium, with its real label or, without one,
its cover. Every system has its own, drawn after the original, with its edge and back.

| Medium | Systems |
| --- | --- |
| Cartridge | Game Boy, Game Boy Color, Game Boy Advance, NES, Super Nintendo, Nintendo 64, Nintendo DS, Nintendo 3DS, Switch, Switch 2, Master System, Mega Drive, 32X, Game Gear, TurboGrafx-16 (HuCard), Neo Geo, Neo Geo Pocket Color, CPS-3, Naomi, Naomi 2, Atomiswave and PICO-8 |
| B-board case | CPS, CPS-1 and CPS-2 |
| Bartop cabinet | Arcade, with the game's marquee (or its title) at the top and its picture on the screen |
| Disc | PlayStation, PlayStation 2, Dreamcast and Wii; GameCube mini disc; PSP UMD |

All the games of a system have the same size and shape, and elongated cartridges are drawn a little larger so that
every system looks about the same size. Related systems share a shape: the Nintendo 3DS one, for example, is the DS
cartridge in light grey.

If your collection has a real picture of the medium (ES-DE `physicalmedia`), that one is shown, with the thickness
and back of the drawn one. The drawn Super Nintendo, Mega Drive and Neo Geo cartridges match those photos so closely
that you cannot tell which games have one.

- **Wide cartridges** can stand upright or lie as the original. Drawn Mega Drive, 32X, CPS-3, Naomi and Naomi 2 ones start upright, so that the whole cover fits.
- **Embossed lettering.** Game Boy and Game Boy Color carry "Nintendo GAME BOY™" on the plastic, and Game Boy Advance "GAME BOY ADVANCE".
- **Master System** cartridges carry the game's name on their red strip.
- **Movement.** The selected one sways for a few seconds and then rests, to save battery. On a touch screen, drag it with a finger to turn it round (a disc spins on itself); let go and it returns to its place.

| Mega Drive | Neo Geo |
| :---: | :---: |
| ![Black Mega Drive cartridges with their labels, 3 Ninjas Kick Back in the centre](../soporte-megadrive-4.png) | ![Black Neo Geo cartridges with the title logo of each game on the label](../soporte-neogeo.png) |

### Shell colours

Cartridges that were sold in a special colour come out in it: Pokémon Red, Blue, Yellow, Gold, Silver and Crystal,
Donkey Kong Land, the Game Boy Advance Pokémon games, Famicom Mini, the golden Zeldas and several dozen more. K'Os
recognises them by file name and region, with the Spanish, French, German and Italian names too.

The shades are taken from photos of the originals, and the plastic has its finish: Gold and Silver carry glitter,
Crystal is translucent blue with glitter and the Game Boy Advance Pokémon games are translucent.

A Game Boy cartridge with no special colour is the neutral grey of the original. On Game Boy Color, the ROM header
says which shell a game gets: clear if it only runs on the Color, anthracite (almost black) if it also runs on the
original Game Boy. When the ROM is compressed and cannot be read, the name decides.

<p align="center"><img src="../cartucho-color-2.png" width="620" alt="Pokémon Crystal on a translucent blue cartridge, between a red one and a silver one"></p>

### The picture on the label

**Settings › Games › Cartridge or disc** changes the picture on all the cartridges or discs of a system at once. The group
only appears if the list or the showcase shows them. From the options of a system, **Box, cartridge and label** takes
you there.

| Option | Values | What it does |
| --- | --- | --- |
| System | Your systems | Which one is being set. To begin with, the one you had in front of you; in Favourites and collections, that of the selected game. |
| Label image | Real or cover (default), Cover, Mix image, Screenshot, Title screen, Marquee, 3D box, Fan art, Back cover | Chooses the picture on the label. Apart from the first two, only the ones you have for that system are listed. |
| Fill the label | On or off | On, the picture fills the label, even if it gets cropped; off, it is shown whole. Cartridge systems only. |
| Position | Lying, Upright | Turns a wide cartridge. |
| Only this game | — | Opens the box of the game selected in the list, if it belongs to that system: see [a cartridge of your own](#a-cartridge-of-your-own). |

A game with its own label keeps it, and one without the chosen picture shows the real label or the cover. A real
photo of a cartridge (`physicalmedia`) only appears with the default option: choose another image and it goes on the
drawn cartridge.

K'Os can also download the scanned sticker of each game: see
[real cartridge labels](scraper.md#real-cartridge-labels).

### A cartridge of your own

Each game can have its own colour, finish and label. Hold **Y** on it in the list to open its box, **This
cartridge**; it works on cartridge systems, with games that are not shown with a real photo. On the others, holding
**Y** goes to **Settings › Games**.

| Option | Values |
| --- | --- |
| Shell colour | Automatic, or one of 16 colours |
| Finish | Automatic, Plain, Glitter, Translucent or Translucent with glitter |
| Label image | Default, or Own label, Real label, Mix image, Screenshot, Title screen, Marquee, 3D box, Fan art or Back cover, when the game has them |
| Own image | Choose a file…: any image on the console |
| Reset | Back to automatic; asks for **A** twice |

Every change shows at once. Default means whatever the system has chosen: to begin with, the real label or the cover.

The image you pick in **Own image** is copied to a `labels` folder and kept:
`ES-DE/downloaded_media/<system>/labels/`, or `Roms/<system>/labels/` if the game's cover comes from `.media`. You
can also drop images there, named like the ROM, and pick them as Own label.

### Arcade boards

For arcade boards, the picture ScreenScraper calls physical media is a photo of the whole cabinet, so K'Os neither
uses nor downloads it. For Arcade, CPS, CPS-1, CPS-2, CPS-3, Naomi and Naomi 2 it always draws its own medium with
the cover.

<p align="center"><img src="../soporte-cps1.png" width="620" alt="Green CPS-1 board cases with the cover of each game on them"></p>

## Videos

If your collection has videos (ES-DE `videos`), the one of the selected game plays after a short wait. K'Os can also
download them if you tick Videos: see [what it downloads](scraper.md#what-it-downloads).

Choose the wait in **Settings › Games › Game videos**: Off, At once, or after 1, 2, 3, 5 or 10 seconds. The default
is 2 seconds; on a TV they start switched off.

- **In the list**, the video plays where the cover is; on a cartridge or a disc, on the label, and on real photos of cartridges too.
- **With two screens**, it plays on the showcase.
- **In the 3D carousel** there is no video.

**Settings › Games › Video sound** mutes them. Full screen always has sound, but while K'Os's music is playing no
video has any.

To watch one full screen, press **X** on the game, which opens its sheet, and **X** again; **A**, **B** or **X**
close it. With two screens, Nintendo DS videos are split: the top screen on top and the bottom one below.

## Opening a game

When you press **A** on a game, K'Os covers the start of the emulator with an animation.

- **With a cartridge**, everything else fades out, the cartridge spins round and drops into a slot that rises at the bottom, until it clicks into place. It clicks again coming out when you return.
- **With a disc**, the disc spins up instead.
- **With covers or boxes**, where there is no cartridge to show, the screen closes in a circle.

Turn the sounds off in **Settings › Games › Cartridge sounds**.

With the [in-game menu turned on](playing.md#turning-the-menu-on) and Android 11 or later, the emulator starts
loading underneath as soon as you press **A**. When the cartridge clicks in, the game is already on screen (around
1.3 seconds with RetroArch on a Retroid Pocket Classic) and the animation fades into it. With covers, the screen
stays black until the game is in front and then dissolves into tiles.

Without the menu, or with an earlier Android, the screen closes in a circle to cover the start. Either way, it opens
in a circle when you come back.

With the menu on, if another game was still open, K'Os swaps it out of sight. It closes the RetroArch one, saved
where it was if **Resume where you left off** is on; in WatermelonDS it answers for you, on the main screen, when
asked whether to change game.

> [!WARNING]
> In WatermelonDS, opening another game loses anything you had not saved.

## Game sheet

The sheet gathers what is known about a game. Press **X** on it in the list.

It shows the picture, the title and, if they are in ES-DE's `gamelist.xml`, the year, genre, developer, publisher,
players, rating and description, along with the time you have played it. Without that information it says so and suggests scraping the game with ES-DE.

| Button | What it does |
| --- | --- |
| **A** | Play |
| **↑ ↓** | Scroll the description |
| **X** | Show the video or cover full screen |
| **Y** | More: everything you can do with the game and its list, with the button that does it from there |
| **B** | Go back to the list |

K'Os reads these details the first time you open a sheet of each system, so they do not slow down the library scan.

Time played runs from opening the game until you come back to K'Os, leaving out the time with the screen off and up to
twelve hours in a row. With the [in-game menu turned on](playing.md#turning-the-menu-on) and a single screen, it also
stops while another app is in front, and if you close the game in RetroArch it only counts up to then. Otherwise, time
spent in other apps before coming back to K'Os is added. It is kept only on the device.

### Hiding a game

In the sheet, **Y** › **Hide this game** takes it out of the lists, search, recent games, favourites and random game,
after asking you to confirm. It deletes and moves no file. To bring it back, unmark it in
**Settings › Library › Hidden games**.

<p align="center"><img src="../ficha-buscar-2.png" width="620" alt="The sheet of Advance Wars 2 with its details and description, and the search screen with its keyboard and results"></p>

## Finding a game

Search finds a game by name among all your systems, except the hidden ones. Hold **SELECT** in the system list or in
a game list, or press **Y** in the recent games.

Type part of the title with K'Os's keyboard; accents and capitals do not matter. Choose a result and K'Os takes you
to it in its system's list, ready to play with **A**.

| Button | What it does |
| --- | --- |
| **D-pad** | Move around the keyboard; **→** past its right edge goes to the results and **←** comes back |
| **A** | Type the key, or pick the highlighted result |
| **X** | Delete |
| **Y** | Type a space |
| **L1 / R1** | Move seven rows up or down the results |
| **START** | Open the first result for what you typed |
| **B** | Cancel |

## Recent games

**SELECT** in the system list shows the last ten games you opened, from any system, including the apps of your app
systems and leaving out hidden systems.

Each has a picture of the moment you closed it (in RetroArch, with **Resume where you left off** on; otherwise its
cover). With the in-game menu on and Android 11 or later, the picture grows into the game, right where it was. See
[carrying on where you left off](playing.md#carrying-on-where-you-left-off).

| Button | What it does |
| --- | --- |
| **A** | Carry on playing |
| **← →** | Choose a game |
| **L1 / R1** | Go to the first or the last one |
| **Y** | Find a game |
| **B** or **SELECT** | Go back |

If you have not played anything yet, **SELECT** opens the search straight away.

## Favourites and collections

A collection is a card in the system list that brings together games from any system.

Press **SELECT** on a game to mark it as a favourite, or to unmark it. The marked games make up the Favourites
collection by themselves, first in the system list. Your collections and app systems follow it, ahead of the other
systems.

To create a collection:

1. Go to **Settings › Library › New collection**.
2. Type a name and press **START**.
3. Search for the games with the keyboard, move to the list with **→**, mark them with **A** and press **B** when you are done.

Each game opens with the emulator of its own system. **Y** on a collection changes its name, games or colour, or
deletes it. Deleting takes a second press of **A**, and the games are left alone. The last row,
**K'Os settings**, opens the settings.

## App systems

An app system is a card made of Android apps instead of games, for example one for *Ports*.

Create it in **Settings › Library › New app system**: type a name and mark the apps. Each app shows its icon large and
opens like a game; hold **Y** on one to give it an image of your own.
Hold **X** to open **More**, with everything you can do with the app and its list.

As with collections, **Y** on the card changes its name, apps or colour, or deletes it.

## Music

K'Os has a music player, last in the system list, for the songs you keep on the device.

Put them in a folder named `Music`, `Musica` or `Música` at the root of the internal storage, the SD card or a USB
drive; subfolders are read too. It plays `mp3`, `ogg`, `flac`, `m4a`, `opus`, `wav` and `aac`.

The player shows the cover art (embedded, or a `cover`, `folder`, `front` or `album` image in the folder), the tags
and the progress, and can shuffle.

The music keeps playing while you browse K'Os, with a small capsule at the top that shows the current song, or that
it is paused. It pauses when a game or another app takes the screen, or the console sleeps, and carries on when you
come back. With two screens, a game opened on the other one leaves it playing.

| Button | What it does |
| --- | --- |
| **↑ ↓** | Choose a song |
| **L1 / R1** | Jump ten songs |
| **A** | Play or pause, or start the selected song |
| **← →** | Previous or next song |
| **X** | Turn shuffle on or off |
| **Y** | Look for music again |
| **START** | Open the equalizer |
| **B** or **SELECT** | Go back |
| **SELECT**, held | See the other buttons in the legend |

The equalizer has nine presets (Flat, Bass boost, Treble boost, Rock, Pop, Jazz, Electronic, Vocal and Manual) and
five bands, from 60 Hz to 14 kHz, of up to ±12 dB. **L1 / R1** change the preset, **← →** choose a band, **↑ ↓**
raise or lower it, and **B** or **START** close it and save.
