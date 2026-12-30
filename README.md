<p align="center">
  <img src="docs/icon.svg" width="132" alt="Mora 10 Launcher icon: a berry made of keyboard keys with two leaves and the number ten">
</p>

<h1 align="center">Mora 10 Launcher</h1>

<p align="center">
  An unofficial home screen for Android in the style of BlackBerry 10.<br>
  Active Frames, the Hub with peek and direct replies, type-to-search, and a keyboard you can live on.
</p>

<p align="center">
  <img alt="Licence: Apache 2.0" src="https://img.shields.io/badge/licence-Apache%202.0-0C9FE0">
  <img alt="Android 11 and later" src="https://img.shields.io/badge/Android-11%2B%20(API%2030)-2A2F3D">
  <img alt="APK about 1 MB" src="https://img.shields.io/badge/APK-about%201%20MB-2A2F3D">
  <img alt="No Google services needed" src="https://img.shields.io/badge/Google%20services-not%20needed-2A2F3D">
</p>

<p align="center">
  <img src="docs/screenshots/home.png" width="270" alt="Home with pages of apps and a folder">
  <img src="docs/screenshots/frames.png" width="270" alt="Open apps as Active Frames">
  <img src="docs/screenshots/hub.png" width="270" alt="The Hub">
</p>

Mora 10 Launcher is written for the BlackBerry Classic (Q20) running Android 11, with its square
720×720 screen, physical keyboard and trackpad. It scales to other screens, runs as an ordinary
app, and does more when a ROM ships it as a system app.

> **Not affiliated with BlackBerry.** This is an independent, non-commercial project. It is not
> made, endorsed or supported by BlackBerry Limited. "BlackBerry" and "BlackBerry 10" are
> trademarks of BlackBerry Limited and are used here only to describe what the launcher is
> modelled on. All code, icons and the bundled wallpaper are original work; no BlackBerry asset
> (icon, wallpaper, sound, logo or typeface) is included.

## Contents

- [What it does](#what-it-does)
- [Keyboard and trackpad](#keyboard-and-trackpad)
- [Two modes](#two-modes)
- [Status](#status)
- [Build and try](#build-and-try)
- [In a ROM](#in-a-rom)
- [Source layout](#source-layout)
- [Credits](#credits)
- [Licence](#licence)

## What it does

### Home

From left to right: the Hub, the Active Frames, the page of the apps you use most, the pages of
all the apps and, when it is turned on and holds something, the page of widgets.

- **The apps you use most**, on the page the home opens on. It fills by itself: an app gains a
  point each time you open it, and a point is worth half as much two hundred openings later, so
  the page follows what you use these days. It does not shuffle: an app goes before another only
  when it is clearly ahead. Hold an icon to arrange the page: drag an icon and it is pinned where
  you put it, touch one to pin it or let it go, and the minus at its corner takes it off for
  good. Any app can be pinned there from its menu or from the list in the settings. A new page
  starts from what the phone already knows of its use, or empty, with a key to choose the apps.
  It can be turned off (Settings, Home), and the home is then the pages of all the apps, as on
  BlackBerry 10.
- **Pages of apps**: five columns and as many rows as the screen fits (three on the Classic).
  Columns and rows are settings.
- **Folders**: drop one icon on another. The name is edited in place, and the apps inside are put
  in order as on a page.
- **Work profile**: the apps of a work profile are on the home and in the search, each with a
  small case on its icon, beside your own copy of the same app. Each has its own frame and its
  own unread count. While the profile is paused they are grey, and opening one offers to turn
  the profile on.
- **Shortcuts from other apps**: "Add to Home screen" in a browser, a web app made with Hermit,
  anything that asks the home to keep a shortcut. It gets a place after the apps, with the small
  icon of the app it came from at its corner, and is moved, put in folders and found by the
  search like an app. Its menu takes it off the home.
- **Moving icons**: hold an icon and drag; hold it at the screen edge to carry it to another page.
- **Pages that stay whole**: with the phone on its side, or with fewer rows chosen, a page gives
  what does not fit to the next; back to the larger grid the pages are as they were.
- **Bottom row**, drawn straight on the wallpaper: a shortcut in each corner and the page
  indicator between them. The corners are the phone and the camera out of the box; hold one to
  make it any app, action or number. Pressed, its icon leaves the corner and flies into the Active
  Frame of the app, as an icon of the pages does.
- **A page indicator that is alive.** The marks swell while pages move. Lay a finger on them and
  they work as a lens: the mark under the finger grows, rises above it and shows its number, its
  neighbours make room, and sliding along the row flicks through the pages. Hold the finger still
  and the search comes up in their place.
- **An icon's menu**, by holding the icon and letting go where it is, or with the Menu key: what
  the app offers from its icon (a new chat, a new tab, up to four), then its details, where it
  stands and whether it is hidden. Holding the icon and moving it carries it, as before.
- **Menus that follow the finger.** In the side menus and in the results of the search a drop of the
  accent colour runs under the finger from row to row, with a light tap at each one, and what it is
  on is taken as the finger leaves; beside the menu it takes nothing. On what deletes it turns red.
  Hold an empty place of the home and slide without lifting: the menu that comes in goes on from
  there. The trackpad and the arrows move the same drop.
- **Unread counts** on icons, taken from the Hub.
- **Apps on their way.** An app that is being installed has its place on the pages at once, faint,
  with a bar that fills as it arrives; it can be moved and put in a folder meanwhile, and stays
  where it was put. The bar shows on the icon of an app being updated too.
- **The look of the icons** (Settings, Home, Icon style): as the apps make them; themed, in two
  tones of one colour, from the shape the app gives for that or, without one, from the icon
  itself, and in the wallpaper's colours on Android 12 and later; or an icon pack installed as an
  app, with its own drawing for the apps it knows and its frame for the others.
- **Another icon for one app** (hold it, Change icon): from any installed pack, with the icons that
  suit the app first and a search by name; a picture of yours; or the app's own while the others
  follow a pack. The home, the folders, the Hub, the search and Active Frames show the same one.
- **Your colour** (Settings, Hub, Colour): a berry whose drupelets are eighteen colours, picked by
  running a finger over them. It ripens along a strip, from white through the full colour to black,
  and can be made of the colours of your wallpaper. The launcher's own wallpaper follows. The unread
  counts have that colour too, or one of their own (Settings, Home, Colour of the counts).
- **Save and restore** (Settings, Home): the pages, the folders, the pinned apps, the widgets, the
  accounts of the Hub and the settings go into a file kept where you choose, and come back from
  it on this phone or on another. An app that is not there yet goes to its place, in its folder,
  when it is installed. The file holds no messages.
- **The whole screen**: the status bar can be hidden on the home (Settings, Home, Screen), for
  the room it takes on a small screen. A swipe down still opens the notifications, and the bar
  is back as soon as an app is in front.
- **Gestures of your choice**: a swipe up, a swipe down and a double tap on an empty place of a
  page each do what you pick (Settings, Home, Apps and gestures): any app, a number, the search,
  the Hub, the notifications, the quick settings, locking the screen and the other actions the
  keys can have. Out of the box a swipe up opens the search, a swipe down the notifications,
  and a double tap does nothing. A swipe starts anywhere on a page, need not be straight, and is
  felt as a light tick when it is taken. A swipe up that is held instead of let go is the peek
  (see the Hub).
- **Locking the screen** from a gesture, a key or a corner. In a ROM the launcher does it by
  itself. As an ordinary app Android gives it one way only, an accessibility service, so the
  launcher has one that does nothing else: it asks for no events and cannot read the screen.
  It is off until you turn it on in Android's settings, and the launcher says so when you choose
  the action. On an APK installed by hand Android 13 and later may first ask you to allow
  restricted settings for the app (App info, the three dots).
- **A word when a gesture fails.** A page let go too soon, a swipe that goes neither up nor
  sideways, one that starts on the keys at the bottom: the second time in a row a line above the
  page marks says what to do differently, as BB10 did. Each is shown three times at most, and a
  setting turns them off.
- **A bedside clock**: the time, large and grey on black, with the day, the next alarm and the
  charge, on a screen that stays on at its darkest. A touch, a key or an incoming call ends it. It
  can be put on a gesture, a key or a corner, is found by the search ("bedside"), and can be
  Android's screen saver, which comes by itself while charging.
- **Folders** are made by dropping an icon on another; a folder dropped on another folder asks
  whether to make them one. Inside, an icon is held and carried to its place, or picked up with
  "Move" in its menu and moved with the trackpad; carried out of the folder it goes back to the page.
- **Your own grid**: icon size from 70 % to 150 % (as far as the grid leaves room), names under
  the icons on or off, and apps hidden from the home, from an icon's menu or from the settings,
  with a switch that keeps them out of the search as well.

<p align="center">
  <img src="docs/screenshots/indicator.png" width="640" alt="The page indicator under a finger, and turned into a search field">
</p>
<p align="center"><sub>The page indicator under a sliding finger, and after a held one.</sub></p>

### Active Frames

Open apps as large tiles with the corners of a key, newest first, up to eight, each with its icon
and name in the strip under it, which takes the colours of the launcher's panels. Where Android
gives no picture of the app the tile shows its icon and, under it, the newest unread message of
that app: who wrote on one line, what they wrote on the next. Two in a row, four fill a page and the others are reached by scrolling; three in a row
(a setting, and what a wide screen gets by itself), all of them stay on one page, the seventh and
the eighth by halving the last places: eight frames are four whole ones and four half ones, as on
BB10's wide square phone. On a tall screen the tiles are as large as BB10 made them, a little
higher than they are wide; on a square one they are lower, so that two whole rows fit. A setting
chooses BB10's size on a square screen too, where the second row then goes on below the edge, two
whole rows anywhere, or three rows of smaller frames, six on a screen with two in a row. "Size and
look" (Settings, Active Frames) has all of this in one panel, with the size of the icon in the frame
and how much of the wallpaper is seen through it, beside a small phone that shows each choice as it
is made. A tap resumes the app, the cross closes it. Going home from an app lands on its frame, and opening one is the same journey
backwards: the home moves to Active Frames, the app takes the first frame and grows out of it to
fill the screen (a setting turns this off). Home pressed on Active Frames goes to the apps, and
from there back; a setting makes it go to Active Frames every time.

Hold a frame and move it to **put it in another place**: the others make room, and the order stays
until an app is used again, which brings its frame to the front as always. With the trackpad it is
Menu, Move, then the arrows.

Hold a frame and let it go to **pin** its app. Up to four pinned apps keep their place before the others, in
the order they were pinned or were given by hand, whether they are open or not: the limit of eight open apps never
closes them, and closing one only empties its frame, which is still there to open it from.

<p align="center">
  <img src="docs/screenshots/minimise.gif" width="300" alt="An app window shrinking into its Active Frame">
</p>
<p align="center"><sub>An app shrinking into its frame (system mode, recorded on the Android 11 emulator).</sub></p>

### Hub

<p align="center">
  <img src="docs/screenshots/hub-conversation.png" width="270" alt="A conversation with a reply field">
  <img src="docs/screenshots/hub-accounts.png" width="270" alt="Hub accounts">
  <img src="docs/screenshots/peek.png" width="270" alt="Peeking at the Hub while dragging">
</p>

- **One list** for every message and notification, grouped by day. Entries stay after they leave
  the status bar, with read and unread state, the picture of who wrote and the pictures they sent.
- **Accounts** narrow the list: all, priority, unread, flagged, later, notifications, text
  messages, calls, and one account for each messaging, mail or social app that has written to the
  Hub (one for each mailbox, when a mail app says which). Each app has rules of its own: how its
  entries show, muted, priority, a colour drawn beside its entries, and where it is seen (in the
  Hub, by itself, or both). An account held in the panel shows its rules; held and dragged, it
  takes another place.
- **Only the apps you want.** "Apps in the Hub", among its settings and in its own menu, lists every
  app with a switch: what is turned off is kept out of the Hub, and is back with its messages when it
  is turned on again.
- **As many rows as you like.** The rows are as high as the screen suggests, or lower, down to those
  of BB10, so that more of them fit (Settings, Hub, Height of the rows).
- **Priority by words.** A rule with words, with names, or with both, for one app or for all: a
  message that has them goes under Priority as it arrives.
- **Sorting through it.** Hold a row for its menu (Flag, Later, Delete, and the app's own first
  action), or touch Tidy up at the top right for two keys on every row, Flag and Delete unless
  you choose others; a delete can be undone. Hold the name of a day to mark as read, or to
  delete, that day or all that came before it. Rows can be picked and dealt with together. As on BB10 a drag to the left sends the
  Hub away from anywhere on the list and one to the right opens the accounts. A row can instead
  be dragged to the left for its actions (Settings, Hub, Gestures; off at first): the Hub then
  goes away only from its edges, which is why it is not the way it comes. A pinch narrows the list to the unread, as
  on BB10. Flagged entries are kept; an entry put off comes back unread at its time. Three or more
  plain notifications of an app on one day share a row.
- **Reply without leaving.** Opening an entry shows the conversation so far, with pictures, links
  that can be touched and a key that copies a code when a message carries one; the notification's
  own actions; and a field to answer, with the answers the app and Android suggest and your own
  quick replies above it, drawn as bubbles of yours not sent yet: a touch sends one as it is, a
  held one puts it in the field to be added to. Marking the entry as read, where the app offers
  it, is a key in the header. What is typed and not sent is kept as a draft. The app itself sends the
  reply, through the reply action it attaches to its notifications.
- **To the message, in its app.** Hold a message: the first entry of its menu opens the app where
  that notification led, also when the notification is gone. Apps give one link to a notification,
  so a chat opens as a whole, not at that message. What Android 15 and later hide from a launcher
  (messages that carry a code) stands in the conversation as received, in fainter words: a touch
  opens it in the app.
- **People.** With contacts allowed, entries carry the contact's picture and favourites count as
  priority senders. The name at the top of an entry opens the person's card: call, text, mail,
  their chat and their call in the apps that keep one in the contact, their conversations in
  every app. Compose starts from who: people who wrote lately, the
  conversations apps publish, contacts.
- **Agenda.** Pulling the list down at its top brings the day's and tomorrow's appointments and
  the next alarm over it, as the calendar did on BB10. An appointment says in how long it begins,
  and the strip beside it how sure it is: whole, in pieces when it is tentative, an outline when
  it leaves the time free.
- **The keys at the foot** lie over the list, with no band behind them: the rows pass under
  them and show between one key and the next. Writing, the main action, is a disc among the
  keys that stands above them, as the main action did on BB10's bar.
- **Search** looks through every message kept, and opens the entry at the one found. Three keys
  narrow it: who wrote or what it says, only entries with pictures, how far back. The last
  searches are under the field.
- **The phone's own calls and text messages** (not in the Google Play build, whose rules keep
  the call log and text messages from a launcher). Once allowed in the Hub's settings, calls come
  from the call log, one row for each number with every call behind it and keys to call back and
  to write; text messages come from the phone, one row for each conversation with its whole
  history, and an answer written in the Hub goes out as a text message. Nothing of them is copied
  into the Hub: it reads them again when they change.
- **Peek.** Dragging the Hub in from the left edge first shows a strip of unread counts running
  ahead of its edge: the accounts' marks and their counts on the wallpaper, with no ground of
  their own. Hub, strip and home stand side by side and move as one. Let go to stay on the home,
  keep going and the Hub opens.
  The same strip comes with BB10's own gesture, from any page of the home: swipe up and keep the
  finger down. The page steps back under the finger as far as it goes, and once the finger
  rests the strip comes in at the left and moves the home over by its own width. Bend to the right without lifting and the Hub follows the finger in as a drawer;
  back to the left it goes away again. Let go with it more than a sixth of the way in and it
  opens, before that everything goes back where it was. A swipe up that is let go while the
  finger still moves stays the swipe of the settings.
- **Peek from other apps** (Settings, Hub, Gestures; off at first). A short line stays at the left edge
  of the screen while an app is in front. Pulled in, it brings the same strip and the Hub behind it over
  the app; let go early and they are gone, further in and the Hub is open. The app stays under it: drag
  the Hub off to the left, or press Back, and you are where you were. Android asks to let the
  launcher display over other apps, which is what draws the line. It is not there while an app has the
  whole screen, such as a film.
- **Tidy up.** The key at the top right puts a remove mark on every row, for clearing the list
  quickly; it is off the rest of the time.
- **Nothing gets stuck.** The account list, an open conversation, the agenda and the side menus
  are pushed away with a swipe, as well as with Back. With actions on rows, the Hub itself goes
  away from the right edge, from the foot of the list where its keys lie, or with Back; the
  gesture on rows can be turned off.

### Search

<p align="center">
  <img src="docs/screenshots/search-action.png" width="270" alt="Search from the keyboard: the bar at the bottom, results in floating cards">
  <img src="docs/screenshots/search-phone.png" width="200" alt="Search on a phone, above the on-screen keyboard">
  <img src="docs/screenshots/folder.png" width="270" alt="An open folder">
</p>

Typing on the home starts a search over apps and the shortcuts they publish, contacts, every
message the Hub keeps, appointments, the system's settings and the launcher's own. On a phone
without a keyboard, hold a finger on the page indicator. Either way the marks of the indicator
turn into the search bar, which stays at the bottom, above the on-screen keyboard when there is
one. Nothing is drawn behind the search: the home stays in view, and what is found floats over it
in one card, with the best match lowest, right above the bar, and on it the key that Enter
presses. Each kind of result is named at the end of its topmost row.

- **The best answer first.** A name that begins with what was typed comes before one that only
  holds it; one slip of the finger is forgiven ("calndar"). What you usually choose for those
  letters moves ahead: the search remembers it on the phone, and forgets it when told to.
- **Before you type** it shows the apps you open most from the search and your last searches.
- **Narrow it** with the key at the start of the bar (apps, people, messages, settings, web) or
  with Tab.
- **Reach a person.** A contact found brings the ways to reach them: a call, their chat in each
  app that keeps one in the contact (the lines the contacts app shows under the numbers), a text
  message, a mail. The one you choose is first the next time you type those letters, and Enter
  opens it. The launcher knows no messaging app by name: it takes the lines apps write in the
  contacts and opens them as the contacts app does.
- **More than open.** Hold a result, or press Menu, for what else it can do: call or text a
  contact, an app's info. Shift+Enter does the first of them.
- **Answers worked out on the phone**, with no network: sums and percentages (`80 + 15%`),
  measures (`12 km in mi`, `70 f in c`), days to a date (`days until 25 dec`), the time elsewhere
  (`time in tokyo`). Enter copies the answer.
- **Hand it to an app.** Choose the apps that should take a search (Settings, Home, Search in
  apps): an assistant, a dictionary, a shop. Each gets a line next to the web search, before it if
  you like, and its name typed first goes straight there. The words reach the app the way it
  takes them from any other app: as a search, or as text shared with it.
- **`?`** (or `help`) lists everything the search can do, with an example of each to type.

Some lines are things to do:

| Type | Does |
|---|---|
| `call anna` or a phone number | calls, or opens the dialler |
| `text marco running late` | new message to Marco with that text |
| `reply anna on my way` | answers Anna's conversation through the Hub |
| `email giulia` | new mail |
| `event dinner tomorrow 20:00` | new appointment, with its day and hour |
| `timer 5` · `alarm 7:30` | sets them |
| `map trieste` · `note buy milk` · `play miles davis` | map, note, music in your player |
| `translate …` · `define …` · `share …` · `copy …` | what they say, with the words |
| `torch` · `volume` · `internet` | the light, and the system's panels |
| `w rome` · `yt …` · `maps …` · `play …` · `gh …` | a keyword sends the words to a site; add your own |
| `gemini how tall is everest` | the name of an app you chose for the search: the words go to it |
| `web …`, or anything else | the web search you chose in the settings |

The Italian verbs work too: `chiama`, `scrivi`, `rispondi`, `evento`, `sveglia`, `mappa`, `nota`,
`suona`, `traduci`, `copia`, `torcia`, `cerca`. The launcher has no network permission: a web
search or a keyword opens an address in your browser, and an app chosen for the search is
started with the words.

### Widgets

<p align="center">
  <img src="docs/screenshots/widgets.png" width="270" alt="The page of widgets: the day on a berry, the song that is playing, the things to do">
  <img src="docs/screenshots/widgets-more.png" width="270" alt="More of the launcher's own widgets: the battery hour by hour, the clock, the stopwatch">
</p>

A page of widgets stands at the far right, after the last page of apps. It is off at first: turn
it on in Launcher settings → Home → Widgets and it is there at once, empty, with a picture and a
key that puts the first widget on it (the home's menu and `add widget` in the search do the
same). Turned off again, it keeps its widgets. It scrolls; a widget takes half the width or all
of it, and as many rows as you give it.

It is arranged as on Android's own home. Hold a widget and it lifts and follows the finger: the
others make room where it passes, and a place that takes it off the page comes down from the top.
Let go, it stands in an outline with round handles on its edges: pull them to make it half the
page wide or all of it, and to give it more rows or fewer. Two keys in its corner open what it
can be set to and take it off; a widget taken off can be put back for a few seconds. A touch
anywhere else ends it. A hold on the empty part of the page brings the home's menu.

- **The launcher's own**, drawn like the rest of it. Four of them count in the grains of a berry:
  - **Day**: the hours from six in the morning to midnight are the eighteen drupelets of the
    launcher's berry. Those gone by are full, the present one fills as its minutes pass, those with
    an appointment stand out, and a touch on one says what is in it. Beside it the time, the date,
    the next alarm, a second city and what comes next; `+` makes an appointment, at the hour you
    touched.
  - **Music**: song, cover and keys of whichever player is on. Drag along the grains to move in the
    song. The large one also says where the sound comes out, goes from one player to the other, and
    has the favourite and what is up next, for the players that offer them.
  - **Energy**: the battery hour by hour, from yesterday to what is expected for tonight, and until
    when it lasts; its temperature, what it is giving or taking, the free storage and memory. Android
    keeps no such history for an app: it starts when you put the widget on the page.
  - **To do**: things to tick off. Write "call Anna 18:00" and the hour goes in its place; what comes
    every day shows its last seven. The mark ticks, the words open it, the title opens the whole
    list. It keeps a list and does not ring: for that there are the alarms.
  - And **Clock** (figures, hours over minutes, hands or the day first; the date, the next alarm, a
    second city), **Agenda** (your next appointments), **People** (your favourite contacts: a touch
    opens the person's card), **Quick actions** (the torch, and whatever apps and launcher actions
    you put there), **Search** (the search as a field to touch), **Note** (a few words to keep in
    sight), **Countdown** (the days left to a day: type "holiday 14 august"), **Stopwatch**.

  With a trackpad, Enter goes into a widget, the arrows go from one of its things to the next and
  Back comes out. They work only while the page is in sight, but for Energy, which writes down the
  battery once an hour while it is on the page.
- **Other apps' widgets** live on the same page, in the same frames. The first time, Android asks
  whether the launcher may hold widgets; a ROM that ships the launcher grants that beforehand.

### Look

<p align="center">
  <img src="docs/screenshots/menu.png" width="270" alt="A side menu">
  <img src="docs/screenshots/hub-light.png" width="270" alt="The Hub in the light theme">
  <img src="docs/screenshots/settings.png" width="270" alt="Launcher settings">
</p>

The way BB10 works, drawn for today. Everything that opens over the home (menus, the Hub,
conversations, search, settings) shares one look that comes from the icon: panels float clear of
the screen edges with wide corners, things to press are shaped like the keys of the berry, and one
accent marks what is new or primary, the counts on the home's icons and frames too: a blue a
little deeper than that of the leaves with white on it, or the colour you choose, whose shades for
words and quiet grounds are worked out so that they can be read. Corners come in three sizes (small
things, keys, panels), with the circle and, for the search bar and the switches, the pill beside
them. Light or dark follows the system
theme, or can be fixed in the settings. Everything is written in the phone's own font, the one a
theme or a font pack gives the rest of Android; the launcher's own, Source Sans 3, is a choice in
the settings.

Nothing jumps, and nothing bounces. Everything moves as one block, with the same curve and three
times: 300 ms for what opens or changes place, 220 for what leaves, 160 for what answers a touch
(`Motion`). Icons and keys give under the finger; a dragged icon is lifted, carried and lands in
its place; a folder opens out of its icon and goes back into it; the icon of an app that is opened
flies into its frame; rows of the Hub slide to make room for what arrives; the search and the
answer in a conversation ride on the on-screen keyboard. What a finger lets go of goes on at the
finger's own speed. The hand is told what matters and nothing else (`Haptics`): a thing
picked up or set down, a step, a switch, the point where letting go sends a panel away.

## Keyboard and trackpad

Everything can be reached with the D-pad focus; Enter (the trackpad click) opens.

A keyboard whose keys feel the finger (the Unihertz Titan phones) works as the trackpad does: a
slide on the keys moves the focus from icon to icon and turns the pages at the edges, a short tap
opens what has the focus. A touch during which a key is pressed is typing, and moves nothing.
The wheel of a mouse turns the pages. Tried on emulators with touchpad motions sent from the
shell, not yet on a Titan. The icons and the pages also answer Android's accessibility actions,
as TalkBack uses them.

| Where | Keys |
|---|---|
| Home | type: search · hold a letter: that letter's shortcut · Space / Shift+Space: next / previous page · Menu: menu for the focused icon |
| Moving icons | Menu → Move, then the arrows move the icon and Enter drops it |
| Active Frames | Enter: resume · Del: close · Menu: pin, move, app info · while moving, arrows: another place, Enter or Back: done |
| Widgets | Menu, or Enter held: arrange the widget · arrows: move it · Shift+arrows: its width and rows · Del: take it off · Enter or Back: done |
| Hub | T top · B bottom · N next · P previous · U next unread · R reply · C compose · S search · A accounts · M read/unread · W flag · L later · X pick · Shift+N/P: pick while moving · Del delete · Menu: actions · Up from the first row: agenda · a letter held: its shortcut, as on the home |
| Conversation | Enter: send · Shift+Enter: new line · Menu: actions |
| Search | Enter: the first result · Shift+Enter: the other thing it can do · Tab: next kind of result · Menu: more to do with it · Up: the results |

Every letter can be bound to an app, a launcher action or a number to dial. The defaults: M Hub,
S search, F frames, P phone, T text messages, C compose, A contacts, B browser, L calendar,
U calculator, R clock, O settings. "Typing on the home" can be switched from search to shortcuts,
as on the BB10 keyboard phones.

## Two modes

Android does not let an ordinary app see or control other apps' windows. The same APK therefore
works in two ways and decides by the permissions it actually holds.

| | Installed as a normal app | Built into a ROM (platform-signed system app) |
|---|---|---|
| Active Frames list | apps opened from the launcher, plus recently used apps once "usage access" is granted | the system's real list of open apps |
| Frame picture | the app's icon on a colour taken from it, and its newest Hub line | the app's last screenshot |
| Closing a frame | forgets it and stops the app's background processes | closes the task |
| Animations | system scale-up from the icon or frame; the frame settles into place on return | the app's own window shrinks into its frame and grows out of it |
| Hub, search, keyboard | the same | the same |

<p align="center">
  <img src="docs/screenshots/frames-unprivileged.png" width="270" alt="Active Frames as a normal app: icons instead of screenshots">
</p>
<p align="center"><sub>Active Frames when installed as a normal app.</sub></p>

## Status

Versions 0.4.0 to 0.7.0 grew the Hub (sorting, richer messages, people, accounts and their rules,
the agenda, and outside Google Play the phone's own calls and text messages), rebuilt the search
(order by use, answers worked out on the phone, more to find and to do) and added the page of
widgets with eleven of the launcher's own. They were built and checked on the Android 11 and
Android 16 emulators, on a square and on a tall screen, with test apps that post notifications of
the shapes real apps use; **none of them has been on a phone or in a ROM yet.**
What was checked and what was not is in the notes of each:
[0.4.0](docs/release/release-0.4.0.md), [0.5.0](docs/release/release-0.5.0.md),
[0.6.0](docs/release/release-0.6.0.md), [0.7.0](docs/release/release-0.7.0.md).

Version 0.7.1 moves the page of widgets to the far right and leaves it off until it is turned on,
writes everything in the phone's font, and teaches the guide to show how the search opens on a
phone without a keyboard: [0.7.1](docs/release/release-0.7.1.md). It was checked the same way and
has not been on a phone either. It is the first of them on Google Play: sent to the closed test
on 19 December 2026.

Version 0.7.2 adds the apps of a work profile and pinned apps in Active Frames, both asked for
by the first people who tried it: [0.7.2](docs/release/release-0.7.2.md). Checked on the
emulators with a work profile made for the purpose, not on a phone; sent to the closed test on
Google Play the same day.

Version 0.7.3 lets the home hide the status bar, asked for by one of them for phones with a
small screen: [0.7.3](docs/release/release-0.7.3.md). Checked on the emulators, not on a phone;
sent to the closed test on Google Play the same day.

Version 0.7.4 takes the shortcuts that browsers and other apps ask the home to keep, and redraws
the strip of the peek in the Hub's colour: [0.7.4](docs/release/release-0.7.4.md). Checked on
the emulators with a demo app that asks for a shortcut as a browser does, not with Chrome and
not on a phone; sent to the closed test on Google Play the same day.

Version 0.7.5 hands a search to the apps you choose (an assistant, for one), can open the search
on a swipe down, and mends two things in the Hub and one in the search that a tester's report
led to: [0.7.5](docs/release/release-0.7.5.md). Checked on the emulators with demo apps that
take words as real ones do, not with ChatGPT or Gemini and not on a phone; sent to the closed
test on Google Play the day after.

Version 0.7.6 puts a page of the most used apps before the pages of all of them, as a reader of
the Reddit thread asked: [0.7.6](docs/release/release-0.7.6.md). Checked on the emulators, not
on a phone and not over weeks of use; sent to the closed test on Google Play the same day.

Version 0.7.7 lists, under a contact found by the search, the ways to reach them, the chats in
other apps among them, as a tester asked: [0.7.7](docs/release/release-0.7.7.md). Checked on the
emulators with demo apps that keep lines in a contact as messaging apps do, not with a real one
and not on a phone; sent to the closed test on Google Play the same day.

Version 0.7.8 mends the pages of apps that stayed with three rows of icons on a tall phone after
it had been held on its side: [0.7.8](docs/release/release-0.7.8.md). Checked on the emulators,
not on the phone it was seen on; sent to the closed test on Google Play the same day.

Version 0.7.9 gives a swipe up, a swipe down and a double tap on the home an action of your
choice, locking the screen among them, stops the wallpaper flashing lighter when the system's
home gesture is made on the home, and lays the Hub's keys over its list with writing in a disc:
[0.7.9](docs/release/release-0.7.9.md). Checked on the emulators, not on a phone; on GitHub,
never sent to Google Play as such.

Version 0.7.10 is 0.7.9 for Google Play, with two things asked by a tester on a Titan: its
keyboard used as a touchpad opens apps and turns pages, and Active Frames can have three rows on
a screen. It comes with a new icon and new pictures for the store:
[0.7.10](docs/release/release-0.7.10.md). Approved and available to the testers of the closed
test on Google Play on 20 December 2026, with the new pictures of the listing.

Version 0.7.11 puts the look in order: one accent, a deeper blue with white on it, also for the
counts on the home; corners in three sizes; Active Frames with round corners, a strip in the
panels' colours and the newest message on two lines; a search in one card with the key that
Enter presses on the best match: [0.7.11](docs/release/release-0.7.11.md). Checked on the
emulators, not on a phone; approved and available to the testers of the closed test on Google
Play on 20 December 2026, with the pictures of the listing taken again.

Version 0.7.12 brings BB10's peek to every page of the home: a swipe up that is held shows the
strip of unread counts at the left while the home steps back, and bending to the right draws the
Hub in under the finger. It is also the first version to carry to Google Play the ready answers
as bubbles and the full Hub that can be pushed away again, made after the bundle of 0.7.11 had
gone. Widgets are arranged as on Android's own home (hold and drag, handles for the size, a place
at the top that takes them off, and a way back), and the keyboard of the Titan phones is read as
a trackpad, which 0.7.10 had not managed: [0.7.12](docs/release/release-0.7.12.md). Checked on
the emulators, not on a phone; approved and available to the testers of the closed test on Google
Play on 20 December 2026.

Version 0.7.13 makes the swipe down start from anywhere on a page and at a slant (it was taken
only from the upper half of the screen and nearly straight, and never on a list that scrolls),
gives the swipes a tick that is felt, lets the search opened by a swipe come in over half a
second and follow the system's animation scale, makes a drag to the left in the Hub always leave
it (rows are no longer dragged unless that is turned on), and shows the page of widgets as soon
as it is turned on, empty, with the key that fills it: [0.7.13](docs/release/release-0.7.13.md). Checked on the
emulators, not on a phone; approved and available to the testers of the closed test on Google
Play on 20 December 2026.

Version 0.7.14 takes the ground away from the strip of the peek, which is now the accounts'
marks and counts on the wallpaper, and puts the launcher's berry beside the Hub's title:
[0.7.14](docs/release/release-0.7.14.md). Checked on the emulators, not on a phone; approved and
available to the testers of the closed test on Google Play on 20 December 2026.

Version 0.7.15 speaks eight more languages, in the interface and in what the search understands:
Spanish, French, Portuguese, German, Dutch, Polish, Turkish and Indonesian:
[0.7.15](docs/release/release-0.7.15.md). Checked on an emulator, not on a phone; approved and
available to the testers of the closed test on Google Play on 28 December 2026.

Version 0.7.16 makes every movement one of a kind: whole blocks instead of parts that set off one
after the other, three times instead of a dozen, one curve and no springs. The search and the
answer in a conversation now ride on the on-screen keyboard:
[0.7.16](docs/release/release-0.7.16.md). Checked on the emulators, not on a phone; approved and
available to the testers of the closed test on Google Play on 28 December 2026.

Version 0.7.17 takes its sizes and the reach of its gestures from BB10, and brings back some of
what BB10's home could do: frames put in order by hand, folders merged, a word after a gesture
that failed, a bedside clock. Menus opened with the trackpad can be used with it again:
[0.7.17](docs/release/release-0.7.17.md). Checked on the emulators, not on a phone; approved and
available to the testers of the closed test on Google Play on 28 December 2026.

Version 0.7.18 is about the icons: what an app offers from its icon is in the icon's menu, an app
being installed shows how far it is, icons can be themed or come from a pack, and the whole
arrangement can be saved to a file and brought back:
[0.7.18](docs/release/release-0.7.18.md). Checked on the emulators, not on a phone; it goes to
Google Play inside 0.7.19.

Version 0.7.19 is about sorting the Hub: accounts with a colour and a place, priority by words,
two keys of your choice while tidying up, whole days dealt with at once, a search that can be
narrowed, and an agenda that says how near things are:
[0.7.19](docs/release/release-0.7.19.md). Checked on the emulators, not on a phone; approved and
available to the testers of the closed test on Google Play on 28 December 2026.

Version 0.7.20 looks and works the same and is lighter on slow phones: shadows are blurred once
instead of at every frame, what moves goes by as one picture, and the Hub is made after the home
has been drawn: [0.7.20](docs/release/release-0.7.20.md). Measured on a Classic, where the Hub gains
most; it goes to Google Play inside 0.7.21.

Version 0.7.21 makes the launcher more your own: another icon for a single app, and the accent in
the colour you pick from a berry, from white to black, or from your wallpaper:
[0.7.21](docs/release/release-0.7.21.md). Checked on the emulators, not on a phone; approved and
available to the testers of the closed test on Google Play on 29 December 2026.

Version 0.8.0 looks and works the same, with a lighter Hub: its list asks a third less of the
graphics card, and the launcher has less than half as much to do while the Hub opens; the rest costs
what it did:
[0.8.0](docs/release/release-0.8.0.md). Measured on the emulators, not on a phone; approved and
available to the testers of the closed test on Google Play on 29 December 2026.

Version 0.8.1 lets you put the apps inside a folder in order, with a finger or the trackpad, and the
Hub no longer shows a wrong year when an app gives its notification a wrong date:
[0.8.1](docs/release/release-0.8.1.md). Checked on the emulators, not on a phone; available to the
testers of the closed test on Google Play since 29 December 2026.

Version 0.8.2 has four new widgets of the launcher's own (the day on a berry, music, energy, things
to do), opens the list of widgets at once, and goes from a message held in the Hub to where its
notification led: [0.8.2](docs/release/release-0.8.2.md). Checked on the emulators, not on a phone;
available to the testers of the closed test on Google Play since 29 December 2026.

Version 0.8.3 lands on Active Frames after an app also when Android had closed the launcher in the
meantime, and has a setting for Home to go there every time. A swipe between pages no longer pulls
the notifications down or opens an app, and on Android 16 and later the wallpaper no longer goes
black as Home is pressed:
[0.8.3](docs/release/release-0.8.3.md). Checked on the emulators, not on a phone; available to the
testers of the closed test on Google Play since 30 December 2026.

Version 0.8.4 has a drop of colour that runs under the finger along the menus and the results of the
search, the two keys at the bottom that fly into their Active Frame, and two whole rows of frames on
a square screen: [0.8.4](docs/release/release-0.8.4.md). Checked on the emulators, not on a phone;
available to the testers of the closed test on Google Play since 30 December 2026.

Version 0.8.5 is what the testers asked for: the peek from inside any app, the size of the icon and the
transparency of Active Frames with a preview, which apps show in the Hub and how high its rows are, and
a colour for the counts: [0.8.5](docs/release/release-0.8.5.md). Checked on the emulators; the peek also
tried on a phone. It was not sent to Google Play: 0.8.6 has all of it.

Version 0.8.6 brings you back to the app you were in when the Hub that the peek opened over it is
closed: [0.8.6](docs/release/release-0.8.6.md). Checked on the emulators, not on a phone; available to the
testers of the closed test on Google Play since 30 December 2026.

Version 0.8.7 puts the peek from other apps in the first-launch guide, with a small screen to try it on and
a key that turns it on: [0.8.7](docs/release/release-0.8.7.md). Checked on the emulators, not on a phone;
available to the testers of the closed test on Google Play since 30 December 2026.

Version 0.3.0 brings the rest of the launcher up to the first-launch guide: the settings are an
index with a page for each part, what has to be chosen is asked in panels of the launcher's own,
empty pages have a picture, and everything moves and answers the hand by the same rules (see
"Look"). Checked on the Android 16 emulator on a tall and on a square screen, light and dark,
English and Italian; the emulator shows the order of the movements, not how smooth they are, and
has no vibrator.

Version 0.2.1 adds an icon in the app list and a first-launch guide, checked on the Android 16
emulator on a tall and on a square screen, light and dark.

Version 0.2.0 was the first build for Google Play (closed test). It targets Android 16 and was
checked on the Android 16 emulator with Google apps, on a tall screen with gesture navigation and
on a square one with only a physical keyboard: layout under the system bars, search above the
on-screen keyboard, Back, the Hub with replies and "Open in app". See
[docs/release/](docs/release/README.md).

Version 0.1.0 was verified on the Android 11 emulator (AOSP image `RSR1.210722.013.A2`, 720×720 at
240 dpi, hardware keyboard and D-pad), in both modes:

- pages, folders by drag, edit mode, the configurable corner shortcuts
- Active Frames with opening and closing, and the window animations
- the Hub with accounts, peek and instant delete; a reply reaching a test chat app
- search and instant actions; D-pad focus and the Menu key

The layout is also checked on a tall phone screen (1080×2400, at 420 and 457 dpi), and the Home
gesture on an Android 13 image with gesture navigation. [AGENTS.md](AGENTS.md) says how.

Not done or not verified yet:

- **Not tried on the phone.** Trackpad feel, the four toolbar keys and speed on the real hardware
  are untested.
- **`Android.bp` has not been compiled in a ROM tree.** The Gradle build is the one that was run.
- **The Hub is built from notifications.** It has no mailbox of its own: it shows what apps
  post. (Calls and text messages can come from the phone's own records instead, but not in the
  Google Play build; picture messages stay in the messaging app, and so do the chats it keeps
  outside the text messages.) Of a letter it has what the notification carries, not the mailbox,
  its folders or its attachments. A conversation's history starts when the Hub is installed. A picture
  shows only when the app hands it to the notification. Answering in place needs an app that
  offers a reply action; otherwise "Open in app" goes to the right chat, when the app published
  it as a shortcut.
- **How the Hub gets on with real apps** (WhatsApp, Telegram, Gmail) was not seen: the emulator
  has only test apps that post notifications of the same shapes. Settings → Hub → Diagnostics
  says, app by app and without any message text, what the Hub understood.
- **The pinch on the Hub's list** could not be tried on the emulator, which has one finger.
- **A work profile** was tried with one made on the emulator, not with one a company manages.
  The shortcuts and the widgets of work apps are not listed. Android's private space and cloned
  apps were not tried: if the system lists them as a profile they show like work apps.
- **The moment before the home answers.** Installed as an app, the launcher gets no touch
  while Android's own animation closes the app you leave (about a third of a second): the touch
  still goes to that app. Android lets only its built-in launcher run that animation; built into
  a ROM this one runs it too. "Transition animation scale" in the developer options shortens it.
- **Widgets were tried on the emulators only**: the launcher's own, and a few of other apps
  (Gallery, the Google search bar, the Clock's digital one; arranging them, with the Settings
  battery one and the Calendar's month). A widget with a list that scrolls inside the page that
  scrolls was not tried. A widget of another app is drawn by that app: how it looks in these
  frames depends on it.
- **The keyboard of a Titan was not tried on a Titan.** What is known of how it reaches an app
  comes from two community projects (see Credits); the launcher was tried with the same kind of
  motions sent from the shell on emulators. Whether the phone's own scroll assistant has to be
  on or off for it, and how a tap feels between two keys, only a Titan can tell.
- **The search has no network.** It works out sums, measures and dates itself, but it has no
  weather, no currency rates and no suggestions from the web. It does not look through photos or
  documents: Android and Google Play do not give those to a launcher.
- **Frames show screenshots, not live covers.** BB10 apps drew their own frame content; Android
  apps cannot.
- **No bezel gesture.** "Minimise" is the Home key (the Classic ROM maps the end-call key to it).
  A swipe up over another app is that app's: the launcher does not get it, short of an
  accessibility service that watches the screen or of the rights of Android's debugging shell,
  and it asks for neither. The peek from other apps
  therefore starts at its line at the left edge, and the app stays where it is under the Hub. Android
  shows no such line over its own settings and permission screens.
- **Widgets of other apps do not travel** in a saved arrangement: Android gives each phone its
  own, so on another phone they have to be added again. The launcher's own widgets do.
- **Where the Home gesture lands depends on what the phone tells.** Android does not say whether
  Home was pressed in an app or on the launcher: it is worked out from the order of events, which
  makers change. It is right on the emulators of Android 11, 16 and 17. On a phone where leaving
  an app still lands on the apps, "Home always goes to Active Frames" settles it.
- **Black for a moment on the way home, when Android had closed the launcher.** On Android 16 the
  system puts the wallpaper away as its own animation ends; a launcher that is still starting then
  has nothing to show for about a tenth of a second.
- Built for Android 11 (API 30), the ROM's version; newer versions run it as an ordinary app.
  On Android 14 and later, closing a frame cannot stop another app's background processes any
  more: the frame is forgotten, the app keeps running.

## Build and try

Requirements: JDK 17 and the Android SDK with platforms 36 and 30 (`hiddenapi/` compiles against
the `android.jar` of 30) and build-tools. Create `local.properties` with
`sdk.dir=/path/to/Android/Sdk`, or set `ANDROID_HOME`.

```bash
./gradlew :app:assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk` (about 1 MB). It uses framework
APIs only: no support library, no Kotlin runtime.

GitHub Actions builds the debug and preview APKs on every push to `main` and on every pull request
(`.github/workflows/build.yml`); they can be downloaded from the run's page, under Artifacts.
Each run signs them with a debug key of its own, so an APK from one run cannot be installed over
one from another run or from a local build: uninstall first.

Sizes follow the display density (the Classic at 240 dpi is the reference), so text and controls
keep their physical size on a phone; the grid takes as many rows as the screen fits.

To try it on a 720×720 emulator without touching any phone attached to the computer (the script
runs its own adb server on another port, with USB scanning off):

```bash
tools/emu.sh create
```

```bash
tools/emu.sh start
```

```bash
tools/emu.sh adb install -r app/build/outputs/apk/debug/app-debug.apk
```

`testapp/` is a small chat simulator for exercising the Hub: it posts conversation notifications
with a reply action and records the replies it receives. `demoapp/` is the same idea dressed up
for the store screenshots.

The Google Play build is `./gradlew :app:bundleRelease`; [docs/release/](docs/release/README.md)
explains the upload key and everything else Play needs.

### On a phone, as a normal app

Install the APK and open **Mora 10 Launcher** from the app list. A short guide does the rest, one
step at a time, and every step can be skipped:

1. it asks Android to make it the home app;
2. it asks for notification access, for the Hub. With an APK installed from a file, Android 13
   and later first want "restricted settings" allowed (App info → ⋮ → Allow restricted settings);
   an install from Google Play does not need that;
3. optional: the peek from other apps. A small screen on that page has the line to try it on, and
   its key opens Android's list of the apps that may display over others. Skipped, the peek stays
   off; without notification access the page is left out;
4. optional: usage access, so Active Frames also show apps opened from elsewhere, and contacts,
   for the search;
5. on a phone without a keyboard, it shows how the search opens: a finger held on the page marks
   at the bottom of the home. The marks on that page are the real ones, to try it on.

The guide can be seen again from Launcher settings → About → "First steps", and everything it
asks for is in the Launcher settings as well.

The APK built from the sources can also show the phone's own call log and text messages in the
Hub, and answer a text message from there: Launcher settings → Hub → "Call log" and "Text
messages" ask for those permissions when they are turned on, and nothing is asked before. The
Google Play build does not have them.

Phones with gesture navigation keep the screen edges for "back": the Hub can be pulled in from
the middle of the left edge, by swiping right on Active Frames, or with the mark in the page
indicator. Android 11 and 13 emulator images have been tested; vendor skins have not.

**If Google Play Protect refuses the install** ("App blocked to protect your device"): on some
phones Play Protect blocks any app opened from a browser, a chat or a file manager that is able
to read notifications, which the Hub does. Two ways round it that leave the protection on:

- install the same APK from a computer: `adb install app-debug.apk`;
- or build the **preview** variant, which has no notification listener (its Hub stays empty) and
  asks for none of the system permissions:

```bash
./gradlew :app:assemblePreview
```

It is written to `app/build/outputs/apk/preview/app-preview.apk`. A ROM without Google services
is not affected.

## In a ROM

[docs/rom-integration.md](docs/rom-integration.md) explains how to build the launcher inside an
Android 11 (LineageOS 18.1) tree: the `Android.bp` module, the permissions and their
`privapp-permissions` file, how to make it the default home, and how to give the Hub notification
access from the first boot.

## Source layout

```text
app/src/main/java/io/github/giannoccarol/mora10/
  HomeActivity, HomeRoot, Pager, Dock, PageIndicator, SideMenu   the home screen and its gestures
  PageScroll                                                     what scrolls on a page of the home
  HubActivity                                                    the Hub over another app
  HubHost, MenuRoot, HubKeys                                     what the home and that page have in common
  EdgePeek, PeekStrip                                            the peek inside other apps, and its marks
  Look, KeyButton, Glyph, Sheet, Picture, EmptyState             what everything is drawn with
  Motion, Haptics                                                how it moves and what the hand feels
  Shade                                                          soft shadows, blurred once and kept
  apps/       app list, saved layout, grid pages, icons, folders, dragging
  frames/     Active Frames and where they come from (TaskSource)
  hub/        notification listener, store and database, accounts and their rules, list,
              conversation, replies, people, agenda, the call log and text messages (Sources)
  search/     search screen, the sources it asks, sums, measures and dates
  widgets/    the page of widgets, other apps' widgets, the launcher's own
  settings/   launcher settings (index and pages), previews, key shortcuts and their keyboard
  setup/      the first-launch guide
  priv/       everything that needs system rights (Priv, RemoteAnim)
hiddenapi/    compile-only declarations of the non-SDK classes used by priv/
rom/          priv-app allowlist, optional default permissions, overlay example
testapp/      chat simulator for development
demoapp/      "Chat" and "Mail" demo apps for the store screenshots, and an icon pack to try
tools/        emulator script (emu.sh), how smooth it is (perf.sh), strings, store screenshots and artwork (store/)
docs/release/ Google Play listing, answers, artwork; docs/privacy.md is the privacy policy
tools/        emulator helper, test-key signing, string tables (languages/ has one file a language)
docs/         ROM integration guide, icon, screenshots
Android.bp    ROM build
```

The interface is in English, Italian, Spanish, French, Portuguese (as in Brazil), German, Dutch,
Polish, Turkish and Indonesian, and follows the language of the phone. English and Italian come
from the table in `tools/strings.py`; every other language is a file of `tools/languages` with a
`key = text` line for each text, so that a correction needs no code: change the line, run
`python3 tools/strings.py`, and send both. The eight that came with 0.7.15 were written with the
help of a machine and not yet read by people who speak them: corrections are welcome.

## Credits

- **Source Sans 3** by Adobe, the launcher's own font (a choice in the settings), release
  [3.052R](https://github.com/adobe-fonts/source-sans/releases/tag/3.052R) of
  [adobe-fonts/source-sans](https://github.com/adobe-fonts/source-sans), SIL Open Font License 1.1
  ([licenses/SourceSans3-OFL.md](licenses/SourceSans3-OFL.md)). The three font files are shipped
  unmodified.
- **Android Open Source Project.** The system-mode window animations use the platform's remote
  app-transition mechanism in the way AOSP's own launcher does
  ([Launcher3](https://android.googlesource.com/platform/packages/apps/Launcher3/), branch
  `android11-release`); the layer offset that lifts the moving window is the one Launcher3 uses.
  The code here was written for this project. The emulator test key fetched by
  `tools/sign-platform.sh` is the public AOSP test platform key from
  [platform/build](https://android.googlesource.com/platform/build/+/refs/tags/android-11.0.0_r48/target/product/security/).
- **Quick Search** by Teja Karlapudi
  ([teja2495/quick-search](https://github.com/teja2495/quick-search), MIT, read at commit
  `619a24f0f5`). A tester asked for the search to be handed to apps "as Quick Search does"; its
  source (`search/core/intentHelpers/SearchEngineIntents.kt`) is where it was learnt that Gemini
  and Claude take a search as shared text. No code of it is here: the launcher asks the system
  which way each app takes words.
- **leukoplast1980** ([pull request 1](https://github.com/giannoccarol/mora-10-launcher/pull/1),
  commit `ea69f4c`): the GitHub Actions workflow that builds the debug and preview APKs, and the
  correction that the build needs SDK platform 30 beside 36.
- **TitanPointer** by htubdawg ([htubdawg/TitanPointer](https://github.com/htubdawg/TitanPointer))
  and **TitanKeys** by Beehtrix ([Beehtrix/titankeys](https://github.com/Beehtrix/titankeys)),
  read on 20 December 2026. Their notes are where it was learnt how the keyboard of a Unihertz
  Titan reaches an app: as a touchpad of its own, handed to the window in front, and not through
  accessibility as this launcher had assumed. No code of them is here.
- **Gradle wrapper** (`gradlew`, `gradle/wrapper/`): Gradle, Apache License 2.0.
- The interaction model is that of BlackBerry 10 by BlackBerry Limited (see the notice at the top).

Other community attempts at a BB10-style home for Android found while starting this one, none of
which is used here: [wayneneko/android_packages_apps_BB10Launcher](https://github.com/wayneneko/android_packages_apps_BB10Launcher),
[00007000/yokos-launcher](https://github.com/00007000/yokos-launcher).

## Licence

Apache License 2.0, see [LICENSE](LICENSE). The bundled typeface has its own licence (see Credits).
The icon and the wallpaper are original artwork released with the project under the same licence.
