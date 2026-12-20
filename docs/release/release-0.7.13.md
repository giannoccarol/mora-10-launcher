# Release 0.7.13: a swipe down that always starts, swipes that are felt, the page of widgets at once

Version code 71300, version name 0.7.13. Four things found by using 0.7.11 and 0.7.12 on a
phone.

## Status

Built on 20 December 2026 and on GitHub. **Not sent to Google Play**: 0.7.12 went for review the
same evening.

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
- **The page of widgets is there as soon as it is turned on.** It used to be in the home only
  while it held a widget: turned on in the settings, nothing came, and the first widget had to
  be added from the home's menu before the page showed. Now the page comes with the setting,
  empty, with a picture, a line and the key that adds the first widget; the widget is put there
  at once. Taking the last widget off leaves the empty page, not a page that goes away. Turned
  off, the page goes and keeps its widgets, as before.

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
