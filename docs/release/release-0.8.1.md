# Release 0.8.1: order inside folders, right dates in the Hub

Version code 80100, version name 0.8.1. Two faults reported by a tester on Reddit.

## Status

Built on 29 December 2026 and on GitHub. **Sent for review on Google Play the same day**, as a release
of the closed test (it takes the place of 80000, which the testers have had since 14:19). The bundle is
that of commit fe254c0. The only message of the Console was the usual one about the missing
deobfuscation file. **Checked on emulators only, not on a phone.** Not in the ROM for the Classic,
which has 0.7.19.

## What changed from 0.8.0

- **Apps inside a folder can be put in order.** It had never been written: while the finger was over
  the open folder the drag did nothing. An icon is now held and carried to its place, and the others
  make room as on a page. A long folder scrolls while the icon is held near its top or bottom.
- **With the trackpad too**: "Move" in the icon's menu picks it up, the arrows carry it, Enter puts it
  down. In edit mode Enter picks it up straight away.
- **A folder opened with a finger takes the trackpad.** The arrows used to move among the icons of the
  page behind it.
- **The Hub no longer believes every date an app gives.** The time of a row was the one written by the
  app in its notification, as it was. A reminder that carries the date of its appointment stood under
  next year, and an app that counts in seconds instead of milliseconds ended up in January 1970. Such a
  row now has the time its notification arrived. A time up to a day ahead is kept.
- **Rows already saved with a date to come are put right** the first time this version starts (the
  Hub's database goes to version 4). As before, going back to an older version empties the Hub.

## Release notes for Google Play

### en-US

```
Apps inside a folder can be put in order: hold an icon and drag it, or use "Move" in its menu.
The Hub no longer shows a wrong year when an app gives its notification a wrong date.
A folder opened with a finger now takes the trackpad too.
```

### it-IT

```
Le app dentro una cartella si possono riordinare: tieni premuta un'icona e trascinala, o usa "Sposta" nel suo menu.
L'Hub non mostra più un anno sbagliato quando un'app dà alla notifica una data errata.
Una cartella aperta con il dito ora risponde anche al trackpad.
```

## Checked

On the square screen (Android 11, 720x720, 240 dpi) unless said otherwise.

- An icon carried from the first place to the fourth and past the last one, also at 280 dpi and on a
  tall screen with Android 16. The order is saved, and the small icons of the folder on the home follow.
- A folder of 13 apps, scrolled by the drag down to the end and back up.
- An icon carried out of the folder, and one held still and let go, which opens its menu.
- The trackpad: "Move" from the menu, the arrows, Enter, Back.
- The faults made again with 0.8.0 (headings of 3 January 2027 and of an impossible year, a row in
  1970), then 0.8.1 installed over it: the dates are plausible.
- `tools/hub-check.sh` has two new notifications, an appointment to come and one counted in seconds. It
  passes on Android 11 and on Android 16, which throws the second away by itself before any launcher
  sees it. `tools/search-check.sh` has 24 new cases for the dates.
- The sources compile against Android 11, and the permissions are those of 0.8.0. No crash.
- Not seen: a real phone, and the app that showed the wrong year to the tester.
