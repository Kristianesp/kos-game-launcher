# Covers and ScreenScraper

[← README](../../README.md) · **English** · [Español](../es/scraper.md)

K'Os downloads the covers and other media your games are missing from
[ScreenScraper](https://www.screenscraper.fr), with your own account. This guide covers the account, what is
downloaded and when, and the real cartridge labels.

## Your account

The ScreenScraper account is the user and password K'Os uses to ask the service for your games' media. Set it in
**Settings › Downloads › ScreenScraper account** and type both on K'Os's keyboard: **Y** goes from lower case to
capitals and symbols, and **SELECT** shows the password.

K'Os checks the account with ScreenScraper and does not save a wrong user or password. If it cannot be checked, for
instance with no connection, K'Os saves it and tells you. To remove the account, leave the user empty.

<p align="center"><img src="../ajustes-scraper-3.png" width="620" alt="Downloads section of the settings, in Spanish: the ScreenScraper account, when to download, the preferred region, a checkbox for each kind of media and the Download all button"></p>

The account is kept only on the device, in `Android/data/com.kos.app/files/screenscraper.properties`, and is sent
only to ScreenScraper, over HTTPS. You can also write the file by hand:

```
ssid=...
sspassword=...
```

> [!NOTE]
> The file is not encrypted: your password is stored in it as plain text.

If you build K'Os yourself without its program ID, that goes in this file too: see
[ScreenScraper credentials](development.md#screenscraper-credentials).

## What it downloads

Each kind of media has its own switch in **Settings › Downloads › What to download**. Everything except the labels and
the logos taken from libretro goes to the ES-DE folders, inside `ES-DE/downloaded_media/<system>/`, so ES-DE sees it
too. It is written to the storage that already has an `ES-DE` folder or, if none does, to internal storage.

| Kind | By default | Where it is saved |
| --- | --- | --- |
| **Covers** | On | `covers` |
| **3D boxes** | On | `3dboxes` |
| **Cartridge or disc** | On | `physicalmedia` |
| **Labels** | On | K'Os's own folder ([real cartridge labels](#real-cartridge-labels)) |
| **Logos** | On | `marquees`; those from libretro, in K'Os's own folder |
| **Screenshots** | Off | `screenshots` |
| **Titles** | Off | `titlescreens` |
| **Fan art** | Off | `fanart` |
| **Videos** | Off | `videos` |

Each file takes the name of the game's file, without the extension. An image can be up to 8 MB and a video up to
40 MB, so videos take a lot of space. How the pictures are shown is in [pictures](library.md#pictures).

Your files are never replaced: covers, 3D boxes and the rest stay as they are. The only thing replaced is a label
that K'Os downloaded itself, when you search that game by hand.

For Arcade, the CPS boards, Naomi and Naomi 2, **Cartridge or disc** and **Labels** are not downloaded:
see [arcade boards](library.md#arcade-boards).

## When it searches

A search goes through your games and downloads what each one is missing. It can start by itself or from a button:
the first two rows below are the values of **Settings › Downloads › When to download**. **Download all** is in the same
section, and **Download covers** in the options of each system (**Y**).

| Setting | What it does |
| --- | --- |
| On opening, on Wi-Fi | The default. K'Os searches by itself when it opens and when you come back to it, only on unmetered networks, never on mobile data. |
| Only with the button | Nothing is searched until you ask. |
| **Download covers** | Searches that system, on any network, mobile data included. |
| **Download all** | Searches every system, on any network, mobile data included. |

A search starts with the system you are viewing (**Download covers**, with the one being set), from the selected game
outwards; the automatic one and **Download all** then go on with the other systems. While it runs, both buttons show how far it has got.

It runs only with K'Os in front: it stops when you open a game and leaves nothing running. Coming back to K'Os does
not start another automatic search until 30 minutes have passed.

Without an account, a search still gets the title logos from libretro and cuts the PICO-8 labels out of the games
themselves. Everything else needs your account.

## One game

You can search for a single game, for instance one whose cover has not turned up. It needs your account and works on
any network.

1. In the game list, hold **X** on the game.
2. If ScreenScraper does not find it, type its title on K'Os's keyboard.
3. Pick the right one from the results.

K'Os remembers your choice for later searches of that game.

## Preferred region

The preferred region decides which image you get when a game has them for several regions. Set it in
**Settings › Downloads › Preferred region**: Automatic (the default), Europe, USA, Japan or Spain.

Automatic takes, in this order, ScreenScraper's own, Spain, Europe, World, USA and Japan; the region in your file's
name does not count. With any other value, that region goes first and the rest follow in the same order.

## Black screen while downloading

A search can take a long time, so K'Os can black out the screens while it runs, to spare an OLED, without the
console going to sleep. Set the wait in **Settings › Downloads › Black screen › While downloading**:
Never, or after 10, 20 or 30 seconds, or 1, 2 or 5 minutes. It is 20 seconds by default.

If you touch nothing for that long, the screens dim and then go black (off, on an OLED), with only a very faint
progress count. The first button only wakes them.

The download keeps the console awake, except below 15 % battery when unplugged.

**Turn on now**, in the same group, blacks out the screens at once, downloading or not.

## Real cartridge labels

A real label is the scan of the sticker of the original cartridge. With your account and **Labels** on, K'Os
downloads it from ScreenScraper (`support-texture`) and puts it on the drawn cartridge in place of the cover.

ScreenScraper identifies each game by its CRC32 (cartridge ROMs up to 64 MB, loose or zipped), file name and size,
so renamed files are usually found too.

libretro has no label scans. From it come the [No-Intro lists](https://github.com/libretro/libretro-database) of
game names and the logos for the title strip of some cartridges (Master System and others), used when ES-DE has no
marquee.

The lists give the name each logo is asked for by: the game is matched by CRC32 or else by name (same title, your
file's region or else USA, World, Europe or Japan, and the latest revision). When in doubt, no logo is taken.

- **Master System.** The real label is the strip on top, as on the original: it goes on the red band and the large window stays off. Any other image chosen for the system or the game goes in the window, as usual.
- **PICO-8.** Labels are cut from the `.p8.png` file itself, without network or account.
- **Games with a photo.** With the default image option, a game that has a photo of its cartridge in `physicalmedia`, yours or downloaded by K'Os, is shown with the photo.

Your own labels and the image you choose for a system come before the downloaded label. To keep covers on a system,
choose Cover in **Settings › Games › Cartridge or disc › Label image**: see
[the picture on the label](library.md#the-picture-on-the-label).

Labels are saved in `Android/data/com.kos.app/files/cartlabels/`, and the logos from libretro in `cartlogos/`, next
to it.

## Limits

These limits keep a search from asking ScreenScraper for more than it needs.

- **Games not found.** For two weeks the automatic search does not ask again about a game it could not complete, unless the file changes, you add an account or you switch on more kinds of media. **Download covers**, **Download all** and holding **X** ask again at once.
- **One at a time.** Requests to ScreenScraper are made one after another, never several at once.
- **Quota.** When ScreenScraper says the quota has been reached, or rejects the account, K'Os stops asking it for the rest of that search.
