#!/usr/bin/env bash
# Copyright 2026 Lorenzo Giannoccaro
# SPDX-License-Identifier: Apache-2.0
#
# The whole series of store screens on the running store emulator, into $OUT. Taps are found by
# text, so the English UI is expected. Tall (the moraplay profile, 1080x1920):
#   tools/store/shoot.sh
# Square (moraplaysq, 720x720, no navigation bar, physical keyboard only; see docs/release/README.md):
#   MORA_AVD=moraplaysq MORA_PORT=5684 OUT=docs/release/screenshots/raw/square \
#     LAYOUT=layout-square.json SHOW_IME=0 SQUARE=1 SWIPE_FROM=600 SWIPE_TO=250 tools/store/shoot.sh
set -u
P="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"; S="$P/tools/store"; A="$S/adb.sh"
OUT=${OUT:-$P/docs/release/screenshots/raw/tall}; mkdir -p "$OUT"
W=$("$A" shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1); WW=${W%x*}; HH=${W#*x}
shot() { "$S/scene.sh" demo; sleep 1; "$A" shot "$OUT/$1.png"; echo "shot $1"; }
untouch() { "$A" shell input tap $((WW/2)) $((HH*${1:-80}/100)); sleep 1; }
open_q() { "$A" shell input keyevent KEYCODE_HOME; sleep 2; "$A" shell input text "$1"; sleep 1.5; "$A" shell input keyevent KEYCODE_ENTER; sleep 5;
           "$A" shell dumpsys activity activities | grep -o "topResumedActivity=[^ ]* [^ ]* [^ /]*" | sed 's/.* //'; }
to_apps() { "$A" shell input keyevent KEYCODE_HOME; sleep 2
  for i in 1 2 3; do "$A" shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1
    "$A" shell cat /sdcard/u.xml | grep -q 'content-desc="Settings"' && return 0
    "$A" shell input swipe $((WW*85/100)) $((HH/2)) $((WW*15/100)) $((HH/2)) 300; sleep 2; done; }
hub_open() { "$A" shell input swipe 2 $((HH/2)) $((WW*65/100)) $((HH/2)) 400; sleep 2.5; }
"$A" shell cmd uimode night no; sleep 1
"$S/scene.sh" install; "$S/scene.sh" hub; "$A" shell input keyevent KEYCODE_HOME; sleep 3
# The home opens on the page of the most used apps, empty on a new install: the first page of apps is the one to show.
to_apps; shot 01-home
for q in photos youtube maps chrome mail chat; do open_q $q; done
"$A" shell input keyevent KEYCODE_HOME; sleep 3; untouch; shot 02-frames
hub_open; shot 03-hub
"$S/scene.sh" tap "Marco Bianchi. I sent you the files, have a look when you can"; sleep 2.5
"$S/scene.sh" tap "Write a reply"; sleep 1.5; "$A" shell input text "Got%sthem,%sthanks!%sLooking%snow"; sleep 1; "$S/scene.sh" tap "Send"; sleep 2
"$A" shell input keyevent KEYCODE_BACK; sleep 1.5; shot 04-conversation
"$A" shell input keyevent KEYCODE_BACK; sleep 1; "$A" shell input keyevent KEYCODE_BACK; sleep 1.5
to_apps; [ "${SQUARE:-0}" = 1 ] || { "$A" shell input swipe $((WW/2)) $((HH-HH*8/100)) $((WW/2)) $((HH-HH*8/100)) 1200; sleep 2.5; }
"$A" shell input text "text%sgiulia%srunning%slate"; sleep 2.5; shot 05-search
"$A" shell input keyevent KEYCODE_BACK; sleep 1; "$A" shell input keyevent KEYCODE_BACK; sleep 1.5
to_apps; "$S/scene.sh" tap "Google"; sleep 2; shot 06-folder
"$A" shell input keyevent KEYCODE_BACK; sleep 1.5
"$A" shell cmd uimode night yes; sleep 4; "$A" shell input keyevent KEYCODE_HOME; sleep 2
hub_open; "$S/scene.sh" tap "Accounts"; sleep 2; shot 07-hub-accounts-dark
"$A" shell input keyevent KEYCODE_BACK; sleep 1.5; "$A" shell input keyevent KEYCODE_BACK; sleep 1.5
"$A" shell am start -n io.github.giannoccarol.mora10/.settings.SettingsActivity >/dev/null; sleep 2.5; shot 08-settings-dark
"$A" shell input keyevent KEYCODE_HOME; sleep 1; "$A" shell cmd uimode night no
