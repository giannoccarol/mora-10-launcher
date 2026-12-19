# Release 0.4.0: the Hub grown up

Version code 40000, version name 0.4.0.

## Status

Built and checked on the emulators on 19 December 2026. **Not uploaded to Google Play, not in a
ROM and not installed on a phone yet.**

## Why

The Hub was a list made from notifications, with a reply field. It kept text only, was gone
through one row at a time, knew nothing of who people are, and its database dropped everything
whenever its tables changed.

## What changed from 0.3.0

- **A database that migrates.** `HubDb` adds to its tables step by step; an update no longer
  costs the history. Installing 0.4.0 over 0.3.0 keeps every row and message (tried on the
  Android 11 emulator).
- **Sorting through rows.** A row dragged to the left shows Later, Flag, Delete and the app's own
  first action; dragged all the way it does the action set in the settings. A delete can be
  undone. Rows can be picked and dealt with together. A pinch narrows the list. Priority, Flagged
  and Later are accounts. Three or more plain notifications of an app on one day share a row. A
  drag to the left on a row no longer sends the Hub away: the right edge and Back do (the gesture
  on rows can be turned off, which gives the old behaviour back).
- **Richer entries.** Pictures of who wrote and pictures sent; links, numbers and addresses that
  can be touched; a key that copies a code; suggested and quick replies; drafts; "on its way"
  until the app takes a reply up; letters and notifications as a page with their actions; search
  through every message kept; "Open in app" to the right chat.
- **People.** Entries tied to contacts (picture, favourites as priority senders), a card for each
  person, and Compose that starts from who.
- **Accounts with rules.** Each app: conversations or notifications, muted, priority, its place,
  hidden. Fixed accounts can be taken off the list. A mailbox each for mail apps that say which.
  Quick replies can be edited.
- **The agenda**, pulled down from the top of the list: appointments of today and tomorrow and
  the next alarm. New permission: `READ_CALENDAR`, asked in the agenda itself.
- **A check script** for the Hub (`tools/hub-check.sh`) and a Diagnostics page that says what the
  Hub understood of each app, without any message text.

## For Google Play

- New runtime permission: `READ_CALENDAR`. No declaration form; the privacy policy and the store
  listing say what it is for. Data safety stays "no data collected": the app still has no
  `INTERNET` permission.
- The privacy policy (`docs/privacy.md`, `docs/it/privacy.md`) was updated on 19 December 2026 for
  the calendar, contacts in the Hub, and the pictures and drafts the Hub keeps.

## Release notes

English:

```
The Hub has grown up.
• Drag a row to the left for Later, Flag and Delete; pick several rows; pinch to see the unread
• Priority, Flagged and Later accounts; rules for each app
• Pictures, links, codes to copy, quick replies and drafts
• People: contact pictures, a card for each person, Compose that starts from who
• Pull the list down for today's agenda
• Search looks through every message kept
```

Italian:

```
L'Hub è cresciuto.
• Trascina una riga a sinistra per Più tardi, Contrassegna ed Elimina; selezionane più d'una; pizzica per vedere i non letti
• Account Priorità, Contrassegnati e Più tardi; regole per ogni app
• Immagini, link, codici da copiare, risposte rapide e bozze
• Persone: foto dei contatti, una scheda per ognuno, Componi che parte dal nome
• Tira giù la lista per l'agenda di oggi
• La ricerca guarda in tutti i messaggi conservati
```

## How it was checked

- `./gradlew :app:assembleDebug :app:assemblePreview :app:bundleRelease`, and the sources compiled
  against the Android 11 SDK as the ROM build does.
- `tools/hub-check.sh` on the square Android 11 profile, the tall Android 11 one and the square
  Android 16 one: the same eight rows on each.
- By hand on those emulators: the row gesture and its keys, delete and undo, picking, a pile
  opening out, Later and its account, a letter with its actions, a group with pictures of its
  senders, a picture sent in a chat, a code and a link, a draft, search in the history, the
  person's card, Compose, the accounts and their rules, quick replies, the agenda. Dark look on
  Android 11, light on Android 16.
- The upgrade from 0.3.0 with a Hub that had entries in it.

## Not checked

- **Real messaging and mail apps.** The emulators have test apps that post notifications of the
  shapes real apps use; WhatsApp, Telegram, Gmail and the others were not seen. The Diagnostics
  page is there to see what the Hub makes of each.
- **The pinch**: the emulator has one finger.
- **A phone.** Nothing of this ran on the Classic or on any other device: smoothness, the
  vibration at the thresholds and the trackpad were not felt.
- **The ROM build**: the sources compile against the Android 11 SDK, but `Android.bp` was not
  built in the LineageOS tree with this version.
