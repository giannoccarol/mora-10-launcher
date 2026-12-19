# Release 0.7.2: the apps of a work profile, pinned apps in Active Frames

Version code 70200, version name 0.7.2, for the "Closed testing - Alpha" track. Both changes were
asked for by the first people who tried the launcher.

## Status

Built and checked on the emulators on 19 December 2026, pushed to GitHub, uploaded to "Closed
testing - Alpha" and sent for review the same day (it takes the place of 70100, which had been
approved a few hours earlier). The only message of the Console was the usual one about the
missing deobfuscation file. bb2droid's `main` pins this version (its commit 2fe5277): it built in
the LineageOS 18.1 tree (`m Mora10Launcher`) and the APK read back as 0.7.2. **Not in a ROM
release and not installed on a phone yet.**

Approved and available to the testers later the same day; 0.7.3 was then sent in its place.

## What changed from 0.7.1

- **The apps of a work profile.** They were missing altogether: the launcher listed the apps of
  its own profile only. Now the apps of the profiles beside it are on the home, after the others,
  and in the search, where the line under the name says "Work profile".
  - Each has a small case at the corner of its icon, drawn by the launcher, so the two copies of
    an app can be told apart everywhere the icon shows.
  - It opens in its own profile, and App info and Uninstall act on that copy.
  - In Active Frames the work copy has its own frame, and on the home its own unread count,
    taken from the notifications of that profile.
  - While the profile is paused its apps are grey; opening one asks whether to turn the profile
    on, which Android lets the home app do.
- **Pinned apps in Active Frames.** Hold a frame, or press Menu on it, for a menu: Open, Pin to
  the top, App info, Close.
  - Up to four apps can be pinned. They stand before the other frames in the order they were
    pinned, each with a pin at the corner of its picture.
  - A pinned app is never the one the limit of eight open apps closes; the other places are for
    whatever is opened next.
  - Closing a pinned app empties its frame and leaves it in place, darker and with the pin where
    the cross was: a touch opens the app again. The pins are kept when the phone restarts.
  - An app that is opened or left takes the first place after the pinned ones; a pinned one
    opens from its own place.
  - A pinned app that is uninstalled keeps its pin and takes no place until it is back.

## For Google Play

- No new permission: `aapt2 dump permissions` on the release APK lists the same ten as 0.7.1.
  The system gives the home app the list of a work profile's apps and starts them for it.
- The store listing was left as 0.7.1 made it.

## For a ROM

- Nothing to change in the build files. In system mode the frames of work apps come from the
  system's own list of tasks, which says whose profile each is.

## Release notes

On Google Play a tester may come from 0.3.0 as well as from 0.7.1, so the notes sent there cover
everything since 0.3.0:

```
<en-US>
A bigger Hub, a search that answers, widgets, work apps.
• Hub: drag a row for Later, Flag and Delete; priority; pictures, links and codes; people; today's agenda
• Search: what you choose comes first; sums, measures and dates; type ? to see it all
• Widgets: a page after your apps, turned on in the settings
• Work profile apps on the home and in search
• Hold an Active Frame to pin its app
• Your phone's font; the guide shows how to search without a keyboard
</en-US>
<it-IT>
Un Hub più grande, una ricerca che risponde, i widget, le app di lavoro.
• Hub: trascina una riga per Più tardi, Contrassegna ed Elimina; priorità; immagini, link e codici
• Ricerca: prima quello che scegli di solito; calcoli, misure e date
• Widget: una pagina dopo le app, da accendere nelle impostazioni
• Le app del profilo di lavoro nella home e nella ricerca
• Tieni premuto un Active Frame per fissare l'app
• Il carattere del telefono; la guida mostra come cercare senza tastiera
</it-IT>
```

For a release that follows 0.7.1, English:

```
Work apps and pinned apps.
• The apps of your work profile are on the home and in the search, with a small case on the icon
• Hold an Active Frame to pin its app: pinned apps stay at the top and are never closed to make room
```

Italian:

```
App di lavoro e app fissate.
• Le app del profilo di lavoro sono nella home e nella ricerca, con una valigetta sull'icona
• Tieni premuto un Active Frame per fissare l'app: quelle fissate restano in cima e non vengono mai chiuse per fare posto
```

## How it was checked

A work profile was made on the emulators with `pm create-user --profileOf 0 --managed`.

- Square Android 11 emulator, launcher signed as a system app: the work apps on the home with
  their mark and in the search with "Work profile"; Contacts opened in the work profile (the
  task belongs to that user) and the user's own Contacts after it, with a frame each; the
  profile paused from Android's settings (grey icons, the question, "Turn on" bringing the apps
  back without restarting the launcher).
- Pins, on the same emulator: the menu by holding a frame and with the Menu key, two apps
  pinned (one of them of the work profile), a pinned app closed and opened again from its empty
  frame, eight more apps opened one after the other (the two oldest that were not pinned were
  closed, the pinned ones stayed), the pins kept after the launcher was stopped.
- Square Android 16 emulator, ordinary install: the work apps listed, the work Clock opened in
  the work profile, its frame, pinned, closed and left in place; the search with both copies of
  Chrome. A pinned app whose icon the system then removed left no empty frame behind.
- `tools/hub-check.sh`, `tools/hub-check.sh phone` and `tools/search-check.sh`; the builds
  (`assembleDebug`, `assemblePreview`, `bundleRelease`, `assembleRelease`), the Android 11 SDK
  check and `aapt2 dump permissions` on the release APK.

## Not checked

- **A phone, and a work profile that a company manages.** A profile made from the command line
  has no policy: one that forbids something to the home app was not seen.
- Notifications from work apps and their unread counts: nothing in the test profile posted one.
- The shortcuts and the widgets of work apps are not listed.
- Android's private space and cloned apps: if the system lists them as a profile, their apps
  show like work apps.
- Pins with the three-in-a-row layout of Active Frames, and with the usage-access mode.
