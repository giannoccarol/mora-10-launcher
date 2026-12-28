# Release 0.7.16: every movement as one block

Version code 71600, version name 0.7.16. The movements of the launcher had grown one at a time:
a dozen durations, two springs, rows and marks that set off one after the other. They are now of
one kind.

## Status

Built on 28 December 2026 and on GitHub. **Sent for review on Google Play the same day** and
approved: available to the testers since 16:31. It went as a
release of the closed test (it takes the place of 71500, approved and available to the testers
since 15:18 of that day). The bundle is that of commit 8ecf7f6. The only message of the Console was
the usual one about the missing deobfuscation file. The store listing in the eight languages of
0.7.15 was sent with it.

The notes sent to Google Play:

```
<en-US>
Every movement has been redone: menus, Hub, search, folders, widgets and pages now move as one piece, at the same pace, and nothing bounces.
The search bar and the answer field rise together with the on-screen keyboard.
The peek brings its counts in whole, attached to the home.
Removed rows and widgets fade away while the others close up.
</en-US>
<it-IT>
Tutti i movimenti sono stati rifatti: menu, Hub, ricerca, cartelle, widget e pagine si muovono come un pezzo solo, allo stesso passo, e niente rimbalza.
La barra della ricerca e il campo della risposta salgono insieme alla tastiera a schermo.
Il peek porta dentro i conteggi tutti insieme, attaccati alla home.
Le righe e i widget tolti svaniscono mentre gli altri si chiudono.
</it-IT>
```

## What changed from 0.7.15

- **Three times and one curve.** What opens, arrives or changes place takes 300 ms, what leaves
  220, what answers a touch 160, all on the curve the Android keyboard moves on. Nothing goes past
  its place and comes back.
- **One block.** What belongs together moves together: a menu and the home that steps aside for
  it, the Hub with its strip and the home, a conversation and the list under it, the rows of a
  list. A finger can take any of them half way and lets it go at its own speed.
- **The peek** comes in whole and moves the home over by its width. The home is no longer made
  smaller.
- **The on-screen keyboard.** Android makes room for it in one step and then slides it in: the
  search bar was gone until the keyboard had passed, and the lower half of the home with it. The
  home now gives way as the keyboard comes up, so the search bar, the list of messages and the
  answer field ride on it.
- **The Hub's list.** A row that is removed fades where it was while the others close up; one that
  arrives makes room for itself, all rows moving at once.
- **Opening an app.** The frames no longer change places behind the icon, and the icon is not
  drawn twice while it flies into its frame. On the way back the frame is whole; with few frames
  open it was cut off below.
- **Widgets.** A widget that is taken off fades away; one that is set down comes down with its
  outline and keys.
- **Settings.** They rise whole from under the edge and go down the same way; a page of theirs
  comes from the right with the one behind it moving a little.
- **The search on a square screen with the on-screen keyboard up** always shows its best answer.
  There was no room for a whole row, and nothing was shown.
- **Empty pages** keep their title and key on a small screen with large type, where the words
  between them did not fit and everything was cut.

## What was tried

- On an Android 11 emulator at 720x720, slowed down five times and looked at frame by frame: the
  menus, the search (typed, from the page marks, from a swipe), the Hub from the edge and closed,
  a conversation, the accounts, the agenda, a row added, removed and brought back, a new message
  in an open conversation, the pages, a folder made, opened and closed, an app opened and left,
  the peek held, bent and let go, widgets added, moved and removed, the settings and a question
  in a panel, the first-launch guide.
- The same phone with animations turned off: everything is in its place at once.
- On an Android 16 emulator at 720x720: the search and an answer with the on-screen keyboard, an
  app opened and left, an empty page with large type.
- `tools/hub-check.sh` on both: as expected on Android 11; on Android 16 the expected rows and one
  more, a notice of that emulator's own system.
- Debug, preview and release builds, the Android 11 compile check, and the permissions of the
  Google Play build (the same ten as before).

## What was not

- **Not on a phone.** The emulators show the order of the movements, not how smooth they are.
- The animations between the launcher and an app that Android itself draws are as they were.
