#!/usr/bin/env bash
# Runs GeoImage's device tests on the connected emulator. Used by .github/workflows/device-tests.yml.
#
#   scripts/device-tests.sh                 everything, about 20 minutes
#   scripts/device-tests.sh update taps     only those parts, out of: parts app reinstall update taps
#   ONLY=^a_ scripts/device-tests.sh app    only some of the app's tests
#   scripts/device-tests.sh published       after a release: the one before it updates itself to it
#
# "reinstall" looks for the photos that "app" took. "update" needs updates/last.apk and
# updates/later.apk: the last release and a later version, both signed with the test key.
set -uo pipefail
APP=io.github.kashish1809.geoimage
APK=app/build/outputs/apk
SDK=$(adb shell getprop ro.build.version.sdk | tr -d '\r')
WANTED=" ${*:-parts app reinstall update taps} "
FAILED=0
mkdir -p shots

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
# Android 11 and newer only let adb into another app's folder as root.
pull() {
  adb pull "/sdcard/Android/data/$APP/files/shots/." shots/ >/dev/null 2>&1 && return
  adb root >/dev/null 2>&1; adb wait-for-device; sleep 3
  adb pull "/data/media/0/Android/data/$APP/files/shots/." shots/ 2>&1 | tail -1
}
# When the emulator's own system goes down, says why and waits for it to come back.
system_back() {
  grep -q 'System has crashed\|IActivityManager' one.txt || return 0
  echo "-- the emulator's system stopped"
  adb logcat -d -b crash,system,main 2>/dev/null | grep -E 'FATAL EXCEPTION IN SYSTEM|WATCHDOG|Fatal signal|system_server.*died|Exit zygote' -A 14 | head -50 | cut -c1-240
  timeout 180 adb shell 'until [ "$(getprop sys.boot_completed)" = 1 ] && pm path android >/dev/null 2>&1; do sleep 2; done'; sleep 25
}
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
      own; crashes; system_back
      adb logcat -d 2>/dev/null | grep -E 'DeviceTest|GeoImageCamera|Shutting down in an error state' | grep -v 'at ' | tail -12 | cut -c1-240
    done
    notes | grep 'frames drawn\|cleared the' | sort -u
  done
  pull
fi

if wanted reinstall; then
  echo "== Removed and installed again"
  fresh; grant_all
  check reinstall 240 AfterReinstallTest
  pull
fi

version() { adb shell dumpsys package $APP | grep -m1 -oE 'versionCode=[0-9]+' | cut -d= -f2; }
if wanted update; then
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

if wanted published; then
  # These are the real files with the real key, so the tests above can't run in them. This reads the
  # screen from outside instead.
  screen() { adb shell 'rm -f /sdcard/screen.xml; uiautomator dump /sdcard/screen.xml' > dump.txt 2>&1; adb exec-out cat /sdcard/screen.xml 2>/dev/null; }
  all_words() { screen | grep -oE ' (text|content-desc)="[^"]+"' | cut -d'"' -f2 | awk '!s[$0]++' | tr '\n' '|' | cut -c1-400; grep -i error dump.txt; true; }
  shot() { adb exec-out screencap -p > shot.png; convert shot.png -resize 400 -quality 72 "shots/$1.jpg" 2>/dev/null || cp shot.png "shots/$1.jpg"; }
  find_words() { # $1 = a pattern for all the words of one item, $2 = seconds to wait. Prints its middle.
    local END=$((SECONDS + $2)) AT
    while [ $SECONDS -lt $END ]; do
      AT=$(screen | python3 -c '
import html, re, sys
for node in re.findall(r"<node [^>]*>", sys.stdin.read()):
    words = [html.unescape(m) for m in re.findall(r" (?:text|content-desc)=\"([^\"]*)\"", node)]
    if any(re.fullmatch(sys.argv[1], w, re.I | re.S) for w in words):
        a, b, c, d = map(int, re.search(r"bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"", node).groups())
        print((a + c) // 2, (b + d) // 2)
        break' "$1")
      [ -n "$AT" ] && { echo "$AT"; return 0; }
      sleep 1
    done
    return 1
  }
  tap_words() { local AT; AT=$(find_words "$1" "$2") && adb shell input tap $AT; }

  { read -r NEW; read -r OLD; } < <(gh api "repos/{owner}/{repo}/releases?per_page=10" --jq '[.[] | select((.draft or .prerelease) | not)][0:2][].tag_name')
  echo "== $OLD updates itself to $NEW"
  gh release download "$OLD" -p '*.apk' -O old.apk --clobber
  gh release download "$NEW" -p '*.apk' -O new.apk --clobber
  adb shell settings put global package_verifier_user_consent -1
  remove
  adb install -r old.apk
  grant_first
  adb shell appops set $APP REQUEST_INSTALL_PACKAGES allow
  FROM=$(version)
  adb logcat -c
  adb shell am start -n $APP/.MainActivity >/dev/null
  offered() { find_words "GeoImage ${NEW#v} is out" "$1" >/dev/null; }
  # The app asks by itself a few seconds after it opens. If GitHub doesn't answer then, ask again the way
  # the release notes say: Settings, Updates, Check now. That also shows GitHub's answer in words.
  for TRY in 1 2 3 4 5 6; do
    offered 25 && { OFFERED=1; break; }
    shot "published_try_$TRY"; echo "-- try $TRY, no offer. On the screen: $(all_words)"
    adb shell am force-stop $APP; adb shell am start -n $APP/.MainActivity >/dev/null
    offered 15 && { OFFERED=1; break; }
    tap_words "Open menu" 20; tap_words "Settings" 10; sleep 1; tap_words "Updates" 10; sleep 1; tap_words "Check now" 10
    offered 15 && { OFFERED=1; echo "-- offered after Check now"; break; }
    SAID=$(all_words); echo "-- try $TRY, Check now says: $SAID"
    [ $TRY = 6 ] || { adb shell input keyevent KEYCODE_HOME; sleep 60; adb shell am start -n $APP/.MainActivity >/dev/null; }
  done
  if [ -z "${OFFERED:-}" ] && [[ "$SAID" == *"reach GitHub"* ]]; then
    # GitHub limits how often one address may ask, and test machines share theirs.
    echo "@@SKIP GitHub doesn't answer this machine. Run it again for this Android version"
  elif [ -z "${OFFERED:-}" ]; then
    echo "@@FAIL $OLD doesn't offer $NEW"; FAILED=1; shot published_no_offer; crashes
  else
    shot published_offer
    tap_words "Update now" 10
    if find_words "This release was signed with a different key.*" 5 >/dev/null || ! tap_words "Install" 120; then
      echo "-- $OLD can't install it on this Android, so by hand"
      shot published_refused
      adb install -r new.apk
    else
      # Android prepares the file first. Its question, with its own Install button, comes after that.
      find_words "Do you want to.*" 90 >/dev/null; shot published_installer
      tap_words "install|update" 10
    fi
    for _ in $(seq 90); do [ "$(version)" != "$FROM" ] && break; sleep 1; done
    adb shell am start -n $APP/.MainActivity >/dev/null; sleep 8; shot published_updated
    if [ "$(version)" = "$FROM" ]; then echo "@@FAIL $OLD to $NEW"; FAILED=1; shot published_stuck
    elif adb logcat -d -b crash | grep -q "$APP"; then echo "@@FAIL $NEW crashed"; FAILED=1; crashes
    else echo "@@PASS $OLD ($FROM) to $NEW ($(version))"; fi
  fi
fi

# What the main thread was doing when Android last said that an app didn't respond.
stuck() {
  adb root >/dev/null 2>&1; adb wait-for-device
  adb shell 'F=$(ls -t /data/anr/* 2>/dev/null | head -1); [ -n "$F" ] && cat "$F"' > anr.txt 2>/dev/null
  grep -m1 'Cmd line' anr.txt
  awk '/^"main" prio/ {on=1} on && /^$/ {exit} on' anr.txt | cut -c1-200 | head -70
  adb shell 'rm -f /data/anr/*' >/dev/null 2>&1
}
monkey() { # $1 = name, $2 = seed
  adb logcat -c
  timeout 420 adb shell monkey -p $APP -s "$2" --throttle 120 --pct-syskeys 0 --pct-appswitch 2 --pct-anyevent 0 --pct-motion 10 --ignore-security-exceptions -v 2500 > monkey.txt 2>&1
  if grep -qE 'CRASH: '"$APP"'|NOT RESPONDING: '"$APP" monkey.txt || adb logcat -d -b crash | grep -q "$APP"; then
    echo "@@FAIL monkey_$1"; FAILED=1; grep -A 22 'CRASH\|NOT RESPONDING' monkey.txt | head -45; crashes
    grep -q 'NOT RESPONDING' monkey.txt && stuck
  elif ! grep -q "$APP" monkey.txt && ! grep -q "Events injected" monkey.txt; then echo "@@FAIL monkey_$1 (didn't run)"; FAILED=1; head -5 monkey.txt
  else
    echo "@@PASS monkey_$1 ($(grep -E "Events injected" monkey.txt || echo "stopped after 7 minutes"))"
    # The app is fine, but something else ended it early.
    grep -q "Events injected: 2500" monkey.txt || { grep -A 8 'CRASH\|NOT RESPONDING\|aborted' monkey.txt | cut -c1-200 | head -40; stuck; }
  fi
}
if wanted taps; then
  # An emulator that has just started is so busy that every app is slow to answer.
  for _ in $(seq 36); do [ "$(adb shell cat /proc/loadavg | cut -d. -f1)" -lt 4 ] && break; sleep 5; done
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
