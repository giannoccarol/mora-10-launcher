# Release 0.7.10: what 0.7.9 made reaches Google Play, with touchpad keyboards and frames in three rows

Version code 71000, version name 0.7.10, for the "Closed testing - Alpha" track. It carries
everything of [0.7.9](release-0.7.9.md), which was never sent to Google Play as such, and two
things a tester on a Unihertz Titan 2 Elite asked for.

## Status

Built on 20 December 2026 and on GitHub. **Sent for review on Google Play the same evening**, as a
release of the closed test (it takes the place of 70800, which was available to the testers),
**and approved**: available to the testers from 18:52 of that day, with the new listing.
The only message of the Console was the usual one about the missing deobfuscation file.

- **Accessibility services declaration**, filled before the release could be saved: the API is
  used for "App functionality" and for nothing else, no personal or sensitive data is collected
  or shared through it, and the notice the app gives is shown in a video (87 seconds, on the
  tall emulator: the home's menu, the settings, "Lock the screen" chosen for the double tap, the
  panel with its two keys, Android's accessibility settings and its own consent, then the double
  tap that locks). The developer put the video on his Google Drive, open to whoever has the
  link, and that link is in the declaration.
- **The store listing went with it.** The new icon, the feature graphics and the eight phone
  screenshots in each language were sent for review the same evening. Saving them asks whether
  the images were created or changed with AI: the developer said to label them, so all nineteen
  carry the AI label on Google Play. Sending them restarted the review of the release, begun a
  few minutes before, so that release and listing are in one review.

A bundle of 0.7.9 (70900) was uploaded as a draft first, so that code is used: this is why the
release is 71000.

## What changed from 0.7.9

- **Keyboards that work as a touchpad click the icons and turn the pages.** On a Titan the
  keyboard used as a touchpad with "slide and click" could not open an app from the home. Such
  keyboards, like TalkBack, click and scroll through Android's accessibility actions; the icons
  did not say they could be clicked, and the pager was hidden from accessibility services. The
  icons now answer a click as they do a tap, and the pager turns its pages on the scroll
  actions.
- **Active Frames in three rows.** A setting (Active Frames, "Rows on a screen") makes it three
  rows of smaller frames instead of two: six frames on a screen without scrolling, with two in
  a row. Two rows stay the default.
- **The names under the icons** sit a little further from them.

## The store listing

- **New graphics**, all of them: the icon (the berry made of keyboard keys, on white), the
  feature graphic in English and in Italian, and the eight phone screenshots in each language,
  taken again with the build of 0.7.9: the Hub with its keys over the list and writing in a
  disc, the home on the first page of apps. They were taken before the names moved a little
  lower under the icons; the difference is a few pixels.
- The texts of the listing are those of 0.7.1: they do not speak of the page of the most used
  apps, of the gestures or of locking the screen.

## For Google Play

- Permissions: `aapt2 dump permissions` on the release APK lists the same ten as 0.7.8; no
  `INTERNET`, no SMS or call log, no `DEVICE_POWER`.
- The accessibility service is the one of 0.7.9 (`LockService`, no events, no window content).
  The icons answering accessibility actions is not a service: it is what any clickable view
  does. The accessibility service of the demo app "Chat" is a test tool and is not in the
  bundle.

## Release notes

For Google Play, where a tester may come from 0.3.0:

```
<en-US>
New: choose what a swipe up, a swipe down and a double tap on the home do; a swipe up opens the search, and Lock the screen is one of the actions. The Hub's keys lie over the list, with a round key to write. Touchpad keyboards (Titan) and TalkBack open apps and turn pages. Active Frames in three rows. New icon.
Fixed: the wallpaper flashed on the home gesture.
Since 0.3.0:
• Hub: drag a row for Later, Flag, Delete
• Search: sums, measures, dates; contacts and chats
</en-US>
<it-IT>
Novità: scegli cosa fanno lo scorrimento in su, in giù e il doppio tocco sulla home; in su apre la ricerca, e c'è l'azione Blocca lo schermo. I tasti dell'Hub stanno sopra la lista, con un tasto tondo per scrivere. Tastiere touchpad (Titan) e TalkBack aprono le app e girano le pagine. Active Frames su tre righe. Icona nuova.
Corretto: lo sfondo lampeggiava al gesto home.
Dalla 0.3.0:
• Hub: trascina una riga per Più tardi, Segna, Elimina
• Ricerca: calcoli, misure, date; contatti e chat
</it-IT>
```

## How it was checked

What is new since 0.7.9 was checked by the session that made it: on the square and on the tall
emulator an accessibility click from outside opens "Clock" (before it did not), the pages turn
on the scroll actions, a plain touch opens as before, and the rows chosen for Active Frames are
kept. Not on a Titan. For this release: debug, preview and release builds and the bundle, the
Android 11 compile check, `search-check`, and the permissions of the release APK.

Everything else is in [release-0.7.9.md](release-0.7.9.md).
