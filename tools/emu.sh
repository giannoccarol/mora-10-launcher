#!/usr/bin/env bash
# Copyright 2026 Lorenzo Giannoccaro
# SPDX-License-Identifier: Apache-2.0
#
# Runs the launcher on an emulator without touching any phone: by default a 720x720 Android 11
# screen like the Classic's; other profiles are a tall phone and a newer Android (see below).
#
# A private adb server is used (port 5038, USB and mDNS scanning off) and the emulator listens on
# ports the default adb server never scans, so a phone attached to the normal adb server on 5037
# is neither seen nor disturbed.
#
#   tools/emu.sh create        make the AVD (needs system-images;android-30;default;x86_64)
#   tools/emu.sh start         boot it headless and wait until it is ready
#   tools/emu.sh adb <args>    adb against the emulator only
#   tools/emu.sh shot <file>   save a screenshot
#   tools/emu.sh slow [percent] hold it back to about a Classic's pace (see below)
#   tools/emu.sh fast          let it run freely again
#   tools/emu.sh stop          shut it down, and the private adb server with it
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
export ANDROID_AVD_HOME="$ROOT/local/avd"
export ANDROID_ADB_SERVER_PORT=5038
export ADB_USB=0 ADB_MDNS=0 ADB_MDNS_AUTO_CONNECT=0
# The default is the Classic's screen. Another screen is another profile, for instance a phone:
#   MORA_AVD=moraphone MORA_W=1080 MORA_H=2400 MORA_DPI=420 MORA_PORT=5678 tools/emu.sh create
# (give the same MORA_AVD and MORA_PORT to the other commands). The emulator always reports a
# keyboard; to see the on-screen one as on a real phone:
#   tools/emu.sh adb shell settings put secure show_ime_with_hard_keyboard 1
#
# A phone with gesture navigation on a newer Android has no hardware keys and another system image:
#   MORA_AVD=mora13 MORA_W=1080 MORA_H=2400 MORA_DPI=420 MORA_PORT=5674 MORA_KEYS=no \
#     MORA_IMAGE="system-images;android-33;default;x86_64" tools/emu.sh create
# and gestures are switched on, once it has booted, with
#   tools/emu.sh adb shell cmd overlay enable-exclusive --category \
#     com.android.internal.systemui.navbar.gestural
# The Android 17 image (android-37.0) needs a feature of the emulator that is off by default:
# without it its screen compositor aborts whenever pixels are read back, which screencap and the
# gesture bar both do. Create it like the one above (MORA_AVD=mora17, another MORA_PORT,
# MORA_IMAGE="system-images;android-37.0;default;x86_64") and start it with
#   MORA_EMU_ARGS="-feature HasSharedSlotsHostMemoryAllocator,GLDirectMem" tools/emu.sh start
# A slow phone: the emulator runs in a systemd scope of its own, with two processors, and "slow"
# caps the time that scope may have, drawing included (100 is one whole processor of this
# computer). tools/perf.sh then says how smooth the launcher is.
# MORA_EMU_ARGS is handed to the emulator as it is, for anything else.
AVD="${MORA_AVD:-mora720}"
W="${MORA_W:-720}"
H="${MORA_H:-720}"
DPI="${MORA_DPI:-240}"
CONSOLE_PORT="${MORA_PORT:-5680}"
IMAGE="${MORA_IMAGE:-system-images;android-30;default;x86_64}"
KEYS="${MORA_KEYS:-yes}"
SERIAL="emulator-$CONSOLE_PORT"
SCOPE="mora-emulator-$AVD"
ADB="$SDK/platform-tools/adb"

adb_() { "$ADB" -s "$SERIAL" "$@"; }

case "${1:-}" in
  create)
    mkdir -p "$ANDROID_AVD_HOME"
    echo no | "$SDK/cmdline-tools/latest/bin/avdmanager" create avd -n "$AVD" \
      -k "$IMAGE" --force
    cfg="$ANDROID_AVD_HOME/$AVD.avd/config.ini"
    set_key() { if grep -q "^$1=" "$cfg"; then sed -i "s|^$1=.*|$1=$2|" "$cfg"; else echo "$1=$2" >> "$cfg"; fi; }
    set_key hw.lcd.width "$W"; set_key hw.lcd.height "$H"; set_key hw.lcd.density "$DPI"
    set_key hw.keyboard yes; set_key hw.dPad yes; set_key hw.mainKeys "$KEYS"
    set_key hw.ramSize 2048; set_key hw.gpu.enabled yes; set_key hw.gpu.mode swiftshader_indirect
    ;;
  start)
    "$ADB" start-server
    mkdir -p "$ROOT/local"
    scope=()
    if command -v systemd-run > /dev/null; then
      systemctl --user reset-failed "$SCOPE.scope" 2> /dev/null || true
      scope=(systemd-run --user --scope --quiet --unit="$SCOPE" -p CPUQuotaPeriodSec=10ms)
    fi
    nohup "${scope[@]}" "$SDK/emulator/emulator" -avd "$AVD" -cores "${MORA_CORES:-2}" -port "$CONSOLE_PORT" -no-window -no-audio -no-boot-anim \
      -no-snapshot -gpu swiftshader_indirect -netdelay none -netspeed full ${MORA_EMU_ARGS:-} \
      > "$ROOT/local/emulator-$AVD.log" 2>&1 &
    echo "emulator pid $!"
    "$ADB" -s "$SERIAL" wait-for-device
    until [ "$("$ADB" -s "$SERIAL" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; do sleep 2; done
    echo "booted"
    ;;
  adb)
    shift
    adb_ "$@"
    ;;
  slow)
    systemctl --user set-property --runtime "$SCOPE.scope" CPUQuota="${2:-150}%"
    ;;
  fast)
    systemctl --user set-property --runtime "$SCOPE.scope" CPUQuota=
    ;;
  shot)
    adb_ exec-out screencap -p > "$2"
    ;;
  stop)
    adb_ emu kill || true
    # The private adb server goes too, unless another profile's emulator is still on it.
    sleep 2
    if ! "$ADB" devices | grep -q "^emulator-"; then "$ADB" kill-server || true; fi
    ;;
  *)
    sed -n '5,18p' "${BASH_SOURCE[0]}"
    exit 1
    ;;
esac
