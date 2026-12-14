#!/usr/bin/env bash
# Only on disposable CI emulators. Keep the unsigned release artifact unchanged.
set -euo pipefail
pkg=com.aistudio.taskyar.fkwpqz
signer=$(ls "$ANDROID_HOME"/build-tools/*/apksigner | sort -V | tail -n1)
timeout 90 adb wait-for-device
[[ ${GITHUB_ACTIONS:-} == true && $(adb get-serialno) == emulator-* ]]
work=$(mktemp -d "$RUNNER_TEMP/gmtask.XXXXXX")
trap 'rm -rf "$work"' EXIT
apk="$work/optimized-qa.apk"
keytool -genkeypair -keystore "$work/qa.p12" -storepass android -keypass android \
  -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 2 -dname "CN=Ephemeral CI"
"$signer" sign --ks "$work/qa.p12" --ks-key-alias androiddebugkey \
  --ks-pass pass:android --key-pass pass:android --out "$apk" app/build/outputs/apk/release/app-release-unsigned.apk
"$signer" verify "$apk"
# Only the disposable emulator may still have the instrumentation build.
if adb shell pm path "$pkg" | grep -q '^package:'; then adb uninstall "$pkg"; fi
adb install "$apk"
if (( $(adb shell getprop ro.build.version.sdk | tr -d '\r') >= 33 )); then
  adb shell pm grant "$pkg" android.permission.POST_NOTIFICATIONS
fi
# Inspect the whole crash buffer on this fresh emulator. API 26 can reject log clearing.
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
