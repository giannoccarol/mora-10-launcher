# Release 0.7.14: the strip of the peek on the wallpaper, the berry beside the Hub's title

Version code 71400, version name 0.7.14. Two things asked for while using 0.7.12 on a phone.

## Status

Built on 20 December 2026 and on GitHub. **Sent for review on Google Play the same evening**, as
a release of the closed test (it takes the place of 71300, which had been approved and was
available to the testers since 22:28), **and approved**: available to the testers from 23:50 of
that day. The bundle is that of commit 1b61f49. The only message of
the Console was the usual one about the missing deobfuscation file. The store listing was not
touched.

The notes sent to Google Play (they speak of 0.7.13 too):

```
<en-US>
New: the peek strip is see-through, only the accounts' icons and counts on the wallpaper. The berry stands beside the Hub's title.
Hub: a swipe left always leaves it, as on BB10. Rows are dragged only if you turn that on (Settings, Hub).
Swipe down starts anywhere on a page and need not be straight. Swipes give a light tick.
The search opened by a swipe comes in more gently.
The page of widgets shows as soon as you turn it on.
</en-US>
<it-IT>
Novità: la fascia del peek è trasparente, solo icone e numeri degli account sullo sfondo. La mora sta accanto al titolo dell'Hub.
Hub: a sinistra si esce sempre, come su BB10. Le righe si trascinano solo se lo accendi (Impostazioni, Hub).
Lo scorrimento in giù parte da tutta la pagina, anche di traverso. I gesti danno un tocco aptico.
La ricerca aperta con un gesto arriva più dolcemente.
La pagina dei widget compare appena la accendi.
</it-IT>
```

## What changed from 0.7.13

- **The strip of the peek has no ground.** The strip of unread counts, which a held swipe up
  brings in at the left and which runs ahead of the Hub when it is dragged in from the edge,
  was a band in the Hub's own colour: a black or white bar down the side of the wallpaper. It
  is now the marks alone, on the wallpaper: the accounts' icons and their counts, white with a
  shadow, as the names of the icons and the page marks are. So that nothing of the home shows
  through it, the home makes room for the strip in the drag from the edge too, as it already
  did in the peek: it grows a little smaller and moves aside by the strip's width. The strips
  of the system bars over and under it stay the wallpaper's.
- **The berry beside the Hub's title.** In the Hub's header the launcher's berry stands before
  the word "Hub": the single-colour layer of the icon, in the colour of the title. It shows
  while the Hub lists everything; an account's own name, and the count of picked rows, stand
  alone as before.

## What was tried

On emulators, with touches sent from the shell.

- Tall Android 16, dark wallpaper: the peek (a swipe up held) with three accounts, the bend to
  the right with the light Hub coming in behind the marks, letting go; the drag from the left
  edge held at two points, with the home smaller and beside the strip, and let go.
- The header with the berry on the light and on the dark Hub, on the tall screen and on a
  720x720 screen with Android 11.
- Debug, preview and release builds and the Android 11 compile check.

## What was not

- **Not on a phone, and not on a light wallpaper**: white marks with a shadow are what the home
  already uses for the names of its icons, but how the counts read on a bright photograph was
  not seen.
- The peek on the 720x720 screen: Android 11's `input` is too slow to hold a swipe; the drawing
  is the same code as on the tall screen.
- The store's pictures and those of the README still show the Hub's header without the berry.
