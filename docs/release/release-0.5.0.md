# Release 0.5.0: a search that answers

Version code 50000, version name 0.5.0. It contains 0.4.0 (the Hub), which was not published.

## Status

Built and checked on the emulators on 19 December 2026. **Not uploaded to Google Play, not in a
ROM and not installed on a phone yet.**

## What changed from 0.4.0

- **Sources.** Each place the search looks in is a class of its own; the quick ones answer at
  once, those that read a database a moment later.
- **Order.** Results are scored (begins with, a word of, the words in any order, holds, initials,
  one slip away) and what is usually chosen for the letters typed comes first. The history is on
  the phone only, can be emptied and turned off.
- **Before typing**: the apps opened most from the search, and the last searches.
- **Scopes**: a row of keys narrows it to apps, people, messages, settings or the web; Tab goes
  through them; a card that cannot hold everything says how many more there are.
- **More to do with a result**: held, or with Menu; Shift+Enter does the first.
- **Answers** without the network: sums and percentages, measures, days to or since a date, the
  day of the week, the number of the week, the time in another city.
- **More to find**: the shortcuts apps publish, contacts with every number and their card,
  appointments, more pages of the settings, the launcher's own pages.
- **More to do**: event, remind, play, reply (through the Hub), translate, define, share, copy;
  the torch and the system's panels; a choice of web search and keywords (w, yt, maps, play, gh,
  osm and the user's own).
- **Help**: "?" lists it all, with an example of each.

## For Google Play

No new permission. The app still has no `INTERNET` permission: a web search or a keyword opens an
address in the browser. The privacy policy says what the search remembers.

## Release notes

English:

```
A search that answers.
• What you usually choose comes first; one slip of the finger is forgiven
• Sums, measures, days to a date and the time elsewhere, worked out on the phone
• New things to type: event dinner tomorrow 20:00, reply anna on my way, torch, w rome
• Narrow it to apps, people, messages or settings; hold a result for more
• Type ? to see everything it can do
```

Italian:

```
Una ricerca che risponde.
• Quello che scegli di solito viene per primo; un errore di battitura è perdonato
• Calcoli, misure, giorni a una data e l'ora altrove, calcolati sul telefono
• Nuove cose da scrivere: evento cena domani 20:00, rispondi anna arrivo, torcia, w roma
• Restringi a app, persone, messaggi o impostazioni; tieni premuto un risultato per altro
• Scrivi ? per vedere tutto quello che sa fare
```

## How it was checked

- `tools/search-check.sh`: 86 cases of sums, measures, dates and moments, on the computer.
- On the square Android 11 emulator: results and their order, the marked letters, a typo, scopes
  and Tab, the menu of a result, the state before typing, help, the four kinds of answer, a
  command, an appointment found, a new appointment, a keyword, a reply through the Hub.
- The builds and the Android 11 SDK check, as for 0.4.0.

## Not checked

- App shortcuts on a phone with apps that publish them: the Android 11 emulator image has none
  worth the name. The code path is the one Compose uses for conversations.
- `play`, `translate` and `define`: they hand over to apps the emulator does not have.
- The torch: the emulator has no light.
- A phone, and the ROM build, as for 0.4.0.
