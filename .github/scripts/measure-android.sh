#!/usr/bin/env bash
# Only on disposable CI emulators. Keep the unsigned release artifact unchanged.
set -euo pipefail
pkg=com.aistudio.taskyar.fkwpqz
signer=$(ls "$ANDROID_HOME"/build-tools/*/apksigner | sort -V | tail -n1)
apk="$RUNNER_TEMP/optimized-qa.apk"
"$signer" sign --ks "$HOME/.android/debug.keystore" --ks-key-alias androiddebugkey \
  --ks-pass pass:android --key-pass pass:android --out "$apk" app/build/outputs/apk/release/app-release-unsigned.apk
"$signer" verify "$apk"
adb install -r "$apk"
if (( $(adb shell getprop ro.build.version.sdk | tr -d '\r') >= 33 )); then
  adb shell pm grant "$pkg" android.permission.POST_NOTIFICATIONS
fi
adb logcat -c
for i in 1 2 3; do
  adb shell am force-stop "$pkg"
  result=$(adb shell am start -W -n "$pkg/com.example.MainActivity" | tr -d '\r')
  echo "$result"
  grep -q '^Status: ok' <<<"$result"
  sleep 5
  adb shell pidof "$pkg" >/dev/null
done
adb shell dumpsys meminfo "$pkg" | grep -E 'TOTAL|Java Heap|Native Heap'
adb shell dumpsys gfxinfo "$pkg" | grep -E 'Total frames|Janky frames|percentile' || true
crashes=$(adb logcat -d -b crash)
if grep -q "$pkg" <<<"$crashes"; then exit 1; fi
