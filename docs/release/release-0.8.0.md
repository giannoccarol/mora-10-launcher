# Release 0.8.0: a lighter Hub

Version code 80000, version name 0.8.0. The same launcher to look at and to use, with less to do for
the phone while the Hub comes in, goes out and scrolls. The other movements cost what they did in
0.7.21.

## Status

Built on 29 December 2026 and on GitHub. **Sent for review on Google Play the same day**, as a
release of the closed test (it takes the place of 72100, approved and available to the testers since
12:48 of that day). Approved and available to the testers since 14:19. The bundle is that of commit 51f43a8. The only message of the Console was the
usual one about the missing deobfuscation file. **Measured and checked on emulators only, not on a
phone.** Not in the ROM for the Classic, which has 0.7.19.

## What changed from 0.7.21

- **Nothing behind the open Hub.** The home is a see-through window over the wallpaper, and on a
  Classic the graphics card puts the two together at every frame. Once the Hub covers the screen the
  window says that it is opaque, and the wallpaper is left out until the Hub moves again.
- **The bars no longer hold the Hub up.** The colour of the status bar was told to the window at every
  frame of the movement, which laid the whole screen out again. It is painted straight away now, and
  the window is told at the two ends.
- **The colours are worked out once.** Since 0.7.21, with an accent of any colour, every frame of the
  Hub worked out all of its shades again.
- **The Hub and the pages are got ready as the finger comes down** on the left edge, before it moves.
- **The search is made ahead**, while nothing moves, and its rows are used again for the next results.
- **In the peek the icons have a soft dark shadow**, as the numbers under them do. It was a coloured
  halo, cut at the corners and blurred again at every frame.
- The first card of the search now rises all the way; the second set of results used to cut it short.

## Measures

An emulator with Android 11, 720x720 at 240 dpi. The two versions were built and signed alike and
installed in turn, twice each.

### Work done

Instructions carried out by programs for one gesture, which hardly depend on what else the computer
is doing (what the system's kernel does is not in them):
`phone` is what the phone's processors carried out, less what they do at rest, `graphics` the threads
that stand in for its graphics card. Each number is the median of four gestures; the two are the two rounds.

| | phone, millions | graphics, thousand millions |
| --- | --- | --- |
| Hub in and out | 362, 333 → 157, 129 | 20.0, 19.7 → 20.4, 20.2 |
| The Hub's list | too little to tell | 39.7, 39.5 → 26.4, 26.1 |
| Peek, four rounds | 232, 137, 143, 146 → 121, 124, 80, 137 | 21.1, 20.8, 17.4, 17.3 → 21.9, 21.9, 17.0, 16.7 |
| Search | 92, 127 → 87, 127 | 16.8, 17.1 → 20.7, 17.1 |
| Typing in the search | too little to tell | 6.3, 5.2 → 6.2, 6.5 |
| Menu | 37, 128 → 28, 43 | 14.9, 14.5 → 14.4, 15.4 |
| Page turns | 160, 165 → 167, 164 | 25.8, 25.3 → 25.0, 22.9 |

So the Hub gives the programs about 60 % less to do as it comes in, and its list a third less to the
graphics card. In the other gestures the two versions differ no more than two rounds of the same one. In
the first round of the search the new version drew 36 frames where the old one drew 31.

### Late frames

`tools/perf.sh` with the emulator held back (`tools/emu.sh slow`), the two versions in turn, only the
rounds taken while the computer had little else to do. The middle of all rounds, and in brackets the
lowest and the highest.

| | half the frames, ms | 95 in 100, ms | frames in a run | late |
| --- | --- | --- | --- | --- |
| Hub in and out | 38 (34-44) → 33 (29-40) | 73 (65-81) → 69 (57-73) | 122 → 137 | 84 % → 81 % |
| The Hub's list | 69 (61-69) → 51 (48-65) | 109 (105-117) → 93 (81-113) | 105 → 179 | 93 % → 94 % |

The list is the real gain: a frame takes a quarter less, and many more of them are drawn in the same
time. The Hub on its way gains about 13 %: the launcher's share has more than halved, but held back
like this the emulator spends most of a frame on painting, which has not changed. Nearly every frame
is late in both versions, as `slow` means them to be. With the emulator running freely neither
version is late.

An emulator's graphics card is the computer's processor. How much of this is felt on a Classic is
still to be measured there with `tools/perf.sh -s`.

## Release notes for Google Play

### en-US

```
A lighter Hub: it opens, closes and scrolls with less work for the phone.
The search is got ready ahead of time.
In the peek the icons have a softer shadow.
The rest looks and works as before.
```

### it-IT

```
Hub più leggero: si apre, si chiude e scorre con meno lavoro per il telefono.
La ricerca viene preparata in anticipo.
Nel peek le icone hanno un'ombra più morbida.
Per il resto l'aspetto e l'uso non cambiano.
```

## Checked

- Screens of 0.7.21 and 0.8.0 compared point by point: home, Hub, menu, search with results, with
  none, with its help and narrowed to one kind are the same. The peek differs in the shadow alone.
- The Hub opened, closed, turned round half way and closed with Home, filmed on Android 11 and on
  Android 16 (1080x1920): no black frame.
- On the tall screen: the on-screen keyboard in a conversation, coming and going, and gesture
  navigation.
- Menus over the open Hub, an app opened and left, the light and the dark theme, a new accent carried
  to a search made before it was chosen; a result held while the results change is not opened.
- The size of the display changed with the launcher running, 240 to 280 dpi: this showed the peek's
  new shadow out of place, which was put right.
- Home and open Hub left alone draw no frame.
- `tools/search-check.sh` and `tools/hub-check.sh` pass, the sources compile against Android 11, and
  the permissions are those of 0.7.21.
- `tools/perf.sh peek` started on the page marks and never held still, so it did not measure the peek;
  it now moves a finger of its own (`tools/finger`).
- Once more before it was sent, against 0.7.21. The wallpaper comes back behind the home after the
  Hub was closed, turned round, left for an app, locked, and turned on its side; the on-screen
  keyboard comes and goes over the open Hub on Android 16 with no dark band in any of 69 frames; the
  search opened with a finger has its keyboard every time. With the emulator running freely the list
  is again about a quarter less work (42 to 32 ms by `tools/perf.sh`); the search is a little more
  (64 to 78), with no more late frames.
- Not seen: a real phone.
