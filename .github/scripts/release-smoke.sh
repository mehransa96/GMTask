#!/usr/bin/env bash
# Installs the exact APK about to be published on the running emulator, launches it and fails
# if the app crashes or is not running after start-up. Catches release-only problems (R8/minify,
# resources, signing) that debug-build tests cannot see.
set -euo pipefail
APK="$1"
PKG="com.aistudio.taskyar.fkwpqz"
ACTIVITY="com.example.MainActivity"

adb install -r "$APK"
adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS || true
adb logcat -c
adb shell am start -W -n "$PKG/$ACTIVITY"
sleep 15

if adb logcat -d -b crash | grep -q "$PKG"; then
  echo "Release APK crashed:" >&2
  adb logcat -d -b crash >&2
  exit 1
fi
if [ -z "$(adb shell pidof "$PKG" | tr -d '\r')" ]; then
  echo "Release APK is not running after launch" >&2
  adb logcat -d | tail -200 >&2
  exit 1
fi
echo "Release APK started and is running without crashes."
