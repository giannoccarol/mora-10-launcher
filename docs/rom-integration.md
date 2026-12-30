# Building Mora 10 Launcher into a ROM

This page is for the maintainer of an Android 11 tree (LineageOS 18.1), written with the
BlackBerry Classic (Q20) port in mind. It explains how to build the launcher from source inside
the tree, which rights it needs to behave like the BB10 home screen, and how to make it the
default home.

**Status of this page:** the launcher's privileged mode has been run on the Android 11 emulator
image (`RSR1.210722.013.A2`, AOSP test keys) with a platform-signed APK built by Gradle. The
`Android.bp` in this repository has **not** been compiled inside a LineageOS tree yet, and nothing
here has been tried on the phone. Points that still need a check on the device are marked
"to verify".

## 1. Add the source to the tree

Put the repository at `packages/apps/Mora10Launcher`, for example with a local manifest:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<manifest>
  <remote name="giannoccarol" fetch="https://github.com/giannoccarol" />
  <project path="packages/apps/Mora10Launcher" name="mora-10-launcher" remote="giannoccarol" revision="main" />
</manifest>
```

Soong only reads `Android.bp`; the Gradle files, `testapp/`, `tools/` and `local/` are ignored by
the ROM build.

## 2. Add it to the product

In the device makefile (`device.mk`):

```make
PRODUCT_PACKAGES += \
    Mora10Launcher
```

That installs:

| File | Where |
|---|---|
| `Mora10Launcher.apk` | `/system_ext/priv-app/Mora10Launcher/` |
| `privapp-permissions-io.github.giannoccarol.mora10.xml` | `/system_ext/etc/permissions/` |

The permission file comes along through `required` in `Android.bp`; it does not need its own line.

If the tree has no `system_ext` partition set up, change `system_ext_specific: true` to
`product_specific: true` (or remove it for `/system`) in the three modules of `Android.bp`.

Optional, only if the ROM should ship with contacts search and direct calling already allowed:

```make
PRODUCT_PACKAGES += \
    default_permissions_io.github.giannoccarol.mora10
```

The same file (`rom/default-permissions-io.github.giannoccarol.mora10.xml`) lists, commented out,
the permissions of the Hub: `READ_CALENDAR` for its agenda, and `READ_CALL_LOG`, `READ_SMS` and
`SEND_SMS` for the phone's own calls and text messages. The build of `Android.bp` declares all of
them; left commented, the launcher asks the user when each is turned on (the agenda the first
time it is pulled down, the other two in Launcher settings → Hub). Uncomment them only if the ROM
should have calls and text messages in the Hub from the first boot without asking: reading and
sending text messages is the kind of thing a user expects to be asked about.

## 3. Rights the launcher uses

The launcher checks each right on its own and falls back when one is missing, so a partly
privileged install still works; it just does less.

| Permission | Level on Android 11 | How it is granted | What it gives |
|---|---|---|---|
| `REAL_GET_TASKS` | signature\|privileged | priv-app + allowlist XML | Active Frames show the apps that are really open |
| `START_TASKS_FROM_RECENTS` | signature\|privileged | priv-app + allowlist XML | A frame resumes exactly where the app was left |
| `CONTROL_REMOTE_APP_TRANSITION_ANIMATIONS` | signature\|privileged | priv-app + allowlist XML | The app's window shrinks into its frame and grows out of it |
| `PACKAGE_USAGE_STATS` | signature\|privileged\|appop | priv-app + allowlist XML | Only used by the unprivileged fallback |
| `SYSTEM_ALERT_WINDOW` | signature\|preinstalled\|appop | nothing to do | "Peek from other apps", off until the user turns it on |
| `BIND_APPWIDGET` | signature\|privileged | priv-app + allowlist XML | Other apps' widgets go on the page of widgets without the system asking first |
| `READ_FRAME_BUFFER` | signature | platform certificate | Frames show the app's last screenshot |
| `REMOVE_TASKS` | signature | platform certificate | The cross on a frame really closes the app |
| `DEVICE_POWER` | signature | platform certificate | "Lock the screen" turns the screen off by itself, with no accessibility service to turn on |

The levels were read from the Android 11 emulator image with `cmd package list permissions -f`.

Two consequences:

- **The platform certificate is needed** (`certificate: "platform"` in `Android.bp`) for
  screenshots and for closing apps. A priv-app signed with another key would list and animate
  tasks but show icons instead of screenshots, and its cross would only hide the frame.
- **The allowlist XML is mandatory** for the four `signature|privileged` permissions. On builds
  with `ro.control_privapp_permissions=enforce` a priv-app that asks for them without the XML
  stops the boot.

Non-SDK interfaces: the privileged code calls a few hidden framework methods
(`IActivityTaskManager.getTaskSnapshot`, `removeTask`, `startActivityFromRecents`,
`Activity.registerRemoteAnimations`, `ActivityOptions.makeRemoteAnimation`,
`SurfaceControl.Transaction.setMatrix` and `setWindowCrop`). Apps signed with the platform key are
exempt from the hidden API checks, so no `hidden-api-whitelisted-app` entry is needed. The
classes are listed in `hiddenapi/` as compile-only declarations and in `priv/Priv.java` and
`priv/RemoteAnim.java`, which are the only two files that touch them.

No SELinux change is expected: a platform-signed app runs in the stock `platform_app` domain
(to verify on the device with `adb logcat | grep avc`).

## 4. Make it the default home

The `HOME` intent filter in the manifest has `android:priority="2"`. Two rules of Android 11 make
that enough:

- the package manager keeps a priority above zero only for privileged apps on the system image
  (it is reset to zero for everything else);
- when the user has not chosen a home app, the home role falls back to the one `HOME` activity
  with the highest priority (`HomeRoleBehavior.getFallbackHolder` in
  `packages/apps/PermissionController`, read in the LineageOS 18.1 source).

Trebuchet declares no priority, so on a fresh install Mora 10 Launcher is the home and Trebuchet
stays available under Settings → Apps → Default apps. A device that already has a home chosen
keeps it until the user picks Mora 10 there. The rule was checked in the source; that a first
boot behaves this way is **to verify** on the device:

```bash
adb shell cmd role holders android.app.role.HOME
```

```bash
adb shell cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME
```

**Keep Trebuchet on the image.** It is possible to leave it out with
`overrides: ["Launcher3", "Launcher3QuickStep", "Trebuchet", "TrebuchetQuickStep"]` in the
`android_app` module, but then Mora 10 would be the only home, and the system's Overview screen
(part of the QuickStep launcher) would go with it. Do that only once the launcher has proved
itself on the device; until then a second home is the way back if something goes wrong.

## 5. Give the Hub notification access from the first boot

The Hub is a notification listener. A user enables it under "Notification access"; a ROM can
pre-grant it with one string in the device overlay of `frameworks/base`
(`overlay/frameworks/base/core/res/res/values/config.xml`):

```xml
<string name="config_defaultListenerAccessPackages" translatable="false">io.github.giannoccarol.mora10</string>
```

`rom/overlay-example-config.xml` holds the same line. The resource exists on Android 11 (checked
on the emulator image); that the grant is applied on first boot is **to verify**:

```bash
adb shell settings get secure enabled_notification_listeners
```

## 6. Device notes for the Classic

- **Screen.** Sizes follow the display density, with the Classic at `ro.sf.lcd_density=240` as the
  reference (one design unit is one pixel there). Changing the density scales the launcher the
  way it scales every other app. Checked on the 720×720 emulator at 240 and at 280 dpi (the
  "Large" display size): the 5×3 grid, the 2×2 Active Frames, the dock and the Hub all fit.
- **Home key.** Pressing Home from an app lands on Active Frames with the app shrinking into its
  frame; pressing it on the home switches between Active Frames and the first page of apps. The
  ROM maps the end-call key to Home, so that key gives the BB10 "minimise".
- **Menu key.** Opens the side menu for the focused icon, frame or Hub entry.
- **Trackpad.** All screens are reachable with the D-pad focus; Enter (trackpad click) opens.
- **Keyboard.** Typing on the home searches; holding a letter runs its shortcut. See the README.
- **Eight frames.** In privileged mode opening a ninth app closes the oldest one, as BB10 does.
  This is a launcher setting ("Keep eight apps open") and can be turned off.
- **Size.** No support library and no Kotlin runtime: the APK is about 1 MB, of which about
  0.6 MB are the three font files.

## 7. First boot checklist

```text
[ ] Android.bp compiles in the tree (mka Mora10Launcher)
[ ] boot completes with the priv-app allowlist enforced
[ ] dumpsys package io.github.giannoccarol.mora10 shows the six permissions of section 3 as granted
[ ] Mora 10 Launcher is the home without asking
[ ] Launcher settings > Active Frames > Mode reads "System", and every capability reads "Yes"
[ ] opening an app and pressing Home shrinks it into a frame with its screenshot
[ ] the cross on a frame closes the app
[ ] the Hub lists a test SMS and a reply sent from the Hub arrives
[ ] no avc denials for platform_app caused by the launcher
[ ] trackpad and the four toolbar keys behave as described in section 6
```

## Trying the privileged mode without a ROM

AOSP emulator images are signed with the public AOSP test keys, so a copy of the debug APK signed
with the test platform key is granted the same rights there:

```bash
./gradlew :app:assembleDebug
```

```bash
tools/sign-platform.sh
```

```bash
tools/emu.sh adb install -r local/mora-platform.apk
```

That key is only "the platform" on test-keys builds; it gives nothing on a real device.
