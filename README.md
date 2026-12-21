<p align="center"><img src="docs/icon-2.png" width="128" alt="K'Os"></p>

# K'Os Game Launcher

**English** · [Español](README.es.md)

**Your retro game collection, with its box art, in a lightweight app built to be used with a controller.**

K'Os is an Android app for handheld consoles: it sorts your games by system, downloads any missing
covers, applies image filters and opens each game in the right emulator. It is not a home launcher:
you install it and open it like any other app.

![System selector](docs/sistemas-10.png)

## In motion

| Retroid Pocket Classic | AYN Thor (two screens) |
| --- | --- |
| ![K'Os on the Retroid Pocket Classic: systems, game list and its views](docs/teaser-retroid.webp) | ![K'Os on the AYN Thor: systems on top and the box or cartridge below](docs/teaser-thor.webp) |

## Screenshots

| 3D carousel | Row | Column | Cube |
| --- | --- | --- | --- |
| ![3D carousel with reflection](docs/juegos-3d-5.png) | ![Row view](docs/juegos-fila-5.png) | ![Column view](docs/juegos-columna-5.png) | ![Cube view](docs/juegos-cubo-5.png) |

| Game Boy | Super Nintendo | Mega Drive | PlayStation |
| --- | --- | --- | --- |
| ![Game Boy cartridges with their real labels and the embossed Nintendo GAME BOY mark](docs/soporte-cartucho-4.png) | ![Super Nintendo cartridge with its real label](docs/soporte-snes-2.png) | ![Mega Drive cartridges](docs/soporte-megadrive-4.png) | ![PlayStation discs](docs/soporte-disco.png) |

| Neo Geo | CPS-1 | Arcade | Shell colours |
| --- | --- | --- | --- |
| ![Neo Geo cartridges, the same with a real photo or drawn](docs/soporte-neogeo.png) | ![CPS-1 board cases with the game cover](docs/soporte-cps1.png) | ![Arcade bartops](docs/soporte-arcade-2.png) | ![Pokémon Red, Crystal and Silver, each in the cartridge of its colour](docs/cartucho-color-2.png) |

| System options (Y) | General settings (START) |
| --- | --- |
| ![System options](docs/ajustes-sistema-6.png) | ![General settings](docs/ajustes-11.png) |

### Two handhelds, two setups

K'Os is tested on every release on an **AYN Thor** (two screens: the list on top and the showcase below), a **Retroid Pocket Classic** (one nearly square screen) and an **AYN Pocket Micro** (one small 3:2 screen); see [It adapts to your handheld](#it-adapts-to-your-handheld) below for how it fits each one.

**AYN Thor**

| Systems and the console box | Game Boy Color | Mega Drive with video | PlayStation 2 |
| --- | --- | --- | --- |
| ![System list on top and the console below](docs/dual-sistemas-3.png) | ![Game Boy Color boxes on top and the Wario Land 3 cartridge below](docs/thor-gbc.png) | ![Game list on top and the cartridge with its video below](docs/dual-juegos-3.png) | ![PlayStation 2 boxes on top and the disc below](docs/thor-ps2.png) |

**Retroid Pocket Classic**

| Game Boy Color | Super Nintendo |
| --- | --- |
| ![Game Boy Color boxes on the Retroid Pocket Classic](docs/retroid-gbc.png) | ![Super Nintendo boxes in the 3D carousel on the Retroid Pocket Classic](docs/retroid-snes.png) |

The screenshots show the app with a personal collection; box art and console images belong to their owners.

## It adapts to your handheld

K'Os is not built for one particular device: the whole interface is drawn to scale, so it fills a square screen, a 3:2,
a 4:3, a 16:9 or both screens of a dual-screen handheld the same way, with no bars and no tiny text. And whatever depends
on taste or screen size can be adjusted from the controller:

- **Any resolution and aspect ratio.** Tested on every release on an **AYN Thor** (two 1080p screens), a **Retroid Pocket Classic** (1240 × 1080, nearly square) and an **AYN Pocket Micro** (960 × 640, 3:2), and meant for any Android 8+ handheld with a controller.
- **System size** (small, medium or large) in the carousel, or a **grid** of two, three or four rows to see them all at once.
- **System logo position** (higher, default or lower): higher leaves room for big cards on short screens; lower brings it next to them.
- **Game size** (cartridges, discs and covers) in every view, and separately for the list and the showcase on dual-screen handhelds.
- **Four themes**: dark, light, OLED (pure black, which costs nothing on OLED panels) and **Pop**, with a bright two-colour background for each console; and in-game bezels in colour or black.
- **Six system card styles** (text, logo, controller, console, **colour tile** or **realistic**), with or without the background box.

  ![Realistic style: controllers and consoles with volume in the carousel](docs/tarjetas-realistas.png)

  | | |
  |:---:|:---:|
  | ![Grid in the Realistic style, with the Favourites logo and the consoles](docs/realista-cuadricula.png) | ![Arcade boards with their stick in each colour, PICO-8 and Music with its logo](docs/realista-recreativas.png) |
  | ![Systems settings: Realistic card style and, below it, the model of each console](docs/modelo-consola.png) | ![Two screens: systems on top and the chosen console large below](docs/dual-realista.png) |

  With two screens, the lower one keeps showing the console of the chosen system, and for handhelds it shows **the box it was sold in**: Game Boy, Game Boy Color, Game Boy Advance, Nintendo DS, Nintendo 3DS, Switch, Game Gear, PSP and Neo Geo Pocket Color. For Nintendo DS and 3DS the box is that of the chosen model (DSi XL or DS Lite, 3DS or New 3DS XL). PICO-8 and Switch 2, which have no box, show the realistic image of the console, large.

  ![Two screens: the Game Boy on top and its box below](docs/dual-caja.png)

- **Clock and battery** at the top, each one can be hidden (**Settings › Look**).
- **Hide systems** you don't use (**Y** › *Hide this system*); **Settings › Systems › Hidden systems** brings them back. Their games are not touched.
- **Button letters to match your pad** (**Settings › Look › Button letters**): Xbox (A below) or Nintendo (B below), so the legend shows the letter printed on your handheld. Only the letters change; every button does the same.
- **Four game views** and **ten kinds of picture** (cover, 3D box, cartridge or disc, mix image, screenshot, title, marquee…), switched on the fly with **Y** and **L2 / R2**.
- **For modest handhelds**: glow and animations, the floor reflection, videos and the button legend can each be turned off; at rest K'Os uses nothing.
- **One or two screens**: with two, one carries the list and the other the showcase, **R3** swaps them and each system opens its games on the one you choose.
- **Six languages** and full controller navigation: you never need to touch the screen.

## Features

- **Automatic library.** Reads the `Roms/<system>` folders on the SD card and internal storage,
  using ES-DE folder names. Nothing to configure.
- **Four game views**, switched with **Y** or in **Settings › Games › View**: row, column, rotating cube and cartridge or disc. Favourites, and sorting by name,
  favourites or recently played.
- **The picture you want for each game** (**Settings › Games › Image**): cover, the downloaded 3D box (with its real spine),
  a perspective carousel with boxes K'Os builds from the cover, cartridge or disc, mix image, screenshot, title screen, marquee, fan art
  or back cover. Only the kinds you have are listed, they work in row, column and cube, and a game without that picture shows its cover. Uses
  the images you already have (ES-DE, `.media` folders) and downloads the missing ones.

  ![Downloaded 3D boxes in the game list](docs/cajas-3d-reales.png)

  In the list, **L2 / R2** step from one picture to the next without opening the settings, and a notice says which one is on.

  ![Mix image, screenshot and marquee in the game list](docs/imagenes-juego.png)
- **Cartridge or disc view**: each game shown as its physical medium, with its cover as the label.
  Every system has its own shape, drawn in code after the real thing: Game Boy, Game Boy Advance,
  NES, SNES, Nintendo 64, DS, 3DS, Switch, Switch 2, Mega Drive, 32X, Master System, Game Gear, HuCard, Neo Geo and Neo Geo
  Pocket cartridges, CDs, GameCube mini discs and UMDs, the CPS-1 and CPS-2 B-board cases, the CPS-3, Naomi and Atomiswave cartridges and a bartop
  cabinet for Arcade, with the game's ES-DE marquee image (or its title) on the marquee and its picture on the screen. Wide cartridges (Mega Drive, 32X, CPS-3, Naomi) stand upright so the whole cover fits, and
  Master System carts carry the game name on their red strip. All games of a system share the same
  size and shape, and elongated carts are drawn a bit larger so every system looks about the same size. If your collection has a real
  picture of the medium (ES-DE `physicalmedia`), that one is shown instead, with the thickness and back of the drawn one; the Super Nintendo and Mega Drive ones are traced from those pictures, so you cannot tell which games have one. It is the fourth view on **Y**, or
  the default for every view in **Settings › Games › Image**. Each cartridge system also has its own option (**Y** in the system list) to
  fill the label with the cover, cropping it, or to show the whole cover, and wide cartridges can be
  shown upright or lying down as the original.
- **Per-system filters and framing.** Light CRT and LCD filters, pixel perfect, bezel or stretched image. The CRT scanlines adapt to each screen's resolution, so they come out even on small ones too.
- **OLED-friendly bezels.** Bezels can be coloured or pure black, to avoid burn-in (**Settings › Emulation › Bezels**).
- **System cards** with text, logo, controller or console art, or as a **colour tile**, your choice. Controllers are the real one of each system, all in the same style; handhelds show the console and arcade boards and PICO-8, which have no controller or console of their own, get a drawing made by the app (arcade stick, cabinet or handheld) in each one's colour. Controller and console cards can drop the box behind them (**Settings › Systems › Card background**) and show just the drawing. The colour tile is a rounded square in the system's colour, like the icons of the settings, with its logo in white on top, in the carousel and in the grid; systems without a logo, or whose logo would turn into a blob in one colour, show their short name. The logo of the selected system sits above the cards, and its game count on the top line, between the time and the battery. The **Realistic** style swaps the flat drawing for an image with volume of each system's real controller (the console for handhelds, an arcade stick in each board's colour for arcade systems), all with the same lighting and finish; Favourites and Music get their own image too (a star and a pocket player), and collections keep their drawing. They are downloaded once from the K'Os repository, like the rest of the art. For Game Boy Color, Nintendo DS and Nintendo 3DS you pick the model in **Settings › Systems › Console model**, right under the card style, or in the system's own settings (**Y**); the option only shows up with the Realistic style selected: seven Game Boy Color colours, including clear purple, blue DSi XL or white DS Lite, and blue 3DS or grey New 3DS XL.

- **Systems menu as a carousel or a grid** (**Settings › Systems › Layout**). **Logo position** moves the system logo up or down above the cards, and **Game count** puts the number of games at the top, under the cards or on each card's colour strip. The grid lays every system out in tiles, like a console's home menu, moved with the d-pad (**L1 / R1** jump three columns). The tiles follow the theme: anthracite tinted with each system's colour in the dark one, near-black in OLED, white in the light one and in the system's bright colour in Pop. **Size** makes the cards of the carousel smaller, or adds rows to the grid (two, three or four). **Settings › Games › Size** does the same with the cartridges, discs and covers of the games list, in every view (small, medium or large).
- **Two screens** (AYN Thor and the like). One screen carries the list and the other the showcase: the system's console, or the cartridge or disc of the selected game, large. **R3** swaps them. **Settings › Two screens › Image** chooses what the showcase shows, apart from the list: any of the pictures above; its size is set below, in **Size** (small, medium or large, which fills the screen), and **List size** shrinks the games when the list is on the other screen. Each system opens its games on the screen you choose (**Y** › *Game screen*; the main one by default): the legend shows it with ▲ or ▼, and holding **A** opens the game on the other one. While playing, the free screen dims after a few seconds and turns off at ten; a button or a tap wakes it. Turn it off or invert it in **Settings › Two screens › Second screen**.
- **Game videos.** If your collection has videos (ES-DE `videos`), the one of the selected game plays where its cover is after the wait you choose in **Settings › Games** (at once, 1, 2, 3, 5 or 10 seconds), or never; **Video sound** mutes them (full screen always has sound, and with K'Os music on none do). **X** on a game opens its sheet and **X** again shows the video full screen; with two screens, Nintendo DS videos are split: the top screen on top and the bottom one below. On real cartridge pictures too, the video plays where the label is, and grows or shrinks with the cartridge.
- **Launch animation.** Everything else fades out, the cartridge spins round in 3D and drops into the slot that rises at the bottom, catching on the contacts before it clicks into place (and clicks again coming out when you return; turn the sounds off in **Settings › Games › Cartridge sounds**); the disc spins up instead. The screen closes in a circle, covering the emulator's start, and opens the same way when you come back; with covers or boxes, where there is no cartridge to show, the circle closes on its own so the jump is never seen.
- **Fast start.** With the in-game menu turned on, the emulator starts loading as soon as you press **A**, underneath the animation: when the cartridge clicks in, the game is already on screen (around 1.3 seconds with RetroArch on a Retroid Pocket Classic). If another game was still open in RetroArch or WatermelonDS, K'Os closes it first, out of sight; in RetroArch it is saved where it was, in WatermelonDS anything you had not saved is lost.
- **Cartridges with depth.** Drawn with the proportions and thickness of the originals, with their edge and back. NES, Super Nintendo, Nintendo 64, DS, Mega Drive, 32X, Master System, Game Gear, HuCard, Neo Geo, Neo Geo Pocket, CPS-1, CPS-2, CPS-3, Naomi and Atomiswave are redrawn from photos of the real ones, many with their own back; the Super Nintendo one has its front edges rounded and a flat back. Game Boy and Game Boy Color carry the embossed «Nintendo GAME BOY™» on the plastic, and Game Boy Advance «GAME BOY ADVANCE», as on the originals. The selected one sways for a few seconds and then rests, to save battery. On a touch screen you can turn it round by dragging with a finger (the disc spins on itself); let go and it returns to its place.

- **Music player**, last in the system list, with the songs in your `Music` folder, which keep playing in the background: cover art (embedded or from
  the album folder), tags, progress, shuffle and an **equalizer** with presets and manual bands.
- **Shell colours per game.** Cartridges that were sold in a special colour come out in it: Pokémon Red, Blue, Yellow, Gold, Silver and Crystal, Donkey Kong Land, the Game Boy Advance Pokémon games, Famicom Mini, the golden Zeldas and several dozen more, recognised by file name and region, in French, German and Italian too. The shades are taken from photos of the originals and the plastic has its finish: Gold and Silver carry glitter, Crystal is translucent blue with glitter and the Game Boy Advance Pokémon games are translucent. On Game Boy Color the ROM header says the rest: clear shell for games that only run on the Color, black for those that also run on the original Game Boy; when the ROM is compressed and cannot be read, the name decides. Finishes are drawn once per cartridge, so they cost no smoothness. The stock Game Boy cartridge is the neutral grey of the original and the Game Boy Color one, anthracite.
- **Recent games, and resuming where you left off.** **SELECT**, in the system list, shows the last ten
  games you opened, from any system, each with a picture of the moment you closed it (in RetroArch; with other
  emulators, its cover). Open it and the picture grows into the game, right where it was. In RetroArch, leaving a game from K'Os's menu saves the exact spot by
  itself, and opening it again takes you back there; *Restart game*, in the menu, starts over. Your own save
  slots are not touched. Turn it off in **Settings › Emulation › Resume where you left off**.

  ![The latest games, with a picture of where you left them](docs/recientes.png)
- **Find a game by name.** Hold **SELECT** in the system list or the game list, or press **Y** in the recent games, and type part of the title with K'Os' keyboard: it searches every game of every system you have not hidden, regardless of accents and capitals, and stays fast with thousands of games. Pick one and K'Os jumps to it in its system's list, ready to play with **A**. With nothing played yet, **SELECT** opens the search straight away.
- **Game sheet.** **X** on a game shows its sheet: the picture, the title and, if ES-DE has scraped them into its `gamelist.xml`, year, genre, developer, publisher, players, rating and the description, which scrolls with **↑ ↓**. **A** plays and **X** shows the video or cover full screen. Without that information it says so and suggests scraping the game with ES-DE. K'Os reads the information only the first time you open a sheet of each system, so it does not slow down the library scan.
  ![Game sheet with ES-DE's data and game search by name](docs/ficha-buscar.png)
- **Faster buttons.** On 2D consoles, RetroArch runs one frame ahead of what you press (*preemptive frames*, a
  single frame). It only repeats work when you press something, so it costs very little: on an AYN Thor it does not show on SNES or
  Mega Drive and adds 12 % CPU use on Game Boy Advance. Turn it off in **Settings › Emulation › Faster buttons**.
- **No RetroArch pop-ups.** Games opened from K'Os do not show its notices (saved, loaded, configuration…).
- **Collections and favourites.** Games marked with **SELECT** form the **Favourites** collection on
  their own, first in the system list. Favourites and Music have their own logo, with the name in K'Os' language. **Settings › Systems › New collection** creates others with games
  from any system: type a name and pick the games with a search and K'Os' own keyboard, driven with
  the d-pad. Each game opens with its own system's emulator. **Y** on a collection changes its name,
  games or colour, or deletes it (the games are left alone).

- **Your own app systems.** **Settings › Systems › New app system** creates a system from the Android
  apps you choose, for example one for *Ports*. Each app shows its icon large and opens like a game;
  holding **Y** gives it an image of your own.

- **Cartridge or disc image per system.** In the system settings (**Y** in the system list), **Cartridge or disc › Image** changes the picture on all its cartridges or discs at once: real label or cover (the default), cover only, mix image, screenshot, title screen, marquee, 3D box… It offers the ones ES-DE has downloaded for that system; a game with its own label keeps it, and games missing that image show the real label or the cover. If the game has a real photo of its cartridge (`physicalmedia`), the photo is shown only with the default option: picking another image puts your choice on the drawn cartridge. See [Real cartridge labels](#real-cartridge-labels).
- **What you change shows in the settings themselves.** In a system's settings, the preview on the left shows the cartridge with the chosen image, fill and position; on **Framing**, a small screen with the game at the size and shape it will have, and on **Console model**, the console. In the general settings, below the sections, the card appears when you change the **Style** or a console's model, and the game when you change its **Image**. Anything that changes the whole systems screen (layout, size, logo position, game count, card background, theme, background, accent, clock, battery and legend) shows in a **miniature of that screen**, which is the real one at scale. On these options the accept button moves to the next value instead of opening the list, so the sample stays in view.

  ![Miniature of the systems screen below the sections, with the grid just chosen](docs/ajustes-miniatura.png)

- **Your own cartridge.** Holding **Y** in the game list opens a panel with the cartridge of the chosen game and its options: shell colour (16 colours), finish (plain, glitter, translucent or both) and label. The label can be the cover, another image of the game from your collection or any image on the console (**Own image**), which is copied to `ES-DE/downloaded_media/<system>/labels/` and kept; you can also drop your own images there, named like the ROM. Every change shows at once, and **Reset** goes back to automatic.
- **Themes.** Pop (the one a fresh install starts with), dark, light and OLED (pure black), in **Settings › Look › Theme**. Pop paints the background with a static gradient of two bright colours from each console's palette (grey consoles get a lively colour taken from their own), tints settings and panels with the system's colour and keeps white text readable on every colour. It costs the same as the others: nothing moves at rest.
- **Your own colours.** **Settings › Look › Background** picks the background colours: each console's own, or one of twelve pairs shared by all (Sunset, Lava, Honey, Lime, Forest, Aurora, Ocean, Midnight, Galaxy, Neon, Bubblegum and Graphite). They show in full in Pop and softly in Dark and Light; OLED stays black. **Accent** changes the colour of the selected item, the switches and the glow: automatic (to go with the background), each console's, or one of nine colours. Cartridges and cards do not change.
  ![Pop's twelve backgrounds, from Sunset to Graphite](docs/fondos.png)
- **Your own background.** **Background › Custom** opens an editor over the background itself: a **solid** colour, **two colours** (top and bottom) or one in each of the **four corners**, blended into a gradient. Each colour has its hue, strength and brightness, and changes show at once on the whole screen; **L1 / R1** go from one corner to the next. Brightness stops where text would no longer be readable. Come back to it in **Background colours**.
- **Your own typeface.** **Settings › Look › Typeface** changes the lettering of the whole interface, the in-game menu included: the system's own (the default) or one of ten bundled typefaces, from rounded (Baloo 2, Lilita One) to arcade pixels (Press Start 2P). Wide ones are drawn a little smaller so texts still fit.

  ![Settings in Baloo 2 and in Press Start 2P](docs/tipografias.png)
- **Hidden systems.** In a system's options (**Y**), *Hide this system* takes it out of the systems menu, favourites, collections and recent games; its files stay where they are. **Settings › Systems › Hidden systems** lists every system found: the marked ones stay hidden, unmark them to bring them back.
- **Glow & animations.** The selected system or game gets an aura in its system's colour, bounces in, catches a sweep of light and floats gently for a few seconds after each button press, then rests, so it costs nothing while idle. The other items fade back for depth, the **A** key glows and each key of the legend lights up when you press its button. The in-game menu (**SELECT + START**) shares the same look. Backgrounds get studio lighting with each console's palette, and menus, the button legend and the status bar have a cleaner finish. Turn the effects off in **Settings › Look › Glow & animations** for a static look; on the OLED theme the background stays pure black and only the selection glows.
- **Game boxes with depth.** In the 3D carousel, covers are boxes with the real proportions of each system: Game Boy, NES or Super Nintendo cardboard (landscape), DVD case, CD case, Mega Drive, Master System, Nintendo DS or PSP… and a box of their own for arcade boards (Arcade, CPS, Naomi, Atomiswave) and Pico-8, which never had one. The ones at the sides show their edge, tinted with the main colour of each cover, and get smaller the further away they are. When a cover does not have the shape of its system's box, the cover wins. The floor reflection, spine included, can be turned off in **Settings › Look** for smoother scrolling on modest handhelds.
- **Start-up animation** that covers the screen while the library loads. When the console wakes from sleep, the screen dissolves into tiles the same way, without the logo; with two screens, both do it together.
- **Library ready at once.** K'Os keeps a copy of the last scan in its own private folder, so on start-up your systems and games appear straight away while it checks the storage behind; if something changed, the list updates by itself and stays on the system and game you had selected. It never touches your games or media, and it scans as usual if the copy no longer matches (another SD card, no access, or a damaged copy).
- **In-game shortcuts**: quit to the launcher, save and load state, and a menu over standalone emulators.
- **Updates from inside the app.** K'Os checks GitHub for a new release and installs it from settings.
- **Emulator of your choice per system**, with a warning when the chosen one is not installed.
- **Any emulator, without waiting for an update.** Pick any installed app with the controller, choose how K'Os hands it the game and test it with a game; or paste a launch command published for ES-DE, Daijishō, Pegasus or Beacon into `emulators.json` (see [Your own emulators](#your-own-emulators-emulatorsjson)).
- **Status bar** with time, battery, Wi-Fi and Bluetooth. **Settings › Look › Clock** and **Battery** hide either side; with both hidden it stops listening to the system.
- **4:3 and widescreen displays.** The interface scales itself to any resolution.
- **Button legend** drawn as key caps at the bottom of each screen; it can be hidden in settings.
- **Clear settings.** Seven sections (Look, Systems, Games, Emulation, Two screens, Scraper and K'Os); every section and option has its own coloured icon, groups are titled, and everything works with the d-pad and **A**. Only what can be used is shown: the console model appears with realistic cards, the card background with the drawn styles, video sound when videos are on and, with two screens, the options of the chosen mode (list or showcase).
- **Clean start without a cartridge.** In cover views, opening a game closes the screen in a circle, holds black while the emulator starts underneath and slowly dissolves into tiles once the game is in front (with the in-game menu enabled).
- **Arcade boards without cabinets.** For CPS-1, CPS-2, CPS-3, Naomi and Arcade, ScreenScraper's "physical media" picture is a photo of the cabinet: K'Os neither uses nor downloads it and always shows its own cartridge or board with the cover. The Neo Geo cartridge is traced from the real photos (measurements, matte black and ridges), so you cannot tell which games have one.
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
| Nintendo | Game Boy, Game Boy Color, Game Boy Advance, NES, Super Nintendo, Nintendo 64, Nintendo DS, Nintendo 3DS, GameCube, Wii, Nintendo Switch, Nintendo Switch 2 |
| Sega | Master System, Mega Drive, Game Gear, 32X, Dreamcast, Naomi, Naomi 2, Atomiswave |
| Sony | PlayStation, PlayStation 2, PSP |
| Others | PC Engine / TurboGrafx-16, Neo Geo, Neo Geo Pocket Color, Arcade, CPS (mixed, or split into CPS-1, CPS-2 and CPS-3), PICO-8 |

### Emulators

Emulators are installed separately; K'Os only opens the game in them. Each system has a default
emulator and, where it makes sense, alternatives: press **Y** on a system and change the
**Emulator** row. The choice is saved per system.

| System | Default | Alternatives |
| --- | --- | --- |
| Game Boy / Game Boy Color | RetroArch · mGBA | Gambatte, SameBoy |
| Game Boy Advance | RetroArch · mGBA | VBA-M |
| NES | RetroArch · FCEUmm | Nestopia, Mesen |
| Super Nintendo | RetroArch · Snes9x | Snes9x 2010, bsnes |
| Nintendo 64 | RetroArch · Mupen64Plus-Next | ParaLLEl N64, Mupen64Plus FZ |
| Nintendo DS | RetroArch · melonDS DS | melonDS (core), DeSmuME, melonDS (app), WatermelonDS |
| Nintendo 3DS | Azahar | — |
| Nintendo Switch | Eden | Eden Nightly |
| Nintendo Switch 2 | nx2arm (opens the app; pick the game there) | — |
| GameCube / Wii | Dolphin | RetroArch · Dolphin |
| Master System / Mega Drive | RetroArch · Genesis Plus GX | PicoDrive |
| Game Gear | RetroArch · Genesis Plus GX | — |
| Sega 32X | RetroArch · PicoDrive | — |
| Dreamcast / Naomi / Naomi 2 / Atomiswave | RetroArch · Flycast | Flycast (app), Redream |
| PlayStation | DuckStation | SwanStation, PCSX-ReARMed, Beetle PSX HW |
| PlayStation 2 | AetherSX2 | — |
| PSP | PPSSPP | PPSSPP Gold, RetroArch · PPSSPP |
| PC Engine / TurboGrafx-16 | RetroArch · Beetle PCE Fast | Beetle PCE |
| Neo Geo Pocket Color | RetroArch · Beetle NeoPop | RACE |
| Neo Geo / Arcade / CPS | RetroArch · FinalBurn Neo | MAME 2003-Plus |
| PICO-8 | RetroArch · Retro8 | — |

An emulator K'Os does not know? The **Other app** row lets you add any installed app as
that system's emulator, all with the controller and without typing:

1. Pick the app from the list of installed apps.
2. Pick how K'Os hands it the game: **Open the game** (the usual way: the game as a
   document from the folder you gave access to), **Shared file** (a read-only link made
   by K'Os just for that game; no folder permission needed, single-file games only), **Send the file
   path** (the path in a `ROM` extra, for apps with access to all files) or **Only open the app**
   (you pick the game inside it). Launch recipes for that app found in `emulators.json` are listed
   first. K'Os looks for the app's screen that opens documents and uses it when there is one.
3. K'Os saves the choice in `emulators.json`, makes it the system's emulator and takes you to
   **Test with a game**, which opens the selected game with it. If it does not start, go back to
   **Other app**, pick the same app and try another way.

**←** on **Other app** removes the one in use if it was made there (recipes you wrote yourself in
`emulators.json` are never deleted from K'Os). If the app does not take games from other apps, K'Os
opens it without one and tells you. The chosen emulator is remembered by a fixed id, not by its
name, so two emulators with the same name never get mixed up.

#### Your own emulators: emulators.json

Each launch recipe lives in `Android/data/com.kos.app/files/emulators.json`, a plain text file you can
edit and share. K'Os reads it on start and again when you come back to it if the file changed. If the
file has a mistake, K'Os does not use it and never overwrites it: it renames it to
`emulators-broken-<number>.json` and tells you; fix it and rename it back. An entry K'Os cannot
understand is skipped with a message naming what is not supported, and the rest still work.
Comments (`//`, `#`) are accepted, but when K'Os saves a choice made with the controller it rewrites
the file without them: before that, if the file has your own comments or layout, it keeps it as it
was in `emulators.json.bak`.

Each entry has a `name`, the `systems` it is offered for (the folder names, like `psp` or `nes`), the
`package`, and either loose fields or a single `command`:

- Loose fields: `activity` (relative like `.Main` or full; empty lets Android choose), `action`
  (`android.intent.action.VIEW` by default when there is `data`), `data`, `mime`, `categories`,
  `extras` (text, `true`/`false`, whole numbers or lists) and `clearTask` (default `true`),
  `clearTop`, `noHistory`. An optional `id` keeps your choice if you rename the entry.
- `command`: a line copied from another frontend. Both styles work. *am start* style (with or
  without `am start`): `-n package/activity`, `-a`, `-d`, `-t`, `-c`, `-e`/`--es`, `--ez`, `--ei`,
  `--el`, `--eu`, `--esa`, `--activity-clear-task`, `--activity-clear-top`,
  `--activity-no-history` (`--user` and `-W` are ignored). ES-DE style: `%ACTION%=`, `%DATA%=`,
  `%CATEGORY%=`, `%MIMETYPE%=`, `%EXTRA_name%=`, `%EXTRABOOL_name%=`, `%EXTRAINTEGER_name%=`,
  `%EXTRAARRAY_name%=` and `%ACTIVITY_CLEAR_TASK%`, `%ACTIVITY_CLEAR_TOP%`,
  `%ACTIVITY_NO_HISTORY%`; `%EMULATOR_...%` is skipped, so give `package` and `activity` as fields.
  With a command, the task is only cleared if the command says so.
- `core` with no `package` adds a RetroArch core to the systems listed, with save states and the
  in-game menu like the built-in ones.

What K'Os puts in place of each marker when it opens a game:

| Marker | Also written as | Becomes |
| --- | --- | --- |
| `{rom}` | `%ROM%`, `{file.path}`, `{file_path}` | Full path of the game (only for apps with access to all files) |
| `{romsaf}` | `%ROMSAF%`, `{file.uri}`, `{file_uri}` | The game as a document from the folder you gave K'Os access to; asks for that folder the first time |
| `{romprovider}` | `%ROMPROVIDER%` | A read-only link made by K'Os for that game only; no folder needed, single-file games |
| `{name}` / `{basename}` / `{romdir}` | `%FILENAME%`, `{file.name}` / `%BASENAME%`, `{file.basename}` / `%GAMEDIR%`, `{file.dir}` | File name, name without extension, folder |
| `{pkg}` | `%ANDROIDPACKAGE%` | The emulator's package |

`%INTERNALDATA%` and `%EXTERNALDATA%` become `/data/user/0` and `/storage/emulated/0`. Not supported,
and reported when found: `%INJECT%`, `%FILEINJECT%`, `%ANDROIDAPP%`, `%ROMPATH%`, the `...RAW` variables,
Daijishō tags (`{tags....}`), Pegasus `{env....}`, `am` options not listed above (such as `-S` or `-f`)
and `file://` links, which Android does not let one app pass to another. Only the game itself is ever
shared with the emulator, read-only.

Example with the three kinds of entry:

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

If the chosen app is not installed, K'Os says so instead of failing silently, and the settings row
shows it as *not installed*. RetroArch cores are downloaded from RetroArch itself (*Load Core →
Download a Core*); if a game comes straight back or stays black, K'Os reminds you which core is
probably missing.

## Controls

The letters are Android's and Xbox's (A below, B on the right). If your handheld prints them the Nintendo way, **Settings › Look › Button letters › Nintendo** swaps them across the whole interface (A↔B, X↔Y) without changing what each button does.

| Button | Systems | Games |
| --- | --- | --- |
| **A** | Open system | Play (held, with two screens: on the other screen) |
| **B** | — | Back |
| **X** | Rescan games | Game sheet; **X** again shows the video or cover full screen (held: search this game's media) |
| **Y** | Emulator, filter and framing for that system | Change view |
| **L1 / R1** | Jump 3 | Previous / next letter (in A–Z; otherwise jump 10) |
| **L2 / R2** | — | Previous / next picture (cover, 3D box, mix, screenshot…) |
| **SELECT** | Recent games (held: find a game) | Favourite (held: find a game) |
| **START** | General settings | General settings |
| **R3** | Swap the two screens | Swap the two screens |

With the systems menu as a grid, the d-pad moves through the tiles in every direction.

Settings take the whole screen. The general ones (**START**) have their sections on the left (*Look*, *Systems*, *Games*, *Scraper* and *K'Os*, plus *Two screens* on consoles that have them), and need only the d-pad: **↑ ↓** pick a section, **→** enters its options, **A** changes the selected one and **←** or **B** go back to the sections (**L1 / R1** still jump between them). Those of a system (**Y**) show its logo and the cartridge of the selected game, which changes at once with each option, and **L1 / R1** go to the next system without leaving. Each option shows its values at a glance (in those of a system **← →** change them too), **A** opens the list when there are many, and the bottom line explains what it does.

In the music player: **A** play/pause, **← →** previous/next, **X** shuffle, **Y** rescan,
**START** equalizer (**L1 / R1** preset, **← →** band, **↑ ↓** gain).

In the recent games, **Y** finds a game by name. In the game sheet: **↑ ↓** scroll the description, **A** play, **X** video or cover full screen, **B** back.

## In-game controls

**SELECT + START** in a game opens the K'Os menu on top of it, with the game paused:

- **Continue** — back to the game (B does the same).
- **Save state** and **Load state** — in RetroArch, on the quick-save slot.
- **Turbo** — in RetroArch, the game at four times its speed, to grind or skip waits; the menu shows
  whether it is on (×4). Every game starts at normal speed.
- **Filter** and **Framing** — on RetroArch systems. They take effect at once when you return to
  the game, without restarting it. Adding or removing the bezel (and framing on arcade) needs
  RetroArch reopened: *Apply changes* shows up then and reopens it at the same point in a couple of
  seconds.
- **Restart game** — closes it and opens it again from the beginning.
- **Exit to K'Os** — saves where you were (in RetroArch), closes the game and returns to the launcher.

Keep both buttons held about a second to exit directly, skipping the menu.

![In-game menu](docs/menu-juego-2.png)

### It has to be turned on once

Android only lets an app see button presses while another app is in front through an accessibility
service, and that permission must be granted by hand by each person. If you downloaded K'Os, do this once:

![K'Os prompt to turn on the in-game menu](docs/aviso-menu.png)

1. K'Os offers it the first time you open it (press **A**); it is also under **START → In-game
   menu**. Android's accessibility screen opens.
2. Turn on **K'Os** in the list and accept the warning.
3. If Android says the setting is restricted (Android 13+ with APKs installed by hand), open the
   K'Os *App info* screen, tap **⋮ → Allow restricted settings**, and repeat step 2.

**If K'Os is not in the list** (this happens on the **Retroid Pocket Classic**, whose accessibility
screen does not show installed apps), you can play with RetroArch's menu without doing anything. If
you prefer the K'Os one, turn it on once from a computer:

1. On the console, turn on *USB debugging* in the developer options and connect it over USB.
2. On the computer, with [ADB](https://developer.android.com/tools/releases/platform-tools), run:

   ```
   adb shell pm grant com.kos.app android.permission.WRITE_SECURE_SETTINGS
   ```

3. In K'Os, open **START → In-game menu** and press **A**: it turns on right away.

With that permission K'Os also brings the menu back by itself when Android turns it off after a force
stop (Android 11 or later). It is used for nothing else, leaves other accessibility services alone and, if you turn
the menu off by hand, does not switch it back on by itself. Uninstalling removes the permission.

What the service does and does not do: it watches SELECT and START and which app is in front, and
taps invisible spots in RetroArch's corners when you choose to save, load, turbo or change the picture. It never keeps
a button press for itself, does not read the screen and sends nothing anywhere. You
can turn it off whenever you like in Android's accessibility settings.

**If you do not turn it on** (or K'Os is not in the list), nothing else is needed: in RetroArch,
SELECT + START opens RetroArch's own menu to save, load, restart or quit, and SELECT + X closes the
game directly. Standalone emulators are left from their own menu.

### RetroArch shortcuts

Each time you open a game, K'Os writes these shortcuts into the RetroArch configuration it keeps for
that system; they work with or without the service:

| Combo | Action |
| --- | --- |
| **SELECT + R1** | Save state |
| **SELECT + L1** | Load state |
| **SELECT + X** | RetroArch quick menu (aspect ratio, shaders, cheats…); without the service, closes the game |

The game's own save is flushed to disk every few seconds, so exiting from the menu loses nothing. If
you keep your own RetroArch override for a games folder, K'Os leaves it alone and the shortcuts are
not added there.

### How save, load and apply work

Android does not let an app press buttons in another one, and RetroArch for Android takes no
commands from outside. What an accessibility service can do is touch the screen, so K'Os gives
RetroArch an invisible touch layer with five tiny zones in the corners (save top left, load top
right, reload the picture bottom left, turbo bottom right and exit, next to the reload one, which needs two taps in a row) and taps them for you. Touching exactly there with a finger
does the same.

Filter and framing are a shader: K'Os writes the new one and asks RetroArch to load it, which is
why they change live. On systems with a known resolution the shader itself fits the picture to the
screen; it costs very little (on SNES, the GPU of a Retroid Pocket Classic goes from 9 % with no
filter to 12 % with LCD and 17 % with CRT).

*Apply changes* saves the game to a separate state, reopens RetroArch with the new picture and
loads it by itself; your quick save is left as it was. It needs RetroArch to keep its states in the
usual folder (`RetroArch/states`); otherwise the game restarts from the beginning.

### Game language

Some games pick their language from the console's. The first time you open a game, K'Os sets the
RetroArch cores that come fixed to English (Flycast, Dolphin and melonDS) to its own language, once: if
you change it in RetroArch afterwards, it stays as you leave it. melonDS DS, DeSmuME and PPSSPP already
follow RetroArch's language. The first three have no Portuguese, so nothing is changed there.

Standalone emulators keep their settings where no other app can write, so it has to be chosen in each
one: Flycast, Dolphin, Azahar, Eden, Cemu, melonDS and WatermelonDS ship in English; PPSSPP follows
Android's language; on PlayStation 2 it is chosen inside the BIOS itself. Game Boy, NES, SNES, Nintendo
64, Mega Drive and PlayStation have no system language: the game's version or its menu decides.

### Limits worth knowing

- Resuming where you left off needs you to leave from K'Os's menu (SELECT + START). If you leave with the home
  button, the game stays behind and is saved when you open another; if the console is turned off first, what
  you saved inside the game is kept. A state older than that save is not loaded, so it never overwrites it.
- RetroArch is really closed when you exit from the menu. Standalone emulators are not: since
  Android 14 no ordinary app may close another one, so they stay suspended in the background (using
  no CPU) until Android needs the memory or you open another game with them. Up to Android 13 K'Os
  closes them.
- Save states, resuming, turbo and image options of standalone emulators are handled in their own menus: they do
  not let another app trigger them.

## Android TV

There is a second APK for televisions and TV boxes with Android TV or Google TV: **`KOs_tv_android.apk`**. It is
the same K'Os with more emulator cores inside, so a TV with nothing else installed can already play. It is a
**preview**: so far it has been tested on one TV (a TCL with Google TV, Android 14, 32-bit) and with its remote.

What the TV version has:

- **It shows up on the TV home screen** with its own banner, and runs on 32-bit and 64-bit TVs.
- **Games run inside K'Os**, with no RetroArch or other emulator to install. Built-in cores: **Game Boy, Game Boy
  Color and Game Boy Advance** (mGBA, Gambatte), **NES** (FCEUmm), **PlayStation** (PCSX-ReARMed) and **PC Engine / TurboGrafx-16** (Beetle PCE Fast). Each system uses
  its built-in core when its usual emulator is not installed; you can choose in the system's options (**Emulator**). Other
  systems still need their emulator, as on a handheld. Games packed as **`.zip` or `.7z`** open too: K'Os unpacks the
  ROM first (arcade sets are passed as they are).
- **Optional cores**: Super Nintendo (Snes9x), Mega Drive, Master System and Game Gear (Genesis Plus GX) and Neo Geo
  and arcade (FinalBurn Neo) are not inside the APK because of their non-commercial licence; the system's options
  offer to download them, with a notice, and to delete them again.
- **In-game menu**: continue, four save-state slots, disc change, image filter (CRT, LCD, zFast CRT, CRT-Pi,
  CRT EasyMode…), the core's own options, restart and exit. When a core has many options (PlayStation has over a
  hundred) they come grouped by category, and holding the D-pad keeps scrolling through the lists. A second
  gamepad plays as player 2. It opens with **BACK** on the remote or
  **SELECT + START** on a gamepad. Battery saves go to `RetroArch/saves` (the same files RetroArch uses) and states
  to `RetroArch/kos/states`. BIOS files are read from `RetroArch/system` (PlayStation plays better with one; PC Engine CD games need `syscard3.pce`).
- **Remote control navigation**: arrows and **OK** to move and open, **BACK** to go back, **MENU** for the settings,
  and holding **OK** for a system's options. The button legend shows the remote's keys.
- **Web panel** (**Settings › K'Os › Web panel**): the TV shows an address, a PIN and a QR code; open it from a
  computer or phone on the same network to see the free space, upload and delete games and BIOS files, see the
  installed apps, uninstall one or send an APK to install (the TV always asks before installing or uninstalling), and
  save or restore K'Os's settings as a file (no passwords or paths in it). It is plain HTTP for your own
  network only, and it closes when you leave the screen.
- **PlayStation**: the built-in core (PCSX-ReARMed) doubles the resolution of 3D games with **Core options ›
  GPU Plugin › Enhanced Resolution**; on the test TV it holds 60 fps. To upscale with Vulkan, K'Os also
  recognises the **32-bit RetroArch** (`com.retroarch.ra32`), the one that installs on 32-bit TVs, and offers its
  cores under **Emulator**.
- **Lighter on a TV**: K'Os notices it is running on a TV and paints its background and effects in a cheaper way,
  and frees its images while a game runs. Game videos start switched off on a TV (**Settings › Games**). Handhelds are
  not affected.

Things to know:

- The TV version only updates itself from a release that carries its own APK; for now, install new versions by hand.
- An APK made only for 64-bit will not install on a 32-bit TV; the web panel says so when you upload one.
- From Android 14 on, K'Os cannot close other apps that stay in the background; the system does that on its own.

The built-in engine (mGBA and FCEUmm), its in-game menu, compressed games, the optional cores and the web panel are in the handheld APK too.

## Installation

1. Download the APK from [Releases](https://github.com/Kristianesp/kos-game-launcher/releases)
   (or build it, see below) and install it on the device.
2. On first launch, press **A** and grant file access so it can read your games: *Allow access to all files*
   on Android 11 and later, Android's storage permission on Android 8 to 10.
3. Put your games in `Roms/<system>` using ES-DE folder names (`gb`, `snes`, `psx`…). If K'Os finds
   none, **X** searches again and **START** opens the general settings.

### Updates

Every time it starts, K'Os asks GitHub whether there is a newer release and, if so, offers to install it:
**A** downloads the APK and hands it to the Android installer, which asks for confirmation (the first time,
also for permission to install apps from K'Os); **B** leaves it for the next start. If the WiFi is not up yet
it tries again, and coming back to K'Os more than ten minutes later it checks once more. In **START → K'Os › Update** you can
check by hand. Android only accepts the update if it is signed with the same key
as the installed version. The 0.1 beta has no updater and was signed with a different key:
uninstall it and install 0.2 by hand once (favourites and settings start from scratch).

### Building

You need the Android SDK and JDK 17.

```
./gradlew assembleRelease
```

The APK is written to `app/build/outputs/apk/release/`; `./gradlew assembleTv` builds the TV one
(`app/build/outputs/apk/tv/KOs_tv_android.apk`). Without a signing key it is signed with the
machine's debug key, so it will not install over an official release. To use your own key, create
`keystore.properties` in the project root (ignored by git) with `storeFile`, `storePassword`,
`keyAlias` and `keyPassword`, or point `KOS_KEYSTORE_PROPERTIES` to such a file.

## Covers and ScreenScraper

**Settings › Scraper** downloads the media of your games from
[ScreenScraper](https://www.screenscraper.fr) with your own account:

![Scraper settings](docs/ajustes-scraper-2.png)

- **What to download**, one switch each: covers, 3D boxes, cartridge or disc, cartridge labels,
  logos, screenshots, title screens, fan art and videos (these take a lot of space and are off by
  default). Everything goes to the ES-DE folders (`ES-DE/downloaded_media/<system>/covers`,
  `3dboxes`, `physicalmedia`, `marquees`…), so ES-DE sees it too. **An existing file is never
  replaced**: your covers, 3D boxes and the rest are kept as they are.
- **When**: on opening K'Os on Wi-Fi (starting with the system you are viewing), or only with the
  **Search now** buttons, for the system you are on or for all of them.
- **Preferred region** for the images when a game has several: automatic (from your file),
  Europe, USA, Japan or Spain.
- **Black screen while downloading**: if you touch nothing for the time set in **Settings › Scraper › Black screen** (20 seconds, or never), the screens go black (off, on an OLED) and the download goes on without the console going to sleep, except below 15 % battery when unplugged. The first button only wakes them. **Turn on now** blacks them out at once, downloading or not.

- **One game**: hold **X** in the game list. If it is not found, type its title with K'Os' keyboard
  and pick the right one from the results.

Set your account in **Settings › Scraper › ScreenScraper account**: K'Os asks for the user and password with
its own keyboard (**Y** goes from lower case to capitals and symbols, **SELECT** shows the password), checks
them with ScreenScraper and saves them only if they are right. An empty user removes the account.

They are stored unencrypted, only on the device, in `Android/data/com.kos.app/files/screenscraper.properties`,
which you can also write by hand:

```
ssid=...
sspassword=...
```

K'Os carries its own program ID (`devid` and `devpassword`), added at build time from a
`screenscraper.properties` file outside git (the `KOS_SCREENSCRAPER_PROPERTIES` variable or
`~/.kos-signing/screenscraper.properties`). If you
build K'Os yourself without it, add your own `devid=` and `devpassword=` lines to the file on the
device. **This repository contains no credentials.** Requests are made one at a time, and the app
stops as soon as the service reports that the quota has been reached.

### Real cartridge labels

With K'Os in front and on Wi-Fi (never on mobile data or while playing), K'Os looks by itself for
the **real label** of each cartridge, the scan of the sticker, starting with the system you are
viewing and the games closest to the selected one. It stops when you open a game and leaves nothing
running.

- Each game is identified by its **CRC32** against the [No-Intro lists of
  libretro-database](https://github.com/libretro/libretro-database), so renamed files are found too.
  Without a match it compares names: same title, your file's region or else USA, World, Europe,
  Japan, and the latest revision. When in doubt it picks nothing.
- The label (`support-texture`) comes from ScreenScraper with your account. libretro has no label
  scans: from it come the lists and the **logos** for the title strip (Master System and others)
  when ES-DE has no marquee.
- On **Master System** the real label is the strip on top, as on the original: it goes on the red band and the large window stays off. Any other image chosen for the system or the game goes back to the window as before.
- **PICO-8** labels are cut from the `.p8.png` itself, without network.
- Everything is saved in `Android/data/com.kos.app/files/cartlabels/` and `cartlogos/`. Nothing of
  yours is overwritten: your own labels, the image chosen for the system and everything from ES-DE
  (covers, 3D boxes, `physicalmedia`, marquees) keep priority. To keep covers on a system, choose
  **Cover** in **Cartridge or disc › Image**.
- A game that is not found is not asked for again for two weeks.

## How it is built

- Kotlin and Jetpack Compose, a single activity, no background services.
- No ads, no telemetry and no accounts: it only goes online when you ask it to download covers
  or system images.
- About 2,400 lines of code in `app/src/main/java/com/kos/app/`:

| File | Contents |
| --- | --- |
| `Library.kt` | Supported systems and library scanning |
| `GameInfo.kt` | Game sheet: information read from ES-DE's `gamelist.xml` |
| `LibraryCache.kt` | Copy of the last scan, to show the library at once on start-up |
| `Launcher.kt` | Opening games in each emulator |
| `Recipes.kt` | Your own emulators: `emulators.json` and launch commands from other frontends |
| `Scraper.kt`, `ScreenScraper.kt` | Cover downloads |
| `CartLabels.kt`, `RomHash.kt`, `NoIntroDat.kt`, `LabelMatch.kt` | Real cartridge labels: search, CRC32, No-Intro lists and name matching |
| `Settings.kt` | Settings panel: sections, options and their values |
| `Looks.kt` | Filters, bezels and framing for RetroArch |
| `Logos.kt` | System card images |
| `Music.kt` | Music player |
| `Update.kt` | Update check, download and install |
| `Insert.kt` | Launch animation: the cartridge or disc going into the slot |
| `CoreLanguage.kt` | Console language for the RetroArch cores that do not follow RetroArch's |
| `Recent.kt` | Recent games with a picture of where you left them |
| `Curtain.kt` | Curtain: the animation on top while the emulator loads underneath |
| `Intro.kt` | Start-up animation |
| `GameMenu.kt` | In-game menu and the service that sees SELECT + START |
| `Status.kt` | Status bar |
| `PaintPanel.kt` | Custom background editor and four-corner gradient |
| `Pop.kt` | Colours of the Pop theme and the colour tiles: bright, readable under white text |
| `Fonts.kt` | Typefaces for the whole interface (Settings › Look › Typeface) |
| `Strings.kt` | Interface translations |
| `Shelves.kt` | Favourites, collections, app systems and keyboard |
| `Ui.kt`, `MainActivity.kt` | Interface and controller handling |
| `Dual.kt` | Second screen, showcase, videos and viewer |

## Inspiration

The idea of a simple game browser with large covers and controller navigation is inspired by
[TortOS](https://tortos.games/). K'Os is an independent project, written from scratch, and shares
no code or assets with it.

## Third-party content

The code is original and the app ships no games, BIOS files, covers, logos or console images: it
reads them from your device or downloads them, when you ask, from these sources, each under its
own licence:

- Built-in emulation: [LibretroDroid](https://github.com/Swordfish90/LibretroDroid) (GPLv3) and libretro cores taken, already built, from [LemuroidCores](https://github.com/Swordfish90/LemuroidCores) 1.17.0: mGBA (MPL 2.0) and FCEUmm (GPLv2) in both APKs; Gambatte (GPLv2), PCSX-ReARMed (GPLv2) and Beetle PCE Fast (GPLv2) in the TV one.
- Built-in engine: LibretroDroid 0.14.0 is modified (patch and build steps in [`engine/`](engine/)): it only accepts OpenGL ES contexts, so cores that ask for desktop OpenGL fall back to GLES, and it adds the zFast CRT ([zfast-crt](https://github.com/libretro/glsl-shaders), SoltanGris42, GPLv2+), CRT-Pi (crt-pi, davej, GPLv2+) and CRT EasyMode (crt-easymode, EasyMode, GPL) image filters, whose scanlines stay on with high-resolution games.
- QR code of the web panel: [ZXing](https://github.com/zxing/zxing) core (Apache 2.0).
- Covers: [libretro-thumbnails](https://github.com/libretro-thumbnails) and [ScreenScraper](https://www.screenscraper.fr).
- Game lists (No-Intro DATs): [libretro-database](https://github.com/libretro/libretro-database), downloaded to the device, not included.
- Design ideas (cartridge-first shelf, label matching): [slot. for Android](https://github.com/Baggio94/slot-for-android); no code taken.
- Logos and controllers: RetroPie's [Carbon](https://github.com/RetroPie/es-theme-carbon) theme and a mirror of the ES-DE Slate theme.
- Realistic style: K'Os's own images (`art/real`, and the boxes in `art/real/box`), generated with Qwen Image from reference photos; non-commercial use. Names and logos shown are trademarks of their owners.
- Consoles: [Recalbox themes](https://github.com/recalbox/recalbox-themes) and Batocera's [Carbon](https://github.com/fabricecaruso/es-theme-carbon) theme.
- Typefaces (**Settings › Look › Typeface**), bundled in the app: Poppins, Russo One, Lilita One, Righteous, Titan One, Bungee, Audiowide, Baloo 2, Orbitron and Press Start 2P, all under the [SIL Open Font License 1.1](https://openfontlicense.org); each one's licence text is in `licenses/fonts/`.

Console and emulator names are trademarks of their owners and are used only to identify the systems.

## License

K'Os is free software under the [GNU General Public License v3.0](LICENSE): you can use, study,
share and modify it; any distributed modified version must keep the same licence and publish its
source. The licence covers K'Os's own code only, not the images, lists or services listed above.
