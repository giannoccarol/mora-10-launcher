# Release 0.7.6: a first page of the most used apps

Version code 70600, version name 0.7.6, for the "Closed testing - Alpha" track. Asked for in a
comment on the launcher's thread on r/blackberry: "can we have a home screen with frequently used
apps please? Instead of simply alphabetical order". With the number of apps a phone holds today,
pages of all of them are not a home any more.

## Status

Built and checked on the emulators on 20 December 2026, pushed to GitHub, uploaded to "Closed
testing - Alpha" and sent for review the same day (it takes the place of 70500, which by then was
approved and available to the testers). The only message of the Console was the usual one about
the missing deobfuscation file. **Not in a ROM and not installed on a phone yet**; bb2droid's
`main` pins 0.7.5.

Approved and available to the testers the same day (20 December, 14:45 in the Console); 0.7.7
was sent in its place a little later.

## What changed from 0.7.5

- **The page of the most used apps.** The page after Active Frames, the one the home opens on,
  holds the apps opened most: as many as a page of the grid holds (15 on the Classic). The pages
  of all the apps follow it as they were, numbered from 1; the page has a star in the row of
  marks.
  - An app gains a point each time it is opened from the home, from the search, from Active
    Frames or from the Hub. A point is worth half as much 200 openings later, so what is opened
    these days counts for more than what was opened long ago. Openings are counted, not days: a
    phone whose date jumps, or one left in a drawer, keeps its habits.
  - The page does not shuffle. An app goes before another only when it is clearly ahead of it,
    and what changed since the home was last in front is taken in while the home is out of
    sight, not under the finger.
  - **Pinned apps.** A pinned app keeps the place it was given however little it is opened; the
    places left over go to the most used.
  - **Arranging it.** Hold an icon and the page is arranged like any other: drag an icon and it
    is pinned where it is put down; a touch on an icon pins it or lets it go (a small pin shows
    on the pinned ones); the minus at its corner takes it off the page for good. With the
    trackpad, the icon's menu has "Pin here", "Take off this page" and "Move".
  - An app is pinned from anywhere else too: "Pin among the most used" in an icon's menu, and
    "Pinned apps" in the home's menu on that page and in the settings, which lists every app.
  - **What it starts from.** Before anything was counted the page takes what is already known:
    what the phone says was used in the last month (where the launcher has usage access), what
    was opened from the launcher lately, what was opened from the search. Nothing is made up:
    with none of it the page is empty, and shows a picture, two lines and a key, "Choose apps".
    There are no words on the page once it holds an app.
  - **Settings, Home, Most used apps**: the page on or off (on, out of the box), the pinned
    apps, the apps taken off (each can be let back), and "Forget what was opened". Off, the
    home is what it was in 0.7.5 and nothing is counted.
- A folder cannot go on the page, an icon cannot be carried from it to another page or to it
  from another, and it is always one page.

## For who updates

The home now opens on the new page, and the first page of all the apps is one page to the right.
Whoever arranged that first page by hand finds it where it was, after the new one; the switch in
Settings, Home, Most used apps takes the new page away.

## For Google Play

- No new permission and nothing new in the manifest: `aapt2 dump permissions` on the release APK
  lists the same ten as 0.7.5.
- What is counted stays in the launcher's private storage. The privacy text says so
  (`docs/privacy.md`, `docs/it/privacy.md`), and says that usage access, where it was granted,
  is also read once to start the page.
- The store listing was left as 0.7.1 made it.

## For a ROM

- Nothing to change in the build files. The launcher of a ROM has usage access from the start,
  so its page starts from the apps used most in the last month.

## Release notes

On Google Play a tester may come from 0.3.0 as well as from 0.7.5, so the notes sent there cover
everything since 0.3.0:

```
<en-US>
New: a first page with the apps you use most. Pin, move or remove them, or turn the page off.
Since 0.3.0:
• Hub: drag a row for Later, Flag and Delete; pictures, links and codes
• Search: sums, measures and dates; hand a search to another app
• Swipe down on the home for the search
• Widgets: a page after your apps
• Work profile apps
• Hold an Active Frame to pin its app
• Hide the status bar
• "Add to Home screen" from a browser
• Your phone's font
</en-US>
<it-IT>
Novità: una prima pagina con le app che usi di più. Le fissi, le sposti, le togli, o la spegni.
Dalla 0.3.0:
• Hub: trascina una riga per Più tardi, Contrassegna, Elimina; immagini, link, codici
• Ricerca: calcoli, misure e date; passala a un'altra app
• Ricerca anche scorrendo in basso
• Widget: una pagina dopo le app
• Le app di lavoro
• Tieni premuto un Active Frame per fissarlo
• Barra di stato a scomparsa
• Le scorciatoie dei browser
• Il carattere del telefono
</it-IT>
```

For a release that follows 0.7.5, English:

```
A first page with the apps you use most.
• It fills by itself as you open apps, and it does not shuffle
• Hold an icon to arrange it: drag to give an app its place, touch to pin, minus to take it off
• Settings, Home, Most used apps: turn the page off, choose the pinned apps, forget what was opened
```

Italian:

```
Una prima pagina con le app che usi di più.
• Si riempie da sola mentre apri le app, e non si rimescola
• Tieni premuta un'icona per sistemarla: trascina per dare un posto a un'app, tocca per fissarla, meno per toglierla
• Impostazioni, Home, App più usate: spegni la pagina, scegli le app fissate, dimentica gli avvii
```

## How it was checked

- Tall Android 16 emulator, Italian: the page after a start with nothing counted (the apps
  opened lately from the launcher); an app opened twice and one opened once from the pages of
  all the apps, both on the page at the next return, the one opened twice ahead; hold, touch to
  pin (the pin shows), drag to the first place (pinned there, the other pin follows its icon),
  the minus (off the page and in the list of the apps taken off); "Pinned apps" from the home's
  menu, two more pinned, placed after what the page showed; the settings (the page off: no star,
  the home as before; on again: the same page), an app let back, "Forget what was opened" (the
  empty page with its picture), "Choose apps" from there; the icon's menu on the page and on
  another page; an icon moved with the keys; the trackpad from the page to the next and back.
- Square Android 11 emulator, launcher signed as a system app, English: the page starting from
  the phone's own usage, the empty page (the picture, the words and the key fit the square
  screen), five apps pinned from it, one dragged to the first place, the marks of edit mode.
- `tools/search-check.sh`, `tools/hub-check.sh` and `tools/hub-check.sh phone`; the builds
  (`assembleDebug`, `assemblePreview`, `bundleRelease`, `assembleRelease`); the sources compiled
  against the Android 11 SDK as a ROM compiles them.

## Not checked

- A real phone, and a real finger: the drag was driven with injected touches.
- Weeks of use. The halving of a point and the rule that keeps two apps from trading places were
  seen with a handful of openings; there is no table of cases for them as there is for the
  search.
- An app of a work profile on the page, and a shortcut from a browser pinned to it.
- The start from usage access on a phone that has a month of use behind it.
