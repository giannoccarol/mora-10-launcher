# Release 0.7.7: the ways to reach a person, in the search

Version code 70700, version name 0.7.7, for the "Closed testing - Alpha" track. Asked for by the
tester whose notes made 0.7.5: "when I search a contact, could you also show options like send a
message to them, write to them on WhatsApp, as Sesame's shortcuts do".

## Status

Built and checked on the emulators on 20 December 2026, pushed to GitHub, uploaded to "Closed
testing - Alpha" and sent for review the same day (it takes the place of 70600, which by then was
approved and available to the testers). The only message of the Console was the usual one about
the missing deobfuscation file. **Not in a ROM and not installed on a phone yet**; bb2droid's
`main` pins 0.7.5.

Approved and available to the testers the same day (20 December, 15:17 in the Console); 0.7.8
was sent in its place later that day.

## What changed from 0.7.6

- **A person found brings the ways to reach them.** Under the contact the search lists a call,
  the person's chat in each app that keeps one in the contact, a text message and a mail. Each
  app's line has the app's icon and the words the app wrote on it ("Message +39 333 ...").
  - The apps' lines are the ones the contacts app shows under the numbers. A messaging app that
    knows a contact writes a line of its own kind in it; the launcher takes the lines whose kind
    is not one of Android's own and that an activity says it opens, and opens them the way the
    contacts app does. No app is known by name.
  - One line an app in the search (its chat, or its call when it keeps no chat); the person's
    card has them all, the calls too.
  - They are shown for the person found first, when the letters begin a name and there are at
    least two of them. With one person found they stand on the same card as the person; with
    several, on a card of their own under that person's name.
  - **What is chosen comes first.** After a person's chat was chosen for some letters, it is the
    first result for those letters, and Enter opens it.
  - Where the on-screen keyboard leaves little room the first ways are what is shown: the call,
    then the chats, then the text message and the mail. The person's row is always kept.
- **The person's card** (from the search and from the Hub) lists the same lines after the
  numbers and the addresses.
- An app opened from one of these lines counts as opened: its frame is the one a return lands
  on, and it gains its point on the page of the most used apps.

## What it cannot do

- An app that writes nothing in the contacts has no line (it is the app's choice, and for some a
  setting of theirs: "sync contacts").
- The lines are read with the contacts permission: without it the search finds no people at all.
- Nothing is sent from the search: a line opens the chat, the words are written there.

## For Google Play

- No new permission and nothing new in the manifest: `aapt2 dump permissions` on the release APK
  lists the same ten as 0.7.6.
- The privacy text says that the lines other apps keep in a contact are read and opened in
  their app (`docs/privacy.md`, `docs/it/privacy.md`).
- The store listing was left as 0.7.1 made it.

## For a ROM

- Nothing to change in the build files.

## Release notes

On Google Play a tester may come from 0.3.0 as well as from 0.7.6, so the notes sent there cover
everything since 0.3.0:

```
<en-US>
New: search a contact to call, text or open their chat in your messaging apps. A first page with the apps you use most.
Since 0.3.0:
• Hub: drag a row for Later, Flag, Delete; pictures, links, codes
• Search: sums, measures, dates; hand a search to another app
• Swipe down on the home for the search
• Widgets: a page after your apps
• Work profile apps
• Hold an Active Frame to pin its app
• Hide the status bar
• "Add to Home screen" from a browser
• Your phone's font
</en-US>
<it-IT>
Novità: cerca un contatto per chiamarlo, scrivergli o aprire la sua chat nelle tue app di messaggi. Una prima pagina con le app che usi di più.
Dalla 0.3.0:
• Hub: trascina una riga per Più tardi, Contrassegna, Elimina
• Ricerca: calcoli, misure, date; passala a un'altra app
• Ricerca anche scorrendo in basso
• Widget: una pagina dopo le app
• Le app di lavoro
• Tieni premuto un Active Frame per fissarlo
• Barra di stato a scomparsa
• Le scorciatoie dei browser
• Il carattere del telefono
</it-IT>
```

For a release that follows 0.7.6, English:

```
Reach a person from the search.
• Type a contact's name: under it there is a call, their chat in each of your messaging apps, a text and a mail
• The one you choose comes first the next time, and Enter opens it
• The person's card lists them all
```

Italian:

```
Raggiungi una persona dalla ricerca.
• Scrivi il nome di un contatto: sotto ci sono la chiamata, la sua chat in ognuna delle tue app di messaggi, l'SMS e la mail
• Quella che scegli viene per prima la volta dopo, e Invio la apre
• La scheda della persona le elenca tutte
```

## How it was checked

The two demo apps keep lines in a contact the way messaging apps do (`tools/store/scene.sh
ways`): Chat a chat and a call, Mail a chat, each of a kind of its own that the app's activity
opens. Each shows and logs what it was opened with.

- Tall Android 16 emulator, Italian, on-screen keyboard: a contact found alone (the person, the
  call, the two chats on one card; the text message where there was room, in the "People" view
  and on the card); the chat opened from the search (the app got the line of the contact); the
  same letters again (the chat first, Enter opens it, the person's row still there); the
  person's card with every line, the call in the app opened from it; two people found (the
  contacts on their card, the first one's ways on a card under their name).
- Square Android 11 emulator, launcher signed as a system app, English, no on-screen keyboard:
  the person and all four ways on one card; the chat opened by a touch and, the next time, by
  Enter, the second request reaching the app too.
- `tools/search-check.sh`, `tools/hub-check.sh` and `tools/hub-check.sh phone`; the builds
  (`assembleDebug`, `assemblePreview`, `bundleRelease`, `assembleRelease`); the sources compiled
  against the Android 11 SDK as a ROM compiles them.

## Not checked

- WhatsApp, Telegram, Signal or any real messaging app: they cannot be installed on the
  emulators. What they write in a contact and how their lines open is known from how the
  contacts app shows and opens them, not from having seen it here.
- A real phone.
- A contact with two numbers in the same app, and a contact of a work profile.
