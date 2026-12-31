#!/bin/bash
# Runs a part of the journeys on the virtual phone and brings the pictures home.
set -x; PKG=io.github.vikramma27.tenfold; mkdir -p shots
. .github/memory.sh
memory
adb install -r -g $(ls app/build/outputs/apk/debug/*.apk) && adb install -r $(ls app/build/outputs/apk/androidTest/debug/*.apk)
adb shell settings put global hide_error_dialogs 1; adb shell settings put system screen_off_timeout 1800000; adb shell svc power stayon true
adb shell am force-stop com.google.android.apps.nexuslauncher; adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS > /dev/null
adb logcat -c; [ -n "$FONT" ] && adb shell settings put system font_scale $FONT; [ -n "$SIZE" ] && adb shell wm size $SIZE && adb shell wm density $DENSITY
adb shell am instrument -w -r -e class "$CLASS" $PKG.test/androidx.test.runner.AndroidJUnitRunner | tee result.txt | grep -E "INSTRUMENTATION_STATUS: test=|FAIL|Error" | uniq
adb pull /sdcard/Android/data/$PKG/files/shots . || true; adb logcat -d -v brief '*:E' AndroidRuntime:E > shots/errors.txt; grep "E/Journey" shots/errors.txt | head -260; grep -A30 "FATAL EXCEPTION" shots/errors.txt | head -80; cp result.txt shots/
grep -E "^INSTRUMENTATION_STATUS: (test|stack)=|^OK|FAILURES|shortMsg" result.txt | sort | uniq -c | head -40
grep -q "^OK (" result.txt
