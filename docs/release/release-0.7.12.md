# Release 0.7.12: the peek on a swipe up that is held

Version code 71200, version name 0.7.12. BB10's own way to glance at what is new: a swipe up
whose finger stays down, from any page of the home, and the Hub drawn in by bending to the
right.

## Status

Built on 20 December 2026 and on GitHub. **Not sent to Google Play**, and no notes for the store
have been written for it.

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

Made by other work since the bundle of 0.7.11, on GitHub and in this version; what was tried of
them is in their commits:

- **Titan keyboards used as a touchpad** (commit 9a3ea71): a slide on the keys moves the focus
  and turns the pages, a tap presses what has the focus; the pager turns on a mouse's wheel.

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

## What was not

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
