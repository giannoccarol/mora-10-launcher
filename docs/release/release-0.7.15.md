# Release 0.7.15: eight more languages

Version code 71500, version name 0.7.15. The launcher was in English and Italian. It is now also
in Spanish, French, Portuguese, German, Dutch, Polish, Turkish and Indonesian.

## Status

Built on 28 December 2026 and on GitHub. **Sent for review on Google Play the same day**, as a
release of the closed test (it takes the place of 71400, which had been approved and was
available to the testers since 23:50 of 20 December). The bundle is that of commit acd18e0. The
only message of the Console was the usual one about the missing deobfuscation file. The store
listing was not touched. Approved and available to the testers since 15:18 of the same day; the
listing in the eight new languages was sent for review with 0.7.16.

The notes sent to Google Play:

```
<en-US>
New: Mora 10 speaks Spanish, French, Portuguese, German, Dutch, Polish, Turkish and Indonesian. It follows the language of your phone.
The search understands them too: "llama a ana", "anna anrufen", "réveil 7:30", days, measures and cities.
Names with special letters are found as you type them: lodz finds Łódź.
Long words fit in menus, keys and in the Hub's title.
Found a wrong word? Write to us and it gets fixed.
</en-US>
<it-IT>
Novità: Mora 10 parla spagnolo, francese, portoghese, tedesco, olandese, polacco, turco e indonesiano. Segue la lingua del telefono.
Anche la ricerca le capisce: "llama a ana", "anna anrufen", "réveil 7:30", giorni, misure e città.
I nomi con lettere speciali si trovano come li scrivi: lodz trova Łódź.
Le parole lunghe ci stanno in menu, tasti e titolo dell'Hub.
Trovi una parola sbagliata? Scrivici e la correggiamo.
</it-IT>
```

## What changed from 0.7.14

- **Eight languages in the interface.** All 643 texts, from the first-launch guide to the
  settings. The launcher follows the language of the phone; one it does not have is shown in
  English, as before. Portuguese is written as in Brazil, and Android gives it to phones set to
  European Portuguese too.
- **The search understands them.** What the search does with typed words was in English and
  Italian only. It now takes the words of every language at once, whatever the phone is set to:
  - what to do: "llama a ana", "écris à marc je suis en retard", "anna anrufen", "ruf anna an",
    "wekker 7:30", "przetłumacz good morning";
  - a name may have its "to" before it ("ligar para ana");
  - days, hours and cities: "días hasta el 25 de diciembre", "tage seit 1. dezember", "25 aralık
    kaç gün", "heure à pékin", "tokyo'da saat kaç", and appointments with "20h30" and "20 uhr";
  - measures and sums: "10 zoll in cm", "3 pies en metros", "raiz de 16", "15% von 80".
  A keyword the user made wins over a verb of some language that is written the same.
- **Letters that are not a plain one with a mark on it are found as people type them**: "lodz"
  finds "Łódź", "strasse" finds "Straße", "isik" finds "Işık". In the Hub this holds for what
  arrives from now on: what it already keeps is found with these letters again as it ages out.
- **Long words fit.** The menu at the side is as wide as its longest action, within the screen;
  its words and those of the keys get a little smaller before they are cut. The title of the Hub
  gives way to the count and to "Tidy up": a long one ("Benachrichtigungen", and in Italian
  "Messaggi di testo") pushed them off a narrow screen.
- **Codes in messages** (the key that copies one) are recognised in the new languages.

## What was tried

- `tools/search-check.sh`: 346 cases, 86 before. Among them every example that the search's help
  shows, in all ten languages: what the help says to type is understood.
- `tools/strings.py` checks that every text is there and carries the same `%1$s` and `%d` as the
  English one.
- The width of the words in the places of a fixed size (menus, keys, titles, tiles), computed for
  every language with Android's own font.
- On an Android 16 emulator, the first-launch guide, the index of the settings, the home, its menu
  and the Hub in each of the eight languages on a tall screen; German and Polish also at 720x720.
  All the pages of the settings and the search's help in German, the longest of them.
- The search on the same emulator, set to German: "tage bis 25. dezember", "10 zoll in cm", "wecker
  um 7:30", "uhrzeit in tokio", "termin zahnarzt morgen um 15 uhr", "taschenlampe"; with contacts,
  "anna anrufen" and "llama a giulia".
- Debug, preview and release builds and the Android 11 compile check.

## What was not

- **No one who speaks these languages has read them.** The texts are a machine's, checked for
  completeness and room, not for how they sound. A wrong word is a line in
  `tools/languages/<code>.txt`.
- Not on a phone. On Android 11 the languages were compiled, not looked at.
- The pictures of the store listing and the privacy policy are in English and Italian only.
- No languages written from right to left (Arabic, Hebrew): the home, the Hub and their gestures
  would have to be mirrored first. Russian, Greek, Chinese, Japanese, Korean and Hindi were left
  for another time.
