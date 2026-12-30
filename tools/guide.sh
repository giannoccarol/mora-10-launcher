#!/usr/bin/env bash
# Copyright 2026 Lorenzo Giannoccaro
# SPDX-License-Identifier: Apache-2.0
#
# Opens the first-launch guide on the emulator at one step, as a phone with or without a
# keyboard, and saves the screen: for looking at a step while it is being written, also one that
# the guide leaves out. The emulator is the one tools/emu.sh talks to (MORA_AVD, MORA_PORT).
#
#   tools/guide.sh shot <step> <file.png> [nokeys|keys|auto]   open the step and save the screen
#   tools/guide.sh open <step> [nokeys|keys|auto]              open the step only
#   tools/guide.sh next                                        press the key under the card
#   tools/guide.sh lang <tag>                                  the system's language: it-IT, en-US
#
# <step> is the step's number in setup/SetupActivity (0 is the welcome). "nokeys", the default,
# shows the guide as on a phone without a keyboard, which the emulator never is by itself; "auto"
# leaves that to the system. The guide is opened through its icon (.Start), the only way in that
# adb has without being root; "lang" does need root, which the AOSP system images allow and the
# Google ones do not. MORA_WAIT is how long to wait for the step (4 s).
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PKG=io.github.giannoccarol.mora10
emu() { "$ROOT/tools/emu.sh" "$@"; }

open_step() {
  local step="$1" keys="${2:-nokeys}" extra=()
  case "$keys" in
    nokeys) extra=(--ez keys false) ;;
    keys) extra=(--ez keys true) ;;
    auto) ;;
    *) echo "nokeys, keys or auto" >&2; exit 1 ;;
  esac
  emu adb shell am force-stop "$PKG"
  emu adb shell am start -n "$PKG/.Start" --ei step "$step" "${extra[@]}" >/dev/null
  sleep "${MORA_WAIT:-4}"
}

case "${1:-}" in
  shot)
    open_step "$2" "${4:-nokeys}"
    emu shot "$3"
    ;;
  open)
    open_step "$2" "${3:-nokeys}"
    ;;
  next)
    # The key under the card is the lowest thing on the screen that can be pressed.
    emu adb shell uiautomator dump /sdcard/guide.xml >/dev/null
    at="$(emu adb shell cat /sdcard/guide.xml | python3 -c '
import re, sys
best = None
for m in re.finditer(r"clickable=\"true\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"", sys.stdin.read()):
    l, t, r, b = map(int, m.groups())
    if best is None or b > best[3]:
        best = (l, t, r, b)
print((best[0] + best[2]) // 2, (best[1] + best[3]) // 2)')"
    # shellcheck disable=SC2086
    emu adb shell input tap $at
    sleep 2
    ;;
  lang)
    emu adb root >/dev/null 2>&1 || true
    emu adb wait-for-device
    # A setting is written a moment after it is given, and the one kept from before would win.
    emu adb shell "setprop persist.sys.locale $2; settings put system system_locales $2; sleep 3; stop; start"
    sleep 20
    until [ "$(emu adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; do sleep 3; done
    sleep 10
    emu adb shell input keyevent WAKEUP
    emu adb shell wm dismiss-keyguard
    ;;
  *)
    sed -n '5,17p' "${BASH_SOURCE[0]}"
    exit 1
    ;;
esac
