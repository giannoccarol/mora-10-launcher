# Release 0.7.4: shortcuts from browsers on the home, a cleaner peek

Version code 70400, version name 0.7.4, for the "Closed testing - Alpha" track. The shortcuts
were asked for by one of the first people who tried the launcher; the strip of the peek was
redrawn after seeing it on a phone with a light Hub.

## Status

Built and checked on the emulators on 19 December 2026, pushed to GitHub, uploaded to "Closed
testing - Alpha" and sent for review the same day (it takes the place of 70300, which by then was
approved and available to the testers). The only message of the Console was the usual one about
the missing deobfuscation file. **Not in a ROM and not installed on a phone yet**; bb2droid's
`main` still pins 0.7.2.

Approved and available to the testers later the same day (19 December, 18:08 in the Console);
0.7.5 was sent in its place the day after.

## What changed from 0.7.3

- **Shortcuts from other apps on the home.** "Add to Home screen" in a browser, a web app made
  with Hermit, and anything else that asks the home to keep a shortcut. Until now the launcher
  had no screen for that request, so Android told those apps that the home takes no shortcuts.
  - The request opens a panel over the app that asked: the picture, the name, where it comes
    from, Cancel and Add.
  - The shortcut takes a place after the apps, with the icon of the app it came from, small, at
    its corner. It is moved, put in folders, given to a bottom corner or a key and found by the
    search like an app; the search says "Shortcut of" and the app's name under it.
  - It opens inside its app, so in Active Frames it is that app's frame.
  - Its menu has Open, Move and "Remove from the home"; in edit mode the bin does the same. It
    asks first: a shortcut can only be had again from its app.
  - Nothing about it is saved by the launcher except its place: the system keeps the list of
    what the home has pinned. It answers the home app only, so the shortcuts show while Mora 10
    is the home app.
- **The strip of the peek.** While the Hub is dragged in, the strip with the unread counts was
  a near-black band over the Hub's own rows that faded as the Hub went on: on a light Hub it was
  a grey smear. It is now in the Hub's colour, light or dark with it, and never see-through: it
  comes out from under the Hub's edge as the drag begins, runs ahead of it, and goes back under
  as the Hub opens further. It also stays while the Hub settles after the finger has left.
- At the bottom of the screen, where Android 15 and later leave the strip under the gesture bar
  to the launcher, the Hub's colour now comes in with the Hub instead of mixing with the home's
  across the whole width.
- The search listed a shortcut twice once it was on the home. It is listed once, with the apps.

## For Google Play

- No new permission: `aapt2 dump permissions` on the release APK lists the same ten as 0.7.3.
  The manifest gains one activity, for the action `android.content.pm.action.CONFIRM_PIN_SHORTCUT`.
- The store listing was left as 0.7.1 made it.

## For a ROM

- Nothing to change in the build files.

## Release notes

On Google Play a tester may come from 0.3.0 as well as from 0.7.3, so the notes sent there cover
everything since 0.3.0:

```
<en-US>
A bigger Hub, a search that answers, widgets, work apps.
• Hub: drag a row for Later, Flag and Delete; priority; pictures, links and codes; people
• Search: what you choose comes first; sums, measures and dates; type ? to see it all
• Widgets: a page after your apps, turned on in the settings
• Work profile apps on the home and in search
• Hold an Active Frame to pin its app
• Hide the status bar on the home
• "Add to Home screen" from a browser now works
• Your phone's font
</en-US>
<it-IT>
Un Hub più grande, una ricerca che risponde, i widget, le app di lavoro.
• Hub: trascina una riga per Più tardi, Contrassegna ed Elimina; priorità; immagini, link e codici
• Ricerca: prima quello che scegli di solito; calcoli, misure e date
• Widget: una pagina dopo le app, dalle impostazioni
• Le app di lavoro nella home e nella ricerca
• Tieni premuto un Active Frame per fissare l'app
• La barra di stato si può nascondere
• Le scorciatoie dei browser nella home
• Il carattere del telefono
</it-IT>
```

For a release that follows 0.7.3, English:

```
Shortcuts from your browser, and a cleaner peek.
• "Add to Home screen" in Chrome, Hermit and other apps now puts the shortcut on the home
• The strip that shows your unread counts while you drag the Hub in takes the Hub's colour
```

Italian:

```
Le scorciatoie del browser, e un peek più pulito.
• "Aggiungi a schermata Home" di Chrome, Hermit e altre app ora mette la scorciatoia nella home
• La fascia con i non letti che si vede trascinando l'Hub prende il colore dell'Hub
```

## How it was checked

The shortcuts were asked for by the demo app, which got the same request a browser makes
(`ShortcutManager.requestPinShortcut`): `am start -S -n demo.msg.chat/demo.msg.MainActivity --es
pin "Train times"`.

- Tall Android 16 emulator: the panel over the app, Add, the shortcut on the home with its
  mark, opened (the demo app says which shortcut it was opened from), its app's frame in Active
  Frames, the bin in edit mode and the question, the shortcut gone from the home and from the
  system's list (`dumpsys shortcut`), two more added, the menu with the Menu key, the search.
- Square Android 11 emulator, launcher signed as a system app: the panel in its wide shape, Add,
  the shortcut on the home, opened.
- The peek on both, held at four points of the drag: with a light Hub on Android 16 and a dark
  one on Android 11.
- `tools/hub-check.sh`, `tools/hub-check.sh phone` and `tools/search-check.sh`; the builds
  (`assembleDebug`, `assemblePreview`, `bundleRelease`, `assembleRelease`), the Android 11 SDK
  check and `aapt2 dump permissions` on the release APK.

## Not checked

- **Chrome and Hermit themselves, and a phone.** Chrome on the emulator stops at its first
  screen, which asks to agree to its terms; Hermit is not installed there.
- Web apps that Chrome installs as apps of their own (WebAPK) need nothing from the launcher:
  they are apps, and were always listed.
- A shortcut of an app in a work profile, and a shortcut whose app is then uninstalled.
- A shortcut given to a bottom corner or to a key: it is opened the same way as from its icon.
- A request to add a widget this way is not taken: the page of widgets has its own picker.
- If another launcher is made the home app and Mora 10 is chosen again later, the shortcuts are
  back but at the end of the pages, not where they were.
