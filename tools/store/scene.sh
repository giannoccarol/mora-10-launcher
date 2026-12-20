#!/usr/bin/env bash
# Copyright 2026 Lorenzo Giannoccaro
# SPDX-License-Identifier: Apache-2.0
#
# Prepares the store emulator: debug launcher, a chosen home layout, invented messages in the Hub
# and a clean status bar. Used by shoot.sh; see docs/release/README.md.
#   scene.sh install   launcher and demo apps, layout ($LAYOUT), wallpaper, permissions
#   scene.sh hub       the invented messages
#   scene.sh demo      status bar: Wi-Fi, full battery, the current time, no notifications
#   scene.sh tap TEXT  tap the element whose text or description is TEXT
#   scene.sh contacts  the four invented contacts (once per emulator)
#   scene.sh ways NAME the lines the demo apps keep in a contact, as messaging apps do (once a contact)
#   scene.sh agenda    a local calendar with three appointments, for the Hub's agenda
#   scene.sh classic   square profile only, once: no navigation bar, no on-screen keyboard
set -u
P="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"; A="$P/tools/store/adb.sh"; D="$P/tools/store/data"
M=io.github.giannoccarol.mora10
tap_text() { # tap the centre of the first node whose text or content-desc is exactly $1
  "$A" shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1
  local b; b=$("$A" shell cat /sdcard/u.xml | grep -o "\(text\|content-desc\)=\"$1\"[^>]*bounds=\"[^\"]*\"" | head -1 | grep -o '\[[0-9,]*\]\[[0-9,]*\]')
  [ -z "$b" ] && { echo "not found: $1"; return 1; }
  "$A" shell input tap $(echo "$b" | sed -E 's/\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]/\1 \2 \3 \4/' | awk '{print int(($1+$3)/2), int(($2+$4)/2)}')
}
post() { "$A" shell "am broadcast -n demo.msg.$1/demo.msg.Poster -a demo.msg.POST -e chat '$2' -e from '$3' -e text \"$4\" --ei ago ${5:-0}" >/dev/null; sleep 1.2; }
case "${1:-}" in
  install)
    "$A" uninstall $M >/dev/null 2>&1
    for p in chat mail; do "$A" install -r "$P/demoapp/build/outputs/apk/$p/debug/demoapp-$p-debug.apk" >/dev/null; "$A" shell pm clear demo.msg.$p >/dev/null; "$A" shell pm grant demo.msg.$p android.permission.POST_NOTIFICATIONS; done
    "$A" install -r "$P/app/build/outputs/apk/debug/app-debug.apk" >/dev/null
    "$A" shell cmd package set-home-activity $M/.HomeActivity
    "$A" shell cmd notification allow_listener $M/$M.hub.HubService
    "$A" shell pm grant $M android.permission.READ_CONTACTS
    "$A" shell settings put global heads_up_notifications_enabled 0
    "$A" shell settings put secure show_ime_with_hard_keyboard ${SHOW_IME:-1}
    "$A" shell am force-stop $M
    "$A" shell run-as $M mkdir -p shared_prefs files
    "$A" exec-in run-as $M sh -c 'cat > files/layout.json' < "$D/${LAYOUT:-layout-tall.json}"
    "$A" exec-in run-as $M sh -c 'cat > shared_prefs/mora10.xml' < "$D/prefs.xml"
    "$A" shell am start -n $M/.settings.SettingsActivity >/dev/null; sleep 2
    for i in 1 2 3 4 5 6; do tap_text "Use the Mora 10 wallpaper" 2>/dev/null && break; "$A" shell input swipe 300 ${SWIPE_FROM:-1500} 300 ${SWIPE_TO:-900} 300; sleep 1; done
    sleep 2; "$A" shell input keyevent KEYCODE_HOME; sleep 2
    ;;
  demo)
    "$A" shell settings put global sysui_demo_allowed 1
    b() { "$A" shell am broadcast -a com.android.systemui.demo -e command "$@" >/dev/null; }
    b enter; b clock -e hhmm ${CLOCK:-$(date +%H%M)}; b battery -e level 100 -e plugged false
    b network -e wifi show -e level 4 -e fully true; b network -e mobile hide
    b notifications -e visible false
    b status -e alarm hide -e bluetooth hide -e location hide -e volume hide -e mute hide -e speakerphone hide
    ;;
  hub)
    post mail news "Studio Lumen" "Your booking for Friday is confirmed" 140
    post chat marco "Marco Bianchi" "Hey, are you around this afternoon?" 75
    post mail anna "Anna Ferri" "Photos from Saturday" 48
    post chat marco "Marco Bianchi" "I sent you the files, have a look when you can" 31
    post chat luca "Luca Moretti" "Train is late, 10 minutes" 12
    post chat giulia "Giulia Conti" "Are we still on for dinner tonight? 🍝" 2
    ;;
  tap) shift; tap_text "$1" ;;
  contacts)
    "$A" shell settings put system time_12_24 24
    i=0
    for c in "Giulia Conti:+1 202 555 0134" "Marco Bianchi:+1 202 555 0187" "Anna Ferri:+1 202 555 0112" "Luca Moretti:+1 202 555 0165"; do
      "$A" shell content insert --uri content://com.android.contacts/raw_contacts --bind account_type:n: --bind account_name:n: >/dev/null 2>&1
      id=$("$A" shell content query --uri content://com.android.contacts/raw_contacts --projection _id | tr -d '\r' | grep -o "_id=[0-9]*" | cut -d= -f2 | sort -n | tail -1)
      "$A" shell "content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:$id --bind mimetype:s:vnd.android.cursor.item/name --bind data1:s:'${c%%:*}'"
      "$A" shell "content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:$id --bind mimetype:s:vnd.android.cursor.item/phone_v2 --bind data1:s:'${c#*:}' --bind data2:i:2"
    done
    "$A" shell content query --uri content://com.android.contacts/contacts --projection display_name
    ;;
  ways)
    # What a messaging app writes in a contact it knows: a line of its own kind for the chat,
    # one for the call, each with the words the contacts app shows. Chat keeps both, Mail a chat.
    name="${2:-Luca Moretti}"
    id=$("$A" shell "content query --uri content://com.android.contacts/data --projection raw_contact_id --where \"mimetype='vnd.android.cursor.item/name' AND data1='$name'\"" | tr -d '\r' | grep -o "raw_contact_id=[0-9]*" | cut -d= -f2 | head -1)
    [ -z "$id" ] && { echo "no contact named $name"; exit 1; }
    number=$("$A" shell "content query --uri content://com.android.contacts/data --projection data1 --where \"mimetype='vnd.android.cursor.item/phone_v2' AND raw_contact_id=$id\"" | tr -d '\r' | sed -n 's/.*data1=//p' | head -1)
    for line in "chat.profile:Message" "chat.voip.call:Voice call" "mail.profile:Message"; do
      "$A" shell "content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:$id --bind mimetype:s:vnd.android.cursor.item/vnd.demo.msg.${line%%:*} --bind data1:s:'$number' --bind data2:s:Demo --bind data3:s:'${line#*:} $number'"
    done
    "$A" shell "content query --uri content://com.android.contacts/data --projection mimetype:data3 --where \"raw_contact_id=$id\""
    ;;
  agenda)
    # A local calendar with three appointments (two later today, one tomorrow), for the Hub's agenda.
    # (The next alarm shows there too when one is set in the clock app.)
    "$A" shell pm grant $M android.permission.READ_CALENDAR
    "$A" shell "content insert --uri 'content://com.android.calendar/calendars?caller_is_syncadapter=true&account_name=mora&account_type=LOCAL' --bind account_name:s:mora --bind account_type:s:LOCAL --bind name:s:Mora --bind calendar_displayName:s:Mora --bind calendar_color:i:-14575885 --bind calendar_access_level:i:700 --bind ownerAccount:s:mora --bind visible:i:1 --bind sync_events:i:1"
    id=$("$A" shell content query --uri content://com.android.calendar/calendars --projection _id | tr -d '\r' | grep -o "_id=[0-9]*" | cut -d= -f2 | sort -n | tail -1)
    now=$("$A" shell date +%s | tr -d '\r')
    tz=$("$A" shell getprop persist.sys.timezone | tr -d '\r'); [ -z "$tz" ] && tz=UTC
    ev() { "$A" shell "content insert --uri content://com.android.calendar/events --bind calendar_id:i:$id --bind title:s:'$1' --bind eventLocation:s:'$2' --bind dtstart:l:$(( (now + $3) * 1000 )) --bind dtend:l:$(( (now + $4) * 1000 )) --bind eventTimezone:s:$tz"; }
    ev "Call with the studio" "" 3600 5400
    ev "Dentist" "Via Roma 12" 14400 18000
    ev "Lunch with Anna" "Trattoria da Gino" 90000 95400
    ;;
  classic)
    # Like the Classic: hardware keys instead of a navigation bar (the Pixel launcher draws the
    # gesture bar on Android 16, so it is turned off), and the physical keyboard only.
    "$A" root; sleep 3; "$A" wait-for-device
    "$A" shell setprop qemu.hw.mainkeys 1
    "$A" shell stop; sleep 2; "$A" shell start
    until [ "$("$A" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; do sleep 2; done; sleep 15
    "$A" shell pm disable-user --user 0 com.google.android.apps.nexuslauncher
    "$A" shell pm disable-user --user 0 com.google.android.inputmethod.latin
    ;;
esac
