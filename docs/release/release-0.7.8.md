# Release 0.7.8: pages that stay whole when the screen changes

Version code 70800, version name 0.7.8, for the "Closed testing - Alpha" track. Seen on a tall
phone: the pages of apps held three rows of icons and nothing under them.

## Status

Built and checked on the emulators on 20 December 2026, pushed to GitHub, uploaded to "Closed
testing - Alpha" and sent for review the same day (it takes the place of 70700, which by then was
approved and available to the testers). The only message of the Console was the usual one about
the missing deobfuscation file. **Not in a ROM and not installed on a phone yet**; bb2droid's
`main` pins 0.7.5.

## What was wrong

A page holds as many icons as the grid has places. With the phone on its side the home has
three rows, so each page gave what did not fit to the next one, and the pages were saved that
way. Upright again a page had room for six rows and still held three: nothing put the icons
back. The same happened after choosing fewer rows in the settings and then more. It was there
before the page of the most used apps; that page only made it easier to notice.

## What changed from 0.7.7

- **The pages come back as they were.** Before a smaller grid cuts the pages, the layout keeps
  them as they are. When the grid is large again they are those pages, icon for icon.
- **After a change made meanwhile** (an icon moved, a folder made or named while the pages were
  cut) the kept pages are no longer what is wanted. The pages are then made anew from the icons
  in the order they stand in, and each icon that began a page before the cut begins one again.
  An icon moved by hand stops marking where a page began.
- **Layouts already cut are mended once.** A saved layout that does not say what it was fitted
  to, whose pages all hold the same number of whole rows short of a page (or two of them do),
  is taken for one cut by a smaller grid: its pages are joined and filled. This runs once, at
  the first start of this version; from then on the layout says what it was fitted to.
- **More rows chosen in the settings** fill the pages that were full, as before only a new
  layout would.

## For Google Play

- No new permission and nothing new in the manifest: `aapt2 dump permissions` on the release APK
  lists the same ten as 0.7.7.
- Nothing new is read or kept beyond the arrangement of the home itself.
- The store listing was left as 0.7.1 made it.

## For a ROM

- Nothing to change in the build files. The Classic's screen is square and its grid does not
  change with the way the phone is held: nothing moves there.

## Release notes

On Google Play a tester may come from 0.3.0 as well as from 0.7.7, so the notes sent there cover
everything since 0.3.0:

```
<en-US>
Fixed: on tall phones the pages of apps could stay half empty after the phone had been on its side.
New: search a contact to call, text or open their chat in your apps. A first page with the apps you use most.
Since 0.3.0:
• Hub: drag a row for Later, Flag, Delete
• Search: sums, measures, dates; hand a search to another app
• Widgets: a page after your apps
• Work profile apps
• Hold an Active Frame to pin its app
• Hide the status bar
• Your phone's font
</en-US>
<it-IT>
Corretto: sui telefoni alti le pagine delle app potevano restare mezze vuote dopo aver tenuto il telefono in orizzontale.
Novità: cerca un contatto per chiamarlo, scrivergli o aprire la sua chat nelle tue app. Una prima pagina con le app più usate.
Dalla 0.3.0:
• Hub: trascina una riga per Più tardi, Contrassegna, Elimina
• Ricerca: calcoli, misure, date
• Widget: una pagina dopo le app
• Le app di lavoro
• Barra di stato a scomparsa
• Il carattere del telefono
</it-IT>
```

For a release that follows 0.7.7, English:

```
Pages of apps that stay whole.
• On a tall phone the pages could keep three rows of icons and stay empty below, after the phone had been on its side or the grid had been changed: they fill again, and layouts already cut are mended at the first start
• Turning the phone and back leaves every page as it was
```

Italian:

```
Pagine di app che restano intere.
• Su un telefono alto le pagine potevano restare con tre righe di icone e vuote sotto, dopo aver tenuto il telefono in orizzontale o cambiato la griglia: ora si riempiono di nuovo, e le disposizioni già spezzate vengono sistemate al primo avvio
• Girare il telefono e tornare lascia ogni pagina com'era
```

## How it was checked

Tall Android 16 emulator, twenty apps, the saved layout read from the phone's files at each step:

- The fault: one page of twenty; on its side two pages of twelve and eight; upright again still
  twelve and eight, the first page with three rows and the rest empty (0.7.7).
- That file with this version: one page of twenty at the first start.
- On its side and back with nothing touched: a hand-made arrangement of seventeen and three
  (and of sixteen and three, with a folder) came back icon for icon, the same icon first on the
  second page.
- On its side, an icon dragged to another place, and back: sixteen and three again, the icon
  where it was put, the second page beginning with the icon it began with.
- Three rows chosen in the settings (twelve and seven), then the rows left to the screen and
  five columns: one page of nineteen.
- An old file already cut (twelve and seven, nothing about what it was fitted to): nineteen on
  one page.

Square Android 11 emulator, launcher signed as a system app: the pages after the update are the
pages before it. `tools/search-check.sh`; the builds (`assembleDebug`, `assemblePreview`,
`bundleRelease`, `assembleRelease`); the sources compiled against the Android 11 SDK as a ROM
compiles them.

## Not checked

- A real phone, and the layout of the phone the fault was seen on: its pages are mended if
  they look cut as described above; pages rearranged by hand after the cut may not be taken
  for cut ones, and are then left as they are.
- A phone with several pages of apps: the emulator has twenty apps, so every case had at most
  two pages.
- A new page made by hand while the phone is on its side: back upright it joins the page
  before it when there is room.
