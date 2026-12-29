#!/usr/bin/env bash
# Copyright 2026 Lorenzo Giannoccaro
# SPDX-License-Identifier: Apache-2.0
#
# How smooth the launcher is: the same gestures, one after the other, and what Android's gfxinfo
# says of each. It only drives the launcher that is installed; it installs and changes nothing.
#
#   tools/perf.sh                    the emulator of tools/emu.sh (make it slow first: emu.sh slow)
#   tools/perf.sh -s SERIAL          a phone on the normal adb server
#   tools/perf.sh ... pages hub      only these gestures (pages hub list menu search peek)
#
# The columns: frames drawn, those late, the 50th/90th/95th percentile of a frame, then of its
# parts, in milliseconds: the graphics card (50th/90th, waits for a free buffer included), the UI
# thread (50th and the worst: a hitch) and the render thread (50th). The parts are those of the last 120 frames. On the emulator
# "made" counts the shapes that had to be made anew for the graphics card meanwhile: blurred shadows,
# and outlines filled in by the processor. The simulated card makes blurs almost for free and a real
# one does not, so a movement should make next to none of them. On the emulator there is
# also "work": the processor time that a frame costs this computer, the drawing of its simulated
# graphics card included. It does not depend on how slow the emulator has been made, so it is the
# number to compare two versions by.
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
PKG=io.github.giannoccarol.mora10
if [ "${1:-}" = "-s" ]; then serial="$2"; shift 2; adb_() { timeout 60 "$SDK/platform-tools/adb" -s "$serial" "$@"; }
else adb_() { timeout 60 "$ROOT/tools/emu.sh" adb "$@"; }; fi
what=("$@"); [ $# -gt 0 ] || what=(pages hub list menu search peek)
size="$(adb_ shell wm size | tr -d '\r' | tail -1 | grep -o '[0-9]*x[0-9]*')"
W="${size%x*}"; H="${size#*x}"
# With the screen off a phone draws nothing, or at the pace of its lowest clock.
adb_ shell "input keyevent 224; wm dismiss-keyguard; sleep 1"
awake() { adb_ shell dumpsys power | grep -q "mWakefulness=Awake"; }
awake || { echo "the screen is off" >&2; exit 1; }
x() { echo $((W * $1 / 100)); }
y() { echo $((H * $1 / 100)); }
# Always from the same place: back from another app the launcher shows the frames, and Home then
# goes to the first page of icons.
home="am start -W -a android.settings.SETTINGS > /dev/null; input keyevent 3; sleep 1; input keyevent 3; sleep 1"
state="dumpsys gfxinfo $PKG"
gesture() {
  case "$1" in
    # From the first page of apps to the one before and back, by finger.
    pages)  echo "for i in 1 2 3; do input swipe $(x 80) $(y 60) $(x 20) $(y 60) 180; sleep 0.6; input swipe $(x 20) $(y 60) $(x 80) $(y 60) 180; sleep 0.6; done" ;;
    # The Hub opened from the edge and closed.
    hub)    echo "for i in 1 2 3; do input swipe 2 $(y 50) $(x 75) $(y 50) 200; sleep 0.8; input keyevent 4; sleep 0.8; done" ;;
    # The Hub's list up and down.
    list)   echo "for i in 1 2 3; do input swipe $(x 50) $(y 75) $(x 50) $(y 30) 120; sleep 0.7; input swipe $(x 50) $(y 35) $(x 50) $(y 75) 120; sleep 0.7; done; input keyevent 4" ;;
    # The menu of the home, on the Menu key.
    menu)   echo "for i in 1 2 3; do input keyevent 82; sleep 0.8; input keyevent 4; sleep 0.8; done" ;;
    # The search, on a letter, and away.
    search) echo "for i in 1 2 3; do input text c; sleep 1; input keyevent 4; sleep 0.8; input keyevent 4; sleep 0.8; done" ;;
    # The peek: a finger goes up on the page, rests until the strip is in, and leaves.
    peek)   echo "for i in 1 2 3; do CLASSPATH=$FINGER app_process /data/local/tmp Finger 'down $(x 14) $(y 78), move $(x 14) $(y 58) 150, wait 600, up'; sleep 0.8; done" ;;
  esac
}
# The finger of the peek (tools/finger) is compiled once, with the tools of the SDK, and put on the phone.
FINGER=/data/local/tmp/mora-finger.dex
case " ${what[*]} " in *" peek "*)
  if [ ! "$ROOT/local/finger/classes.dex" -nt "$ROOT/tools/finger/Finger.java" ]; then
    mkdir -p "$ROOT/local/finger"
    javac --release 8 -nowarn -cp "$(ls -d "$SDK"/platforms/android-* | tail -1)/android.jar" -d "$ROOT/local/finger" "$ROOT/tools/finger/Finger.java" 2> /dev/null
    "$(ls -d "$SDK"/build-tools/* | tail -1)/d8" --min-api 30 --output "$ROOT/local/finger" "$ROOT/local/finger/Finger.class"
  fi
  adb_ push "$ROOT/local/finger/classes.dex" "$FINGER" > /dev/null ;;
esac
# What the emulator has used of the processor so far, in microseconds; nothing for a phone.
STAT="/sys/fs/cgroup$(systemctl --user show "mora-emulator-${MORA_AVD:-mora720}.scope" -p ControlGroup --value 2> /dev/null)/cpu.stat"
used() { if [ -z "${serial:-}" ] && [ -r "$STAT" ]; then awk '/^usage_usec/ {print $2}' "$STAT"; else echo 0; fi; }
printf '%-8s %6s %6s %5s  %-14s %-10s %-9s %5s %5s %5s\n' "" frames late "%" "frame 50/90/95" "gpu 50/90" ui draw made work
for g in "${what[@]}"; do
  start="$home"
  if [ "$g" = list ]; then start="$home; input swipe 2 $(y 50) $(x 75) $(y 50) 200; sleep 1"; fi
  adb_ shell "$start" > /dev/null
  before="$(used)"
  out="$(adb_ shell "$state; echo =====; $state reset > /dev/null; $(gesture "$g"); $state framestats" | tr -d '\r')"
  after="$(used)"
  python3 -I -c '
import re, sys
was, t = sys.stdin.read().split("=====\n", 1)
masks = lambda s: sum(int(x) for x in re.findall(r"(?:Mask Filtered Masks|SW Path Mask):\n(?:.*\n)??.*\((\d+) entr", s))
n = lambda p: (re.search(p, t) or [0, "?"])[1]
rows = [l.split(",") for l in t.splitlines() if re.match(r"0,\d+,", l)]
at = lambda v, q: "%.1f" % (sorted(v)[min(len(v) - 1, int(len(v) * q))] / 1e6) if v else "?"
# 5 input, 9 handed over, 10 taken by the render thread, 12 given to the card, 16 drawn by the card
uis = [int(r[9]) - int(r[5]) for r in rows]; ui = at(uis, .5) + "/" + at(uis, 1); draw = at([int(r[12]) - int(r[10]) for r in rows], .5)
gpu, last = [], 0
for r in rows:
    end = int(r[16]) if len(r) > 17 else 0
    if 0 < end < 1 << 62: gpu.append(max(0, end - max(int(r[12]), last))); last = end
pc = "/".join(n(r"\n%sth percentile: (\d+)ms" % q) for q in ("50", "90", "95"))
frames = n(r"Total frames rendered: (\d+)"); spent = int(sys.argv[2])
work = "%.1f" % (spent / 1000 / int(frames)) if spent and frames not in ("?", "0") else ""
print("%-8s %6s %6s %5s  %-14s %-10s %-9s %5s %5s %5s" % (sys.argv[1], frames, n(r"Janky frames: (\d+)"), n(r"Janky frames: \d+ \(([\d.]+)"), pc, at(gpu, .5) + "/" + at(gpu, .9), ui, draw, max(0, masks(t) - masks(was)), work))' "$g" "$((after - before))" <<< "$out"
done
awake || echo "the screen went off meanwhile: these numbers are worth nothing" >&2
