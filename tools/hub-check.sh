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

# An empty Hub, then the launcher again with its listener bound.
a shell am force-stop $M
a shell "run-as $M sh -c 'rm -f databases/hub.db* shared_prefs/hub_diag.xml; rm -rf no_backup/hub'"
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
sleep 1

if [ "${1:-}" = write ]; then hub > "$WANT"; cat "$WANT"; exit 0; fi
GOT="$(hub)"
if [ "$GOT" = "$(cat "$WANT")" ]; then
  echo "hub-check: OK ($(echo "$GOT" | head -1))"
else
  echo "hub-check: DIFFERENT"; diff <(echo "$GOT") "$WANT"
  exit 1
fi
