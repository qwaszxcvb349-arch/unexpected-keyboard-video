#!/usr/bin/env bash
# QA pass: installs the build and drives it with real touches.
set -x
set +e
mkdir -p shots
exec > >(tee -a shots/shell.log) 2>&1
adb install -r out/unexpected-keyboard-video.apk
adb shell pm list packages | grep keyboard2
if [ "$PHASE" = "compare" ]; then
  curl -sL -o /tmp/uk.apk https://github.com/Julow/Unexpected-Keyboard/releases/download/2.3.0/Unexpected-Keyboard-release.apk
  ls -l /tmp/uk.apk
  python3 scripts/compare_test.py
else
  python3 scripts/interaction_test.py "${PHASE:-full}"
fi
