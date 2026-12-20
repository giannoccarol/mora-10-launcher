# Release 0.7.13: a swipe down that always starts, swipes that are felt, the page of widgets at once

Version code 71300, version name 0.7.13. Five things found by using 0.7.11 and 0.7.12 on a
phone, and one that was looked into and cannot be changed.

## Status

Built on 20 December 2026 and on GitHub. **Sent for review on Google Play the same evening**, as
a release of the closed test (it takes the place of 71200, which had been approved and was
available to the testers since 20:53), **and approved**: available to the testers from 22:28 of
that day. The bundle is that of commit 15b5b7f. The only message of
the Console was the usual one about the missing deobfuscation file. The store listing was not
touched.

The notes sent to Google Play (they speak of 0.7.12 too, for the testers who go from 0.7.11
straight to this one):

```
<en-US>
New: BB10's peek. Swipe up and hold to see what is unread, then bend right for the Hub.
Widgets as on Android: hold and drag, handles to resize, Remove at the top with Undo. Their page shows as soon as you turn it on.
Hub: a swipe left always leaves it, as on BB10. Rows are dragged only if you turn that on.
Swipe down starts anywhere on a page, and swipes give a light tick.
Titan keyboards: a slide on the keys moves the highlight, a tap opens.
</en-US>
<it-IT>
Novità: il peek di BB10. Scorri in su e tieni premuto per vedere i non letti, poi piega a destra per l'Hub.
Widget come su Android: tieni premuto e trascina, maniglie per la misura, Togli in alto con Annulla. La pagina compare appena la accendi.
Hub: a sinistra si esce sempre, come su BB10. Le righe si trascinano solo se lo accendi.
Lo scorrimento in giù parte da tutta la pagina, e i gesti danno un tocco aptico.
Tastiere Titan: scorrere sui tasti sposta l'evidenziazione, un tocco apre.
</it-IT>
```

## What changed from 0.7.12

- **The swipe down did not always start.** Three reasons, each seen on an emulator before and
  after:
  - It was taken only when the finger came down in the upper 55 % of the screen, "as a pull of
    the status bar would". From the lower rows of icons nothing happened. It now starts anywhere
    on a page, as the swipe up does (not on the keys of the dock).
  - It had to be nearly straight: 1.6 times further down than sideways. A thumb that comes down
    at a slant fell between the swipe and the turn of the page, and did neither. Up or down is
    now what goes 1.2 times further that way than sideways, the same the pager asks of a turn
    of the page the other way round. This is for the swipe up and the peek too.
  - On a page that scrolls (Active Frames with many frames, a long page of widgets) the list
    took a drag down as its own after a few pixels, also at its top where nothing can follow,
    and kept it from the home. A list at its top now leaves a pull down alone. In the middle of
    the list a drag down scrolls it as before.
- **The swipes are felt.** A light tick when a swipe down is taken, when a swipe up runs its
  action as the finger leaves, and a lighter one when a swipe up that is held becomes the peek.
  They follow the system's touch feedback setting, like the rest.
- **The search opened by a swipe comes in more slowly, and follows the system's animations.**
  The page marks gathered into the search field in about a fifth of a second, and that part is
  drawn frame by frame against the clock, so it ran at the same speed whatever the animation
  scale of the phone. Now a search that a swipe or a key opens takes about half a second (the
  marks gather, the field grows, the bar widens), and the page marks follow the system's
  animator scale as the rest of the launcher does. A search started by typing is as quick as
  before, since the letters wait for it.
- **In the Hub a drag to the left always leaves, as on BB10.** Since 0.4.0 a row dragged to the
  left showed its actions, and the Hub went away only from the header, the right edge and the
  strip of its keys: with a full list nobody could tell where the drag deleted and where it
  left. Dragging a row is now off unless turned on (Settings, Hub, Gestures). A drag to the left
  anywhere on the list sends the Hub away, one to the right opens the accounts, and a row is
  dealt with from its menu (a hold) or with Tidy up, which puts a key on every row. Who had
  never touched the setting gets the new way; who turned it on keeps it.
- **The page of widgets is there as soon as it is turned on.** It used to be in the home only
  while it held a widget: turned on in the settings, nothing came, and the first widget had to
  be added from the home's menu before the page showed. Now the page comes with the setting,
  empty, with a picture, a line and the key that adds the first widget; the widget is put there
  at once. Taking the last widget off leaves the empty page, not a page that goes away. Turned
  off, the page goes and keeps its widgets, as before.

## Looked into, not changed: the moment before the home answers

Coming back to the home with the gesture or with the Home key, a touch is not taken at once.
On the tall Android 16 emulator the launcher is started again 15 ms after the key and has the
window focus after 130 ms, yet a touch 210 ms after the key never reaches it: it still goes to
the window of the app that is closing, for as long as Android's own closing animation runs
(about 0.3 s there). With the system's transition animation scale at 0 the same touch is taken.
Android's own launcher takes it at 210 ms, because the system lets the built-in launcher run
that animation itself. A launcher installed as an app cannot: asking for no animation
(`overridePendingTransition`, `overrideActivityTransition`) changes nothing for a task brought
to the front. Built into a ROM the launcher runs the animation itself (`RemoteAnim`). On a phone
the wait is as long as that phone's closing animation; halving "Transition animation scale" in
the developer options halves it.

## What was tried

On emulators, with touches sent from the shell.

- Tall Android 16, the swipe down on a page of icons: from the top, from the bottom rows, at a
  slant of 1.5 and of 1.25, starting on an icon, short and quick: the notifications came every
  time. With the code of 0.7.12 the one from the bottom and the one at a slant did nothing. A
  sideways swipe that leans still turns the page.
- The same on the page of widgets with ten widgets, at its top, with a slow finger (a quick one
  hides the difference): from a card and from between two cards the notifications came; with the
  code of 0.7.12 they did not. In the middle of the list the drag scrolls the list, and back at
  the top the swipe is the home's again.
- The swipe up: let go, straight and at a slant, the search; held, the peek.
- The page of widgets from empty: turned on, it is the last page with its picture and key;
  the key opens the list and the clock chosen there stands on the page at once; taken off, the
  empty page is back under the bar that puts it back, and stays when that is gone. Turned off
  the page is gone, turned on it is back.
- The search opened by a swipe with the system's animator scale at 5: half a second after the
  swipe the search is still coming in over the home (at 1 it is whole by then). How long it
  takes at 1 was not measured: on the emulator a recording mixes it with the keyboard coming up.
- The Hub with the setting as it comes: a slow drag to the left that starts on a row sends the
  Hub away, a drag to the right opens the accounts, a hold on a row brings Flag, Later, Delete.
- A 720x720 screen with Android 11 at 240 dpi: the empty page with its picture, words and key
  above the dock; the swipe down from the bottom row.
- Debug, preview and release builds, the Android 11 compile check, `search-check`.

## What was not

- **Not on a phone.** The emulators have no vibrator: that the ticks are played was read in the
  code, not felt. Which of the three reasons was the one met on the phone is not known.
- The empty page at 280 dpi on the square screen was not looked at (the page of the most used
  apps uses the same picture and words in the same place, and was).
- The swipe up at the end of a list that scrolls is still the list's: only the pull down at the
  top was given to the home.
