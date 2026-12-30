---
title: Privacy policy
permalink: /privacy
---

# Mora 10 Launcher: privacy policy

Last updated: 30 December 2026 · [Italiano](it/privacy)

Mora 10 Launcher ("the launcher") is a home screen app for Android. It is made by Lorenzo
Giannoccaro as an independent, non-commercial and open-source project; the source code is at
[github.com/giannoccarol/mora-10-launcher](https://github.com/giannoccarol/mora-10-launcher).

## In short

The launcher does not collect personal data. It does not have the Internet permission, so it
cannot send anything off your phone. There are no accounts, ads, analytics, crash reports or
trackers. What it reads stays on your phone, in the launcher's private storage, and is deleted
when you uninstall it.

The launcher installed from Google Play is the one described here. A build made from the source
code, or one that comes with a ROM, can do two things more, only if you allow them: see "Builds
that are not from Google Play" below.

## What the launcher reads on your phone, and why

- **Your apps.** The names and icons of the apps that can be opened, to show them on the home
  screen and in search. While an app is being installed, its name, its icon and how far it is,
  which Android gives to the home app.
- **Notifications, only if you turn on notification access.** The Hub lists your messages and
  notifications in one place. It keeps a copy of each entry (app, sender, title, text and time) in
  the launcher's private database for the time you choose in the settings, 30 days unless you
  change it; entries you flag are kept until you delete them. With an entry it keeps, in the same
  private storage, a small copy of the sender's picture and of the pictures the notification
  carried (you can turn the pictures off), and what you typed in answer and did not send. "Clear
  the Hub" in the settings deletes all of it at any time. The words and the names you write as
  rules for what goes under Priority are kept there too, until you delete the rule; they are
  compared with the messages on the phone. When you answer from the Hub,
  the launcher hands your text to the app that posted the notification, through the reply button
  that app provides; that app sends it, under its own privacy policy.
- **Contacts, only if you allow it.** To find people in search and to use them in actions such
  as "call" or "text", and in the Hub to show who wrote with their picture, to treat your
  favourites as priority senders and to list their numbers and addresses on their card. With a
  person the launcher also shows the lines other apps keep in that contact (a chat in a
  messaging app, for example); choosing one opens it in that app. Contacts are read when needed;
  the launcher keeps no copy of them, except the small picture shown beside an entry of the Hub,
  which is deleted with that entry.
- **Calendar, only if you allow it.** To show your appointments of the next days when you pull
  down the Hub's list. The calendar is read each time that agenda opens; nothing of it is kept.
  The time of the next alarm is shown there too, which Android gives to any app.
- **Phone, only if you allow it.** To start a call you asked for with a "call" action, when
  "Call directly" is on. Otherwise the dialler opens with the number filled in.
- **Usage access, only if you grant it.** To show in Active Frames the apps you opened from
  outside the launcher, and, once, to start the page of the most used apps from the apps the
  phone says you used most in the last month. It is read on the phone; of that month only which
  apps came first is kept, in the launcher's private storage.
- **The apps you open most.** To fill the page of the most used apps, the launcher counts how
  often you open each app from the home, the search, Active Frames and the Hub, and remembers
  the apps you pinned to the page or took off it. It is kept in the launcher's private storage.
  "Forget what was opened" in the settings empties the counts, and with the page turned off
  nothing is counted.
- **What you choose in the search.** To put first what you usually open, the search remembers
  which results you chose, for which letters, and your last few searches, those made inside the
  Hub included. It is kept in the launcher's private storage; you can empty it or turn it off in
  the settings.
- **Widgets.** A widget of another app that you put on the page of widgets is drawn by that app;
  the launcher gives it a place and does not read what it shows. The launcher's own widgets show
  what it already reads when you allowed it: your appointments, your favourite contacts, and the
  name and cover of the song that is playing (through notification access). The battery level and
  the free storage and memory they show are given by Android to any app. While the Energy widget is
  on the page the launcher writes down the battery level once an hour, keeps the last day of it in
  its private storage, and deletes it when you take the widget off. What you write in a note, in
  the things to do or as the day of a countdown is kept with your layout.
- **Locking the screen, only if you turn its service on.** Android lets an ordinary app lock the
  screen only through an accessibility service. The launcher has one for the "Lock the screen"
  action, off until you turn it on in Android's settings. It asks Android for no events and
  cannot read what is on the screen: it reads, keeps and sends nothing, and only locks the screen
  when a gesture, a key or a corner you set asks for it.
- **Displaying over other apps, only if you turn on "Peek from other apps".** Android then lets the
  launcher draw over the app in front. It draws a short line at the left edge of the screen and, when
  you pull it in, the unread counts and the Hub. It gets only the touches made on that line, or on what
  you pulled in, and it cannot see what the app shows.
- **Your layout and settings**, kept in the launcher's private storage. "Save to a file" in the
  settings writes them to a file in the place you choose, only when you ask for it: which apps are
  on the home and where, folders, pinned and hidden apps, the settings, how the Hub treats each
  app, and the launcher's own widgets with what is in them, such as the text of a note, the things
  to do and the people you chose. If you choose a picture of yours as the icon of an app, the launcher keeps a
  small copy of it in that storage, and the file holds that copy too. The file holds no messages,
  no notifications, no search history and none of your rules for Priority. The launcher does not
  send it anywhere; anyone you give it to can read it.

## Builds that are not from Google Play

Google Play does not let a launcher read the call log or text messages, so the build published
there does not ask for them and cannot. A build made from the source code, or the one that comes
inside a ROM, has two more things you can turn on in Launcher settings → Hub, each with Android's
own permission question:

- **Call log.** The Hub shows your calls, one row for each number. The call log is read on the
  phone each time it changes; the launcher keeps no copy of it. It remembers only which rows you
  have read, flagged or removed from the Hub.
- **Text messages.** The Hub shows your text message conversations and their history, read from
  the phone in the same way and not copied. If you answer one from the Hub, the launcher asks
  for the permission to send text messages and then **sends your answer as a text message**,
  through the phone's own messaging service, to the number of that conversation. It is sent like
  any other text message, by your carrier and at your carrier's price, and the phone records it
  among the sent ones. The launcher sends a text message only when you write one and press send.

A ROM can grant these permissions beforehand; you can take them back in Android's settings.

## What leaves your phone

Nothing, through the launcher installed from Google Play. Three things are worth knowing (and,
for other builds, the text messages you send from the Hub, described above):

- **Android backup.** If backup to your Google account is on, Android may include the
  launcher's layout and settings in it. The Hub's database is excluded. The backup is run by
  Android and Google under your account; the developer never receives it.
- **Links and actions.** A web search (with the search engine you chose, or a keyword such as
  "w" for Wikipedia), a link to this page or to the source code opens in your browser, and actions such as calling or texting open the app that does it. What happens there
  is up to those apps.
- **Apps you choose for the search.** If you turn on "Search in apps" for an app (an assistant,
  for example), picking its line in the search starts that app with the words you typed. The
  launcher sends them nowhere else; what the app does with them, and whether it sends them over
  the network, is up to that app and its own privacy policy.
- **Replies from the Hub** are sent by the messaging app that receives them, as described above.

## Your choices

You can turn off notification access, usage access, displaying over other apps, contacts, calendar and
phone at any time in Android's settings, clear the Hub from the launcher's settings, or uninstall the launcher, which deletes
everything it stored.

## Children

The launcher is not directed at children under 13.

## Changes

If this policy changes, the new version is published on this page with a new date.

## Contact

Lorenzo Giannoccaro, [lorenzo.giannoccaro998@gmail.com](mailto:lorenzo.giannoccaro998@gmail.com)
