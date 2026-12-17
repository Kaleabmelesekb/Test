#!/usr/bin/env bash
# Runs on the CI emulator: instrumented tests, then collect their screenshots.
status=0
./gradlew :app:connectedDebugAndroidTest --stacktrace || status=$?
adb pull /sdcard/Download/hig-shots screenshots || echo "No screenshots to collect"
exit "$status"
