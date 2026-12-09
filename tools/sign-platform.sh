#!/usr/bin/env bash
# Copyright 2026 Lorenzo Giannoccaro
# SPDX-License-Identifier: Apache-2.0
#
# Signs the debug APK with the public AOSP test platform key, so the privileged mode can be tried
# on an AOSP emulator image (those are built with test keys). The result is only "privileged" on
# systems signed with that same test key: it is a development aid, not a way to gain rights on a
# real device. A ROM signs the launcher with its own platform key when it builds it.
#
#   tools/sign-platform.sh            writes local/mora-platform.apk
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
KEYS="$ROOT/local/aosp-testkey"
BASE="https://android.googlesource.com/platform/build/+/refs/tags/android-11.0.0_r48/target/product/security"

mkdir -p "$KEYS"
for f in platform.pk8 platform.x509.pem; do
  [ -s "$KEYS/$f" ] || curl -fsSL "$BASE/$f?format=TEXT" | base64 -d > "$KEYS/$f"
done
APKSIGNER="$(ls -d "$SDK"/build-tools/*/ | sort -V | tail -1)apksigner"
"$APKSIGNER" sign --key "$KEYS/platform.pk8" --cert "$KEYS/platform.x509.pem" \
  --out "$ROOT/local/mora-platform.apk" "$ROOT/app/build/outputs/apk/debug/app-debug.apk"
echo "$ROOT/local/mora-platform.apk"
