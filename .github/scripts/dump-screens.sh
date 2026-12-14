#!/usr/bin/env bash
# Prints the screenshots UiScreenshotTest stored on the emulator as base64 blocks, so they can be
# reviewed from the job log (artifact downloads are not available to every reviewer).
set -u
DIR=/data/local/tmp/gmtask-screens
for f in $(adb shell ls "$DIR" 2>/dev/null | tr -d '\r'); do
  [[ "$f" == *.jpg ]] || continue
  echo "=====SCREEN $f====="
  adb exec-out cat "$DIR/$f" | base64 -w0
  echo
  echo "=====END $f====="
done
