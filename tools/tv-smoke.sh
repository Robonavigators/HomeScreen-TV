#!/usr/bin/env bash
set -euo pipefail
mkdir -p tv-evidence
SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:?Android SDK unavailable}}"
IMAGE='system-images;android-34;android-tv;x86'
sdkmanager="$SDK/cmdline-tools/latest/bin/sdkmanager"
if [[ ! -x "$sdkmanager" ]]; then sdkmanager="$(find "$SDK/cmdline-tools" -path '*/bin/sdkmanager' -print | sort -V | tail -1)"; fi
[[ -x "$sdkmanager" ]] || { echo 'Android command-line tools unavailable' >&2; exit 1; }
[[ -c /dev/kvm ]] || { echo 'No KVM on the GitHub runner' >&2; exit 1; }
sudo chgrp "$(id -gn)" /dev/kvm
sudo chmod g+rw /dev/kvm
"$sdkmanager" --sdk_root="$SDK" emulator platform-tools "$IMAGE" platforms\;android-34 build-tools\;34.0.0
unset ANDROID_SDK_HOME
export ANDROID_USER_HOME="$RUNNER_TEMP/homescreen-android"
export ANDROID_EMULATOR_HOME="$ANDROID_USER_HOME"
export ANDROID_AVD_HOME="$ANDROID_USER_HOME/avd"
mkdir -p "$ANDROID_AVD_HOME"
"${sdkmanager%/*}/avdmanager" create avd --force --name HomeScreenTV --package "$IMAGE" --device tv_720p --path "$ANDROID_AVD_HOME/HomeScreenTV.avd" <<< no
[[ -f "$ANDROID_AVD_HOME/HomeScreenTV.ini" ]]
export PATH="$SDK/platform-tools:$PATH"
export ANDROID_SERIAL=emulator-5554
adb start-server
"$SDK/emulator/emulator" -avd HomeScreenTV -port 5554 -accel on -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader -feature -Vulkan -memory 3072 -cores 2 > tv-evidence/emulator.log 2>&1 &
EMU=$!
trap 'timeout 12 adb logcat -d -t 2500 > tv-evidence/logcat.txt || true; timeout 8 adb exec-out screencap -p > tv-evidence/final-screen.png || true; timeout 8 adb shell uiautomator dump /sdcard/homescreen-ci-window.xml >/dev/null 2>&1 && timeout 8 adb pull /sdcard/homescreen-ci-window.xml tv-evidence/final-window.xml || true; kill "$EMU" 2>/dev/null || true' EXIT
# Only the CI emulator is targeted; no real TV is paired or changed.
for _ in $(seq 1 65); do
  kill -0 "$EMU" 2>/dev/null || { echo 'TV emulator exited early'; exit 1; }
  state="$(timeout 5 adb get-state 2>/dev/null || true)"
  if [[ "$state" == 'device' && "$(timeout 5 adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)" == 1 ]]; then break; fi
  sleep 3
done
[[ "$(timeout 5 adb shell getprop sys.boot_completed | tr -d '\r')" == 1 ]]
adb shell pm list features | grep -Fx 'feature:android.software.leanback' | tee tv-evidence/tv-features.txt
adb shell input keyevent KEYCODE_WAKEUP
(cd launcher && bash gradlew --no-daemon :app:assembleDebug :app:assembleDebugAndroidTest)
APP=com.robonavigators.homescreentv
HOME_ACTIVITY="$APP/com.gathin.tvhome.MainActivity"
adb install -r launcher/app/build/outputs/apk/debug/app-debug.apk
# The APK/test APK come from the same Gradle invocation and debug key.
adb install -r -t launcher/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
timeout 120 adb shell am instrument -w -r "$APP.test/androidx.test.runner.AndroidJUnitRunner" | tr -d '\r' | tee tv-evidence/instrumentation.log
grep -Fx 'OK (2 tests)' tv-evidence/instrumentation.log
# Screenshot evidence from the actual instrumented Android TV UI, not rendered mockups.
mkdir -p tv-evidence/screens
for screen in launcher launcher-settings tv-control applications storage system network home-assistant home-assistant-direct; do
  adb exec-out run-as "$APP" cat "files/ci-$screen.png" > "tv-evidence/screens/$screen.png"
  test -s "tv-evidence/screens/$screen.png"
done
if adb shell run-as "$APP" test -f files/ci-default-prompt.png; then
  adb exec-out run-as "$APP" cat files/ci-default-prompt.png > tv-evidence/screens/default-prompt.png
fi
# Verify the exact artifacts to be published, not just a fresh build from the same source.
(cd development && sha256sum -c SHA256SUMS)
# Only the app/test package in the disposable CI emulator is removed for signature isolation.
adb uninstall "$APP.test"
adb uninstall "$APP"
for variant in debug optimized; do
  adb install "development/HomeScreen-TV-dev-$variant.apk" | tee "tv-evidence/install-$variant.txt"
  grep -q 'Success' "tv-evidence/install-$variant.txt"
  for attempt in 1 2 3; do
    adb shell am force-stop "$APP"
    adb shell am start -W -n "$HOME_ACTIVITY" | tee "tv-evidence/startup-$variant-$attempt.txt"
    grep -Eq 'Status: ok' "tv-evidence/startup-$variant-$attempt.txt"
    sleep 2
    adb shell pidof "$APP" > /dev/null
    adb shell dumpsys meminfo "$APP" > "tv-evidence/memory-$variant-$attempt.txt"
  done
  adb exec-out screencap -p > "tv-evidence/launcher-$variant.png"
  if [[ "$variant" == debug ]]; then adb uninstall "$APP"; fi
done
{
  echo '### Android TV API 34 emulator (3 GB RAM, 2 cores; not physical TV)'
  grep -H -E 'TotalTime|WaitTime' tv-evidence/startup-*.txt
  echo 'PSS snapshots (KiB):'
  grep -H -E 'TOTAL PSS|TOTAL +[0-9]+' tv-evidence/memory-*.txt || true
} | tee -a "$GITHUB_STEP_SUMMARY"
