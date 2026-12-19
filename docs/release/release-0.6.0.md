# Release 0.6.0: widgets

Version code 60000, version name 0.6.0. It contains 0.4.0 (the Hub) and 0.5.0 (the search), which
were not published.

## Status

Built and checked on the emulators on 19 December 2026. **Not uploaded to Google Play, not in a
ROM and not installed on a phone yet.**

## What changed from 0.5.0

- **A page of widgets** between Active Frames and the apps, with its own mark in the page
  indicator, there only while it holds something. Four cells wide; a widget takes half the width
  or all of it and as many rows as it is given.
- **Other apps' widgets** are hosted: the system's question about holding widgets, the widget's
  own set-up screen, its size, and a place kept for one whose app is gone.
- **Arranging**: a widget held lifts and shows keys (up, down, width, taller, shorter, settings,
  take off); dragged onto another it takes its place.
- **Six widgets of the launcher's own**: Clock, Hub, Agenda, Now playing, People, Quick actions.
- "Add a widget" in the home's menu and in the search.

## For Google Play

- No new permission in the Play build. `BIND_APPWIDGET` is for a ROM and is removed from the
  release manifest, like the other system permissions; an ordinary install gets the system's
  "Create widget and allow access?" question instead.
- A new `<queries>` entry (`android.appwidget.action.APPWIDGET_UPDATE`) lets the Play build see the
  apps that offer widgets without `QUERY_ALL_PACKAGES`.
- The privacy policy says what widgets are and what the launcher's own show.

## For a ROM

`rom/privapp-permissions-io.github.giannoccarol.mora10.xml` lists `BIND_APPWIDGET`: with it the
launcher takes widgets without the question. See `docs/rom-integration.md`.

## Release notes

English:

```
Widgets.
• A page of widgets between Active Frames and your apps
• Six of the launcher's own: Clock, Hub, Agenda, Now playing, People, Quick actions
• Other apps' widgets on the same page
• Hold a widget to move it, resize it or take it off
```

Italian:

```
I widget.
• Una pagina di widget fra gli Active Frames e le tue app
• Sei del launcher: Orologio, Hub, Agenda, In riproduzione, Persone, Azioni rapide
• I widget delle altre app nella stessa pagina
• Tieni premuto un widget per spostarlo, ridimensionarlo o toglierlo
```

## How it was checked

- Square Android 11 emulator, launcher signed as a system app: the page appearing with the first
  widget and staying after a restart, the six widgets (the music one with the demo app's player
  that plays nothing), the keys of a held widget and the change of width, the Gallery widget with
  its set-up screen, the Google search bar.
- Square Android 16 emulator, ordinary install, light look: Clock, Hub and Agenda; the list of
  other apps' widgets; the system's question, and the Clock's digital widget after it.
- The builds and the Android 11 SDK check, as for 0.4.0.

## Not checked

- **The Play build's view of widget providers.** The debug build sees every package; the release
  build relies on the new `<queries>` entry, which was not tried on a device.
- Dragging a widget onto another with a real finger (the emulator was driven with taps), a widget
  with a scrolling list, a widget restored from a backup, People with real favourites and photos.
- A phone, and the ROM build, as for 0.4.0.
