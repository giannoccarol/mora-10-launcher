# Release 0.7.21: your icons, your colour

Version code 72100, version name 0.7.21. Two things asked for by a tester: an icon pack does not
cover every app, so the icon of a single one can now be changed; and the accent no longer has to be
blue.

## Status

Built on 29 December 2026 and on GitHub. **Sent for review on Google Play the same day**, as a
release of the closed test (it takes the place of 71900, approved and available to the testers since
18:34 of the 28th); it also brings what 0.7.20 changed. The bundle is that of commit 0b635ed. The
only message of the Console was the usual one about the missing deobfuscation file. Approved and
available to the testers since 12:48 of the 29th. Checked on the emulators, not on a phone. Not in the ROM for the Classic, which has 0.7.19.

## What changed from 0.7.20

### Another icon for one app

- **Hold an icon, Change icon.** Like the others; the app's own; from an installed pack; or a
  picture of yours, chosen with the system's picker, so that no permission is needed.
- **A pack opens as a page of icons**, those that suit the app first, found by its name and by the
  parts of its package's name, and a search by name for the rest. It works with keys and trackpad.
- The icon is the same on the home, in folders, in the Hub, in the search and in Active Frames.
- When the pack is removed, or no longer has that icon, the app goes back to its own.
- **Settings, Home, Icons of single apps** lists those changed and puts them all back.
- They are in the file of "Save in a file", pictures included.

### The colour

- **Settings, Hub, Colour** opens a berry, the one of the icon: each of its eighteen drupelets is a
  colour. A tap or a finger that runs over them picks one, and the colour spills over the page from
  there. Beside it, or under it on a tall screen, a message, an answer, a key and a switch show it.
- **It ripens** along a strip: from white through the full colour to black.
- **From the wallpaper**: the berry in the colours Android tells of the wallpaper, when it has any.
- **Read in any colour.** The shades for words and quiet grounds are worked out from the colour, and
  what is written on it is white or dark. Where the colour is as dark, or as light, as the panels, a
  thin line is drawn round what it fills.
- **The launcher's own wallpaper**, the rings, takes the colour too. One set with an earlier version
  has to be set once more to follow.
- The blue is still the default, with the same shades as before.

### Mended

- In the panels the first arrow after a touch went nowhere: the focus had been left on the ground
  behind the panel.

## Release notes for Google Play

### en-US

```
Change the icon of a single app: hold it, then Change icon. Take one from any icon pack, or a picture of yours.
Choose the colour of the launcher: run a finger over the berry in Settings, Hub, Colour. From white to black, or from your wallpaper.
Lighter on slow phones: the Hub, the pages and the menus have less to draw.
```

### it-IT

```
Cambia l'icona di una sola app: tienila premuta e scegli Cambia icona. Da un pacchetto di icone o da una tua immagine.
Scegli il colore del launcher: passa il dito sulla mora in Impostazioni, Hub, Colore. Dal bianco al nero, o dal tuo sfondo.
Più leggero sui telefoni lenti: Hub, pagine e menu hanno meno da disegnare.
```

## Checked

On the emulators, Android 11: the square 720x720 screen at 240 and 280 dpi, and the tall 1080x2400
one upright and on its side; Italian and German.

- Colour: by tap, by finger and with the arrows; white and black in the light and in the dark theme,
  on the home, in the Hub, in a conversation, in menus, search, settings and widgets; from the
  wallpaper; kept when the screen is turned.
- Icons: from a pack, from its search, from a picture; the pack removed; all put back.
- Save in a file, everything put back, then restored from it: colour and icons return.
- `tools/hub-check.sh` and `tools/search-check.sh` pass, and the sources compile against Android 11.
- On Android 16 (1080x1920) as well: a colour picked by tap and by finger and carried to the home, the
  Hub's counts and the search; the icon of one app from a pack, still there after the launcher was
  stopped, the same in the search, and back to its own once the pack was removed. A pack shows up in
  the choice a few seconds after it is installed.
- Not seen: the black theme of the ROM, which the emulator does not have, and how the vibration at
  each drupelet feels.
