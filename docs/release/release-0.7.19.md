# Release 0.7.19: sorting the Hub

Version code 71900, version name 0.7.19. What BB10's Hub could do to put things in order, and this
one could not yet.

## Status

Built on 28 December 2026 and on GitHub. **Sent for review on Google Play the same day**, as a
release of the closed test (it takes the place of 71700, approved and available to the testers
since 17:10 of that day). The bundle is that of commit 7246dc5. The only message of the Console was
the usual one about the missing deobfuscation file. Approved and available to the testers since 18:34
of the same day.

0.7.18 did not go to Google Play by itself: this bundle has it too, and the notes tell of both.

The notes sent to Google Play:

```
<en-US>
Hub: give each account a colour and a place, send messages to Priority by their words, choose the two Tidy up keys, hold the name of a day to mark it read or delete it, search by sender, pictures or time.
Hold an icon and let go: its menu now has the app's own shortcuts.
Apps being installed show on the home with a progress bar.
Themed icons and icon packs.
Save the home and the settings to a file, and bring them back.
</en-US>
<it-IT>
Hub: dai a ogni account un colore e un posto, manda in Priorità i messaggi con certe parole, scegli i due tasti di Riordina, tieni premuto un giorno per segnarlo letto o eliminarlo, cerca per mittente, immagini o data.
Tieni premuta un'icona e lasciala: nel menu ci sono le scorciatoie dell'app.
Le app in installazione compaiono nella home con una barra.
Icone a tema e pacchetti di icone.
Salva la home e le impostazioni in un file e riprendile.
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
