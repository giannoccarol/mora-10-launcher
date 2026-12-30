# Play Console answers

Answers for **Policy → App content** and the other forms of Play Console, with the reason for
each. Facts come from the code of version 0.2.0 (18 December 2026); if the manifest or the Hub
change, check them again.

Package: `io.github.giannoccarol.mora10`. Developer account: Lorenzo Giannoccaro (personal).
Contact: lorenzo.giannoccaro998@gmail.com.

## Before you start

- **Personal developer account:** production needs a closed test first, with at least 12 testers
  opted in for 14 days in a row.
- **Privacy policy:** https://giannoccarol.github.io/mora-10-launcher/privacy, built by GitHub
  Pages from `docs/privacy.md` (Italian: `/it/privacy`). The app links to it from Launcher
  settings → About → "Privacy policy".
- **The build:** `./gradlew :app:bundleRelease` with `keystore.properties` in the root (see
  [README.md](README.md)). The release build is the Play variant: target SDK 36, no
  `QUERY_ALL_PACKAGES` and none of the ROM-only permissions (`app/src/release/AndroidManifest.xml`).

## Permissions in the release build

Checked with `aapt2 dump permissions` on 30 December 2026 (version 0.8.5, the build that was uploaded):

| Permission | Why | Play declaration |
|---|---|---|
| `EXPAND_STATUS_BAR` | Swipe down on the home opens the notification shade | none |
| `REORDER_TASKS` | Bring an open app back from its frame | none |
| `KILL_BACKGROUND_PROCESSES` | Closing a frame stops the app's background processes | none |
| `REQUEST_DELETE_PACKAGES` | "Uninstall" in an icon's menu opens the system's uninstall dialog | none |
| `SET_WALLPAPER` | "Use the Mora 10 wallpaper" | none |
| `SET_ALARM` | The "alarm" and "timer" search actions | none |
| `READ_CONTACTS` (runtime) | People in search and in "call"/"text" actions, and in the Hub (pictures, favourites, the person's card); asked when first used | none |
| `READ_CALENDAR` (runtime) | The agenda pulled down in the Hub; asked there, the first time | none |
| `CALL_PHONE` (runtime) | "Call directly", off unless the user turns it on | none |
| `PACKAGE_USAGE_STATS` (special access) | Optional: apps opened elsewhere in Active Frames | none |
| `SYSTEM_ALERT_WINDOW` (special access, from 0.8.5) | Optional, off at first: "Peek from other apps", a line at the edge of the screen that brings in the unread counts and the Hub | none |
| Notification listener (special access) | The Hub | none |
| Accessibility service (`LockService`, from 0.7.9) | Only "Lock the screen": it performs the lock-screen action when the user's gesture, key or corner asks. No event types, no window content | **Accessibility declaration**, see below |

No SMS, call log, all-files, exact alarm, foreground service, location, camera,
microphone or photo permissions. No `INTERNET`. The main manifest does declare `READ_CALL_LOG`,
`READ_SMS` and `SEND_SMS`, for the ROM and for builds from the sources;
`app/src/release/AndroidManifest.xml` removes them from the Play build, and this check is what
proves they stayed out: run it again before every upload. Apps are seen through `<queries>` (launcher
intent, web search, dial, sms and mail), not `QUERY_ALL_PACKAGES`, so there is no package
visibility declaration.

## Data safety

| Question | Answer | Why |
|---|---|---|
| Does your app collect or share any of the required user data types? | **No** | Google's definition of "collect" is sending data off the device. The app has no `INTERNET` permission and no SDK that could; what it reads (notifications, contacts, app list, usage) is processed and stored only on the phone, in its private storage. |

With "No", the form ends: no data types, no encryption or deletion questions. The listing shows
"No data collected" and "No data shared with third parties".

Two things a reviewer could ask about:

- **Replies from the Hub** are handed to the messaging app through the notification's own reply
  action (`hub/Replies.java`); that app sends them. The launcher transmits nothing.
- **Android Auto Backup** is on for layout and settings; the Hub database is excluded
  (`res/xml/backup_rules.xml`, `res/xml/data_extraction_rules.xml`). Backup is a service of
  Android under the user's account, and the developer receives nothing.

## Content rating

- **Category:** "All other app types".
- **Answer No to everything:** violence, fear, sexuality, language, controlled substances, crude
  humour, gambling, user-generated content shared with others, location sharing, digital
  purchases, unrestricted internet access, web browser or search engine.
- **Interaction between users:** No. The launcher has no messaging of its own; a reply typed in
  the Hub is sent by the user's messaging app, which carries its own rating.
- **Expected result:** IARC 3+ / PEGI 3 / ESRB Everyone.

## Target audience and content

- **Target age groups:** 18 and over. A launcher has no reason to target children, and an adult
  audience keeps the Families policy out of the way. It can be widened later.
- **Could the app unintentionally appeal to children?** No.

## Ads

- **Contains ads:** No.
- **Advertising ID:** not used. No `AD_ID` permission, no Play services, no libraries.

## App access

**"All functionality is available without any special access."** There is no login.

If Play Console asks for instructions anyway, this fits in the 500 characters:

> No login or account. Open Mora 10 Launcher from the app list: a short guide makes it the home app and asks for notification access (the Hub needs it); "Not now" and "Skip" pass every step. Then swipe right from the apps for Active Frames, again for the Hub. Type on the home or hold the page indicator to search; try "timer 5". Settings: long-press an empty spot on the home.

375 characters. The labels are those of the English build 0.2.1 of 18 December 2026.

## Other declarations

| Page | Answer |
|---|---|
| Government apps | No |
| News apps | No |
| Health apps / Health Connect | No |
| Financial features | "My app doesn't provide any financial features" |
| COVID-19 contact tracing | No |
| Foreground services, exact alarms, photo and video permissions | Not used |
| Restricted permissions (SMS, call log, all files, package visibility) | None |
| Accessibility API (answered on 20 December 2026, with the release of 0.7.10: "App functionality", no data collected or shared, a link to a video of the notice) | Used, not as an accessibility tool (`isAccessibilityTool` is not set). Purpose: the user's own "Lock the screen" action, through `GLOBAL_ACTION_LOCK_SCREEN`. The service asks for no event types and cannot retrieve window content, so it reads, collects and shares nothing. The app shows what the service is for, and that it collects nothing, in a panel with "Cancel" and "Open the settings" before the user is sent to turn it on (`ScreenLock.explain`). The Console may ask for a short video of that panel and of the action |

## DSA trader status

Set at account level for Monetine on 8 December 2026: **not a trader**. Mora 10 is free, with
no ads, purchases or subscriptions, so the declaration fits it as well. If either app ever makes
money, the declaration has to change first.

## Closed testing

- **Track:** "Closed testing - Alpha", all countries.
- **Testers:** the Google Group `mora-10-launcher-testers@googlegroups.com`
  (https://groups.google.com/g/mora-10-launcher-testers, created on 18 December 2026; anyone can
  join, only managers post and see the members). Members opt in from
  `https://play.google.com/apps/testing/io.github.giannoccarol.mora10` with the same account.
- **Feedback:** the same email as the listing.
- **Release notes:** see [release-0.2.0.md](release-0.2.0.md).
