# Release 0.8.4: menus that follow the finger

Version code 80400, version name 0.8.4.

## Status

Built on 30 December 2026 and on GitHub. Sent for review to the closed test on Google Play at 11:14
the same day (it takes the place of 80300), and **available to the testers since 11:37**. The bundle is that of commit 0f89633. The only message
of the Console was the usual one about the missing deobfuscation file. **Checked on emulators only,
not on a phone.** Not in the ROM for the Classic, which has 0.8.0.

## What changed from 0.8.3

- **One light for all the rows of a menu.** In the side menus and in the results of the search a drop of
  the accent colour runs under the finger from row to row: it stretches between two of them, shows
  what is under it a little larger, and stops where it belongs without going past it. Each row it
  comes to is felt as a light tap. What it is on is taken as the finger leaves; beside the menu the
  drop goes and nothing is taken. On what deletes it turns red.
- **The menu goes on from the finger that called it.** Hold an empty place of the home and slide without
  lifting: the drop is under the finger as it reaches the actions. Lifted without moving, the menu
  stays open, as before. An icon that is held is still carried by moving it, and its menu opens when it is let go.
- **A side menu longer than the screen scrolls as the finger comes to its ends.** It was scrolled by dragging it.
  The results of the search are still scrolled by dragging them.
- The trackpad and the arrows move the same drop. **They work in a side menu that was opened with a finger too**: the
  first arrow gave the focus to what was behind the menu, and Enter opened that. It was so in 0.8.3 as well.
- **The two keys at the bottom fly into their frame.** The icon leaves the corner, turns into the one of the app
  on the way and lands in the first Active Frame, which then opens: what the icons of the pages did
  already. The phone and the camera of the start did nothing of the kind. Where Android would ask which
  app to use, or with that journey turned off in the settings, the app grows out of the key.
- **Two whole rows of Active Frames on a square screen.** The frames had the size of BB10 there, and the
  second row was cut. Settings, Active Frames, Rows on a screen, "As on BB10" gives that size back, and who
  had chosen it by hand keeps it. On a tall screen nothing changes.

## Release notes for Google Play

### en-US

```
• Menus and search results now follow your finger: slide along them and lift on the one you want
• Hold an empty spot on the home and slide straight to an action
• The two keys at the bottom fly into their Active Frame, like the other icons
• Square screens now show two whole rows of Active Frames
```

### it-IT

```
• I menu e i risultati della ricerca seguono il dito: scorri e alza il dito sulla voce che vuoi
• Tieni premuto un punto vuoto della home e scorri direttamente fino all'azione
• I due tasti in basso volano nel loro Active Frame, come le altre icone
• Sugli schermi quadrati ora si vedono due file intere di Active Frames
```

## Checked

On Android 11 (720x720, 240 dpi; the frames at 280 dpi too) and Android 16 (1080x1920).

- The home's menu by a held finger that then slides, up and down, to an action and out to the side; the menu of an
  icon down to Uninstall and back up, which scrolls; the menu of a frame, also from its title.
- The search: a finger along the results, a long press on one, more than a screen of them dragged, and the arrows.
- Vibrations as Android 11 lists them: one for each row the finger comes to.
- The keys at the bottom: phone (both), camera (Android 16), an app chosen for one of them, with the journey through the
  frames turned off, and Home pressed three times while the icon was in the air: the key is back each time.
- The arrows in the home's menu, opened with the Menu key and after a finger had touched the screen (both versions of Android);
  a plain touch on the last row; a swipe to the side that sends the menu away; a row of the Hub held and slid into its menu.
- Light and dark, with the default blue, orange, black on dark and white on light. Animations turned off: the drop is at once where the finger is.
- At rest nothing is drawn, with a row lit too. The same gestures as on 0.8.3 on the menu and on the search cost the same.
- The sources against Android 11.
