# Release 0.8.2: four widgets made of a berry's grains

Version code 80200, version name 0.8.2.

## Status

Built on 29 December 2026 and on GitHub. **Sent for review on Google Play the same day**, as a release
of the closed test (it takes the place of 80100, which the testers have had since 18:27). The bundle is
that of commit 3083c5a. The only message of the Console was the usual one about the missing
deobfuscation file. **Checked on emulators only, not on a phone.** Not in the ROM for the Classic,
which has 0.8.0.

## What changed from 0.8.1

- **Day**, a new widget. The hours from six to midnight are the eighteen drupelets of the launcher's
  berry: full when they are gone, filling while they pass, standing out when they hold an appointment.
  A touch on one says what is in it. Beside it the time, the date, the next alarm, a second city and
  the next appointment, with a key for a new one.
- **Music** takes the place of "Now playing": a larger cover, the place in the song as a row of grains
  to drag along, where the sound comes out, a key to go from one player to the other, and the favourite
  and what is up next for the players that offer them.
- **Energy** takes the place of "Battery and storage": the battery hour by hour, with what is expected
  for the next six, and until when it lasts. Below, the temperature, the current, the free storage and
  memory. The history starts when the widget is put on the page: Android gives none to an app.
- **To do**, a new widget: things to tick off, with an hour or a day when it is written at the end
  ("call Anna 18:00"), or for every day, and then with its last seven days. What is done once leaves
  the next day. It does not ring.
- **The Hub's own widget is gone**: the Hub is one swipe away from every page. A page that had it
  closes over its place.
- **The list of widgets opens at once** on a phone with many apps, and a second touch while it is being
  made opens no second one.
- **From a message in the Hub to its notification**: a message held has "Open in app" first, which goes
  where its notification led, also when that is gone. The messages Android 15 and later hide from a
  launcher are shown as received, under the name of the conversation; they were taken for your own.
- Widgets already on the page keep their place and their size.

## Release notes for Google Play

### en-US

```
Four new widgets for the widgets page:
• Day: the hours of the day on a berry, with what comes next
• Music: cover, keys and a row of dots to move in the song
• Energy: the battery hour by hour, and how long it lasts
• To do: things to tick off, once or every day
The list of widgets now opens at once. In the Hub, hold a message and "Open in app" goes where its notification led.
```

### it-IT

```
Quattro widget nuovi per la pagina dei widget:
• Giornata: le ore del giorno su una mora, con il prossimo impegno
• Musica: copertina, tasti e una fila di punti per spostarsi nel brano
• Energia: la batteria ora per ora, e quanto durerà
• Da fare: cose da spuntare, una volta o ogni giorno
L'elenco dei widget ora si apre subito. Nell'Hub, tieni premuto un messaggio: "Apri nell'app" porta dove portava la sua notifica.
```

## Checked

On the square screen (Android 11, 720x720, 240 and 280 dpi) and on a tall one (Android 16, 1080x1920),
dark on the first and light and dark on the second.

- The four widgets from one row to four, on half the page and on all of it, in Italian; German and Polish with a 12-hour
  clock on the tall screen; a white and a black accent; no permission for the calendar; nothing
  playing; an empty list.
- The hours of the berry touched one by one and with the arrows; the song dragged along its grains
  without the page turning; the queue, next and pause, with a player made for the purpose
  (`demo.msg.Tune`). Not with a real player.
- Things added, ticked, changed, made of every day and of once, taken off; midnight going by with the
  page open.
- The battery with a history written for the test, on its first day, charging, and with the hourly job
  run by hand; the history goes with the widget. How good the forecast is on a phone in use is not known.
- What a screen reader finds in them, read from the accessibility tree; TalkBack itself was not run.
- With the page open and nothing playing nothing is drawn but once a minute; with the large Music
  widget in sight, once a second.
- `tools/hub-check.sh` on both, `tools/search-check.sh`, the sources against Android 11, and the ten
  permissions of the Google Play build, the same as before.
