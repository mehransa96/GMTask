#!/usr/bin/env bash
# Runs the instrumented suite, then prints the UI screenshots whatever the outcome.
./gradlew --no-daemon --stacktrace :app:connectedDebugAndroidTest
rc=$?
bash .github/scripts/dump-screens.sh
exit $rc
