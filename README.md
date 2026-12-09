# Ten Launcher

An unofficial home screen for Android in the style of BlackBerry 10: Active Frames, the Hub with
peek and direct replies, type-to-search with instant actions, and full keyboard and trackpad
control. It is written for the BlackBerry Classic (Q20) running Android 11, with its square
720×720 screen and physical keyboard, and scales to other screens.

> **Not affiliated with BlackBerry.** This is an independent, non-commercial project. It is not
> made, endorsed or supported by BlackBerry Limited. "BlackBerry" and "BlackBerry 10" are
> trademarks of BlackBerry Limited and are used here only to describe what the launcher is
> modelled on. All code, icons and the bundled wallpaper are original work; no BlackBerry asset
> (icon, wallpaper, sound, logo or typeface) is included.

| Apps | Active Frames | Hub |
|---|---|---|
| ![Home with pages of apps and a folder](docs/screenshots/home.png) | ![Open apps as Active Frames](docs/screenshots/frames.png) | ![The Hub](docs/screenshots/hub.png) |

| Reply from the Hub | Peek | Type to search |
|---|---|---|
| ![A conversation with a reply field](docs/screenshots/hub-conversation.png) | ![Peeking at the Hub while dragging](docs/screenshots/peek.png) | ![Instant action from the keyboard](docs/screenshots/search-action.png) |

An app shrinking into its frame when the user goes home (privileged mode, recorded on the
Android 11 emulator):

![An app window shrinking into its Active Frame](docs/screenshots/minimise.gif)

## What it does

**Home.** From left to right: the Hub, the Active Frames, then pages of apps (5×3 by default;
columns and rows are settings). Icons can be moved by dragging, carried to another page at the
screen edge, and dropped on one another to make folders; folders can be renamed in place. The
bottom row sits on the wallpaper: a shortcut in each corner (phone and camera out of the box,
both configurable by holding them) and, between them, the page indicator.

**Active Frames.** Open apps appear as large tiles, newest first, two columns, up to eight. A tap
resumes the app, the cross closes it. Going home from an app lands on its frame.

**Hub.** Every message and notification in one list, grouped by day, kept after it leaves the
status bar, with read and unread state. Accounts on the left narrow the list: all, unread,
notifications, text messages, calls, and one account for each messaging, mail or social app that
has written to the Hub. Opening an entry shows the conversation so far, the notification's own
actions and a field to answer; the reply is sent by the app itself through the reply action it
attaches to its notifications. Dragging the Hub in from the left edge shows a strip of unread
counts first, as BB10's peek does. Light or dark follows the system theme.

**Search.** Typing on the home starts a search over apps, contacts, system settings and Hub
entries. Lines such as `call anna`, `text marco running late`, `email …`, `timer 5`,
`alarm 7:30`, `map …`, `note …` or a phone number become instant actions; the Italian verbs
(`chiama`, `messaggio`, `sveglia`, `mappa`, `nota`, `cerca`) work too.

**Keyboard and trackpad.** Everything can be reached with the D-pad focus.

| Where | Keys |
|---|---|
| Home | type: search · hold a letter: that letter's shortcut · Space / Shift+Space: next / previous page · Menu: menu for the focused icon · Enter on an icon held: same menu |
| Moving icons | Menu → Move, then arrows move the icon and Enter drops it |
| Active Frames | Enter: resume · Del: close |
| Hub | T top · B bottom · N next · P previous · U next unread · R reply · C compose · S search · A accounts · M read/unread · Del delete · Menu: actions |
| Conversation | Enter: send · Shift+Enter: new line |

Every letter can be bound to an app, a launcher action or a number to dial (defaults: M Hub,
S search, F frames, P phone, T text messages, C compose, A contacts, B browser, L calendar,
U calculator, R clock, O settings). "Typing on the home" can be switched from search to
shortcuts, as on the BB10 keyboard phones.

## Two modes

Android does not let an ordinary app see or control other apps' windows, so the same APK works in
two ways and decides by the permissions it actually holds.

| | Installed as a normal app | Built into a ROM (platform-signed priv-app) |
|---|---|---|
| Active Frames list | apps opened from the launcher, plus recently used apps once "usage access" is granted | the system's real list of open apps |
| Frame picture | the app's icon on a colour taken from it, and its newest Hub line | the app's last screenshot |
| Closing a frame | forgets it and stops the app's background processes | closes the task |
| Animations | system scale-up from the icon or frame; the frame settles into place on return | the app's own window shrinks into its frame and grows out of it |
| Hub, search, keyboard | the same in both | the same in both |

[docs/rom-integration.md](docs/rom-integration.md) lists the permissions, the `privapp-permissions`
file and how to make the launcher the default home in a LineageOS 18.1 tree.

## Status

Verified on the Android 11 emulator (AOSP image `RSR1.210722.013.A2`, 720×720 at 240 dpi,
hardware keyboard and D-pad), in both modes: pages, folders by drag, edit mode, the configurable
corner shortcuts, Active Frames with opening and closing, the window animations, the Hub with
accounts, peek, instant delete, a reply reaching a test chat app, search and instant actions.

Not done or not verified yet:

- **Not tried on the phone.** Trackpad feel, the four toolbar keys and speed on the real hardware
  are untested.
- **`Android.bp` has not been compiled in a ROM tree.** The Gradle build is the one that was run.
- **The Hub is built from notifications.** It has no mailbox, SMS or call-log reader of its own:
  it shows what apps post, and answering needs an app that offers a reply action. There is no
  attachments view, no Priority Hub and no calendar peek.
- **Frames show screenshots, not live covers.** BB10 apps drew their own frame content; Android
  apps cannot.
- **No bezel gesture.** "Minimise" is the Home key (the ROM maps the end-call key to it).
- Dragging icons to reorder them *inside* a folder is not there (dragging out is; so is "remove
  from folder" in the menu). No widgets, no app shortcuts, no work-profile apps.
- The settings screen is always dark; only the Hub follows the system theme.
- Only Android 11 (API 30) is supported for now.

## Build

Requirements: JDK 17, the Android SDK with platform 30 and build-tools. Create `local.properties`
with `sdk.dir=/path/to/Android/Sdk`, or set `ANDROID_HOME`.

```bash
./gradlew :app:assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk` (under 1 MB; framework APIs
only, no support library).

To try it on a 720×720 emulator without touching any phone attached to the computer (the script
uses its own adb server on another port with USB scanning off):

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
with a reply action and records the replies it receives.

To build inside an Android 11 tree, see [docs/rom-integration.md](docs/rom-integration.md).

## Layout of the source

```text
app/src/main/java/io/github/giannoccarol/ten/
  HomeActivity, HomeRoot, Pager, Dock, PageIndicator, SideMenu   the home screen and its gestures
  apps/       app list, saved layout, grid pages, icons, folders, dragging
  frames/     Active Frames and where they come from (TaskSource)
  hub/        notification listener, store, accounts, list, conversation, replies
  search/     search screen and engine (instant actions)
  settings/   launcher settings and key shortcuts
  priv/       everything that needs system rights (Priv, RemoteAnim)
hiddenapi/    compile-only declarations of the non-SDK classes used by priv/
rom/          priv-app allowlist, optional default permissions, overlay example
testapp/      chat simulator for development
tools/        emulator helper, test-key signing, string table (English and Italian)
Android.bp    ROM build
```

## Credits

- **Source Sans 3** by Adobe, release
  [3.052R](https://github.com/adobe-fonts/source-sans/releases/tag/3.052R) of
  [adobe-fonts/source-sans](https://github.com/adobe-fonts/source-sans), SIL Open Font License 1.1
  ([licenses/SourceSans3-OFL.md](licenses/SourceSans3-OFL.md)). The three font files are shipped
  unmodified.
- **Android Open Source Project.** The privileged window animations use the platform's remote
  app-transition mechanism in the way AOSP's own launcher does
  ([Launcher3](https://android.googlesource.com/platform/packages/apps/Launcher3/), branch
  `android11-release`, `QuickstepAppTransitionManagerImpl`); the layer offset used to lift the
  moving window is the value from that file. The code here was written for this project. The
  emulator test key fetched by `tools/sign-platform.sh` is the public AOSP test platform key from
  [platform/build](https://android.googlesource.com/platform/build/+/refs/tags/android-11.0.0_r48/target/product/security/).
- **Gradle wrapper** (`gradlew`, `gradle/wrapper/`): Gradle, Apache License 2.0.
- The interaction model is that of BlackBerry 10 by BlackBerry Limited (see the notice at the top).

Other community attempts at a BB10-style home for Android found while starting this one, none of
which is used here: [wayneneko/android_packages_apps_BB10Launcher](https://github.com/wayneneko/android_packages_apps_BB10Launcher),
[00007000/yokos-launcher](https://github.com/00007000/yokos-launcher).

## Licence

Apache License 2.0, see [LICENSE](LICENSE). The bundled typeface has its own licence (above).
