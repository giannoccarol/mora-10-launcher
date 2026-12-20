# Release 0.7.9: gestures of your choice, a double tap that locks the screen, the Hub's keys over its list

Version code 70900, version name 0.7.9. Asked for while trying 0.7.8 on a phone: the wallpaper
flickered when the system's home gesture was made on the home, the swipes on the home should be
of one's own choice with a swipe up that opens the search, and a double tap should be able to
lock the screen.

## Status

Built and checked on the emulators on 20 December 2026 and pushed to GitHub. **Not uploaded to
Google Play**: more is to come before the next upload, and this version brings an accessibility
service, which the Play Console wants declared (see "For Google Play"). Not in a ROM and not
installed on a phone yet; bb2droid's `main` pins 0.7.5.

## What changed from 0.7.8

- **A swipe up, a swipe down and a double tap, each with an action of your choice** (Settings,
  Home, Apps and gestures). The choice is the one the keys and the corners have: none, an app, a
  number to dial, or an action of the launcher. Out of the box a swipe up opens the search, with
  the marks of the pages gathering into its field as they do under a held finger; a swipe down
  brings the notifications; a double tap does nothing. Whoever had chosen the quick settings or
  the search for the swipe down keeps that.
- A swipe is the page's own where the page scrolls that way (Active Frames with many frames, the
  page of widgets), and no gesture runs while the home is being edited. A double tap counts on
  an empty place of a page: not on an icon, a frame, a widget or a key.
- **Three more actions**, for the gestures and for the keys and corners as well: Notifications,
  Quick settings, Lock the screen.
- **Lock the screen.** In a ROM the launcher is signed with the platform's key and turns the
  screen off by itself. As an ordinary app Android gives it one way, an accessibility service
  asked to lock the screen; the launcher has one that does nothing else (`LockService`): it asks
  for no events and cannot retrieve what is on the screen. It is off until the user turns it on.
  Choosing the action, or using it, while the service is off brings a panel that says so and
  opens Android's accessibility settings.
- **The wallpaper no longer flashes on the home gesture.** With gesture navigation, a swipe up
  from the bottom edge on the home has the system take the home's window for its own animation
  and fade it for a moment. The dark veil the home lays over the wallpaper is part of that
  window, so the wallpaper showed lighter for about a quarter of a second. Where the system is
  moved with gestures the veil now starts off; "Darken the wallpaper" in the settings still turns
  it on, and whoever had set it keeps what they set. With the three keys nothing changes. The
  names of the icons keep their shadow, which is what makes them readable.

- **The Hub's keys lie over the list, and writing is a disc.** Asked for after looking at
  the bar of BB10 beside the Hub's own, on drawings of four ways to bring the two closer. The
  four keys are as they were, with their caps and the names "Unread" and "Search". The wide
  "Compose" key is now a disc of the accent among them, larger than the keys and standing above
  them. The row has no band behind it and takes no room of its own: the list goes on to the
  foot of the screen and its rows pass under the keys, showing between one and the next. The
  keys cast a light shadow so that they do not run into what is under them, and the last rows
  come up clear of them. A touch between the keys goes to the row under it. The keys for the
  rows picked lie over the list in the same way, and there the disc is "Done": it stands
  between Read and Flag on one side and Later and Delete on the other.
- **The trackpad in a Hub opened with a finger.** The first move of the trackpad took the focus
  to an icon of the home hidden behind the Hub, and the next ones moved it about there. Now
  nothing of the home takes the focus while the Hub is open, and the first move puts it on the
  first row of the list. Down from the last row goes to the disc, left and right move along the
  keys, up goes back to the list.

## What it does not do

- The icons still fade and come back during that gesture: that is the system's animation of
  the home, and a launcher that is not the system's own cannot change it.
- On a phone where the veil is turned on by hand with gesture navigation, the flash is back.
- Locking through the accessibility service is a lock, as the power key gives: what unlocks the
  phone afterwards is what the phone is set to.
- The rows under the Hub's keys are not blurred: the keys are solid. The names on the keys give
  way to the icon alone where a key is too narrow for both, as before ("Da leggere" on a tall
  phone in Italian).
- The pictures of the store listing still show the Hub with the wide "Compose" key.
- On an APK installed by hand, Android 13 and later hold back the accessibility switch of the
  app until "Allow restricted settings" is chosen in its App info. Installs from Google Play do
  not have this.

## For Google Play

- **An accessibility service is in the manifest for the first time.** Before 0.7.9 can be
  uploaded the Console asks for the accessibility declaration: what the service is used for
  (the user's "Lock the screen" action, nothing else), that it is not an accessibility tool, and
  possibly a short video. `docs/release/play-console.md` has the answers ready. The panel shown
  before the user is sent to the settings says what the service does and that it collects
  nothing, with a way to refuse.
- Permissions: `aapt2 dump permissions` on the release APK lists the same ten as 0.7.8.
  `DEVICE_POWER`, new in the main manifest for the ROM, is removed from the Play build.
- The privacy policy has a paragraph on the service, in both languages.

## For a ROM

- `DEVICE_POWER` is a signature permission: the platform certificate grants it, and the
  allowlist XML does not change. With it "Lock the screen" needs nothing turned on.

## Release notes

Not sent anywhere yet. For Google Play, where a tester may come from 0.3.0:

```
<en-US>
New: choose what a swipe up, a swipe down and a double tap on the home do. A swipe up opens the search. Lock the screen is one of the actions.
Fixed: the wallpaper flashed on the home gesture; pages of apps half empty on tall phones.
Since 0.3.0:
• Hub: drag a row for Later, Flag, Delete
• Search: sums, measures, dates; contacts and their chats
• A first page with the apps you use most
• Widgets: a page after your apps
• Work profile apps
</en-US>
<it-IT>
Novità: scegli cosa fanno lo scorrimento in su, in giù e il doppio tocco sulla home. In su si apre la ricerca. Tra le azioni c'è Blocca lo schermo.
Corretto: lo sfondo lampeggiava al gesto home; pagine di app mezze vuote sui telefoni alti.
Dalla 0.3.0:
• Hub: trascina una riga per Più tardi, Contrassegna, Elimina
• Ricerca: calcoli, misure, date; contatti e le loro chat
• Una prima pagina con le app più usate
• Widget: una pagina dopo le app
</it-IT>
```

For a release that follows 0.7.8, English:

```
Gestures of your choice.
• A swipe up, a swipe down and a double tap on an empty place of the home each do what you pick in the settings: an app, a number, the search, the Hub, the notifications, the quick settings, locking the screen
• Out of the box a swipe up opens the search and a swipe down the notifications
• Lock the screen: in a ROM it works by itself; elsewhere turn on the launcher's accessibility service, which does nothing else
• The wallpaper no longer flashes lighter when the home gesture is made on the home
```

Italian:

```
Gesti a scelta.
• Lo scorrimento in su, quello in giù e il doppio tocco su un posto vuoto della home fanno ciò che scegli nelle impostazioni: un'app, un numero, la ricerca, l'Hub, le notifiche, le impostazioni rapide, il blocco dello schermo
• In partenza lo scorrimento in su apre la ricerca e quello in giù le notifiche
• Blocca lo schermo: in una ROM funziona da solo; altrove va attivato il servizio di accessibilità del launcher, che non fa altro
• Lo sfondo non lampeggia più quando il gesto home viene fatto sulla home
```

## How it was checked

Tall Android 16 emulator with gesture navigation (ordinary app) and square Android 11 emulator
with the three keys (signed with the platform's test key):

- The flash: the screen recorded during a swipe up from the bottom edge on the home, and the
  brightness of a patch of wallpaper read frame by frame. Before: 22.6 at rest, 30.9 for eight
  frames during the gesture. After, with the veil at its new default: 30.9 to 31.0 on every
  frame.
- Swipe up on a page of icons: the search opens with the keyboard, on both emulators. Swipe
  down: the notifications. On Active Frames with more frames than fit, both swipes scroll the
  frames.
- The settings show the three rows with what each does; the choice lists the three new actions.
- Double tap set to "Lock the screen" on Android 16: the panel explains, its key opens the
  accessibility settings, where the service is listed with its summary. With the service on
  (set from the shell), a double tap on an empty place of the page of the most used apps and of
  Active Frames turns the screen off. One tap, two taps 0.8 s apart and two taps in different
  places do nothing.
- On Android 11 with the platform's key: no panel, the double tap turns the screen off with no
  service on (`DEVICE_POWER` granted, read from `dumpsys package`).
- The Hub's keys, square emulator, light and dark: each key does what it did (accounts, unread
  with its chosen look, the compose panel from the disc, search, more); the list scrolled to its
  end leaves the last row clear of the keys; a touch in the strip above the keys opens the row
  under it; picking rows brings its four keys and the "Done" disc over the list, the disc
  ends the picking, and "Deleted, Undo" shows above the disc. Tall emulator: the same row, with the unread key down to its icon in Italian.
- The trackpad, square emulator, after opening the Hub with a swipe: the first move down lands
  on the first row (read from the focused view in `dumpsys activity top`), fifteen more reach
  the disc and stay there, right and left move along the keys, up returns to the last row.
  The same while rows are picked, where down from the last row lands on "Done".
- Debug, preview and release builds, the bundle, the Android 11 compile check, `search-check`,
  `hub-check` on the square emulator. On the tall one `hub-check` counts one row more, a
  notice of that emulator's own system ("Set a screen lock"), not something of the launcher.

Not checked: a phone; the Hub's keys with the real trackpad of the Classic; a conversation
or the accounts open when the trackpad first moves; the accessibility switch pressed by hand, with the system's own consent
dialog; the gestures of Samsung, Xiaomi and others, which may not say they are on the way
Android's own do; a double tap on the page of widgets; TalkBack.
