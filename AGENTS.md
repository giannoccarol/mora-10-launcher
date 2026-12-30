# AGENTS.md — Mora 10 Launcher

Notes for whoever works on this repository, people and coding agents alike. The README says what
the launcher is and how to build it; this file says how changes are made and checked.

## Test on a square screen and on a tall one

Every change that touches what is drawn or how it is laid out is checked on **both** kinds of
screen before it is committed:

| Screen | Why | Emulator profile |
| --- | --- | --- |
| Square, 720×720, at 240 **and** 280 dpi | The BlackBerry Classic, the phone the launcher is made for | `mora720` (the default of `tools/emu.sh`) |
| Tall, 1080×2400, 420 dpi | Ordinary phones, where the launcher is installed as an app | `moraphone` |

A layout that is right on one is often wrong on the other: the square screen is wide in design
units and short, the tall one is narrow and long. Things to look at on each: the grid of icons
(gaps between icons, names, the two sides), the bottom bar, Active Frames, the Hub and its
conversation view, search, menus and settings.

```bash
export ANDROID_HOME=~/Android/Sdk

# Square screen (Classic). 240 dpi is the profile's own density; check 280 dpi too.
tools/emu.sh start
tools/emu.sh adb install -r app/build/outputs/apk/debug/app-debug.apk
tools/emu.sh adb shell cmd package set-home-activity io.github.giannoccarol.mora10/.HomeActivity
tools/emu.sh shot /tmp/square-240.png
tools/emu.sh adb shell wm density 280
tools/emu.sh shot /tmp/square-280.png
tools/emu.sh adb shell wm density reset
tools/emu.sh stop

# Tall screen (phone). The same commands, with the profile named in front.
export MORA_AVD=moraphone MORA_PORT=5678
tools/emu.sh start
tools/emu.sh adb install -r app/build/outputs/apk/debug/app-debug.apk
tools/emu.sh adb shell cmd package set-home-activity io.github.giannoccarol.mora10/.HomeActivity
tools/emu.sh shot /tmp/tall.png
tools/emu.sh stop
```

The profiles are made once with `tools/emu.sh create` (see the comments at the top of the script
for the tall one). Other phone widths can be tried on the tall profile with `wm density`: 457 dpi
gives a narrow phone of about 380 dp, 360 dpi a wide one.

Two things need more than a screenshot:

- **The on-screen keyboard.** The emulator always reports a physical keyboard, so the launcher's
  search comes up without one. `tools/emu.sh adb shell settings put secure
  show_ime_with_hard_keyboard 1` shows it, as on a phone; put it back to `0` for the Classic.
- **Gesture navigation and anything else that depends on the Android version** (the Home role,
  notification access). These are checked on a newer system image with gestures switched on; the
  script's comments say how to make that profile (`mora13`). When the order of events matters,
  log the activity's lifecycle and read it back rather than trusting what the screen shows.

`tools/emu.sh` uses its own adb server and never touches a phone attached to the computer.

## Slow phones

The launcher is made for a phone with two slow cores and a graphics card of 2011. Anything that is
drawn while something moves is measured before and after:

```bash
tools/emu.sh slow
tools/perf.sh pages hub menu
tools/emu.sh fast
```

`slow` holds the emulator back until most of its frames are late, as they are on a Classic. It is
not a Classic, though: its graphics card is the computer's processor, which pays for every pixel
that is painted and hardly anything for a blur, so a blur that is gone does not show in its times.
Read `made` first, the shapes that had to be made anew during a movement: it should stay at 0 or
close to it. `work`, taken with the emulator running freely, compares two versions; a page turn with
nothing drawn on the pages is about 35. One run differs from the next: take the versions in turn,
and say how far apart the runs were. Builds of other projects on the same computer can double every
time: look at `/proc/loadavg`, and leave out the first run after an install. The columns are explained at the top of the script.

The answer that counts is a phone's: `tools/perf.sh -s SERIAL`. There the two versions have to be
alike in all the rest: built the same way and not debuggable, signed alike, both compiled after the
install (`cmd package compile -m speed -f`), the version read back from the phone (`adb install -r
-d`, or the older one is refused), the screen on all the time.

- No `setShadowLayer` on what stands on the wallpaper or changes size: it is blurred again at every
  frame. `Shade` blurs once and keeps the picture.
- What slides stops on whole pixels (`Motion.px`): between two pixels every outline is made anew.
- What is carried, dimmed or made see-through as a whole is held as one picture for as long as that
  lasts, and let go after (`Motion.hold`, `Motion.arrive`). Not with an animator's `withLayer()`: it
  has the picture made at once and the UI thread waits for it.
- What is not seen at the start is not made at the start: the Hub is made once the home has been
  drawn (`HomeActivity.hub()`), and the pages not yet seen are got ready a few icons at a time.
- The window is see-through because of the wallpaper, and on a Classic both are put together by the
  graphics card at every frame. While the Hub covers the home the window says that it is opaque
  (`HomeActivity.setSolid`) and the wallpaper is left out; it has to say so late, once nothing of
  the home shows, and take it back before the first pixel of the home comes in.
- During a movement the bars are painted in the window's own strips (`Bars.paint`); the window is
  told their colour at the two ends only, because telling it lays everything out again.
- `Look.of` gives the same `Look` until the theme or the colour changes: nothing in it may be
  written after it is made. Whatever keeps views made ahead (the search) asks whether they were made
  with the present one.
- The rows of the search are used again for the next results: `Row.bind` redraws what is different
  and drops a press whose result has changed under the finger.
- At rest nothing is drawn: `dumpsys gfxinfo` must count no frames on a home left alone.

## Sizes

Nothing is measured in pixels. Sizes are design units, `Ui.u(n)`: one unit is two thirds of a dp,
which is one pixel on the Classic at 240 dpi. Space that depends on the screen (columns, rows,
margins) is worked out from the size of the view, never from a device name.

## Code

- Java on the framework alone: no AndroidX, no Kotlin, no other library.
- Corners come in three sizes, `Look.R_SMALL` (12), `Look.R_KEY` (20) and `Look.R_PANEL` (30),
  never a number written where it is used: small things (the square behind a row's icon, a
  count), what is pressed or written in (keys, lit rows, bubbles, fields, frames), what holds
  other things (panels, groups, cards). Beside them only the circle and, for the search bar and
  switches, the pill. The guide's cards and the pictures keep their own.
- One accent, `look.accentFill` with `look.onAccent` on it (`Look.fill()` and `Look.ink()` on the
  home); red is `look.danger`, for what deletes. The counts on the home's icons and frames and the dot
  of the Hub have it too unless the user gave them a colour of their own: ask `Look.count()`,
  `Look.countInk()` and `Look.countDot()` for those.
  The user chooses it (`Prefs.ACCENT`, the blue `Accent.BLUE` out of the box), so no colour made
  from it is written as a number: `Accent` works out every shade. The blue's own shades must not
  move.
- The accent can be any colour, white and black too. What it fills is drawn with `look.rim` after
  it (`Look.rimOnHome` on the home), a thin line that appears only where the colour would be lost on
  the panels; a dot or a line of its own takes `Look.dot()` or `look.accentLine`. Try a new view in
  black on the dark theme and in white on the light one.
- The colour page (`AccentActivity`) draws the berry from `res/drawable/ic_launcher_monochrome.xml`
  (`Berry.shape`): the leaves first, then eighteen drupelets, the one with the "10" sixteenth. A new
  drawing of the icon has to keep that order.
- The icon of an app is asked of `IconStyle`, never of the package manager: it knows the style, the
  pack and the icon chosen for that app alone (`IconPicks`).
- Views are drawn by hand; colours come from `Look`, icons from `Glyph`, buttons are `KeyButton`.
  Icons are line icons on the keys of menus and panels, and filled ones (`Glyph.solid`) on the
  bottom row of the home and in the Hub. `python3 tools/glyph_preview.py out.png` draws them all.
- Strings live in `tools/strings.py` (English and Italian) and in `tools/languages/<code>.txt` for
  the other languages, a `key = text` line each; run `tools/strings.py` after changing either.
  A new text is added to the table, and to the other languages when it can be: the script names
  those that lack it, and they show it in English. It refuses a text whose `%1$s` and `%d` are
  not those of the English one. Portuguese is Brazil's; Indonesian is `in`, as Android has it.
- Words are much longer in some languages: what is drawn by hand in a fixed room goes through
  `Ui.fit`, which makes it smaller before it cuts it (`SideMenu`, `KeyButton`, the Hub's title).
  To see a language on an emulator with Android 13 or later: `am force-stop` the launcher, then
  `cmd locale set-app-locales io.github.giannoccarol.mora10 --user 0 --locales de-DE`.
- What the search understands is not in the string tables: the verbs are in `search/Verbs.java`,
  days, hours and cities in `When`, measures in `Units`, all of them in every language at once and
  written without accents (`Letters.fold`). A new language needs its words there too:
  `tools/search-check.sh` tries the examples that the search's help shows in each language, and
  fails when one is not understood.
- The pictures are drawn in `tools/setup_art.py`, which writes the vector drawables: those of
  the first-launch guide (`res/drawable/setup_*.xml`, for the coloured card of their step) and
  the spot pictures of empty pages (`spot_*.xml`, on a disc of their own, for any background).
  Edit the drawing there and run it; give it a directory to get SVG previews. `Picture` shows
  one (three layers, animated), `EmptyState` is a picture with its words and one key. The guide
  has its own ink-and-paper colours on coloured cards; everything else keeps to `Look`.
- The icon is drawn in `docs/icon-source/`: `mora-10.svg` in colour on a clear ground and
  `mora-10-monocromo-semplice.svg` in one colour for themed icons (the other two are variants
  kept with them). `python3 tools/icon.py` writes everything from them: the front layer as a
  bitmap per density (the colour drawing has gradients a vector drawable cannot draw), the white
  back layer, the monochrome layer as a vector, `docs/icon.svg` and `docs/icon.png`; then
  `tools/store/make_graphics.py` makes the Play icon and feature graphic. The berry is also the
  subject of the guide's welcome picture: that layer is a bitmap written by `tools/icon.py`
  (`drawable-nodpi/setup_welcome_main.png`), and `tools/setup_art.py` leaves it alone.
- Text is written with `Ui.regular`, `Ui.semibold` and `Ui.light`, never with a typeface made
  where it is used: they are the phone's own font, or Source Sans 3 when the settings ask for the
  launcher's (`Prefs.OWN_FONT`, loaded by `Ui.fonts`). The home is made again when the choice
  changes. A new screen is looked at in both: the phone's font is the wider of the two.
- The first-launch guide (`setup/SetupActivity`) is a row of steps, each a coloured card with a
  picture, a title, a few lines and one key. A step that this phone has nothing to say about is
  left out by `skipped()`: the step about the peek without notification access, the search step
  where there is a keyboard, the widgets step while `Prefs.WIDGETS_PAGE_DEFAULT` is false. A step
  with something to try shows a small screen (`SmallScreen`) instead of a picture: `HomeDemo` is a
  small home with the real page indicator, `PeekDemo` an app with the peek's line at its edge. The
  emulators always report a
  keyboard: `tools/guide.sh shot <step> <file.png>` opens the guide at one step as a phone
  without one and saves the screen, also for a step that is left out; `tools/guide.sh next`
  presses the key under the card, `tools/guide.sh lang it-IT` changes the system's language.
- An app is an `AppInfo`, and the same app in a work profile is another one. The saved layout
  knows it by `key`; Active Frames, pins and the Hub's counts know it by `owner`, the package in
  its profile. An app is opened with `HomeActivity.launchApp`, never with an intent made where
  it is needed: only the system starts something in another profile. To try a work profile on a
  rooted emulator: `pm create-user --profileOf 0 --managed Work`, then with the number it gives
  `settings put --user N secure user_setup_complete 1` (without it the system keeps the profile's
  tasks out of the recent ones) and `am start-user N`; `pm remove-user N` takes it away.
- A shortcut that an app asked the home to keep (`apps/PinActivity`, "Add to Home screen" of a
  browser) is an `AppInfo` too, with `shortcut` set to its id: it has a key and a place in the
  layout like an app, but no entry by package or by owner, no unread count, and it opens with
  `LauncherApps.startShortcut`. The list of them is asked of the system at each reload; nothing
  but the place is saved. Where a list of apps must hold apps only, leave out the ones with
  `shortcut != null`. To ask for one as a browser does:
  `am start -S -n demo.msg.chat/demo.msg.MainActivity --es pin "Train times"`.
- An app on its way (`apps/Installs`) is an `AppInfo` with `arriving` set and the key
  `install:` and its owner. It is in `AppModel.onHome()`, which is what the pages are made from, and
  not in `all()`: lists of apps, the search and the Hub do not know it. When the app is there the
  layout gives it that place (`Layout.settle`). To try one, the Chat demo app installs as a store
  does, step by step: see the head of `demo.msg.Put`.
- Icons go through `apps/IconStyle` once they are rendered; the colour of an app (`tint`) is taken
  before, from its own icon. `IconStyle.signature` says what the icons were drawn with, and a
  change of it makes them all again. A pack is an app with a list of icons in it
  (`xml/appfilter`), whoever made it: no pack and no other launcher is known by name. The demo
  pack is `./gradlew :demoapp:assemblePackDebug`.
- `AppModel.reload` may be asked twice in a row: what a reading keeps from the one before comes from
  `lastRead`, never from `byKey`, which the main thread sets later.
- A new setting that belongs to the arrangement of the home goes in the lists of
  `settings/Backup` too, or a restored file leaves it out. What tells of the user's messages does
  not go there. A home that is on screen while a file is restored is made again
  (`Backup.generation`).
- The apps a search can be handed to (`search/AppSearch`) are found by asking the system which
  activity of an app takes words, in a fixed order of ways; no app is known by name. The demo
  apps take words in the ways real apps do (`demo.msg.Ask`: Chat as shared and as picked-out
  text, Mail by a search of its own and as shared text) and log what they got: `logcat -s
  demo.msg`. An activity started this way needs `FLAG_ACTIVITY_CLEAR_TOP`, or a second request
  only brings the app's task to the front.
- The page of the most used apps (`apps/Frequent`, and the part of `HomeActivity` under that
  name) is the pager's page 1 while it is on: a `GridPage` of entries that are not in the
  `Layout`, or, with none, an `EmptyState` with the picture `spot_frequent`. The pages of all
  the apps begin at `firstGrid()`, not at a fixed index, and `iconPages()` is every page of
  icons. `DragController` moves an icon of that page within it only (`evaluateFrequent`). No
  words are drawn on the page while it holds an app. To start it over on an emulator:
  `run-as io.github.giannoccarol.mora10 rm shared_prefs/frequent.xml`, then `am force-stop`
  (in this order: the home is started again at once and writes what it has in memory).
- What a page of icons holds changes with the screen (on its side a phone has three rows) and
  with the grid chosen. `apps/Layout.fit` is the one place that brings the pages in line with
  it: it keeps the pages as they were before a smaller grid cut them and gives them back, and
  says in the file what the pages were fitted to. Call it wherever the capacity may have
  changed (it is called when the apps are listed and when the grid is changed), never
  `normalize` alone; mark an arrangement made by the user with `Layout.edited()` (the methods
  that move things do it). To try it: `settings put system accelerometer_rotation 0`, then
  `settings put system user_rotation 1` and back to `0`, reading `files/layout.json` with
  `run-as` at each step.
- The ways to reach a person (`hub/People.Way`) are the lines other apps write in a contact:
  a row of the contacts' data whose kind is not one of Android's own (`vnd.android.cursor.item/vnd.…`)
  and that an activity opens on `ACTION_VIEW`. The search shows them as results of kind `REACH`
  (`search/ContactSource`), which `SearchOverlay.fit` puts on the person's card when one person
  is found. The demo apps keep such lines: `tools/store/scene.sh ways "Luca Moretti"` writes
  them (once a contact), and `logcat -s demo.msg` says what an app was opened with.
- Touches injected on a slow emulator: `input swipe` over less than half the width may reach
  the pager with no speed, and the page goes back, so swipe further or tap the page's mark.
  A drag needs `input motionevent DOWN/MOVE/UP` with a first move of about 30 px (more is taken
  by the pager as a page turn) and a pause on the place the icon should take.
- When the search closes, its field must tell the keyboard it is done (`SearchOverlay.release`):
  after a touch no other view takes the focus, and the keyboard would go on taking the keys typed
  on the home. Try any change to how the search closes with: type, touch outside, type again.
- A swipe up, a swipe down and a double tap on an empty place of a page each run an action of
  `settings/Shortcuts` (`Prefs.gesture`, kept as `gesture_up`, `gesture_down`, `gesture_double`;
  "none" is kept as the word). `HomeRoot.detect` takes a swipe only when the page in front has
  nothing of its own to scroll that way and an action is set: from anywhere on a page (above the
  dock), once the finger has gone 48 units and twice as far up or down as sideways (`sure`,
  `STEEP`). A thumb that turns a page moves in an arc and often sets off more down than to the
  side: judged after twice the touch slop, one such swipe in six pulled the notifications down.
  What is less sure stays open for the pager, and is looked at again as the finger leaves
  (`leaning`, 1.2 times further than sideways, as the pager asks the other way round), so a swipe
  down at a slant still counts. Try both kinds after a change here. A list that
  scrolls (`PageScroll`) leaves a pull down alone while it stands at its top, or the list would
  take it after one touch slop and the home would never see it. When trying a swipe from the
  shell give it a duration (`input swipe x1 y1 x2 y2 900`): a quick one jumps past both
  thresholds in one move and hides who would have taken it first. The swipe that is taken is
  felt (`Haptics.threshold`), and so is the moment a swipe up becomes the peek. `HomeRoot.watchTaps` only watches
  the touches, from `dispatchTouchEvent`, and `HomeActivity.emptyAt` says whether a touch fell on
  no icon, frame, widget or key. To try a double tap: `cmd input tap x y; cmd input tap x y` in
  one shell on Android 16; on Android 11 `input` is too slow, so `monkey -f` with a script of two
  `Tap(x,y,40)` and a `UserWait(90)` between them.
- The swipe up waits for the finger (`HomeRoot`, the part under "the swipe up that is held").
  Once it has surely gone up the root takes the touch (`beginRise`), also from
  over an icon, a frame or a widget, and the page gives under it (`lift`). Let go while it
  still moves, it is the swipe of the settings, whose action now runs as the finger leaves.
  Still for `REST_MS`, or turned to the right, it is the peek (`hold`): the strip of the edge
  drag comes in alone and whole (`shown`), with the home attached to it: Hub, strip and home stand
  side by side and move as one, at their own size, and what does not fit goes off the screen
  (`place`). One number says how far they have gone, `hubReach` out of `hubWay`; a finger or
  `HomeActivity.settleHub` moves it through `placeHub`, which brings the strip in first and the
  Hub behind it. Turned to the right, what the hold has brought in of the strip goes on with the
  Hub (`takeStrip`), so that nothing jumps. The Hub tells the root each time it moves
  (`hubMoved`); whatever is added there has to end in `atRest`, also when the Hub is caught half
  way by another touch, or the home stays aside. The strip has no ground: it is its marks on the
  wallpaper, white with a shadow (`drawPeek`). That only reads because nothing of the home is
  ever under it, so the home's left edge is always at `lead`, in the drag from the edge as in the
  peek, and the system bars' strips end at the Hub's edge (`tintStatusBar`), not at the strip's.
- The peek over other apps (`EdgePeek`) is two windows of `TYPE_APPLICATION_OVERLAY`: the line, and what
  is pulled in, a picture of the home's own Hub (`HomeActivity.pictureOfHub`) with the marks of
  `PeekStrip` before it. `HubActivity` comes up under that picture when it has arrived, and the picture
  fades once the page has been drawn, so nothing is seen to change. The window that is pulled in must not be `FLAG_NOT_TOUCHABLE`: Android 12 and later
  draw such an overlay at 80 %. The line is not over the home, nor over an app without a status bar.
  To try it: `appops set <package> SYSTEM_ALERT_WINDOW allow`, over the clock and not over Android's
  settings, which hide every overlay; also turned, with the launcher killed behind the app, and with
  the permission taken back. `am crash` makes Android forget which app is the home.
- The Hub over an app is `HubActivity`, a see-through page in a task of its own (`taskAffinity=":hub"`), and
  not the home: Android 11 and 16 draw the home below every app, whatever its theme says, so the app could
  not be seen while the Hub leaves. What the Hub needs of the page it is on is in `HubHost`, which the home is too:
  code of `hub/` never names `HomeActivity`. `Bars.over` paints the strips of the system's bars up to the Hub's
  edge, and the shadow on the app. The page ends when it is left for anything that was not opened from it;
  what was opened from it comes back to it with Back. A shortcut on a held letter is the home's, which comes up for
  it (`HomeActivity.run`). To try after touching it: the drag to the left stopped half way, Back, Home with a
  menu open, a chat opened and left, a draft, the screen turned and switched off, the launcher killed.
- How far a gesture has to go is BB10's: a sixth of the way for a page (`Pager.TURN_AT`) and for
  the Hub, counted from where the finger came down; a quick one goes by its direction, and a slow
  one that is on its way back turns nothing. Every speed is asked of a `FingerSpeed`, never of a
  `VelocityTracker`: Android's goes on giving the speed of the last move of a finger that has
  been lying still since.
- What opens something under a finger passes its touches through a `Stray` (frames, the keys of the
  dock), or drops the press after one touch slop by itself (`IconView`): Android takes any touch
  that ends on the view for a press, and a short or slanted swipe opened the app it was made on.
- The rows of a side menu and of the search are lit by one drop, in `DropList`, which has all the
  touches of its rows: a row (`DropList.Row`) draws itself at rest in `onDraw` and what it says in
  the light in `drawLit`, and lights nothing by itself. A row that is bound to something else has to
  say so (`changed`), or a finger that came down on one thing would take another. `MenuRoot.menuCame`
  hands a side menu the finger that is still down from holding the home; an icon keeps its own,
  which carries it. To see it: the home's menu by a held finger that then slides, an icon's menu on
  the square screen down to Uninstall (it scrolls at its ends, and the drop turns red), a search
  with more than a screen of results (the finger scrolls it), and the arrows.
- `HomeActivity.launchIntent` opens what a key at the bottom asks for (the phone, the camera) in the
  frame of the app that takes it. Without an app that Android would open by itself, and for a
  gesture or a letter, it just starts it.
- `Hints` says a line after a gesture that failed twice within a few seconds. `HomeRoot.watchMisses`
  only watches, like `watchTaps`, and `Pager.Listener.onPageKept` tells of a page let go too soon;
  what comes off calls `Hints.right`. To see them again: remove `gesture_hint_shown_0` to `_2` from
  the preferences.
- Where a frame goes and how large it is comes from `FrameSlots`, for the page and for the preview in the
  settings, and `FrameView` tells the preview how large the icon is: a new measure goes there, or the
  small phone (`PhonePreview`, with `GridPreview` and `FramesPreview`) shows something else than the home.
- Frames are put in order by hand in `FramesPage` ("arranging"): while one is held, `order` says
  which place each frame has and the list of children stays as it is; `TaskSource.arrange` keeps
  the order, and `FrameOrder` (plain Java) brings it together with the one the system gives. A
  new list is not bound while `arranging()`.
- A panel that only swallows touches (`setClickable(true)`) is also made focusable by Android, and
  then takes the focus the arrows should give to what is in it: add `setFocusable(false)`.
- `night/` is the bedside clock: one view, shown by an activity (the action `act:bedside`) and by
  a `DreamService`. It learns of a call from the mode of the audio, which asks no permission. To
  try the screen saver: `settings put secure screensaver_components
  io.github.giannoccarol.mora10/.night.BedsideDream`, then `am start -n
  com.android.systemui/.Somnambulator`.
- Home pressed in an app lands on Active Frames, Home pressed on the launcher goes between them
  and the apps, and Android does not say which of the two it was: `HomeActivity.onNewIntent` works
  it out from what came before. `cameBackAt` is let go only by a real touch or key (`used()`):
  `onUserInteraction` is also called by Android itself when the launcher gives way. A launcher
  closed while an app was in front is made again with the Home intent before `onResume`, and
  `startOnFrames` keeps the page until the apps are listed. To try it: open an app, `run-as
  io.github.giannoccarol.mora10 sh -c 'kill -9 <pid>'`, then the home gesture.
- From Android 16 the system keeps the wallpaper at alpha 0 until the animation of the Home key is
  over (not with the home gesture, nor with Back). `Backdrop` lays something of the same colour
  under the home for that time and takes it away at `onEnterAnimationComplete`. The colour is the
  mean of the counts inside `WallpaperColors`, never the main colour: that one is picked for themes,
  and over a black picture with blue lines it is the blue. To see it, record the screen
  (`screenrecord`) over a light wallpaper and go through the frames: over a dark one it hides.
- A page that scrolls holds a `PageScroll`, not a `ScrollView`: a ScrollView touched between its
  things takes every drag up or down after a few pixels, also with nothing to scroll, and the
  swipes of the home were never seen from an empty place of Active Frames or of the widgets.
- A finger that stays down cannot be made with `input swipe`, and `input motionevent` takes
  more than half a second for each event on the emulators: the finger is then still long enough
  for a long press, and every pause is a hold. Use `monkey -f` with a script of pointers, each
  after its wait (down is 0, move 2, up 1; the first number, the same in every line, is the
  touch):

  ```text
  type= raw events
  count= 11
  speed= 1.0
  start data >>
  DispatchPointer(1000,1000,0,360,480,1,1,0,1,1,0,0)
  UserWait(16)
  DispatchPointer(1000,1016,2,360,420,1,1,0,1,1,0,0)
  UserWait(16)
  DispatchPointer(1000,1032,2,360,300,1,1,0,1,1,0,0)
  UserWait(1500)
  DispatchPointer(1000,2532,2,400,300,1,1,0,1,1,0,0)
  UserWait(16)
  DispatchPointer(1000,2548,2,580,300,1,1,0,1,1,0,0)
  UserWait(1500)
  DispatchPointer(1000,4048,1,580,300,1,1,0,1,1,0,0)
  ```

  `adb push` it and run `monkey -f /data/local/tmp/peek.txt 1` (these are places on the square
  screen). With no wait longer than 16 it is a swipe and must open the search. The first long
  wait makes it a hold: the strip, which needs unread messages (`tools/store/scene.sh hub`).
  The Hub starts from where the finger turns, the first move to the right, so the second
  brings it a quarter of the way in, and letting go there sends everything back; further, it
  opens. Run it under `screenrecord` and cut the frames with ffmpeg (`-fps_mode passthrough`)
  to see the order of what moves. On an emulator that is short of processor the waits grow,
  and a swipe may be taken for a hold. Try it also with `settings put global
  animator_duration_scale 0`: the strip and the home must then change place at once, and the
  Hub still follow the finger.
- "Lock the screen" (`ScreenLock`): with the platform's key the launcher holds `DEVICE_POWER`
  and asks the power manager; as an ordinary app it needs `LockService`, an accessibility
  service that asks for no events (`res/xml/lock_service.xml`) and that the user turns on. On
  an emulator: `settings put secure enabled_accessibility_services
  io.github.giannoccarol.mora10/io.github.giannoccarol.mora10.LockService`, then
  `settings put secure accessibility_enabled 1`. Google Play wants the accessibility
  declaration for it (`docs/release/play-console.md`).
- The veil over the wallpaper (`Prefs.wallDim`) starts off where the system is moved with
  gestures (`Bars.gestureNavigation`): there a home gesture made on the home has the system fade
  the home's window for a moment, the veil goes with it, and the wallpaper flashes lighter. To
  see it: `screenrecord` while `input swipe 540 1915 540 1100 180` on the home, and compare the
  brightness of a patch of wallpaper frame by frame.
- The Hub's keys lie over the foot of its list (`HubPanel`): each row of keys is in the column
  with a negative top margin of its own height (`over()`), so it takes no room and the list,
  padded at its foot, passes under it. The keys are `KeyButton.raised()` (a shadow from an
  outline of their shape), and writing is a round primary key larger than the row. Because the
  keys are over the list and not under it, the search for the next view in a direction does
  not join the two: `HubPanel.onShortcut` sends down from the last row to the disc and up from
  a key to the list. While the Hub is open the home takes no focus
  (`HomeActivity.setHubOpen`), and the focus that comes into the Hub goes to its list
  (`HubPanel.onRequestFocusInDescendants`). To see where the focus is on an emulator:
  `dumpsys activity top`, the view whose second group of flags has an `F`.
- A question for the user is a `Sheet` (a panel of the launcher's own), never an `AlertDialog`. One
  opened on the home closes with Home (`Sheet.leave`), and what it changed is applied then.
- A keyboard whose keys feel the finger (the Unihertz Titan phones) does not click through
  accessibility, as 0.7.10 assumed: what the finger does on it reaches the window in front as
  motions of a touchpad that is not the screen (`SOURCE_TOUCHPAD`, through
  `onGenericMotionEvent`). `Touchpad` turns a slide into the arrows of a trackpad and a short
  tap into its click, and every window hands it its motions and its keys (`HomeActivity`,
  `SettingsActivity`, `SetupActivity`, `Sheet`): a new window does the same. An app may not
  inject keys, not even into itself (Android 16 refuses), so the arrows go to the window's own
  `dispatchKeyEvent` and `Touchpad` moves the focus when nobody takes them. To try it on an
  emulator: `input touchpad swipe 200 300 480 300 150` (a step is 130 units when the device
  says nothing of its size), `input touchpad tap 300 300`, and
  `input touchpad motionevent DOWN|MOVE|UP x y` with an `input keyevent` in between for a touch
  that is typing. The wheel of a mouse turns the pager's pages
  (`input mouse scroll 540 900 --axis HSCROLL,1`, on Android 16; Android 11's `input` has no
  `scroll`).
- The page of widgets is arranged as on Android's home (`WidgetCard`, `WidgetFrame`,
  `WidgetsPage`). The card itself watches for the hold, in `dispatchTouchEvent`, over whatever
  the widget holds, and once held it takes the rest of the touch: never take the card out of
  the column while it is in the hand (the column is laid out in the order of the list, not of
  its children), or the touch that carries it ends. To try it: `input swipe x y x y 900` is a
  hold, `input draganddrop x1 y1 x2 y2 2500` a hold and a drag, and
  `input motionevent DOWN|MOVE|UP x y` holds a widget at the edge while the column moves. Keep
  such touches off the dock: the page indicator turns the page.
- A widget of the launcher's own with several things to touch extends `SpotWidget`: `place` works
  out where everything goes and names each thing with `spot`, `paint` only draws. From the spots come
  the touch, the drag along one of them, the arrows with their frame, and what a screen reader finds.
  Nothing is measured in `paint`, and what changes calls `change()`. What a widget holds is one string,
  `item.conf`, which is also what a saved arrangement carries. Try every size the page allows
  (4 or 2 columns, from one row up) on both screens: one row of a tall phone is 86 units high.
  `am start -n demo.msg.chat/demo.msg.Tune --ez two true` is a pair of players for the music one, and
  `cmd battery unplug`, `cmd battery set level 40`, `cmd battery reset` move the battery.
- What opens on a tap must also open on a click that does not come from the glass, as TalkBack
  makes it through accessibility. So a view drawn by hand that handles its
  own touches is still `setClickable(true)` and does its work in `performClick()` (`IconView`,
  `FrameView`), and the `Pager` turns its pages on the accessibility scroll actions. The Chat
  demo app has an accessibility service that clicks and scrolls that way, to try it on an
  emulator:
  `settings put secure enabled_accessibility_services demo.msg.chat/demo.msg.Clicker`, then
  `settings put secure accessibility_enabled 1`, then
  `am broadcast -p demo.msg.chat -a demo.msg.CLICK -e text Clock` (or `-e scroll forward`),
  and `logcat -s demo.msg` says whether the launcher took it. Switch it off again with
  `settings delete secure enabled_accessibility_services`.
- Original code and artwork only. No BlackBerry assets of any kind: icons, wallpapers, sounds,
  logos, fonts.

## Motion and touch feedback

Nothing changes place, appears or leaves without moving, and it all moves the same way.

- There are three times and one curve, in `Motion`, and no numbers written where they are used:
  what opens, arrives or changes place takes `OPEN` (300 ms), what leaves takes `CLOSE` (220),
  what answers a touch takes `TOUCH` (160), all on `CURVE`. Nothing goes past its place and comes
  back: no springs. What passes between two screens is in `res/anim`, with the same times and
  `@interpolator/motion`, which is the same curve: change them together.
- A movement is one block. All that moves with a panel (its place, the veil, what steps aside
  behind it) hangs on one number, a `Motion.Slide`; rows, keys or marks do not set off one after
  the other. A finger takes the number over (`hold`) and lets it go with its own speed (`letGo`,
  `to`), in the same time.
- A view that is drawn by hand follows its state with `Motion.Level` (how far it is pressed, how
  much it is lit) instead of testing `isPressed()` when it draws: `Level.press` for a touch,
  `Level.state` for what stays. An ordinary view takes `Motion.pressable`. A list that changes
  moves its rows from where they were (`Motion.beforeDraw`), all together.
- A panel leaves the way it came, and can be pushed away with the finger.
- The home stands in a `Keyboard`, which keeps its lower edge on the on-screen keyboard while that
  moves: Android makes room for the keyboard in one step and only then slides it in. A field at
  the bottom of the home needs nothing of its own for that. Try it with `settings put secure
  show_ime_with_hard_keyboard 1` on both emulators: the search, and the answer in a conversation.
- On the home nothing is marked with a colour: what is touched gives, and what has the trackpad's
  focus grows. The accent is for the keys and rows
  of panels. Every view that can take the focus calls `setDefaultFocusHighlightEnabled(false)`
  and shows the focus itself.
- What follows a finger follows it from where it is: no state begins with a jump. When the
  finger leaves, what it held goes on from there to its place (`HomeRoot.letGo`), and a touch
  that comes back before it has arrived takes it from where it has got to.
- What the hand feels goes through `Haptics`, and is kept for moments that mean something: a
  thing picked up or set down, a step among several values, a switch, a gesture reaching the
  point where letting go does it, a thing done or refused. A tap that only opens something is
  silent.
- To look at a movement, slow it down: `settings put global animator_duration_scale 5`, record
  with `screenrecord` and go through the frames; then once at 1 and once at 0, where everything
  has to be in its place at once. Put it back with `settings delete global animator_duration_scale`.
- The emulator has no graphics card and no vibrator: it shows that things move in the right order,
  not how smooth they are or how they feel. Say so when reporting.

## The Hub is checked by a script

`tools/hub-check.sh` installs the debug launcher and the two demo apps on the emulator, has them
post one notification of each shape real apps use (a chat, a group with pictures of its senders, a
letter with its account and actions, a missed call, a picture, a notice, things that must be left
out, one that times out, one that its app takes away, one that Android hides) and compares what the Hub then holds with
`tools/hub-check.expected`. Run it on the Android 11 profile and on an Android 16 one after any
change to how notifications are read or kept (`hub/Notes.java`, `HubStore.java`, `HubDb.java`):

```bash
./gradlew :app:assembleDebug :demoapp:assembleChatDebug :demoapp:assembleMailDebug
tools/hub-check.sh                                   # square Android 11 profile
MORA_AVD=moraplaysq MORA_PORT=5684 tools/hub-check.sh
tools/hub-check.sh phone                             # with the call log and the text messages
```

`phone` allows the launcher to read the call log and the text messages (the debug build can; the
Google Play one cannot), sends a text message and a missed call from the emulator's console, and
wants one row for each, read from the phone's records, no second row from the notification of the
phone or messaging app, and the other rows unchanged. Run it after a change to `hub/Sources.java`,
`CallSource.java`, `SmsSource.java` or to what `HubStore` does with rows whose `source` is not a
notification. Those rows are not in the Hub's database: what the Hub knows of them is in the
`hub_sources` preferences.

A plain notification with words, a tag and a time of its own, for piles and for a notification
posted twice: `am broadcast -n demo.msg.mail/demo.msg.Shapes -a demo.msg.SHAPE -e shape note -e
tag n1 -e title "Anna replied" -e text "See you at eight" [--el at <millis>]`; `-e shape gone -e
what n1` takes it away as its app would.

From Android 15 a launcher gets a message that may carry a code with its words, its sender and its
title taken away. `hub/Hidden.java` tells such a message by the words Android puts there. The
emulator's image does not look for codes, so nothing is ever hidden on it: the shape `hidden` is
made by the demo app in the same form, and only from Android 15 (before, the words do not exist).

A new shape goes in `demoapp/src/main/java/demo/msg/Shapes.java` and in the script; `tools/hub-check.sh
write` then writes the expected file again, to be read before it is committed. The Hub is read with
`dumpsys activity service` on its listener, which prints rows with their text only in a debug build.

The database has a version (`HubDb`): a change to its tables is a new step in `onUpgrade`, never a
drop. Try it by installing the new build over the last release with a Hub that has entries in it.

How the Hub gets on with real apps (WhatsApp, Telegram, Gmail) cannot be seen on an emulator: the
Diagnostics page under the Hub's settings says, app by app and without any message text, what the
Hub understood.

## The search's sums, measures and dates are checked on the computer

`search/Calc.java`, `Units.java` and `When.java`, the Hub's rules by words (`hub/WordRule.java`) and
what it makes of the dates apps give (`hub/Times.java`) are plain Java on purpose, with no Android class in them: `tools/search-check.sh` compiles them with `javac` and runs a table of cases
(`tools/search-check/Checks.java`) in a second, without a phone. Add a case there for every form of
question taught to them, in both languages, and for what must *not* be taken for a sum or a date
(a phone number, "timer 5", a name).

## Build

```bash
./gradlew :app:assembleDebug :app:assemblePreview
```

`debug` is the full launcher; `preview` is the same without the notification listener, for phones
where Play Protect refuses a sideloaded app that reads notifications. `Android.bp` builds the
privileged variant inside a ROM tree (see `docs/rom-integration.md`).

## Google Play

The Gradle `release` build is the Google Play app: target SDK 36, no `QUERY_ALL_PACKAGES` and none
of the ROM-only permissions (`app/src/release/AndroidManifest.xml`), signed with the upload key in
`keystore.properties`. `docs/release/` has the listing, the Play Console answers, the release
notes and how the screenshots are made; the privacy policy is `docs/privacy.md`, published by
GitHub Pages. Raise `versionCode` for every upload (major * 1000000 + minor * 10000 + patch * 100).

The version is written twice: `versionCode` and `versionName` in `app/build.gradle`, and the same
two values in `aaptflags` of `Android.bp`, which the ROM build reads. Change them together.

The same Java sources build the ROM app with `Android.bp`, against the **Android 11 SDK**. Gradle
compiles against SDK 36 and does not notice an API that Android 11 lacks, so after touching the
code check it the way the ROM will:

```bash
javac -nowarn --release 8 -d /tmp/mora-api30 \
  -cp ~/Android/Sdk/platforms/android-30/android.jar:app/build/intermediates/compile_and_runtime_r_class_jar/debug/processDebugResources/R.jar \
  $(find hiddenapi/src/main/java app/src/main/java -name "*.java")
```

Newer APIs are reached by reflection (see `hub/Replies.java`), and manifest attributes that the
Android 11 SDK does not know go in the Gradle-only manifests under `app/src/{debug,release,preview}/`.

Android 15 and later lay the window out under the system bars and leave the keyboard to the app:
`Bars` wraps the home and the settings so they look as on Android 11. Check the bar strips, the
search above the on-screen keyboard and Back on the Android 16 emulator (`moraplay`, see
`docs/release/README.md`) as well as on the square Android 11 one.

A home that hides its status bar (`Prefs.HIDE_STATUS_BAR`, `Bars.hidesStatus()`) is wrapped by
`Bars` on every version, Android 11 included, and leaves no room for the bar whether it shows or
not: the bar comes back over the home each time an app opens or the system puts something in
front, and the home must not move. A `Sheet` opened from that home hides the bar too. Try a
change there with the switch on and off, and with a cutout turned on in the developer options.

## Commits

- Messages in English, saying what changed and why.
- No credits and no tool or assistant attribution in commit messages; credits for reused work go
  in the README.
