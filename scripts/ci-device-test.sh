#!/bin/sh

set -eu

width_px="$(adb shell wm size | sed -n 's/.*size: \([0-9][0-9]*\)x.*/\1/p' | tail -n 1)"
density="$(adb shell wm density | sed -n 's/.*density: \([0-9][0-9]*\).*/\1/p' | tail -n 1)"

if [ -z "${width_px}" ] || [ -z "${density}" ] || [ "${density}" -eq 0 ]; then
  echo "Unable to determine emulator width and density" >&2
  exit 1
fi

width_dp=$((width_px * 160 / density))
echo "Emulator display: ${width_px}px at ${density}dpi = ${width_dp}dp wide"

if [ "${width_dp}" -lt "${MIN_WIDTH_DP}" ] || [ "${width_dp}" -gt "${MAX_WIDTH_DP}" ]; then
  echo "Unexpected ${FORM_FACTOR} width: ${width_dp}dp" >&2
  exit 1
fi

# A status bar that never changes, so that pictures of two runs only differ where the app does.
status_bar() {
  adb shell am broadcast -a com.android.systemui.demo -e command "$@" > /dev/null || true
}
adb shell settings put global sysui_demo_allowed 1
status_bar enter
status_bar clock -e hhmm 1000
status_bar battery -e level 100 -e plugged false
status_bar network -e wifi show -e level 4 -e mobile hide
status_bar notifications -e visible false

# Before Android 10, Gradle does not always find a folder on the device for the pictures of the screens.
set --
if [ "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" -lt 29 ]; then
  folder=/sdcard/Android/data/com.kiroku.app.debug/files/test_data
  set -- "-Pandroid.testInstrumentationRunnerArguments.additionalTestOutputDir=${folder}"
fi

# A test that hangs would only end with the time limit of the job, and nobody would know where.
if ! timeout 20m ./gradlew connectedDebugAndroidTest "$@" --no-daemon --console=plain; then
  echo "The last tests, and what the app is doing if it still runs:" >&2
  adb logcat -d -s TestRunner AndroidRuntime ActivityManager | tail -n 80 || true
  adb root && adb wait-for-device || true
  adb shell 'kill -3 $(pidof com.kiroku.app.debug) && sleep 5 && cat $(ls -t /data/anr/* | head -n 1)' |
    sed -n '/^"main"/,/^$/p; /^"Instr/,/^$/p' | head -n 160 || true
  exit 1
fi

# Gradle does not say how many tests ran, and without any it succeeds as well.
find app/build -path '*androidTest-results*' -name 'TEST-*.xml' -exec grep -ho '<testsuite [^>]*' {} +
