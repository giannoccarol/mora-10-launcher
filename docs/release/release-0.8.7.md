# Release 0.8.7: the peek in the first-launch guide

Version code 80700, version name 0.8.7.

## Status

Built on 30 December 2026 and on GitHub. **Available to the testers of the closed test on Google Play since 15:28
the same day**, sent for review at 15:05 (it takes the place of 80600). The bundle is that of commit 713c045. The only message of the Console was the
usual one about the missing deobfuscation file. **Checked on emulators only, not on a phone.** Not in the ROM for
the Classic.

## What changed from 0.8.6

- **The guide has a page about the peek from other apps**, after the one about the Hub. A small screen shows an app
  with the line at its left edge: a finger pulls the line in, the counts come first and the Hub behind them, and
  pushed back it leaves the app that was there.
- The key of that page turns the peek on and opens Android's list of the apps that may display over others. Back
  from there with the access given, the page says so and the guide goes on; without it, or skipped, the peek stays off.
- The page is left out without notification access: there would be nothing to pull in.
- In the page about the search, on a square screen, long words no longer run out of the small search field.

The guide can be seen again from Settings, About, "First steps".

## Permissions

The same eleven of 0.8.6, without `INTERNET`, the call log or text messages: `aapt2 dump permissions` on
30 December 2026.

## Release notes for Google Play

### en-US

```
• The guide you see at the first start now has a page about the peek from other apps: try it with a finger, turn it on right there or skip it
• To see the guide again: Settings, About, First steps
```

### it-IT

```
• La guida del primo avvio ora ha una pagina sul peek dalle altre app: provalo con il dito, attivalo da lì oppure salta
• Per rivedere la guida: Impostazioni, Informazioni, Primi passi
```

## Checked

On Android 11, tall (1080x2400) and square (720x720, 240 and 280 dpi), and on Android 16 (1080x1920, gesture
navigation).

- The small screen: half way, all the way, pushed back. The key, back from Android's list with and without the
  access, the access given beforehand, the page skipped, Back from the page after it, no notification access.
- On Android 16 also the access given by hand on the system's own screens, the line that is then at the edge, and
  the Hub pulled in over the clock and closed again.
- The page in the ten languages on the square screen, in eight of them on the tall one.
- The two other pages with a small screen, which now share its drawing: the search, tried with a held finger, and
  the widgets, which stays out of the guide.
- The Hub's check (11 rows) and the search's (387 cases); the sources against Android 11.
- Not checked: a real phone, and Android 12 to 15.
