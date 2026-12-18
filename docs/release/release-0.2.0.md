# Release 0.2.0: first build for Google Play

Version code 20000, version name 0.2.0, for the "Closed testing - Alpha" track.

## What changed from 0.1.0

- **Target SDK 36 (Android 16)**, as Play requires for new apps since 31 August 2026. The ROM
  build (`Android.bp`) still compiles against the Android 11 SDK: every source file was compiled
  against `android-30/android.jar` on 18 December 2026 to make sure.
- **Android 15 and later draw an app under the system bars**, ignore its bar colours and no
  longer shrink it for the keyboard. `Bars` puts the home and the settings in a frame that keeps
  clear of bars and keyboard and paints the strips, so the layout is the same as on Android 11.
- **Back:** the launcher handles Back in `onBackPressed` and in its key events, so the Gradle
  manifests keep `enableOnBackInvokedCallback="false"`.
- **Opening a message from the Hub:** from Android 14 the app that sends another app's intent has
  to allow its activity to come forward. `Replies` does (by reflection, for the Android 11 SDK).
- **Play variant:** the release build has no `QUERY_ALL_PACKAGES` and none of the ROM-only
  permissions; apps are found through `<queries>`.
- **Backup:** the Hub database stays out of Android's cloud backup.
- **Privacy policy** link in Launcher settings → About.

## Checked on 18 December 2026

On the Android 16 emulator with Google apps (1080×1920, gesture navigation), release build
signed with the debug key: all apps listed without `QUERY_ALL_PACKAGES`; status bar and gesture
bar strips; search with the on-screen keyboard (bar above the keyboard, the home stays still);
Back closing the search; the Hub with a reply reaching the chat app and "Open in app" opening the
notification's own screen (`BAL_ALLOW_VISIBLE_WINDOW [realCaller]` in the log); settings in light
and dark. On a 720×720 Android 16 emulator without navigation bar and with the physical keyboard
only: the full screenshot series.

Not checked: the Android 11 Classic ROM build (`Android.bp`), and a real phone.

## Release notes

English (en-US):

```text
First test build on Google Play.
• Built for Android 16: the home, the Hub and the search keep their place under the system bars and above the keyboard
• Opening a message from the Hub works on Android 14 and later
• Privacy policy in Launcher settings → About
Reports are welcome on GitHub or by email. Thanks for testing!
```

Italiano (it-IT):

```text
Prima versione di prova su Google Play.
• Pensata per Android 16: home, Hub e ricerca restano al loro posto sotto le barre di sistema e sopra la tastiera
• Aprire un messaggio dall'Hub funziona da Android 14 in poi
• Informativa sulla privacy in Impostazioni del launcher → Informazioni
Le segnalazioni sono benvenute su GitHub o via email. Grazie per le prove!
```

## Steps

1. `./gradlew :app:bundleRelease` with the upload key in `keystore.properties`; the AAB is
   `app/build/outputs/bundle/release/app-release.aab`.
2. Play Console → Create app: "Mora 10 Launcher", English (United States), App, Free, the two
   declarations.
3. App content: the answers in [play-console.md](play-console.md).
4. Main store listing: [store-listing.md](store-listing.md), then the Italian translation.
5. Testing → Closed testing → Alpha: countries, testers, upload the AAB (accept Play App
   Signing), release notes above, then "Send for review".

## Submitted on 18 December 2026

- App created in Play Console (app ID 4974324608988708193), package `io.github.giannoccarol.mora10`,
  English (United States) as default language, free. **Automatic protection turned off** when the
  app was created: it adds Google's own installer check to the code, and the binary on Play should
  stay the one built from this repository. It can be turned on later under App integrity.
- App content: all the answers in [play-console.md](play-console.md). Content rating "For
  everyone" (IARC). Store settings: Personalization, tag "Launcher" (Avvio applicazioni), contact
  lorenzo.giannoccaro998@gmail.com, website the GitHub repository.
- Store listing in en-US and it-IT with the eight framed screenshots of each language, in order,
  and the feature graphic of each language. AI declaration: assets not labelled (screenshots of
  the app and artwork drawn by scripts), as for Monetine.
- Closed testing - Alpha: 178 countries, testers from the Google Group
  `mora-10-launcher-testers@googlegroups.com` (anyone can join; only managers post and see the
  members), feedback to the contact email. Release 20000 (0.2.0) with the notes above, signed with
  the upload key shared with Monetine.
- Sent for review on 18 December 2026. Opt-in link once approved:
  https://play.google.com/apps/testing/io.github.giannoccarol.mora10
