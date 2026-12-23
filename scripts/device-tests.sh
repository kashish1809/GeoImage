#!/usr/bin/env bash
# Runs GeoImage's device tests on the connected emulator. Used by .github/workflows/device-tests.yml.
set -uo pipefail
APP=io.github.kashish1809.geoimage
SDK=$(adb shell getprop ro.build.version.sdk | tr -d '\r')
FAILED=0

adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
adb shell settings put secure location_mode 3
adb shell settings put system screen_off_timeout 1800000
adb shell input keyevent 82
adb logcat -G 16M

grant() { for p in CAMERA RECORD_AUDIO ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION READ_EXTERNAL_STORAGE WRITE_EXTERNAL_STORAGE \
  ACCESS_MEDIA_LOCATION READ_MEDIA_IMAGES READ_MEDIA_VIDEO POST_NOTIFICATIONS; do adb shell pm grant $APP android.permission.$p >/dev/null 2>&1; done; true; }
crashes() { adb logcat -d -b crash,main 2>/dev/null | grep -A 25 'FATAL EXCEPTION\|ANR in '"$APP" | head -80; }

echo "== Tests on Android API $SDK"
adb install -r -t app/build/outputs/apk/debug/app-debug.apk
adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
grant
TOKEN=$(cat ~/.emulator_console_auth_token 2>/dev/null)
# One process per test, so a crash only fails the test it happened in.
adb shell am instrument -w -r -e consoleToken "$TOKEN" -e class $APP.PartsOnDeviceTest $APP.test/androidx.test.runner.AndroidJUnitRunner > parts.txt
grep -E 'INSTRUMENTATION_STATUS: (test|stack)|^\s+at io\.github|INSTRUMENTATION_STATUS_CODE: -2|Error|OK|Process crashed' parts.txt | sort -u | grep -v 'test=' | head -40
grep -q '^OK (' parts.txt || { echo "@@FAIL parts"; FAILED=1; }
for T in $(grep -oE 'fun [a-z]_[A-Za-z]+' app/src/androidTest/java/io/github/kashish1809/geoimage/AppOnDeviceTest.kt | cut -c5- | grep -E "${ONLY:-.}"); do
  # The oldest emulators' pretend camera sometimes breaks by itself, so a failed test gets one more try.
  for TRY in 1 2; do
    adb logcat -c
    timeout 300 adb shell am instrument -w -e consoleToken "$TOKEN" -e class $APP.AppOnDeviceTest#$T $APP.test/androidx.test.runner.AndroidJUnitRunner > one.txt
    grep -q '^OK (' one.txt && { echo "@@PASS $T (try $TRY)"; break; }
    [ $TRY = 2 ] && { echo "@@FAIL $T"; FAILED=1; } || echo "@@RETRY $T"
    grep -vE '^\s+at (androidx|org.junit|java|android|dalvik|com.android)' one.txt | head -14; crashes
    adb logcat -d 2>/dev/null | grep -E 'DeviceTest|GeoImageCamera|Shutting down in an error state' | grep -v 'at ' | tail -12 | cut -c1-240
  done
done
[ -n "${ONLY:-}" ] && { mkdir -p shots; adb pull "/sdcard/Android/data/$APP/files/shots/." shots/ >/dev/null 2>&1; exit $FAILED; }
mkdir -p shots; adb pull "/sdcard/Android/data/$APP/files/shots/." shots/ >/dev/null 2>&1

echo "== Removed and installed again"
adb uninstall $APP >/dev/null; adb install -r -t app/build/outputs/apk/debug/app-debug.apk; grant
adb logcat -c
timeout 240 adb shell am instrument -w -e consoleToken "$TOKEN" -e class $APP.AfterReinstallTest $APP.test/androidx.test.runner.AndroidJUnitRunner > one.txt
if grep -q '^OK (' one.txt; then echo "@@PASS reinstall"; else echo "@@FAIL reinstall"; FAILED=1; grep -vE '^\s+at (androidx|org.junit|java|android|dalvik|com.android)' one.txt | head -14; crashes; fi
adb logcat -d | grep DeviceTest | cut -c1-240
adb pull "/sdcard/Android/data/$APP/files/shots/." shots/ >/dev/null 2>&1

echo "== Random taps, with permissions"
monkey() { # $1 = name, $2 = seed
  adb logcat -c
  timeout 420 adb shell monkey -p $APP -s "$2" --throttle 120 --pct-syskeys 0 --pct-appswitch 2 --pct-anyevent 0 --pct-motion 10 --ignore-security-exceptions -v 2500 > monkey.txt 2>&1
  if grep -qE 'CRASH: '"$APP"'|NOT RESPONDING: '"$APP" monkey.txt || adb logcat -d -b crash | grep -q "$APP"; then
    echo "@@FAIL monkey_$1"; FAILED=1; grep -A 22 'CRASH\|NOT RESPONDING' monkey.txt | head -45; crashes
  elif ! grep -q "$APP" monkey.txt && ! grep -q "Events injected" monkey.txt; then echo "@@FAIL monkey_$1 (didn't run)"; FAILED=1; head -5 monkey.txt
  else echo "@@PASS monkey_$1 ($(grep -E "Events injected" monkey.txt || echo "stopped after 7 minutes"))"; fi
}
monkey debug 101
echo "== The shrunk release build"
adb uninstall $APP.test >/dev/null; adb uninstall $APP >/dev/null
adb install -r app/build/outputs/apk/release/app-release.apk
echo "-- nothing allowed"; monkey release_nothing_allowed 7
adb shell am force-stop $APP; grant
monkey release 202
monkey release_again 303
exit $FAILED
