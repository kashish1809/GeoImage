#!/usr/bin/env bash
# Runs GeoImage's device tests on the connected emulator. Used by .github/workflows/device-tests.yml.
#
#   scripts/device-tests.sh                 everything, about 20 minutes
#   scripts/device-tests.sh update taps     only those parts, out of: parts app reinstall update taps
#   ONLY=^a_ scripts/device-tests.sh app    only some of the app's tests
#
# "reinstall" looks for the photos that "app" took. "update" needs updates/last.apk and
# updates/later.apk: the last release and a later version, both signed with the test key.
set -uo pipefail
APP=io.github.kashish1809.geoimage
APK=app/build/outputs/apk
SDK=$(adb shell getprop ro.build.version.sdk | tr -d '\r')
WANTED=" ${*:-parts app reinstall update taps} "
FAILED=0

adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
adb shell settings put secure location_mode 3
adb shell settings put system screen_off_timeout 1800000
adb shell input keyevent 82
adb logcat -G 16M
TOKEN=$(cat ~/.emulator_console_auth_token 2>/dev/null)

wanted() { [[ "$WANTED" == *" $1 "* ]]; }
grant() { for p in "$@"; do adb shell pm grant $APP android.permission.$p >/dev/null 2>&1; done; true; }
# What the app asks for when it is first opened. Allowing storage on Android 9 and older allows reading too.
grant_first() {
  grant CAMERA RECORD_AUDIO ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS
  [ "$SDK" -le 28 ] && grant READ_EXTERNAL_STORAGE WRITE_EXTERNAL_STORAGE; true
}
grant_all() { grant_first; grant READ_EXTERNAL_STORAGE ACCESS_MEDIA_LOCATION READ_MEDIA_IMAGES READ_MEDIA_VIDEO; }
crashes() { adb logcat -d -b crash,main 2>/dev/null | grep -A 25 'FATAL EXCEPTION\|ANR in '"$APP" | head -80; }
notes() { adb logcat -d 2>/dev/null | grep DeviceTest | cut -c1-240; }
pull() { mkdir -p shots; adb pull "/sdcard/Android/data/$APP/files/shots/." shots/ >/dev/null 2>&1; true; }
own() { grep -vE '^\s+at (androidx|org.junit|java|android|dalvik|com.android)' one.txt | head -14; }
# $1 = seconds, $2 = class, or class#test. The answer is in one.txt.
run() {
  adb logcat -c
  timeout "$1" adb shell am instrument -w -e consoleToken "$TOKEN" -e class "$APP.$2" $APP.test/androidx.test.runner.AndroidJUnitRunner > one.txt
  grep -q '^OK (' one.txt
}
check() { # $1 = what to call it, then the same as run
  if run "$2" "$3"; then echo "@@PASS $1"; else echo "@@FAIL $1"; FAILED=1; own; crashes; fi
  notes
}
remove() { adb uninstall $APP.test; adb uninstall $APP; } >/dev/null 2>&1
fresh() { # Only the test build of this version, with its tests
  remove
  adb install -r -t $APK/debug/app-debug.apk
  adb install -r -t $APK/androidTest/debug/app-debug-androidTest.apk
}

if wanted parts || wanted app; then
  echo "== Tests on Android API $SDK"
  fresh; grant_all
fi

if wanted parts; then
  adb logcat -c
  adb shell am instrument -w -r -e consoleToken "$TOKEN" -e class $APP.PartsOnDeviceTest $APP.test/androidx.test.runner.AndroidJUnitRunner > parts.txt
  grep -E 'INSTRUMENTATION_STATUS: (test|stack)|^\s+at io\.github|INSTRUMENTATION_STATUS_CODE: -2|Error|OK|Process crashed' parts.txt | sort -u | grep -v 'test=' | head -40
  if grep -q '^OK (' parts.txt; then echo "@@PASS parts"; else echo "@@FAIL parts"; FAILED=1; fi
  notes | grep release
fi

if wanted app; then
  # One process per test, so a crash only fails the test it happened in.
  for T in $(grep -oE 'fun [a-z]_[A-Za-z]+' app/src/androidTest/java/io/github/kashish1809/geoimage/AppOnDeviceTest.kt | cut -c5- | grep -E "${ONLY:-.}"); do
    # The oldest emulators' pretend camera sometimes breaks by itself, so a failed test gets one more try.
    for TRY in 1 2; do
      run 420 "AppOnDeviceTest#$T" && { echo "@@PASS $T (try $TRY)"; break; }
      [ $TRY = 2 ] && { echo "@@FAIL $T"; FAILED=1; } || echo "@@RETRY $T"
      own; crashes
      adb logcat -d 2>/dev/null | grep -E 'DeviceTest|GeoImageCamera|Shutting down in an error state' | grep -v 'at ' | tail -12 | cut -c1-240
    done
  done
  pull
fi

if wanted reinstall; then
  echo "== Removed and installed again"
  fresh; grant_all
  check reinstall 240 AfterReinstallTest
  pull
fi

if wanted update; then
  version() { adb shell dumpsys package $APP | grep -m1 -oE 'versionCode=[0-9]+' | cut -d= -f2; }
  update_to() { # Replaces GeoImage with $1 from inside the app, the way Update now does
    local OLD; OLD=$(version)
    adb push "$1" /data/local/tmp/newer.apk >/dev/null
    if run 300 UpdateTest#installTheNewerVersion; then
      echo "-- by hand, because the installed version can't do it on this Android"
      adb install -r -t "$1"
    fi
    notes
    for _ in $(seq 60); do [ "$(version)" != "$OLD" ] && break; sleep 1; done
    if [ "$(version)" = "$OLD" ]; then echo "@@FAIL updating $OLD"; FAILED=1; own; crashes; else echo "@@PASS updating $OLD to $(version)"; fi
  }
  echo "== Updating from the last release"
  adb shell settings put global package_verifier_user_consent -1
  remove
  adb install -r -t updates/last.apk
  adb install -r -t $APK/androidTest/debug/app-debug-androidTest.apk
  grant_first
  adb shell appops set $APP REQUEST_INSTALL_PACKAGES allow
  run 150 UpdateTest#filmWithTheLastRelease || { echo "-- version $(version) can't film on this Android"; own | head -4; }
  check "filling version $(version)" 420 UpdateTest#fillTheLastRelease
  update_to $APK/debug/app-debug.apk
  check "nothing lost by updating" 240 UpdateTest#nothingIsLost
  # This version has to be able to update itself later, on every Android version.
  update_to updates/later.apk
  check "nothing lost by updating again" 240 UpdateTest#nothingIsLost
  pull
fi

monkey() { # $1 = name, $2 = seed
  adb logcat -c
  timeout 420 adb shell monkey -p $APP -s "$2" --throttle 120 --pct-syskeys 0 --pct-appswitch 2 --pct-anyevent 0 --pct-motion 10 --ignore-security-exceptions -v 2500 > monkey.txt 2>&1
  if grep -qE 'CRASH: '"$APP"'|NOT RESPONDING: '"$APP" monkey.txt || adb logcat -d -b crash | grep -q "$APP"; then
    echo "@@FAIL monkey_$1"; FAILED=1; grep -A 22 'CRASH\|NOT RESPONDING' monkey.txt | head -45; crashes
  elif ! grep -q "$APP" monkey.txt && ! grep -q "Events injected" monkey.txt; then echo "@@FAIL monkey_$1 (didn't run)"; FAILED=1; head -5 monkey.txt
  else echo "@@PASS monkey_$1 ($(grep -E "Events injected" monkey.txt || echo "stopped after 7 minutes"))"; fi
}
if wanted taps; then
  echo "== Random taps, with permissions"
  fresh; grant_all
  monkey debug 101
  echo "== The shrunk release build"
  remove
  adb install -r $APK/release/app-release.apk
  echo "-- nothing allowed"; monkey release_nothing_allowed 7
  adb shell am force-stop $APP; grant_all
  monkey release 202
  monkey release_again 303
fi
exit $FAILED
