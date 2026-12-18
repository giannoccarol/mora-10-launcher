# Release 0.2.1: an icon and a first-launch guide

Version code 20100, version name 0.2.1, for the "Closed testing - Alpha" track.

## Status

Uploaded to "Closed testing - Alpha" and sent for review on 18 December 2026 (it takes the place
of 20000); approved and available to the testers the same day. The only message of the Console was the usual one about the missing deobfuscation
file: the build is not minified.

## Why

Installed from Google Play, 0.2.0 had no icon: the only way in was Android's "default home app"
setting, and nothing said so. A tester who installs it has to find something to open.

## What changed from 0.2.0

- **An icon in the app list** (`.Start`, an alias of the guide). The launcher leaves its own
  package out of its pages, so the icon shows only in other launchers.
- **A first-launch guide** (`setup/SetupActivity`): welcome, home app, notification access for
  the Hub, the two optional accesses (usage access and contacts), and a last page with how to
  get around. Each step is a coloured card with its own picture, a title, a few lines and one
  key; every step can be skipped, and what is already granted shows as done.
  - The home step uses Android's own "set as default home app" question (`RoleManager`); becoming
    the home app restarts the process, and the guide picks up where it was.
  - The Hub step opens the system's notification access page of the launcher itself.
  - It also opens once from the home when the launcher was made the home app from Android's
    settings; in a ROM that makes it the home app and grants notification access it never shows.
  - Once finished, the icon opens the Launcher settings; the guide is under About → "First steps".
- **The pictures** are original vector artwork drawn by `tools/setup_art.py`, three layers each,
  animated by the guide.

## Checked on 18 December 2026

Android 16 emulator with Google apps, debug build, starting from the Pixel launcher as home app:
the icon in its app list; the whole guide on the tall screen (1080×1920) in light and dark, with
the system dialogs for the home app, notification access and contacts; the same pages on the
square screen (720×720), and the pages in Italian. The sources still compile against the
Android 11 SDK.

On the emulator there is a moment of black between the splash and the first page. The pictures
are drawn off the main thread, and an empty app takes almost a second for its first frame there
too (no graphics card), so it looks like the emulator: to be looked at on a phone.

Not checked: a real phone, and the Classic ROM.

## Release notes

English (en-US):

```text
• Mora 10 now has an icon in your app list
• New first-launch guide: it makes Mora 10 your home screen and asks for what the Hub and the search need, one step at a time
Bugs and ideas are welcome in the testers group. Thanks for testing!
```

Italiano (it-IT):

```text
• Mora 10 ora ha un'icona nell'elenco delle app
• Nuova guida al primo avvio: imposta Mora 10 come schermata home e chiede ciò che serve all'Hub e alla ricerca, un passo alla volta
Bug e idee sono benvenuti nel gruppo dei tester. Grazie per le prove!
```
