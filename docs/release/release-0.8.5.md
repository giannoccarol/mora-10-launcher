# Release 0.8.5: what the testers asked for

Version code 80500, version name 0.8.5.

## Status

Built on 30 December 2026 and on GitHub. **Not sent to Google Play**: [0.8.6](release-0.8.6.md), made the same
day, has all of it and takes its place there. Checked on emulators; the peek also tried on a phone, where it
works. Not in the ROM for the Classic.

## What changed from 0.8.4

Everything here was asked for by people who use the launcher, on Reddit and in the testers' group. Whoever
does not touch the settings sees no change.

- **The peek from inside any app.** Settings, Hub, Gestures, "Peek from other apps", off at first. A short line
  stays at the left edge of the screen: pulled in, it brings the strip of unread counts and the Hub behind
  it over the app; let go early they go back, further in the Hub is open. Android asks to let the launcher
  display over other apps. The line is not there on the home, nor while an app has the whole screen, and
  Android hides it over its own settings and permission screens.
- **"Size and look" of Active Frames**, one panel for what were three settings: frames in a row, rows on a screen,
  the size of the icon in the frame (new) and how much of the wallpaper is seen through it (new, up to 75 %). A
  small phone beside them shows each choice as it is made, with the measures of the real page.
- **Apps in the Hub.** A list of every app with a switch, in the Hub's settings and in its own menu. What is turned
  off is kept out, and is back with its messages when it is turned on again.
- **Height of the rows of the Hub**, down to that of BB10, so that more of them fit.
- **Colour of the counts** on the icons, on Active Frames and beside the Hub's mark: the launcher's colour as before, or
  one of eight.
- A panel opened on the home closes with Home; it stayed over it.
- A word a little too long for its key is made a little smaller, as was meant. It was sometimes cut by an ellipsis.

## Permissions

One more in the Google Play build, `SYSTEM_ALERT_WINDOW` ("display over other apps"), for the peek from other
apps alone. The user gives it in Android's settings, when that is turned on. Eleven in all, still without
`INTERNET`, the call log or text messages: `aapt2 dump permissions` on 30 December 2026. The privacy policy says
what is drawn and which touches are received.

## Release notes for Google Play

### en-US

```
What you asked for:
• Peek from inside any app: turn on a line at the left edge, pull it in for the unread counts and the Hub (Settings, Hub)
• Active Frames: icon size and transparency, with a live preview
• Choose which apps show up in the Hub, and how high its rows are
• Unread counts can have their own colour
```

### it-IT

```
Quello che avete chiesto:
• Peek da dentro le altre app: attiva la linea sul bordo sinistro e tirala per i non letti e l'Hub (Impostazioni, Hub)
• Active Frames: dimensione dell'icona e trasparenza, con anteprima dal vivo
• Scegli quali app compaiono nell'Hub e quanto sono alte le righe
• I conteggi dei non letti possono avere un colore loro
```

## Checked

On Android 11 (720x720, 240 and 280 dpi) and Android 16 (1080x1920, gesture navigation).

- The peek over an app: pulled in and let go, pulled to the Hub, a plain tap on the line, with the screen turned, with
  the launcher killed behind the app, with the permission refused, given and taken back, over a film.
- The preview against the real frames: two and three in a row, two and three rows, small icon, 50 and 75 %.
- Apps turned off and on again from the home and from the settings, after a restart too; the lower rows with the keys
  of Tidy up and with a selection.
- Red counts on the icons, the frames and the mark of the Hub.
- The peek of the home and the preview of the grid, whose drawing is now shared: as before.
- German texts; the Hub's own check and the search's (387 cases); nothing drawn at rest, on the home and behind an
  app with the line there; the sources against Android 11.
- Not checked: frames with real pictures of the apps (system mode) made transparent.
