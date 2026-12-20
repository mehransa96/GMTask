#!/usr/bin/env bash
# Runs the instrumented suite, then prints the UI screenshots whatever the outcome.
./gradlew --no-daemon --stacktrace :app:connectedDebugAndroidTest
rc=$?
bash .github/scripts/dump-screens.sh
# Large screenshot transfers can briefly disconnect the emulator transport.
if [[ ${GITHUB_ACTIONS:-} == true ]]; then
  adb reconnect offline || true
  timeout 90 adb wait-for-device || exit 1
fi
mkdir -p app/build/qa-screens
adb pull /data/local/tmp/gmtask-screens/. app/build/qa-screens/ || true
if [[ $rc == 0 && "${GITHUB_ACTIONS:-}" == true ]]; then
  set -o pipefail
  bash .github/scripts/measure-android.sh | tee app/build/qa-screens/performance.txt || exit 1
fi
exit $rc
