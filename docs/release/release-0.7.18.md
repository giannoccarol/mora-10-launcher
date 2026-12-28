# Release 0.7.18: the icons and the arrangement

Version code 71800, version name 0.7.18. What an app offers from its icon, how far an install is,
how the icons look, and a home that can be saved and brought back.

## Status

Built on 28 December 2026 and on GitHub, commit afed14e. Not sent to Google Play by itself: it
reached it inside 0.7.19 (see [release-0.7.19.md](release-0.7.19.md)).

Notes written for Google Play, taken up in those of 0.7.19:

```
<en-US>
Hold an icon and let go: its menu now has what the app offers, like a new chat or a new tab.
Apps being installed show on the home at once, with a bar that fills.
New icon style: themed icons, or an icon pack you installed.
Save the home and the settings to a file, and bring them back here or on another phone.
</en-US>
<it-IT>
Tieni premuta un'icona e lasciala: nel suo menu c'è anche ciò che offre l'app, come una nuova chat o una nuova scheda.
Le app in installazione compaiono subito nella home, con una barra che si riempie.
Nuovo stile delle icone: a tema, o un pacchetto di icone installato da te.
Salva la home e le impostazioni in un file e riprendile qui o su un altro telefono.
</it-IT>
```

## What changed from 0.7.17

- **App shortcuts.** The menu of an icon has up to four of the things its app offers from it, with
  their own pictures, between "Open" and the rest.
- **The menu of an icon with a finger.** An icon held and let go where it is brings its menu.
  Before, that only started the arranging of the page, and the menu needed the Menu key. Held and
  moved, the icon is carried as before; "Move" in the menu goes on arranging.
- **Installing.** An app being installed has an icon at the end of the pages at once: faint, with
  a bar. It can be moved and put in a folder, and the app takes that place when it arrives. An
  app being updated shows the bar on its icon. The icon of an updated app is read again: until now
  a new icon with the same name stayed the old one until the launcher was started again.
- **Icon style** (Settings, Home): original, themed or an icon pack. Themed icons use the
  one-colour drawing apps give for this; an app without one gets the two tones from its own icon.
  Packs are recognised by what is in them, a list of icons, not by name.
- **Save and restore** (Settings, Home): a file with the pages, folders, pinned and hidden apps,
  widgets, frames, the rules of the Hub's accounts and the settings. Apps that are missing keep
  their place until they are installed.

## What was tried

- On an Android 11 emulator at 720x720 and on an Android 16 one at 1080x1920: the menu with a
  finger and with keys, a shortcut opened, an icon held and carried; an install from a demo
  installer to its end and given up half way, an update, an app on its way moved into a folder,
  the launcher killed meanwhile; a demo icon pack with drawings, frame, cut and shine, then
  uninstalled while in use; themed icons, light and dark, with the drawing of the app and without.
- A file saved on one emulator and restored on the other; an app uninstalled, restored and
  installed again, back in its folder at its place; a file that is not one of these.
- With animations off, and at 280 dpi.
- The build against the Android 11 SDK, the permissions of the bundle, the search's cases, the
  Hub's check.

## Not tried

- On a phone.
- Icon packs that people use: the demo pack has the parts they have.
- An install from Google Play.
