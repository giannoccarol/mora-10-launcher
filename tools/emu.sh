#!/usr/bin/env bash
# Copyright 2026 Lorenzo Giannoccaro
# SPDX-License-Identifier: Apache-2.0
#
# Runs the launcher on a 720x720 Android 11 emulator without touching any phone.
#
# A private adb server is used (port 5038, USB and mDNS scanning off) and the emulator listens on
# ports the default adb server never scans, so a phone attached to the normal adb server on 5037
# is neither seen nor disturbed.
#
#   tools/emu.sh create        make the AVD (needs system-images;android-30;default;x86_64)
#   tools/emu.sh start         boot it headless and wait until it is ready
#   tools/emu.sh adb <args>    adb against the emulator only
#   tools/emu.sh shot <file>   save a screenshot
#   tools/emu.sh stop          shut it down, and the private adb server with it
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
export ANDROID_AVD_HOME="$ROOT/local/avd"
export ANDROID_ADB_SERVER_PORT=5038
export ADB_USB=0 ADB_MDNS=0 ADB_MDNS_AUTO_CONNECT=0
CONSOLE_PORT=5680
SERIAL="emulator-$CONSOLE_PORT"
ADB="$SDK/platform-tools/adb"
AVD=mora720

adb_() { "$ADB" -s "$SERIAL" "$@"; }

case "${1:-}" in
  create)
    mkdir -p "$ANDROID_AVD_HOME"
    echo no | "$SDK/cmdline-tools/latest/bin/avdmanager" create avd -n "$AVD" \
      -k "system-images;android-30;default;x86_64" --force
    cfg="$ANDROID_AVD_HOME/$AVD.avd/config.ini"
    set_key() { if grep -q "^$1=" "$cfg"; then sed -i "s|^$1=.*|$1=$2|" "$cfg"; else echo "$1=$2" >> "$cfg"; fi; }
    set_key hw.lcd.width 720; set_key hw.lcd.height 720; set_key hw.lcd.density 240
    set_key hw.keyboard yes; set_key hw.dPad yes; set_key hw.mainKeys yes
    set_key hw.ramSize 2048; set_key hw.gpu.enabled yes; set_key hw.gpu.mode swiftshader_indirect
    ;;
  start)
    "$ADB" start-server
    mkdir -p "$ROOT/local"
    nohup "$SDK/emulator/emulator" -avd "$AVD" -port "$CONSOLE_PORT" -no-window -no-audio -no-boot-anim \
      -no-snapshot -gpu swiftshader_indirect -netdelay none -netspeed full \
      > "$ROOT/local/emulator.log" 2>&1 &
    echo "emulator pid $!"
    "$ADB" -s "$SERIAL" wait-for-device
    until [ "$("$ADB" -s "$SERIAL" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; do sleep 2; done
    echo "booted"
    ;;
  adb)
    shift
    adb_ "$@"
    ;;
  shot)
    adb_ exec-out screencap -p > "$2"
    ;;
  stop)
    adb_ emu kill || true
    "$ADB" kill-server || true
    ;;
  *)
    sed -n '5,16p' "${BASH_SOURCE[0]}"
    exit 1
    ;;
esac
