# Release 0.7.1: widgets at the far right, the phone's font, the search in the guide

Version code 70100, version name 0.7.1, for the "Closed testing - Alpha" track. It contains 0.4.0
to 0.7.0, which were not published by themselves.

## Status

Built and checked on the emulators on 19 December 2026, pushed to GitHub the same day, uploaded to
"Closed testing - Alpha" and sent for review (it takes the place of 30000) together with the new
full descriptions of the store listing in English and Italian. The only message of the Console
was the usual one about the missing deobfuscation file, and its quick checks found nothing. It
was approved and made available to the testers the same day. **Not in a ROM and not installed on
a phone yet.**

## What changed from 0.7.0

- **The page of widgets is the last page**, to the right of the apps, instead of standing between
  Active Frames and the apps. Its mark is the last one of the page indicator. With the trackpad,
  moving right past the last page of apps enters it, and left past its edge goes back.
- **The page of widgets is off at first.** Launcher settings → Home → Widgets turns it on; while
  it is off the home's menu and the search do not offer "Add a widget", and the widgets already
  on the page are kept. Putting a widget on the page now always turns to it. Whether it starts
  on or off is one constant, `Prefs.WIDGETS_PAGE_DEFAULT`.
- **The phone's own font.** Everything is written in the font the rest of Android uses, the one
  a theme or a font pack sets (`config_bodyFontFamily`, else the default typeface). Launcher
  settings has a new choice under Appearance, "Font": the phone's, or Mora 10's, which is the
  Source Sans 3 every version before this one used.
- **The guide shows how the search opens without a keyboard.** On a phone that has no keyboard
  the first-launch guide has one more step, "Hold the dots to search", with a small home screen
  that carries the launcher's real page indicator: holding a finger on the marks gathers them
  into the search field, as on the home, and a tap or a slide turns the small pages. The last
  page of the guide gives the tip that fits the phone. With a keyboard, where typing on the home
  starts a search, the step is left out.
- **A step about the page of widgets is ready and not shown.** It is left out while the page of
  widgets is off by default, and comes in when `Prefs.WIDGETS_PAGE_DEFAULT` is made true.
- The marks at the foot of the guide's cards count only the steps the phone is shown.

## For Google Play

- Nothing changes in what the build may do: `aapt2 dump permissions` on the release APK lists the
  same ten permissions as 0.7.0, without the call log and text messages.
- The store listing's full descriptions were replaced with those of
  [store-listing.md](store-listing.md): the Hub's sorting, pictures and agenda, the search's
  answers, the widgets and where their page is, the calendar among the permissions. The
  screenshots were left as they are: they were taken with Source Sans 3, and new ones would show
  the phone's font.
- The privacy policy that the listing links to was published with the push, before the upload:
  it now covers the calendar, the pictures the Hub keeps, what the search remembers and widgets.

## For a ROM

- Nothing to change in the build files. A ROM that wants the page of widgets on from the first
  boot makes `Prefs.WIDGETS_PAGE_DEFAULT` true.
- A ROM that sets its fonts with `config_bodyFontFamily` gets them in the launcher too.

## Release notes

On Google Play the testers had 0.3.0, so the notes sent there cover everything since:

```
<en-US>
A bigger Hub, a search that answers, widgets.
• Hub: drag a row for Later, Flag and Delete; priority; pictures, links and codes in messages; people; today's agenda
• Search: what you choose comes first; sums, measures and dates; new things to type; ? shows them all
• Widgets: a page after your apps, turned on in the settings, with eleven of the launcher's own
• Your phone's font; Mora 10's own is a choice in the settings
• Without a keyboard, the guide shows how to open the search
</en-US>
<it-IT>
Un Hub più grande, una ricerca che risponde, i widget.
• Hub: trascina una riga per Più tardi, Contrassegna ed Elimina; priorità; immagini, link e codici; persone; l'agenda di oggi
• Ricerca: prima quello che scegli di solito; calcoli, misure e date; scrivi ? per vedere tutto
• Widget: una pagina dopo le app, da accendere nelle impostazioni
• Il carattere del telefono; quello di Mora 10 si sceglie nelle impostazioni
• Senza tastiera, la guida mostra come aprire la ricerca
</it-IT>
```

For a release that follows 0.7.0, English:

```
Closer to your phone.
• Everything is written in your phone's font; Mora 10's own is a choice in the settings
• The page of widgets moved to the far right and is turned on in the settings
• On phones without a keyboard, the guide shows how to open the search
```

Italian:

```
Più vicino al tuo telefono.
• Tutto è scritto col carattere del telefono; quello di Mora 10 si sceglie nelle impostazioni
• La pagina dei widget è passata in fondo a destra e si accende dalle impostazioni
• Sui telefoni senza tastiera la guida mostra come si apre la ricerca
```

## How it was checked

- The page of widgets, on the square Android 11 emulator (launcher signed as a system app): its
  place and its mark, turning it off and on in the settings (also while it was the page in
  front), the home's menu without "Add a widget" while it is off, a widget added from the first
  page of apps turning to it, the trackpad's keys crossing its left edge both ways. A fresh
  setting starts with the page off.
- The font: the choice in the settings, the home made again in the other font when it comes back;
  in the phone's font, the home, the Hub's list and a conversation, the search with results, the
  page of widgets, the widget chooser, the settings. On the square Android 16 emulator, the home
  and the settings in the system's font, and again with the system's own font pack turned on
  (`com.android.theme.font.notoserifsource`): the launcher was written in that pack's font.
- The guide, started as a phone without a keyboard (`--ez keys false`): the way from "A little
  extra" to the search step and on to the last page, the marks held (field shown, then back), a
  tap on a mark turning the small pages, the widgets step opened by itself; on a tall Android 11
  screen in English and Italian, and on the square screen at two display sizes.
- `tools/hub-check.sh`, `tools/hub-check.sh phone` and `tools/search-check.sh`; the builds
  (`assembleDebug`, `assemblePreview`, `bundleRelease`, `assembleRelease`), the Android 11 SDK
  check and `aapt2 dump permissions` on the release APK.

## Not checked

- **A phone, and a phone without a keyboard in particular.** The emulators always report a
  keyboard, so the rule that brings the search step in (no keyboard in the system's
  configuration) was tried only through the switch made for it.
- **Fonts set in other ways.** One font pack of stock Android 16 was followed. The font packs of
  LineageOS and the font settings phone makers add were not tried, and a font much wider than
  Roboto may shorten more names with dots.
- The system's text size is still not followed: sizes are the launcher's own units.
- The guide in landscape on a tablet.
