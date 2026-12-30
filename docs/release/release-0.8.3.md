# Release 0.8.3: back to Active Frames, and swipes that do what they say

Version code 80300, version name 0.8.3.

## Status

Built on 30 December 2026 and on GitHub. Sent for review at 10:32 the same day and **available to the
testers of the closed test on Google Play since then** (it takes the place of 80200). The bundle is
that of commit 6d1bbd2. The only message of the Console was the usual one about the missing
deobfuscation file. **Checked on emulators only, not on a phone.** Not in the ROM for the Classic,
which has 0.8.0.

## What changed from 0.8.2

- **Leaving an app lands on Active Frames also when Android had closed the launcher** to make room
  while the app was in front: it started again on the page of the apps. This is what happened on the
  emulator; the tester who reported it did not say which phone they have, so it may not be all of it.
- **A return from an app is no longer taken for a press on the launcher** when the phone tells the
  launcher that it is giving way before it hands over the Home press. Corrected by reading the code:
  no emulator sends the events in that order.
- **Home always goes to Active Frames**, a new setting in Launcher settings, Active Frames, off by default:
  the gesture or the key goes there from any page, the Hub included. Off, Home on Active Frames goes
  to the apps, as before.
- **The wallpaper no longer goes black when Home is pressed in an app**, on Android 16 and 17, with the
  Home key or button. Those versions of Android keep the wallpaper out of sight until their animation is over,
  about 0.2 seconds, and the home stood on black meanwhile. An app cannot show the wallpaper sooner, so the
  home lays under itself the mean colour of the wallpaper, or the launcher's own rings where they are the
  wallpaper, and clears it away over the real one. The home gesture never had this.
- **A swipe to the side no longer pulls the notifications down.** A thumb that turns a page moves in an arc
  and often sets off more down than to the side; the home decided after about two millimetres. It now waits
  until the finger has gone further and straighter, and looks again as it leaves.
- **A swipe that is too short or too slanted to turn the page no longer opens the app** it was made on, on
  Active Frames and on the two keys at the bottom.
- After a restart the launcher shows Active Frames once it knows what is open: it said "No open apps" for a
  moment.
- With Active Frames in front, a change of theme, font or colour leaves them in front.
- The launcher still opens on the apps when the phone starts.

## Release notes for Google Play

### en-US

```
• Leaving an app now lands on Active Frames also when Android had closed the launcher in the meantime
• New setting: Home always goes to Active Frames (Launcher settings, Active Frames)
• Swiping between pages no longer pulls the notifications down or opens an app by mistake
• The wallpaper no longer flashes black when you press Home (Android 16 and later)
```

### it-IT

```
• Uscendo da un'app si torna agli Active Frames anche quando Android nel frattempo aveva chiuso il launcher
• Nuova impostazione: Home porta sempre agli Active Frames (Impostazioni del launcher, Active Frames)
• Scorrendo tra le pagine non si aprono più per sbaglio le notifiche o un'app
• Lo sfondo non diventa più nero per un attimo quando premi Home (Android 16 e successivi)
```

## Checked

On Android 11 (720x720, 240 and 280 dpi), Android 16 and Android 17 (1080x1920), the last two with the
real gesture.

- The launcher killed while an app is in front, then Home: Active Frames. On 0.8.2 the same steps gave
  the page of the apps (Android 16).
- An app left normally: Active Frames; Home again: the apps.
- With the setting on (Android 11 and 16): Home on the apps, on Active Frames and on the Hub.
- A change of light and dark with Active Frames in front; a restart of the phone (Android 11 and 16).
- The settings page in English, Italian, German, Polish and Turkish.
- The return with the Home key, recorded frame by frame (Android 16): over a light wallpaper, a dark one
  and the launcher's rings, from the pages and from the Hub, no black. On Android 17 the same, and black again with
  the correction switched off. Back and the home gesture are as they were.
- Swipes made as a thumb makes them (Android 11, 720x720): 24 to the side, no notifications; 14 down,
  13 opened them, and the one that did not came while the shade of the one before was still closing; 10 up,
  10 opened the search.
- The same on Android 16 and 17 (1080x1920, home gesture on): 24 to the side, no notifications; 12 of 12 down;
  10 of 10 and 14 of 14 up. A swipe up held still shows the strip of the Hub, bent to the right it opens the Hub,
  let go it puts everything back.
- The sources against Android 11; the permissions of the build for Google Play, the same ten.

## Known limit

When Android had closed the launcher and the home gesture is made in an app, Android 16 can still show
black for about a tenth of a second: the system puts the wallpaper away when its own animation ends, and
the launcher is still starting. If it starts sooner than that, there is no black.
