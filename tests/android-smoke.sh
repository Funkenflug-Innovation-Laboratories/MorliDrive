#!/usr/bin/env bash
set -euo pipefail

if [[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" != 1 ]]; then
    echo "The smoke test writes fixtures and changes settings on a disposable emulator."
    exit 1
fi

apk=app/build/outputs/apk/debug/app-debug.apk
test_apk=app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
app=at.mlautner.morlidrive.recovered
runner="$app.test/at.mlautner.morlidrive.SmokeInstrumentation"

run_phase() {
    local phase=$1 result
    result="$(adb shell am instrument -w -e phase "$phase" "$runner" | tr -d '\r')"
    printf '%s\n' "$result"
    grep -Fx "INSTRUMENTATION_RESULT: morlidrive=PASS $phase" <<< "$result"
}

echo "Install app and test APKs"
adb install "$apk"
adb install -t "$test_apk"
run_phase denied

echo "Grant precise location and, where required, Bluetooth"
adb install -r -g "$apk"
echo "Turn off Wi-Fi and unregister mobile data"
api="$(adb shell getprop ro.build.version.sdk | tr -d '\r')"
if [[ "$api" -le 26 ]]; then
    # Oreo protects the airplane-mode broadcast. This is a disposable emulator.
    adb root
    adb wait-for-device
    adb shell settings put global airplane_mode_on 1
    adb shell am broadcast -a android.intent.action.AIRPLANE_MODE --ez state true
    adb unroot
    adb wait-for-device
else
    adb shell svc wifi disable
fi
adb emu gsm data unregistered
echo "Apply tablet portrait configuration"
adb shell wm size 1200x1920
adb shell wm density 220
adb shell settings put system accelerometer_rotation 0
adb shell settings put system user_rotation 0
run_phase portrait

echo "Reinstall without clearing app data and apply landscape configuration"
adb shell am force-stop "$app"
adb install -r "$apk"
adb shell settings put system user_rotation 1
run_phase landscape
