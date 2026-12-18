#!/usr/bin/env bash
# Copyright 2026 Lorenzo Giannoccaro
# SPDX-License-Identifier: Apache-2.0
# adb against the store emulator only (tools/emu.sh, private adb server); "shot <file>" saves a screenshot.
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
export MORA_AVD="${MORA_AVD:-moraplay}" MORA_PORT="${MORA_PORT:-5682}"
if [ "${1:-}" = shot ]; then exec "$ROOT/tools/emu.sh" shot "$2"; fi
exec "$ROOT/tools/emu.sh" adb "$@"
