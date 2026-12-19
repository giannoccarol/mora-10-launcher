# Release 0.7.3: the status bar can be hidden

Version code 70300, version name 0.7.3, for the "Closed testing - Alpha" track. Asked for by one
of the first people who tried the launcher, for phones with a small screen.

## Status

Built and checked on the emulators on 19 December 2026, pushed to GitHub, uploaded to "Closed
testing - Alpha" and sent for review the same day (it takes the place of 70200, which by then was
approved and available to the testers). The only message of the Console was the usual one about
the missing deobfuscation file. **Not in a ROM and not installed on a phone yet**; bb2droid's
`main` still pins 0.7.2.

Approved and available to the testers later the same day; 0.7.4 was then sent in its place.

## What changed from 0.7.2

- **Hide the status bar.** A switch in the settings, under Home, Screen. Off, as it has always
  been, the home shows the status bar.
  - On, the home has the whole height of the screen: the Hub, Active Frames, the pages of apps
    and the page of widgets all start at the top edge. On a screen like the Classic's (720 by
    720 at 240 dpi) that is 36 pixels more.
  - A swipe down on the home still opens the notifications (or the quick settings, as chosen),
    and a swipe from the top edge shows the bar for a moment.
  - The bar is back as soon as an app is in front, and whenever the system puts something of
    its own over the home. It then passes over the home, which does not move.
  - The panels the launcher opens over the home keep the bar hidden.
  - On a phone with a camera cutout at the top the home keeps clear of it, so there the strip
    stays empty, with the wallpaper in it: nothing is gained in height.

## For Google Play

- No new permission: `aapt2 dump permissions` on the release APK lists the same ten as 0.7.2.
- The store listing was left as 0.7.1 made it.

## For a ROM

- Nothing to change in the build files.

## Release notes

On Google Play a tester may come from 0.3.0 as well as from 0.7.2, so the notes sent there cover
everything since 0.3.0:

```
<en-US>
A bigger Hub, a search that answers, widgets, work apps.
• Hub: drag a row for Later, Flag and Delete; priority; pictures, links and codes; people; today's agenda
• Search: what you choose comes first; sums, measures and dates; type ? to see it all
• Widgets: a page after your apps, turned on in the settings
• Work profile apps on the home and in search
• Hold an Active Frame to pin its app
• Hide the status bar on the home
• Your phone's font; the guide shows how to search without a keyboard
</en-US>
<it-IT>
Un Hub più grande, una ricerca che risponde, i widget, le app di lavoro.
• Hub: trascina una riga per Più tardi, Contrassegna ed Elimina; priorità; immagini, link e codici
• Ricerca: prima quello che scegli di solito; calcoli, misure e date
• Widget: una pagina dopo le app, dalle impostazioni
• Le app di lavoro nella home e nella ricerca
• Tieni premuto un Active Frame per fissare l'app
• La barra di stato si può nascondere
• Il carattere del telefono; la guida spiega la ricerca senza tastiera
</it-IT>
```

For a release that follows 0.7.2, English:

```
The status bar can be hidden.
• Settings, Home, Screen: hide the status bar and the home takes the whole screen
• Swiping down on the home still opens your notifications
```

Italian:

```
La barra di stato si può nascondere.
• Impostazioni, Home, Schermo: nascondi la barra di stato e la home prende tutto lo schermo
• Scorrendo in giù sulla home si aprono ancora le notifiche
```

## How it was checked

- Tall Android 11 emulator: the switch turned on and off from the settings (the home is laid
  out again on the way back), the pages of the home, the Hub and its search with the on-screen
  keyboard, the search of the home with the on-screen keyboard, a panel opened over the home,
  the notifications by swiping down, the bar shown for a moment by a swipe from the top edge, an
  app opened and left, the system's chooser over the home (the bar is back, the home does not
  move). The same with a tall camera cutout turned on in the developer options: the home and
  the Hub keep clear of it.
- Square Android 11 emulator, launcher signed as a system app: the pages before and after, and
  an app opened from the home and closed again, frame by frame from a recording: the frames
  keep their place while the bar comes and goes.
- Tall Android 16 emulator with gesture navigation: the pages, the notifications, the search,
  the Hub, a panel with the on-screen keyboard.
- `tools/hub-check.sh`, `tools/hub-check.sh phone` and `tools/search-check.sh`; the builds
  (`assembleDebug`, `assemblePreview`, `bundleRelease`, `assembleRelease`), the Android 11 SDK
  check and `aapt2 dump permissions` on the release APK.

## Not checked

- **A phone.** The cutout was a simulated one, and only the tall kind.
- A screen turned on its side, and a phone with a cutout on a long edge.
- The square Android 16 emulator.
- With the bar hidden the home shows no clock unless the page of widgets has one.
