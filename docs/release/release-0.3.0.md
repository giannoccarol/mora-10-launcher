# Release 0.3.0: the care of the guide, everywhere

Version code 30000, version name 0.3.0, for the "Closed testing - Alpha" track.

## Status

Uploaded to "Closed testing - Alpha" and sent for review on 18 December 2026 (it takes the place
of 20100). The only message of the Console was the usual one about the missing deobfuscation
file. The ROM takes this version from commit 2333716, pinned in bb2droid's
`android/lineage-18.1/q20-apps.xml` the same day; it built in the LineageOS 18.1 tree
(`m Mora10Launcher`).

Installed on the Classic on 18 December 2026 as an update of the ROM's own copy (the debug build
signed with the test platform key, `tools/sign-platform.sh`: that ROM is a test-keys build), where
it keeps the rights of the system app: Active Frames show the apps that are really open, with
their pictures.

## Why

The first-launch guide of 0.2.1 set a standard the rest of the launcher did not meet: empty pages
were a line of grey text, every choice in the settings opened a grey system dialog, the settings
were one list of thirty rows, and most things changed state without moving.

## What changed from 0.2.1

- **Empty pages** have a picture, a title and a line: no open apps, an empty Hub, the Hub without
  notification access (with the key to give it), a search in the Hub that finds nothing. The
  pictures are "spot" drawings on a disc of their own (`tools/setup_art.py`), so they sit on the
  light look, the dark one and the wallpaper; they step aside where there is little room.
- **Panels instead of system dialogs** (`Sheet`): what has to be chosen comes up from the bottom
  of a tall screen or sits in the middle of a square one, shows the present choice, and leaves by
  its keys, Back, a touch outside or a push downwards.
- **Settings**: an index (the launcher's card, one tile for each part saying how it is set, light
  or dark) and a page for each part: Home, Keyboard, Active Frames, Hub, Permissions, About.
  - The grid is one panel with a small phone that shows columns, rows and icon size as they are
    chosen.
  - Key shortcuts are shown on the keyboard they belong to; a touch on a key, or the letter on a
    real keyboard, asks what it should open.
  - Permissions lists everything the launcher may see or do, in one place.
  - Switches turn where they are; a value that changed shows it.
- **No highlight on the home.** An icon, a folder, a corner shortcut or a frame that is touched
  gives and springs back, and shows nothing else: the blue box is gone. With the trackpad on it,
  it grows instead (and grows more when it has been picked up to be moved); an icon that a
  carried one would join grows to take it. Android's own grey focus rectangle is switched off
  everywhere.
- **Solid icons where BB10 had them.** The two corners of the bottom row and the Hub (its keys,
  its accounts, the send key) use filled white shapes instead of line icons: the handset with its
  thin curved neck, the compact camera with its button, ring lens and flash window, and a filled
  form of every shortcut that can be put in a corner. They are redrawn by hand for this project
  after the shapes BB10 used; `tools/glyph_preview.py` draws every icon on one sheet.
- **Active Frames closer to BB10.** Every frame carries its app's small icon before the name in
  the strip. Frames can stand three in a row (Settings → Active Frames → "Frames in a row": Auto,
  2 or 3; Auto is three on a wide screen): then everything stays on one page of two rows, as on
  BB10's wide square phone, and a seventh and an eighth frame are made room for by halving the
  last places, so eight frames are four whole ones and four half ones. Two in a row is as
  before: four to a page, the others by scrolling.
- **Motion** by one set of rules (`Motion`): icons, keys, rows and frames give under the finger
  and spring back; a dragged icon is lifted, carried and lands in its place or into the folder it
  is dropped on; folders open out of their icon; the icon of an app that is opened flies into its
  frame while the page clears; rows of the Hub slide to make room and a conversation that gets a
  message comes back to the top; a conversation slides over the list, which gives way; a reply
  swells into place; menus and panels bring their entries in one after the other; pages of the
  settings come from the right and go back there; the search closes into a ball that drops onto
  the page marks, which spread out again. A cold start no longer shows the page of the frames
  before the icons.
- **Touch feedback** (`Haptics`) for what means something: picking an icon up and setting it
  down, each place it moves over, the moment it will join a folder, a step on a row of keys, a
  switch, the point where letting go sends a panel away, a reply sent or refused.

## Checked on 18 December 2026

Android 16 emulator with Google apps, debug build: every page of the settings and every panel on
the tall screen (1080×1920) in light and dark, in English and Italian, and on the square one
(720×720, with the trackpad and a letter key); the empty pages on both; Active Frames two and three in a row with up to eight apps, on
both screens; dragging, making and opening a folder; opening an app and coming back; messages arriving in the Hub, a conversation,
a reply; the search opened by typing and closed with Back. Movements were looked at frame by
frame from screen recordings. The sources still compile against the Android 11 SDK.

On the Classic (Android 11 ROM, 720×720 at 280 dpi): the home, Active Frames in system mode and
the index of the settings, from screenshots taken over adb; the frame times the system reported
for the launcher in that short run were 7 ms at the median and 20 ms at the 90th percentile.

Not checked: every movement on the phone itself, by eye, and what the touch feedback feels like
(the emulator has no graphics card and no vibrator, and the phone was only driven over adb).

## Release notes

English (en-US):

```text
• Settings redone: one tile for each part, a live preview of the icon grid, key shortcuts on a keyboard you can touch
• The launcher's own panels instead of grey system dialogs
• Everything moves: icons give under your finger, folders open out of their icon, the search closes back into the page marks
• Active Frames: the app's icon under each frame, and three in a row as an option
• Filled icons in the bottom corners and in the Hub
• Pictures on empty pages
```

Italiano (it-IT):

```text
• Impostazioni rifatte: un riquadro per ogni parte, anteprima dal vivo della griglia, scorciatoie su una tastiera da toccare
• Pannelli del launcher al posto delle finestre grigie di sistema
• Tutto si muove: le icone cedono sotto il dito, le cartelle si aprono dalla loro icona, la ricerca si richiude nei segni di pagina
• Active Frames: l'icona dell'app sotto ogni riquadro, e tre per riga a scelta
• Icone piene agli angoli in basso e nell'Hub
• Illustrazioni nelle pagine vuote
```
