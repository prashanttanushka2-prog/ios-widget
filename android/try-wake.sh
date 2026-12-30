#!/bin/bash
# The app checks its own detector at start with a built-in "Hi Motu"; this reads the result.
curl -fsSL -o Motu.apk "https://github.com/${GITHUB_REPOSITORY}/releases/download/latest/Motu.apk"; P=com.prashant.motu
adb install -r -g Motu.apk || exit 1
adb logcat -c; adb shell am start -W -n $P/.MainActivity; for i in $(seq 1 40); do sleep 3; adb logcat -d | grep -q "MotuWake.*\(self-test\|could not\)" && break; done; sleep 15
{ adb logcat -d | grep -E "MotuWake|AndroidRuntime.*(FATAL|motu)|F DEBUG|libtensorflow" | head -40; adb shell dumpsys package $P | grep versionCode; adb shell top -b -n 1 | grep -i motu | head -3; adb shell run-as $P true 2>/dev/null; adb shell pidof $P; } | tee wake-check.txt
grep -q "self-test yes=0.[89]" wake-check.txt && ! grep -q "FATAL" wake-check.txt
