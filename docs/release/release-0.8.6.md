# Release 0.8.6: back to the app you were in

Version code 80600, version name 0.8.6.

## Status

Built on 30 December 2026 and on GitHub. **Available to the testers of the closed test on Google Play since 14:55
the same day**, sent for review at 14:33 (it takes the place of 80400). The bundle is that of commit 3679fec. The only message of the Console was the
usual one about the missing deobfuscation file. **Checked on emulators only, not on a phone.** Not in the ROM for
the Classic. On Google Play it is the first with what [0.8.5](release-0.8.5.md) made, so its notes there tell both.

## What changed from 0.8.5

- **Closing the Hub that the peek opened over an app brings that app back.** Before, the home was behind it. The
  app stays under the Hub, and is seen again as the Hub is dragged off to the left; Back does the same. The
  Hub is the one of the home, with its menus, conversations, drafts and keys.
- A chat opened from that Hub comes back to it with Back, and with Back again to the app. Home goes home, and a
  shortcut on a held letter runs on the home.
- The Hub of the home is as it was.

## Permissions

The same eleven of 0.8.5, without `INTERNET`, the call log or text messages: `aapt2 dump permissions` on
30 December 2026.

## Release notes for Google Play

### en-US

```
What you asked for:
• Peek from inside any app: turn on a line at the left edge, pull it in for the unread counts and the Hub, close it and you are back in your app (Settings, Hub)
• Active Frames: icon size and transparency, with a live preview
• Choose which apps show up in the Hub, and how high its rows are
• Unread counts can have their own colour
```

### it-IT

```
Quello che avete chiesto:
• Peek da dentro le altre app: attiva la linea sul bordo sinistro e tirala per i non letti e l'Hub; quando lo chiudi torni all'app di prima (Impostazioni, Hub)
• Active Frames: dimensione dell'icona e trasparenza, con anteprima dal vivo
• Scegli quali app compaiono nell'Hub e quanto sono alte le righe
• I conteggi dei non letti possono avere un colore loro
```

## Checked

On Android 11 (720x720, 240 and 280 dpi) and Android 16 (1080x1920, gesture navigation), over the clock.

- The Hub dragged half way with the app seen beside it, let go both ways, pushed off, closed with Back and with Esc;
  the bars of the system in the light and in the dark look, and with the status bar hidden.
- A conversation, a draft kept over Home and found again, an answer sent, the menu of a row, "Later", a
  person's card with the permission for the contacts given there, the accounts on a swipe to the right, the actions
  of a row.
- A chat opened and left with Back and with Home; Home with a menu open; the screen turned, and switched off and
  on; the launcher killed behind the app; a held letter; the arrows.
- The home's own Hub; the Hub's check (11 rows) and the search's (387 cases); nothing drawn in three seconds at rest;
  the sources against Android 11.
- Not checked: the system mode of the ROM, where the launcher also moves the windows of the apps.
