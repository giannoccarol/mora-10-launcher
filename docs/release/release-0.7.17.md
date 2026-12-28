# Release 0.7.17: BB10's sizes and gestures

Version code 71700, version name 0.7.17. The launcher had BB10's look by eye. Its sizes, and how
far a finger has to go, are now the ones BB10 10.3 had, and some of the things its home could do
are back.

## Status

Built on 28 December 2026 and on GitHub. **Sent for review on Google Play the same day** and
approved: available to the testers since 17:10. It went as a release of the closed test (it takes
the place of 71600, approved and available to the testers since 16:31 of that day). The bundle is
that of commit bb3890c. The only message of the Console was the usual one about the missing
deobfuscation file.

The notes sent to Google Play:

```
<en-US>
Gestures and sizes now follow BB10: pages and the Hub open with a shorter swipe, icons and Active Frames have BB10's measures.
Hold a frame and drag it where you want it. Drop a folder on another to merge them.
New bedside clock, also as a screen saver.
A tip appears when a gesture fails twice.
Menus work with the trackpad again.
Larger frames are the default: Settings, Active Frames brings back two whole rows.
</en-US>
<it-IT>
Gesti e misure ora seguono BB10: pagine e Hub si aprono con uno scorrimento più corto, icone e Active Frames hanno le misure di BB10.
Tieni premuto un riquadro e trascinalo dove vuoi. Lascia una cartella su un'altra per unirle.
Nuovo orologio da comodino, anche come salvaschermo.
Un consiglio compare se un gesto fallisce due volte.
I menu si usano di nuovo col trackpad.
Riquadri più grandi: in Impostazioni, Active Frames tornano due righe intere.
</it-IT>
```

## What changed from 0.7.16

- **Gestures.** A page turns, and the Hub opens, once the finger has gone a sixth of the way; it
  was half for a page and more than a quarter for the Hub. A finger that goes back before it
  leaves turns nothing. A page held in place and let go no longer flies off with the speed the
  finger had before it stopped.
- **Sizes.** Icons of 90 units with a tenth of the wallpaper showing through them, 27 units free at
  the sides and above the grid and 18 below, a bar of 108 units with its two keys 16 units from
  the edges, frames as high as they are wide with a strip of 44.
- **Active Frames look different on a square screen**: the frames are larger, and the second row
  goes on below the edge, as on BB10. "Two whole rows" in the settings (Active Frames, Rows on a
  screen) gives the frames of before.
- **Frames in your order.** A frame that is held can be carried to another place. An app that is
  used comes first again, and the others stay as they were put. Pinned frames stay before the
  others, and can be put in order among themselves.
- **Folders** can be dropped on folders: the launcher asks, and makes them one.
- **The mark of the page in front**, touched, makes the page give a little.
- **A word after a gesture that failed twice**, three times at most for each; a setting turns it off.
- **A bedside clock**, for a gesture, a key, a corner or the search, and as Android's screen saver.
- **Menus with the trackpad.** In the menu of an icon or a frame opened with the Menu key the arrows
  did not reach the actions: the panel took the focus for itself.
  In the Hub's accounts opened with a finger they went to the list behind.

## What was tried

- On an Android 11 emulator at 720x720: pages and the Hub let go before and after the sixth, held
  still, and taken back; the three words of advice; the mark of the page in front; frames carried
  by hand, to the edge of the page, and with the arrows; the order after an app was opened; two
  folders merged; the bedside clock ended by a touch and by a call, with the volume keys left
  alone, and as a screen saver.
- The same phone at 280 dpi: the frames and a page of icons.
- On an Android 16 emulator at 1080x1920: the frames, one carried by hand, a page of icons, the
  bedside clock, the Hub's accounts opened with a drag, the new settings in Italian and German.
- `tools/hub-check.sh` on Android 11 and `tools/search-check.sh`: as expected.
- Debug, preview and release builds, the Android 11 compile check, and the permissions of the
  Google Play build (the same ten as before).

## What was not

- **Not on a phone.** What a finger feels at the new distances is for the Classic to say.
- BB10's durations, and its home that grows smaller in the peek, were left out: the launcher has
  three times of its own and moves as one block, by choice.
- BB10's way of telling a quick swipe from a slow one is not known for certain; the launcher keeps
  Android's measure.
