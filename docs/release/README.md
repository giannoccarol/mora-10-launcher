# Google Play release kit

Everything needed to publish Mora 10 Launcher on Google Play. English is the main language of
the listing; Italian is the translation.

| File | What it is |
|---|---|
| [store-listing.md](store-listing.md) | Name, short and full description (en-US, it-IT), category, graphics and screenshot captions |
| [play-console.md](play-console.md) | Answers for Data safety, content rating, target audience, ads, app access, permissions and closed testing |
| [release-0.2.0.md](release-0.2.0.md) | What the first Play build changes, how it was checked, release notes, steps |
| [release-0.2.1.md](release-0.2.1.md) | The icon in the app list and the first-launch guide |
| [release-0.3.0.md](release-0.3.0.md) | Settings, panels, empty pages, motion and touch feedback |
| [release-0.4.0.md](release-0.4.0.md) | The Hub grown up: sorting, richer messages, people, accounts, the agenda |
| [release-0.5.0.md](release-0.5.0.md) | The search: order by use, answers, verbs, commands, keywords |
| [release-0.6.0.md](release-0.6.0.md) | Widgets: their page, other apps' widgets, six of the launcher's own |
| [release-0.7.0.md](release-0.7.0.md) | Calls and text messages from the phone's own records (not on Play), five more widgets |
| [release-0.7.1.md](release-0.7.1.md) | Widgets at the far right and off at first, the phone's font, the search in the guide |
| [release-0.7.2.md](release-0.7.2.md) | The apps of a work profile, pinned apps in Active Frames |
| [release-0.7.3.md](release-0.7.3.md) | The status bar can be hidden on the home |
| [release-0.7.4.md](release-0.7.4.md) | Shortcuts from browsers on the home, a cleaner peek |
| [release-0.7.5.md](release-0.7.5.md) | A search handed to apps, the search on a swipe down, the Hub's piles |
| [release-0.7.6.md](release-0.7.6.md) | A first page of the most used apps |
| [release-0.7.7.md](release-0.7.7.md) | The ways to reach a person, in the search |
| [release-0.7.8.md](release-0.7.8.md) | Pages that stay whole when the screen changes |
| [release-0.7.9.md](release-0.7.9.md) | Gestures of your choice, a double tap that locks the screen, the Hub's keys over its list |
| [release-0.7.10.md](release-0.7.10.md) | What 0.7.9 made, for Google Play, with touchpad keyboards and frames in three rows; new graphics |
| [release-0.7.11.md](release-0.7.11.md) | One blue with white on it, corners in three sizes, round frames, a search in one card |
| [release-0.7.12.md](release-0.7.12.md) | The peek on a swipe up that is held; widgets arranged as on Android's home; Titan keyboards as a trackpad |
| [release-0.7.13.md](release-0.7.13.md) | A swipe down that always starts, swipes that are felt, the page of widgets there as soon as it is turned on |
| [release-0.7.14.md](release-0.7.14.md) | The strip of the peek on the wallpaper, without a ground; the berry beside the Hub's title |
| [release-0.7.15.md](release-0.7.15.md) | Eight more languages, in the interface and in the search |
| [release-0.7.16.md](release-0.7.16.md) | Every movement as one block, three times, no springs |
| [release-0.7.17.md](release-0.7.17.md) | BB10's sizes and gestures, frames in your order, folders merged, a bedside clock |
| [release-0.7.18.md](release-0.7.18.md) | What apps offer in an icon's menu, installs shown on the home, themed icons and icon packs, save and restore |
| [release-0.7.19.md](release-0.7.19.md) | Sorting the Hub: colours and places of accounts, priority by words, keys of your choice, days, search filters |
| [release-0.7.20.md](release-0.7.20.md) | The same launcher, lighter on slow phones |
| [release-0.7.21.md](release-0.7.21.md) | Another icon for a single app; the accent in the colour you choose |
| [release-0.8.0.md](release-0.8.0.md) | A lighter Hub |
| [release-0.8.1.md](release-0.8.1.md) | Order inside folders, right dates in the Hub |
| [release-0.8.2.md](release-0.8.2.md) | Four widgets made of a berry's grains; the list of widgets at once |
| [release-0.8.3.md](release-0.8.3.md) | Back to Active Frames after every app; no black wallpaper on the way home; swipes that do not pull the notifications down |
| [release-0.8.4.md](release-0.8.4.md) | A drop that runs along the menus; the bottom keys fly into their frame; two whole rows of frames on a square screen |
| [release-0.8.5.md](release-0.8.5.md) | The peek from inside any app; size and transparency of Active Frames with a preview; which apps are in the Hub; colour of the counts |
| [release-0.8.6.md](release-0.8.6.md) | Closing the Hub that the peek opened brings back the app you were in |
| [release-0.8.7.md](release-0.8.7.md) | The peek from other apps in the first-launch guide, to try and to turn on |
| [../privacy.md](../privacy.md) · [../it/privacy.md](../it/privacy.md) | The privacy policy, published by GitHub Pages |
| [graphics/](graphics/) | 512×512 icon and 1024×500 feature graphic (`tools/store/make_graphics.py`) |
| [screenshots/](screenshots/) | Framed screenshots per language and the raw screens (`tools/store/`) |

## Privacy policy

GitHub Pages builds `docs/` of `main` (Jekyll, the default theme). `docs/privacy.md` and
`docs/it/privacy.md` carry a `permalink`, so the addresses are:

- https://giannoccarol.github.io/mora-10-launcher/privacy (Play Console and the app, in English)
- https://giannoccarol.github.io/mora-10-launcher/it/privacy (the app, when the phone is in Italian)

## Upload key

The release is signed with an upload key kept outside the repository; Google re-signs the APKs
for users with the app signing key (Play App Signing). `app/build.gradle` reads
`keystore.properties` in the root of the project, which git ignores:

```properties
storeFile=/home/<you>/keys/<upload-key>.jks
storePassword=…
keyAlias=upload
keyPassword=…
```

Without the file `bundleRelease` still runs, but the AAB is unsigned and Play refuses it.

## Screenshots

The raw screens come from the Android 16 emulator image with Google apps, so the icons are the
current ones and not the AOSP set. `demoapp/` provides the "Chat" and "Mail" apps that post the
invented messages; every name and number is invented. The two profiles are made once:

```bash
export ANDROID_HOME=~/Android/Sdk IMG="system-images;android-36;google_apis;x86_64"
MORA_AVD=moraplay MORA_W=1080 MORA_H=1920 MORA_DPI=420 MORA_PORT=5682 MORA_KEYS=no MORA_IMAGE=$IMG tools/emu.sh create
MORA_AVD=moraplaysq MORA_W=720 MORA_H=720 MORA_DPI=240 MORA_PORT=5684 MORA_KEYS=yes MORA_IMAGE=$IMG tools/emu.sh create
```

1080×1920 because Play refuses a phone screenshot whose long side is more than twice the short
one. After the first boot of each, `tools/store/scene.sh contacts` adds the invented contacts
(name the profile with `MORA_AVD` and `MORA_PORT` as for `tools/emu.sh`), and on the square one
`tools/store/scene.sh classic` removes the navigation bar and the on-screen keyboard, as on the
Classic. Then, with the debug launcher and the demo apps built
(`./gradlew :app:assembleDebug :demoapp:assembleChatDebug :demoapp:assembleMailDebug`),
`tools/store/shoot.sh` takes the whole series (its header has the square variant), and:

```bash
python3 tools/store/frame_all.py
```

```bash
python3 tools/store/make_graphics.py
```
