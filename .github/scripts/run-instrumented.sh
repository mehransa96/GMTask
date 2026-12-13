#!/usr/bin/env bash
# Runs the instrumented suite, then prints the UI screenshots whatever the outcome.
./gradlew --no-daemon --stacktrace :app:connectedDebugAndroidTest
rc=$?
bash .github/scripts/dump-screens.sh
mkdir -p app/build/qa-screens
adb pull /data/local/tmp/gmtask-screens/. app/build/qa-screens/ || true
exit $rc
