# Appearance and layout

[← README](../../README.md) · **English** · [Español](../es/appearance.md)

How K'Os looks and how its screens are laid out: colours, typeface, system cards, the two screens of dual-screen
handhelds, effects and the settings themselves.

## Theme and colours

The theme and the colours set the look of every screen: the background, the panels and the colour of whatever is
selected. They are in **Settings › Look**.

| Option | Values | What it does |
| --- | --- | --- |
| **Theme** | Dark, Light, OLED, Pop | The overall look of the interface. Pop is the theme of a new installation |
| **Background** | Each console's (default), Custom or one of twelve pairs | The colours behind everything |
| **Accent** | Automatic (default), Each console's, Red, Orange, Yellow, Green, Turquoise, Blue, Purple, Pink, Grey | The colour of the selected item, the switches and the glow |

Pop paints the background with a still gradient of two bright colours from each console's palette; grey consoles get
a lively colour taken from their own. It tints settings and panels with the system's colour, keeps white text readable
on every colour and costs the same as the other themes: nothing moves at rest.

OLED is pure black, which costs nothing on OLED panels.

The twelve pairs, shared by all consoles, are Sunset, Lava, Honey, Lime, Forest, Aurora, Ocean, Midnight, Galaxy,
Neon, Bubblegum and Graphite. Backgrounds show in full in Pop and softly in Dark and Light; OLED stays black.

With **Accent** on Automatic, the colour goes with the background: that of the background you chose or, with Each
console's, that of each console. Cartridges and cards do not change with it.

<p align="center"><img src="../fondos.png" width="620" alt="The systems menu in the Pop theme with each of the twelve shared backgrounds, from Sunset to Graphite"></p>

### A background of your own

**Settings › Look › Background › Custom** opens an editor over the background itself, to mix your own colours.

- There are three modes: Solid, a single colour; Two colours, top and bottom; and Four corners, one in each,
  blended into a gradient.
- Each colour has its own hue, strength and brightness, and changes show at once on the whole screen.
- **L1 / R1** go from one corner to the next.

Brightness stops where text would no longer be readable. To come back to the editor, choose **Background colours**,
which is listed while the background is Custom.

## Typeface

**Settings › Look › Typeface** changes the lettering of the whole interface, the in-game menu included.

You can keep the system's own (System, the default) or pick one of ten bundled typefaces: Poppins, Russo One,
Lilita One, Righteous, Titan One, Bungee, Audiowide, Baloo 2, Orbitron and Press Start 2P. They go from rounded ones,
such as Baloo 2 or Lilita One, to the arcade pixels of Press Start 2P. Wide ones are drawn a little smaller so that
texts still fit.

<p align="center"><img src="../tipografias.png" width="620" alt="The Look section of the settings twice: in Baloo 2 on the left and in Press Start 2P on the right"></p>

## System cards

A system card is what stands for each system in the systems menu. **Settings › Systems › Style** offers six.

| Style | What the card shows |
| --- | --- |
| Text | The name of the system on its colour |
| Console logo (default) | The logo of each system |
| Controller | The real controller of each system, in colour and all in the same style. Handhelds show the console; arcade boards get an arcade stick and PICO-8 a handheld, both drawn by K'Os in the system's colour |
| Console | The console alone. Arcade boards get a cabinet and PICO-8 a handheld, drawn by K'Os in the system's colour |
| Colour tile | A rounded square in the system's colour with its logo in white; a system with no logo, or whose logo would turn into a blob in one colour, shows its short name |
| Realistic | An image with volume of the real controller: the console for handhelds (PICO-8 included) and, for arcade boards, an arcade stick in each board's colour, all with the same lighting and finish |

Favourites, collections, app systems and Music have a drawing of their own in the Console logo, Controller and Console
styles. In Realistic, Favourites (a star) and Music (a pocket player) get their own image too, and collections keep
their drawing. Above the cards, Favourites and Music have a logo with their name in K'Os's language.

In the carousel, Controller, Console and Realistic cards can drop the box behind them
(**Settings › Systems › Card background**) and show just the image.

In the grid, the tiles of those three styles follow the theme: anthracite tinted with each system's colour in Dark,
near-black in OLED, white in Light and the system's bright colour in Pop. Logos keep a light tile in every theme, and
Text and Colour tile use the system's colour.

The images are downloaded once: the Realistic ones and the names of Favourites and Music from the K'Os repository;
logos, controllers and consoles from the ES-DE, RetroPie, Recalbox and Batocera themes.

| Realistic, carousel without card background | Realistic, grid |
| :---: | :---: |
| ![The GameCube controller in the middle of the carousel, its logo above, between a Nintendo DS and a Wii Remote](../tarjetas-realistas.png) | ![Grid of tiles with arcade sticks in several colours, the PICO-8 handheld and Music selected, under the Music logo](../realista-recreativas.png) |

### Console model

For Game Boy Color, Nintendo DS and Nintendo 3DS you can choose which model the realistic card shows.

| Console | Models |
| --- | --- |
| Game Boy Color | Teal (default), Lime, Fuchsia, Red, Purple, Yellow, Clear purple |
| Nintendo DS | DSi XL (default, blue), DS Lite (white) |
| Nintendo 3DS | 3DS (default, blue), New 3DS XL (grey) |

Pick it in **Settings › Systems › Console model**, just below the card options, or in the system's own options (**Y**).
The option only shows up with the Realistic style.

<p align="center"><img src="../modelo-consola.png" width="620" alt="Systems settings with the Realistic style chosen and, below, the console model of Game Boy Color and Nintendo DS"></p>

## Carousel and grid

The systems menu can be a carousel, with the selected system in the centre, or a grid of tiles, like a console's home
menu. It is set up in **Settings › Systems**.

| Option | Values | What it does |
| --- | --- | --- |
| **Layout** | Carousel (default), Grid | A carousel, or a grid that shows many more systems at a time |
| **Size** | Small, Medium, Large (default) | The size of the cards in the carousel. In the grid it sets the rows: four, three or two |
| **Logo position** | Higher, Default, Lower | Moves the system logo up or down above the cards |
| **Game count** | Higher (default), Lower, On the card | Where the number of games goes: on the top line, between the time and the battery; under the cards; or on each card in the carousel |

In the grid the d-pad moves in every direction, **L1 / R1** jump three columns and the screen scrolls sideways.

The logo of the selected system sits above the cards with every style except Console logo and Colour tile, which
already show it on the card; with Colour tile the name is written there instead. On a short screen, Higher leaves room
for big cards, and Lower brings the logo next to them.

The size of the games is set apart, in **Settings › Games › Size**: see
[Games and library](library.md#views-and-order).

## Hidden systems

Hiding a system gets it out of the way without touching its files.

Press **Y** on it and choose **Hide this system**: it leaves the systems menu, favourites, collections and recent
games.

**Settings › Systems › Hidden systems** lists every system found. The marked ones stay hidden; unmark them to bring
them back.

You can also hide [a single game](library.md#hiding-a-game).

## Two screens

On an AYN Thor and similar handhelds, one screen carries the list and the other the showcase, which shows the system
or the selected game, large. **R3** swaps them.

The options are in **Settings › Two screens**. List size only appears when the second screen carries the list; Image
and Size, when it carries the showcase.

| Option | Values | What it does |
| --- | --- | --- |
| **Second screen** | Showcase (default), Game list, Not used | What the second screen carries: Game list swaps the two round and Not used turns it off |
| **List size** | Small, Medium, Large | The size of the games when the list is on the second screen |
| **Image** | Those of **Settings › Games › Image**; Cartridge or disc by default | What the showcase shows, whatever the list shows |
| **Size** | Small, Medium, Large (default) | The size of the cartridge, disc or cover in the showcase; Large fills the screen |

<p align="center"><img src="../dual-realista.png" width="620" alt="Two screens: the systems menu on top with the Super Nintendo controller selected, and the console large below"></p>

### What the showcase shows

The showcase follows what you are looking at on the other screen.

- In the systems menu, the console of the chosen system, or its controller if the cards already show consoles.
- In a game list, the selected game, with the picture set in **Image**.

With the Realistic card style, handhelds show in the systems menu the box they were sold in: Game Boy, Game Boy Color,
Game Boy Advance, Nintendo DS, Nintendo 3DS, Switch, Game Gear, PSP and Neo Geo Pocket Color. For Nintendo DS and 3DS
the box is that of the chosen model. PICO-8, which has no box, shows its realistic image, large, and Switch 2 shows
its flat console drawing.

<p align="center"><img src="../dual-caja.png" width="620" alt="Two screens: the Game Boy card on top and the box it was sold in below"></p>

### Where each game opens

Each system can open its games on either of the two screens.

- Choose it per system with **Y** › **Screen for the game**; it is the main one by default.
- The button legend shows the screen with ▲ or ▼, and holding **A** opens the game on the other one.

While you play, the free screen dims after a few seconds and turns off at ten; a tap wakes it.

## Status bar and button legend

The time and the battery are at the top of the screen; at the bottom, a legend says what each button does. Their
options are in **Settings › Look**.

- **Clock** shows or hides the time.
- **Battery** shows or hides the battery, along with Wi-Fi and Bluetooth. With both this and the clock hidden, K'Os
  stops listening to the system.
- **Button legend** is the row of key caps at the bottom of each screen; it can be hidden. It names four actions at
  most: the rest are, with their buttons, in the options of the system (**Y**) and in **More**, inside a game's sheet.
- **Button letters** makes the legend show the letters of your handheld: Xbox (A below, the default) or Nintendo
  (B below). Only the letters change (A↔B, X↔Y); every button does the same.

## Effects

Effects give light and movement to what is selected and animate changes of screen.

**Settings › Look › Visual level** sets them all at once:

| Level | What it shows |
| --- | --- |
| Automatic (the default) | Picks by the memory of the device and steps down if it cannot keep up |
| Maximum | Every effect |
| Balanced | The same ones, simpler, with no blur or reflection |
| Fast | None: screens change at once |

**Customise effects** lets you set the background, glow, depth, shadows, transitions, blur and reflection one by one.
With all of them on:

- In the carousel and the game list, the selected system or game gets an aura in the accent colour (its system's by
  default), bounces in, catches a sweep of light and floats gently for a few seconds after each button press. Then it
  rests, so it costs nothing while idle.
- In the grid, the selected tile grows and catches the light.
- The other items fade back for depth, the **A** key glows and each key of the legend lights up when you press its
  button.
- Backgrounds get studio lighting with each console's palette, and the [in-game menu](playing.md#in-game-menu) shares
  the same look.

With the OLED theme the background stays pure black and only the selection glows.

There are also two full-screen animations, except on the Fast level:

- **At start-up**, an animation covers the screen while the library loads.
- **When the console wakes**, the screen dissolves into tiles the same way, without the logo; with two screens, both do
  it together.

## Getting around the settings

The settings take the whole screen and work with the d-pad and **A**. **START** opens the
general ones; **Y** on a system opens those of that system.

The general ones have their sections on the left:

| Section | What is in it |
| --- | --- |
| **Look** | Theme, background, accent, typeface, status bar, effects, button legend and button letters; with a single screen, the black screen too |
| **Systems** | Layout, size, card style, console models, new collections and app systems, hidden systems and games. Under Advanced, the logo position, game count and card background |
| **Games** | View, image, size and order of the [game list](library.md#views-and-order), videos and cartridge sounds |
| **Emulation** | [In-game menu](playing.md#turning-the-menu-on), Bezels, Resume where you left off, Faster buttons and [Performance mode](playing.md#performance-mode) |
| **Two screens** | Only on handhelds that have them: second screen, list size, showcase and black screen |
| **Scraper** | ScreenScraper account, what to download and when ([covers and ScreenScraper](scraper.md)) |
| **K'Os** | Language, updates, [web panel](android-tv.md#web-panel) and licences |

Those of a system show its logo and the cartridge of the selected game, and hold its
[emulator](emulators.md#the-emulator-of-each-system), its [filter and framing](playing.md#filters-and-framing), the
[picture on its cartridges](library.md#the-picture-on-the-label), its console model and **Hide this system**. Under
**More** are finding a game, the recent games and reading the library again. The last row, **K'Os settings**, opens the general ones.

- In the general ones, **↑ ↓** pick a section and **→** or **A** enter its options; **←** or **B** go back to the
  sections, and **L1 / R1** jump from one to another.
- In those of a system, **← →** change the value and **L1 / R1** go to the next system without leaving.

Each option shows its value at a glance. **A** moves to the next value or, if there are more than three, opens the
list. In general options that show a sample it only moves to the next one, so that the sample stays in view;
**Background** is the exception and still opens its list. The bottom line explains what the selected option does.

Most options that would do nothing are hidden: the console model only appears with realistic cards; the card
background, with Controller, Console or Realistic; bezels, if a system uses them; video sound, with videos on; and, with two screens, only the options
of the chosen mode.

You can also touch the screen: one tap picks a row, a system or a game, and another opens it.

What you change shows in the settings themselves:

- In those of a system, the preview on the left shows the cartridge with the chosen image, fill and position, and
  changes at once. On **Framing** it shows a small screen with the game at the size and shape it will have, and on
  **Console model**, the console.
- In the general ones, below the sections, the card appears when you change the **Style** or a console's model, and the
  game when you change its **Image**.
- Anything that changes the whole systems screen (layout, size, logo position, game count, card background, theme,
  background, accent, clock, battery and button legend) shows in a miniature of that screen, which is the real one at
  scale.

<p align="center"><img src="../ajustes-miniatura.png" width="620" alt="General settings on the Systems section, with Grid just chosen and a miniature of the systems screen below the sections"></p>

**Settings › K'Os › Language** chooses the language: English, Español, Français, Deutsch, Italiano or Português.
Automatic, the default, follows the console's language and uses English if it is not one of those six.

## Screen sizes and performance

K'Os is not made for one particular handheld: the whole interface is drawn to scale, so it fills a square screen, a
3:2, a 4:3, a 16:9 or both screens of a dual-screen handheld in the same way, with no bars and no tiny text. It is meant
for any handheld with Android 8.0 or later and a controller.

Every release is tested on these:

| Handheld | Screen |
| --- | --- |
| AYN Thor | Two 1080p screens: the list on top and the showcase below |
| Retroid Pocket Classic | 1240 × 1080, nearly square |
| AYN Pocket Micro | 960 × 640, 3:2 |

On a Retroid Pocket Classic the menu runs at 60 fps and K'Os takes about 60 MB of memory. At rest it uses nothing.

On a modest handheld, the automatic visual level already drops what costs most. You can also change these by hand:

| What | Where |
| --- | --- |
| Effects | **Settings › Look › Visual level**, set to Fast, or **Customise effects** |
| What K'Os does in the background while you play | **Settings › Emulation › Performance mode** |
| Game videos | **Settings › Games › Game videos**, set to Off |
| Button legend | **Settings › Look › Button legend** |
