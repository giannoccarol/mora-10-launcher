# Release 0.7.19: sorting the Hub

Version code 71900, version name 0.7.19. What BB10's Hub could do to put things in order, and this
one could not yet.

## Status

Built on 28 December 2026. Not on GitHub's releases, nor sent to Google Play, yet.

Notes for Google Play:

```
<en-US>
Give each account of the Hub a colour, a place in the list, and say where it is seen.
Priority by words: messages that say what matters to you go to the top account as they arrive.
Tidy up now has two keys on every row, and you choose which.
Hold the name of a day to mark as read or delete that day, or all that came before.
Search the Hub by who wrote, by pictures or by time.
</en-US>
<it-IT>
Dai a ogni account dell'Hub un colore, un posto nell'elenco e scegli dove si vede.
Priorità dalle parole: i messaggi che dicono ciò che ti interessa vanno in Priorità appena arrivano.
Riordina ora ha due tasti su ogni riga, e scegli tu quali.
Tieni premuto il nome di un giorno per segnare come letto o eliminare quel giorno, o tutto ciò che viene prima.
Cerca nell'Hub per chi scrive, per immagini o per data.
</it-IT>
```

## What changed from 0.7.18

- **Two keys while tidying up.** Tidy up put a key that deletes on every row. Now there are two,
  Flag and Delete at first; Settings, Hub, In the list has the others: mark as read, later, the
  app's own first action (Archive, for a mail), none.
- **A day at once.** The name of a day, held, has a menu: mark as read or delete that day, or all
  that came before. It says how many, asks before it deletes, and can be undone; flagged entries
  stay. A touch on the name of a day used to open the row under it, and now does nothing.
- **Accounts in the order you want.** In the panel an account held shows its rules, and held and
  dragged it takes another place. All of them can be moved now, not only the apps.
- **Where an account is seen.** Both in the Hub and by itself, only in the Hub, or only by itself:
  a newsletter's app can stay out of the Hub and out of its count, and still be there when wanted.
- **A colour for an account**, one of five, drawn at the side of its entries and in the panel.
- **Priority by words.** Rules with words, with names, or with both, for one app or for all. Whole
  words, small letters or capitals, with accents or without. A conversation that had them in a line
  not read yet stays a priority when other lines follow.
- **The search of the Hub** has three keys under it: who wrote or what it says, only entries with
  pictures, how far back. Under them are the last searches, six at most; they follow the "Search
  history" setting and go with "Clear the Hub".
- **Letters held in the Hub** run their shortcut, as on the home. The letters that have a command
  there (N, P, B...) do it when they are let go.
- **The agenda** says in how long an appointment begins, within six hours, and follows the clock
  while it is open. The strip beside it is whole when the time is taken, in pieces when the
  appointment is tentative, an outline when it leaves the time free.
- Back closes the search of the Hub the first time it is pressed on a phone with keys of its own.
  The first press went to the keyboard, which had nothing to close.

The database of the Hub goes to its third version. Accounts' colours and places are in the file of
"Save to a file"; the rules by words are not, as they can hold names.

## What was tried

- On an Android 11 emulator at 720x720, with keys and with a finger: both keys while tidying up and
  the app's own action reaching the app; a day marked, deleted and brought back; accounts dragged,
  up to the foot of a list that scrolls; colours and places; rules by words, kept after the
  launcher is started again; the three keys of the search and the last searches; letters held and
  letters let go; the agenda with taken, tentative and free time.
- The database of 0.7.18, with entries in it, opened by this version with nothing lost.
- On an Android 16 emulator at 1080x1920: the same lists, the search with an on-screen keyboard, an
  account dragged, a file saved and restored with colours and places, the agenda left open while
  the minutes went by.
- With animations off, in the dark theme, at 280 dpi, and in German, whose words are the longest.
- The build against the Android 11 SDK, the permissions of the bundle, the search's cases (with
  those of the rules by words), the Hub's check on Android 11.

## Not tried

- On a phone.
- The rules with messages of real apps: the test apps post notifications of the same shapes.
