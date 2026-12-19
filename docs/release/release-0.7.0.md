# Release 0.7.0: the phone's own calls and text messages, more widgets

Version code 70000, version name 0.7.0. It contains 0.4.0 (the Hub), 0.5.0 (the search) and 0.6.0
(widgets), which were not published.

## Status

Built and checked on the emulators on 19 December 2026. **Not uploaded to Google Play, not in a
ROM and not installed on a phone yet.**

## What changed from 0.6.0

- **Calls and text messages from the phone's own records, outside Google Play.** In the build of
  the ROM and in the one made from the sources, Launcher settings → Hub has two more rows, "Call
  log" and "Text messages". Each asks for its permission when it is turned on.
  - Calls: one row for each number with its latest call, unread while a missed call has not been
    seen; opened, every call with that number, and keys to call back and to write.
  - Text messages: one row for each conversation, with its history read from the phone when it is
    opened. An answer written in the Hub goes out as a text message, after the permission to
    send has been given; the phone records it among the sent ones.
  - Nothing is copied into the Hub's database. The rows are read again when the phone's records
    change; the Hub remembers only which it has read, flagged or removed.
  - While a source is on, the notifications of the phone app and of the messaging app do not make
    a second row. A call from a chat app is not in the call log and keeps its row; so does a chat
    the messaging app keeps outside the text messages.
  - The Hub's search finds these rows and looks through the text messages on the phone.
- **Five more widgets of the launcher's own**: Search (the search as a field to touch), Battery
  and storage, Note, Countdown (set by typing what it is and when: "holiday 14 august"),
  Stopwatch (it goes on while the page is out of sight).
- **Two more faces for the Clock**: hours over minutes, and the day of the month first.
- The keys that arrange a widget fit the card they are on, also a card one row high or half the
  width.
- Android's backup no longer carries the search's history and what the Hub's diagnostics page
  remembers: like the Hub's database, they stay on the phone.

## For Google Play

- **The Play build is unchanged in what it may do.** `READ_CALL_LOG`, `READ_SMS` and `SEND_SMS` are
  declared in the main manifest and removed in `app/src/release/AndroidManifest.xml` (and in the
  preview build). `aapt2 dump permissions` on the release APK lists the same ten permissions as
  0.6.0; the table in [play-console.md](play-console.md) is still right. Run that check again
  before an upload: a build with those permissions would need Google's declaration form, which a
  launcher does not qualify for.
- In the Play build the two rows do not appear in the settings, and the Hub has calls and text
  messages from their notifications, as before.
- The store listing gained a line about the search's answers and a block about widgets
  ([store-listing.md](store-listing.md)); nothing was uploaded.
- The privacy policy has a section, "Builds that are not from Google Play", which says what those
  builds read and that an answer to a text message is sent as one.

## For a ROM

- The build of `Android.bp` declares the three permissions. They are run-time permissions: the
  launcher asks for each when its row is turned on.
- `rom/default-permissions-io.github.giannoccarol.mora10.xml` lists them, with `READ_CALENDAR`,
  commented out. A ROM that wants calls and text messages in the Hub from the first boot
  uncomments them; see [../rom-integration.md](../rom-integration.md). What that file granted
  before (contacts, direct calls) is unchanged.

## Release notes

English:

```
More widgets.
• Five more of the launcher's own: Search, Battery and storage, Note, Countdown, Stopwatch
• Two more clock faces
• The keys that arrange a widget now fit small widgets too
```

Italian:

```
Altri widget.
• Altri cinque del launcher: Ricerca, Batteria e memoria, Nota, Conto alla rovescia, Cronometro
• Due nuovi quadranti per l'orologio
• I tasti per sistemare un widget ora stanno anche nei widget piccoli
```

The notes for Google Play leave out calls and text messages, which that build does not have. For
a release on GitHub or in a ROM add: "The Hub can show the phone's own call log and text messages,
and answer a text message (Launcher settings → Hub)".

## How it was checked

- `tools/hub-check.sh` and `tools/hub-check.sh phone` on the square Android 11 emulator (launcher
  signed as a system app) and on the square Android 16 one (ordinary install). `phone` sends a
  text message and a missed call from the emulator's console and wants one row for each, read
  from the phone's records, none from the notification of the phone or messaging app, and the
  rows of the ordinary check unchanged, among them a missed call posted by a chat app.
- By hand on the Android 11 emulator: the list with a text message and a missed call from two
  contacts, the conversation with its history, an answer sent from the Hub (found afterwards in
  the phone's sent messages), the calls of a number with the keys to call and to write. On rows
  of the phone's records: flag (kept when the row is read again), delete and undo, a deleted row
  staying out until a newer message or call and after the launcher is started again, mark as
  unread.
- The five widgets, the two clock faces at half and at full width, the arranging keys on cards of
  every size, the Clock's settings, the search opened from its widget: square Android 11 emulator.
- `tools/search-check.sh`, the builds (`assembleDebug`, `assemblePreview`, `bundleRelease`,
  `assembleRelease`), the Android 11 SDK check and `aapt2 dump permissions` on the release APK.

## Not checked

- **A phone.** The emulator's telephony is simulated: a real SIM, two SIMs, a long history of
  messages and how fast it is read were not tried. The Classic used for tests has no telephony.
- **Sending a long text message** (more than one part), a message to an alphanumeric sender, a
  failed send. Picture messages (MMS) are not read: the row of such a conversation shows its text
  messages only, and the messaging app's notification makes its own row.
- **Google's Messages with RCS chats**: on the Android 16 emulator only a plain text message was
  sent. The rule that tells a text message from a chat (its words are among the phone's text
  messages, from the same sender) was not seen at work on a real RCS conversation.
- **The two rows in the settings** were turned on with `adb` (`pm grant`), not by answering
  Android's question on the screen.
- **The ROM build** of `Android.bp`, and granting the permissions from the default-permissions
  file.
- The Battery widget with a battery that is not full or is running low, the Countdown past its
  day, the Stopwatch across a restart of the phone, Italian texts of the new widgets on screen.
