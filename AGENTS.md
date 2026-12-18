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

## Sizes

Nothing is measured in pixels. Sizes are design units, `Ui.u(n)`: one unit is two thirds of a dp,
which is one pixel on the Classic at 240 dpi. Space that depends on the screen (columns, rows,
margins) is worked out from the size of the view, never from a device name.

## Code

- Java on the framework alone: no AndroidX, no Kotlin, no other library.
- Views are drawn by hand; colours come from `Look`, icons from `Glyph`, buttons are `KeyButton`.
- Strings live in `tools/strings.py` (English and Italian); run it after changing them.
- The pictures of the first-launch guide (`setup/SetupActivity`) are drawn in `tools/setup_art.py`,
  which writes the vector drawables `res/drawable/setup_*.xml`: edit the drawing there and run
  it. Give it a directory to get SVG previews. The guide has its own ink-and-paper colours on
  coloured cards; everything else keeps to `Look`.
- Original code and artwork only. No BlackBerry assets of any kind: icons, wallpapers, sounds,
  logos, fonts.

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

## Commits

- Messages in English, saying what changed and why.
- No credits and no tool or assistant attribution in commit messages; credits for reused work go
  in the README.
