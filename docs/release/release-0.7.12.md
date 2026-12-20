# Release 0.7.12: the peek on a swipe up that is held, widgets arranged as on Android, Titan keyboards

Version code 71200, version name 0.7.12. BB10's own way to glance at what is new: a swipe up
whose finger stays down, from any page of the home, and the Hub drawn in by bending to the
right. The widgets are moved, sized and taken off the page as on Android's own home. The
keyboard of the Titan phones moves the focus as a trackpad does.

## Status

Built on 20 December 2026 and on GitHub. **Sent for review on Google Play the same evening**, as
a release of the closed test (it takes the place of 71100, which had been approved and was
available to the testers since 19:31), **and approved**: available to the testers from 20:53 of
that day. The bundle is that of commit 3d40fff. The only message of
the Console was the usual one about the missing deobfuscation file. The store listing was not
touched: its pictures are those sent with 0.7.11.

The notes sent to Google Play:

```
<en-US>
New: BB10's peek. Swipe up and keep the finger down to see what is unread, then bend right to draw the Hub in.
Widgets are arranged as on Android: hold and drag, pull the handles to resize, drop on Remove at the top, with Undo.
Titan keyboards: a slide on the keys moves the highlight, a tap opens it.
Hub: ready answers are bubbles to send.
New look since 0.7.10: one blue accent, softer corners, a search in one card.
</en-US>
<it-IT>
Novità: il peek di BB10. Scorri in su e tieni il dito giù per vedere i non letti, poi piega a destra per tirare dentro l'Hub.
I widget si sistemano come su Android: tieni premuto e trascina, tira le maniglie per la misura, lascia su Togli in alto, con Annulla.
Tastiere Titan: scorrere sui tasti sposta l'evidenziazione, un tocco apre.
Hub: le risposte pronte sono bolle da inviare.
Aspetto nuovo dalla 0.7.10: un solo azzurro, angoli più morbidi, ricerca in una scheda.
</it-IT>
```

It is also the first version to carry to Google Play, when it is sent, the two changes listed in
[release-0.7.11.md](release-0.7.11.md) under "Made after the bundle went to Google Play": the
ready answers drawn as bubbles to send, and the full Hub that can be pushed away again from the
foot of its list. They were on GitHub under the name 0.7.11 but not in the bundle 71100.

## What changed from 0.7.11

- **The peek on a swipe up that is held.** On BB10 a finger that swipes up and stays down sees
  what is new without leaving what it was doing. Here, from any page of the home (the most used
  apps, the pages of apps, Active Frames, the widgets), also when the finger starts over an
  icon, a frame or a widget:
  - While the finger goes up, the page steps back under it: it grows smaller by as much as the
    finger has gone, up to about a fifth, with no fixed jump.
  - When the finger rests (150 ms without moving), the strip of unread counts comes in at the
    left: the same strip that runs ahead of the Hub when it is dragged in from the edge, in the
    Hub's colour. Its marks follow it in one after the other. The whole home, pages and dock,
    makes room for it: it grows smaller and moves aside by just as much as the strip has come
    in, so nothing of it lies under the strip.
  - Bending to the right, the Hub follows the finger in as a drawer, from where the finger
    turned; the strip slips back under it past a third of the way, as in the edge drag. Back to
    the left the Hub goes away under the finger and the strip is alone again. A finger that
    turns to the right without resting first is taken the same way.
  - Letting go with the Hub more than 28 % of the width in, or with a flick to the right, opens
    it with the launcher's usual settle; before that everything goes back as one thing let go.
    A light tick marks the point where letting go would open it, and the way back from it;
    nothing else is felt.
  - With animations turned off in the system the page does not follow the finger and nothing
    moves in between: the strip and the home change place at once when the finger rests, the
    Hub still follows the finger, and letting go puts everything where it belongs at once.
  - With nothing unread there is no strip, as in the edge drag: the page steps back, and the
    Hub can still be drawn in.
- **A swipe up runs its action as the finger leaves.** It ran as soon as the finger had gone up
  a little, still down. A swipe is now a finger that leaves while it still moves; one that has
  rested or bent is the peek, and letting go does nothing but put it away. A finger that comes
  back down to where it set out and leaves there does nothing.
- **Swipes from an empty place of Active Frames and of the page of widgets.** There a drag up
  or down that began between the frames or under the widgets was taken by the list after a few
  pixels, also when all of it was in view and nothing could scroll, and neither the swipe up
  nor the swipe down of the home was seen. A list with nothing to scroll now leaves the touch
  alone. A list that does scroll scrolls as before, and takes no swipe.
- **A Hub let go from rest has no speed.** The Hub, dragged by its edge or in the peek, was
  thrown open or shut by the speed of the finger's last move, however long before it left. A
  finger that lay still for a tenth of a second before leaving now counts only for where the
  Hub is.
- **No hairline between the Hub and its strip.** While the Hub was dragged, the wallpaper
  showed between its edge and the strip as a line one pixel wide that came and went, whenever
  the edge fell between two pixels. The strip now begins a pixel under the Hub's edge. This is
  in the edge drag too.

Made by other work since the bundle of 0.7.11, in this version:

- **Widgets are arranged as on Android's own home.** Holding a widget used to bring a panel of
  eight keys over it, and it could be dragged only after that, with a second touch; a widget of
  another app made of keys and lists could not be held at all.
  - Held, a widget lifts and follows the finger in the same touch. The others make room where it
    passes: it takes the place of the one it is carried over once past its middle, goes into
    the empty half of a row, or to the end of the page. Near the top and the bottom of the page
    the column moves under it.
  - While it is carried, a place that takes it off the page comes down from the top. A drag
    that starts under it has to leave it once before it counts.
  - Let go, it stands in an outline with round handles on the edges that can move: the one
    towards the middle of the page makes it half the page wide or all of it, the bottom one
    gives it rows. Two keys stand in its corner: what it can be set to, and off the page. A
    touch anywhere else ends it. A widget just added comes in its outline.
  - A widget taken off can be put back for eight seconds, in the place it was lifted from.
  - With the keys: Menu on a widget, or Enter held, arranges it; the arrows move it, with Shift
    or Alt they change its size, Delete takes it off, Enter or Back ends. Menu did nothing on a
    widget before.
  - A hold on the empty part of the page brings the home's menu, as on the pages of apps.
- **Titan keyboards used as a touchpad** (commit 9a3ea71). A tester on a Titan 2 Elite reported
  that 0.7.10 had changed nothing: it assumed such keyboards click and scroll through
  accessibility. What the finger does on the keys reaches the window in front as motions of a
  touchpad that is not the screen, and nothing in the launcher read them. A slide now moves the
  focus from icon to icon and turns the pages at the edges, as a trackpad does, in the home, the
  Hub, the search, the settings and the sheets; a short tap presses what has the focus. A touch
  during which a key is pressed, or that starts right after one, is typing and moves nothing.
  The pager also turns its pages on the wheel of a mouse.

## What was tried

All of it on emulators, with touches made by `monkey` scripts (`AGENTS.md` says how), recorded
with `screenrecord` and looked at frame by frame.

- Square Android 11 (720x720) at 240 and 280 dpi, with a light Hub: the swipe up held, the
  strip with its three counts, the Hub bent in, back and in again past the threshold; a hold
  let go; a bend let go under the threshold, and a flick to the right under it; a swipe let go
  at once (the search). With six frames open, a drag up on Active Frames scrolls them and
  starts nothing else; with one, it is the swipe or the peek.
- Tall Android 11 (1080x2400), with a dark Hub: the same, and the turn to the right without
  resting; from the page of the most used apps, from Active Frames (over a frame and beside
  it), from the page of widgets (over a card and under it); with animations off; the double
  tap and the long press on an empty place.
- Square Android 16, where the launcher paints the strips of the bars itself: the whole
  gesture from a page of icons and from Active Frames with nothing open; a Hub let go past the
  threshold, caught on its way in by another touch, dragged back out and let go; a second
  swipe up right after a hold was let go; a finger that goes up and comes back down.
- Tall Android 13 with gesture navigation: a held swipe that starts low on a page, just above
  the dock, is the launcher's; Android's own gesture from the bottom edge, quick or held, is
  Android's (home, recent apps) and starts nothing in the launcher.
- Still working, on the square and on the tall Android 11: a tap on an icon, the long press
  that picks an icon up, turning pages, the swipe down, the Hub dragged in from the left edge
  (held half way and let go, and opened), the search from the page indicator, a row of the
  Hub dragged to the left and the swipe from the foot of its list that sends it away.
- Where the emulator kept up with its sixty frames a second (the square Android 16), the
  recordings were measured frame by frame: the width of the strip and the places of the home
  and of the page. They change by steps that follow the curves and the finger, the home's edge
  stays on the strip's, and a touch that comes back takes the page from where it is. That is
  the order and the continuity of the movement, not how it looks on a phone's screen.
- The sources compile against the Android 11 SDK, as the ROM builds them.
- **Widgets**, on the tall Android 16 and on a 720x720 screen with Android 11 (the tall Android
  11 emulator with its screen set to that size), with touches sent from the shell: a hold, a
  drag with the others making room (down the page, across a row, into an empty half), a widget
  held at the bottom edge while the column moves, the three handles, the corner keys, off the
  page by the drag and by the key and back again in its place, the keys, a hold on the empty
  part. Two widgets of other apps, the Settings battery one and the Calendar's month: added,
  held on their own keys, moved, taken off and put back. A touch on a widget still does what it
  did, and a swipe that starts on one still turns the page. With this version's peek in the
  same build: a swipe up held over a widget is the peek, a still hold lifts the widget.
- **Titan keyboards**, on the tall Android 16 and Android 11 emulators, with touchpad motions
  sent from the shell: the focus moves and shows, the pages turn at the edges, a tap opens an
  app, a Hub conversation, a settings page and an entry of a sheet; a key pressed during the
  touch stops the moves. The wheel on Android 16 only (Android 11 has no way to send it).

## What was not

- **Not on a Titan.** How its keyboard reaches an app is taken from two community projects
  (TitanPointer and TitanKeys, see the README's credits), and what was tried is the launcher's
  answer to the same kind of motions. Whether the phone's scroll assistant has to be on or off,
  and whether a tap between two keys is told from typing, only the tester can say.
- **Widgets with a real finger**: the outline's handles are small (ten units across, with forty
  around them for the finger), and how easily they are caught was not felt.
- **Not on a phone**: neither the Classic nor a tall one. The emulators have no graphics card
  and no vibrator: they show that things move in the right order and from where they are, not
  how smooth it is nor how the tick feels. How long a finger must rest (150 ms) and how far the
  page steps back were chosen on reasoning and are the first things to try by hand.
- A finger on glass trembles and the injected one does not: the rest is told with a tolerance
  of half the touch slop, which no real hand has yet tried.
- **A tall Android 16 with gesture navigation**: that emulator was in use by other work. The
  gesture navigation was tried on Android 13, Android 16 on the square screen with keys.
- A second finger laid down during the held swipe ends it and sends everything back: written,
  not tried, the scripts make one finger.
- **From inside another app** the gesture cannot be had: a launcher gets no touches there
  without drawing over the other apps or an accessibility service that watches the screen, and
  it asks for neither.
- A list of frames or widgets longer than the screen keeps the swipe up for itself, so there
  the peek starts from another page or from the edge.
