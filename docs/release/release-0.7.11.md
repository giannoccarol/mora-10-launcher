# Release 0.7.11: one blue with white on it, corners in three sizes, round frames, a search in one card

Version code 71100, version name 0.7.11. A review of how the launcher looks, made on a canvas of
every colour and corner in use and then of a few ways to put them in order; the developer chose
among them.

## Status

Built on 20 December 2026 and on GitHub. **Sent for review on Google Play the same evening**, as
a release of the closed test (it takes the place of 71000, which had been approved and was
available to the testers since 18:52), **and approved**: available to the testers from 19:31 of
that day. The only message of the Console was the usual one about
the missing deobfuscation file; the accessibility declaration made for 0.7.10 stands.

With it went the pictures of the store listing, taken again with this look: the feature graphic
in English and in Italian and the eight phone screenshots in each language (the icon is the
same). All of them are labelled as made with AI, as the developer chose for 0.7.10.

The notes sent to Google Play:

```
<en-US>
New look: one blue accent with white on it, softer corners in three sizes, rounder Active Frames, and a search in one card with the key that Enter presses.
Also new: choose what a swipe up, a swipe down and a double tap on the home do (Lock the screen is one of the actions); the Hub's keys lie over the list, with a round key to write; touchpad keyboards (Titan) and TalkBack open apps and turn pages; Active Frames in three rows. New icon.
Fixed: the wallpaper flashed on the home gesture.
</en-US>
<it-IT>
Aspetto nuovo: un solo azzurro con il bianco sopra, angoli più morbidi in tre misure, Active Frames arrotondati e la ricerca in una scheda sola, con il tasto che Invio preme.
Novità: scegli cosa fanno lo scorrimento in su, in giù e il doppio tocco sulla home (c'è anche Blocca lo schermo); i tasti dell'Hub stanno sopra la lista, con un tasto tondo per scrivere; tastiere touchpad (Titan) e TalkBack aprono le app e girano le pagine. Icona nuova.
Corretto: lo sfondo lampeggiava al gesto home.
</it-IT>
```

## What changed from 0.7.10

- **One accent, a deeper blue with white on it.** The accent as a fill is `#0092CC` (it was
  `#19B8F0` with a dark ink): keys under the finger or the trackpad, the disc that writes, one's
  own bubble, the key that sends, switches. Its quiet forms follow it (text and marks, the
  container of counts and of what is chosen), in light, dark and black. White on this blue is
  3.5:1: enough for icons and large words, under the 4.5:1 asked of small text, and a choice of
  the developer for a look nearer BlackBerry's.
- **No red on the home.** The counts on icons and on frames and the dot on the Hub's mark in the
  page indicator are in the accent; red stays for what deletes. The blue of the default
  wallpaper and of the bottom keys is the same accent, no longer a second one.
- **Corners in three sizes**: 12 for small things (the square behind a row's icon, a count), 20
  for what is pressed or written in (keys, lit rows, bubbles, fields, the Hub's list, frames),
  30 for what holds other things (panels, the open folder, groups and tiles of the settings,
  cards of widgets). Eleven different corners between 16 and 36 are gone. Beside them only the
  circle and, for the search bar and the switches, the pill. The guide's cards keep theirs.
- **Lit rows agree with their panel.** A row that is pressed, has the focus or is chosen lies
  ten units inside its panel or group, so that its corner follows the panel's: in panels, menus,
  the Hub's accounts, the search and, now, the rows of the settings, which were lit from edge
  to edge. The rows of the Hub's list still light whole, with their day's block.
- **Active Frames** have the corners of a key and a strip in the colours of the launcher's
  panels, light or dark with the theme (it was always light). Where there is no picture of the
  app, the newest unread message stands under the icon on two lines, who wrote and what, each
  cut short and never broken in two.
- **The search is one card.** The best match is the lowest row, with the key that Enter presses
  on it ("Go"); the others stack above it kind by kind, with a line between kinds and each
  kind's name at the end of its topmost row. The keys that narrowed the search, which ran off
  the screen, are one key at the start of the bar: it names the kind and opens the choice in
  the card. Tab still goes through the kinds, and Back puts the choice away before the search.

## Made after the bundle went to Google Play

These two are on GitHub (commit fcfecf6) under the same version name, but they are **not in the
bundle 71100** that was sent to the closed test: they reach Google Play with the next version.

- **Ready answers are bubbles to send.** Under a conversation the answers the app suggests and
  one's own quick replies were keys like any other, with "Mark as read" among them, and ran off
  the screen. They are now outlines of one's own bubble at the right, each with the mark of
  sending, on two lines at most: a touch sends one as it is (it went in the field before), a
  held one puts it in the field to be added to. Marking as read is a key in the header, there
  while the app's notification is; the app's other actions stay keys above the answers.
- **A full Hub can be pushed away again.** Since its keys lie over the list (0.7.9) a list long
  enough to pass under them left no place for the swipe to the left that sends the Hub away:
  every touch fell on a row, which showed its actions. The foot of the list, where the keys
  are, belongs to that swipe again, as the strip along the right edge does.

## What was tried

- The store's scene on the Android 16 emulators, tall (1080x1920) and square (720x720): home,
  Active Frames, Hub, conversation, search with and without the on-screen keyboard, the choice
  of kinds, an open folder, the Hub's accounts and the settings in dark, a panel of choices, a
  pressed row of the settings.
- The square Android 11 profile with the platform's test key, at 240 and 280 dpi: frames with
  the pictures of the apps, the home, the search, the Hub.
- `tools/hub-check.sh` on the square Android 16 profile: the Hub holds what is expected, plus a
  notification of Android's own on that emulator ("Set a screen lock").
- The sources compile against the Android 11 SDK, as the ROM builds them.
- The conversation on a tall Android 13 emulator and on the square Android 11 one: an answer
  touched reaches the demo app and comes back as one's own bubble, a held one goes in the
  field; the key that marks as read is there while the notification is. With eleven rows in
  the Hub, a swipe to the left from the foot of the list sends the Hub away and one on a row
  shows its actions.
- Not on a phone: neither the Classic nor a tall one. The emulators have no graphics card and
  no vibrator.
