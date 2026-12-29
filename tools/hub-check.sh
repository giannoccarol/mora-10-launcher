#!/usr/bin/env bash
# Copyright 2026 Lorenzo Giannoccaro
# SPDX-License-Identifier: Apache-2.0
#
# Checks what the Hub makes of notifications, on the emulator of tools/emu.sh (give MORA_AVD and
# MORA_PORT for a profile other than the square one). It installs the debug launcher and the two
# demo apps, empties the Hub, has the demo apps post one notification of each shape, and compares
# what the Hub then holds with tools/hub-check.expected. The Hub is read with "dumpsys activity
# service" on its listener, which a debug build answers with one line a row.
#
#   tools/hub-check.sh          run the check
#   tools/hub-check.sh write    write tools/hub-check.expected from what the Hub holds now
#   tools/hub-check.sh keep     run it and leave the Hub as it is, to look at it
#   tools/hub-check.sh phone    the same with the call log and the text messages allowed (not in the
#                               Google Play build): the rows above must not change, and a text
#                               message and a missed call sent from the emulator's console must
#                               each make one row, read from the phone's own records
set -u
P="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
E="$P/tools/emu.sh"
M=io.github.giannoccarol.mora10
WANT="$P/tools/hub-check.expected"
a() { "$E" adb "$@"; }
shape() { a shell "am broadcast -n demo.msg.$1/demo.msg.Shapes -a demo.msg.SHAPE -e shape $2 ${3:-}" >/dev/null; sleep 1.2; }
chat() { a shell "am broadcast -n demo.msg.chat/demo.msg.Poster -a demo.msg.POST -e chat '$1' -e from '$2' -e text \"$3\" --ei ago $4" >/dev/null; sleep 1.2; }
hub() { a shell dumpsys activity service $M/.hub.HubService | tr -d '\r' | sed 's/^ *//' | sed -n '/^Hub:/,$p'; }

# MORA_APK: another build of the launcher, for instance local/mora-platform.apk on an emulator
# that has the platform-signed one.
for f in "${MORA_APK:-$P/app/build/outputs/apk/debug/app-debug.apk}" "$P/demoapp/build/outputs/apk/chat/debug/demoapp-chat-debug.apk" \
    "$P/demoapp/build/outputs/apk/mail/debug/demoapp-mail-debug.apk"; do
  [ -f "$f" ] || { echo "missing $f: ./gradlew :app:assembleDebug :demoapp:assembleChatDebug :demoapp:assembleMailDebug"; exit 2; }
  a install -r "$f" >/dev/null || exit 2
done
a shell cmd package set-home-activity $M/.HomeActivity >/dev/null
a shell cmd notification allow_listener $M/$M.hub.HubService
a shell settings put global heads_up_notifications_enabled 0
for p in chat mail; do
  a shell pm clear demo.msg.$p >/dev/null
  a shell pm grant demo.msg.$p android.permission.POST_NOTIFICATIONS 2>/dev/null
done

# The phone app and the messaging app keep notifications of their own (a missed call, an unread
# text message from an earlier "phone" run) and post them again when they like: their rows are
# not this check's, and are left out of the comparison.
phoneapps() {
  a shell telecom get-default-dialer 2>/dev/null
  a shell settings get secure sms_default_application 2>/dev/null
  for r in DIALER SMS; do a shell cmd role get-role-holders android.app.role.$r 2>/dev/null; done
  a shell cmd package resolve-activity --brief -a android.intent.action.SENDTO -d smsto:1 2>/dev/null | cut -d/ -f1
}
APPS="$(phoneapps | tr -d '\r' | tr ';' '\n' | grep -E '^[A-Za-z0-9_]+(\.[A-Za-z0-9_]+)+$' | sort -u)"
theirs() { local t; t="$(cat)"; for p in $APPS; do t="$(echo "$t" | grep -v "pkg=$p ")"; done; echo "$t"; }
# What the Hub holds of this check's own notifications, with the first line counting those rows.
# (Android's own, such as the advice to set a screen lock, are left out too.)
ours() { local r; r="$(hub | sed 1d | grep -v " src=" | grep -v "pkg=android " | theirs)"; echo "Hub: $(echo "$r" | grep -c .) rows, connected=true"; echo "$r"; }

# The phone's own records are read only by "phone": otherwise the rows are the notifications' alone.
PHONE=0; [ "${1:-}" = phone ] && PHONE=1
for p in READ_CALL_LOG READ_SMS; do
  if [ $PHONE = 1 ]; then a shell pm grant $M android.permission.$p || { echo "this build cannot read the phone's records"; exit 2; }
  else a shell pm revoke $M android.permission.$p >/dev/null 2>&1; fi
done

# An empty Hub, then the launcher again with its listener bound.
a shell am force-stop $M
a shell "run-as $M sh -c 'rm -f databases/hub.db* shared_prefs/hub_diag.xml shared_prefs/hub_sources.xml; rm -rf no_backup/hub'"
# Android starts the home again as soon as it is stopped: it may have read the Hub before it was emptied.
a shell am force-stop $M
a shell am start -n $M/.HomeActivity >/dev/null
for i in $(seq 1 30); do hub | grep -q "connected=true" && break; sleep 1; done
hub | grep -q "connected=true" || { echo "the Hub's listener did not connect"; hub; exit 2; }

chat marco "Marco Bianchi" "Hey, are you around?" 50
shape mail mail "--ei ago 40"
shape chat group "--ei ago 30"
shape chat call "--ei ago 20"
shape chat picture "--ei ago 15"
shape chat photo "--ei ago 12"
shape chat plain "--ei ago 10"
shape chat progress          # left out
shape chat silent            # left out unless "silent notifications" is on
chat marco "Marco Bianchi" "I sent you the files" 5      # the same conversation: one row, two messages
shape chat timeout "--ei ago 3 --ei after 2"; sleep 4    # goes away by itself: stays unread
shape chat gone "-e what plain"                          # taken away by its app: read
# Posted, taken away by its app, and posted again under another tag with the words and the time
# it had: the same row, still read.
AT=$(( ($(date +%s) - 420) * 1000 ))
shape chat note "-e tag twice1 -e title 'Posted twice' -e text 'The same words' --el at $AT"
shape chat gone "-e what twice1"
shape chat note "-e tag twice2 -e title 'Posted twice' -e text 'The same words' --el at $AT"
# A time counted in seconds is the time it means, 35 minutes ago and not January 1970; one that is
# still to come is not when the notification came: that row is the newest. The rows are in order of
# time. Posted again like the one above, the second too stays read.
shape chat note "-e tag seconds -e title 'Counted in seconds' -e text 'Sent 35 minutes ago' --el at $(( $(date +%s) - 2100 ))"
THEN=$(( ($(date +%s) + 14 * 86400) * 1000 ))
shape chat note "-e tag ahead1 -e title 'Appointment' -e text 'In two weeks' --el at $THEN"
shape chat gone "-e what ahead1"
# From Android 15 a message with a code in it comes with Android's words and no sender: it is one
# received, under the name the conversation had, and two in a row are one.
shape chat hidden "--ei ago 5 -e title Bank -e text 'Your card is on its way'"
shape chat hidden "--ei ago 3"
shape chat hidden "--ei ago 2"
shape chat note "-e tag ahead2 -e title 'Appointment' -e text 'In two weeks' --el at $THEN"
sleep 1

if [ "${1:-}" = write ]; then ours > "$WANT"; cat "$WANT"; exit 0; fi
if [ $PHONE = 1 ]; then
  a emu sms send +12025550187 "Are we still on for tonight" >/dev/null; sleep 2
  a emu gsm call +12025550112 >/dev/null; sleep 4; a emu gsm cancel +12025550112 >/dev/null; sleep 6
  ALL="$(hub)"
  SMS=$(echo "$ALL" | grep -c "text=\[Are we still on for tonight\].* src=1")
  CALLS=$(echo "$ALL" | grep -c "^kind=3 .*unread=1.* src=2")
  DOUBLES=$(( $(echo "$ALL" | sed 1d | grep -v " src=" | grep -c .) - $(echo "$ALL" | sed 1d | grep -v " src=" | theirs | grep -c .) ))
  if [ "$SMS" != 1 ] || [ "$CALLS" != 1 ] || [ "$DOUBLES" != 0 ]; then
    echo "hub-check: the phone's records made $SMS rows for the text message and $CALLS for the missed call (1 and 1 wanted), and their notifications $DOUBLES more (0 wanted)"
    echo "$ALL"; exit 1
  fi
fi
GOT="$(ours)"
WANTED="$(cat "$WANT")"
without() {
  WANTED="$(echo "$WANTED" | grep -vF "title=[$1]")"
  WANTED="Hub: $(echo "$WANTED" | sed 1d | grep -c .) rows, connected=true
$(echo "$WANTED" | sed 1d)"
}
# Android 16 throws away by itself what is dated years ago: there the Hub never sees that one.
if a logcat -d -s NotificationService | grep -q "Ignored enqueue for old .*|seconds|"; then
  without "Counted in seconds"
fi
# Before Android 15 nothing is hidden, and the demo app posts none.
[ "$(a shell getprop ro.build.version.sdk | tr -d '\r')" -ge 35 ] || without "Bank"
if [ "$GOT" = "$WANTED" ]; then
  echo "hub-check: OK ($(echo "$GOT" | head -1)$([ $PHONE = 1 ] && echo "; a text message and a missed call from the phone's records"))"
else
  echo "hub-check: DIFFERENT"; diff <(echo "$GOT") <(echo "$WANTED")
  exit 1
fi
