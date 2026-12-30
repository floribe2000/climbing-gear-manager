#!/usr/bin/env bash
# Runs the instrumented tests on a fresh emulator. Needs ANDROID_HOME and, for bearable speed, KVM.
set -euo pipefail
cd "$(dirname "$0")/../.."

api=34
image="system-images;android-$api;google_apis;x86_64"
name=ci
tools="$ANDROID_HOME/cmdline-tools/latest/bin"
adb="$ANDROID_HOME/platform-tools/adb"
# Without this, avdmanager and the emulator can look for the device in different directories.
ANDROID_AVD_HOME=$(mktemp -d)
export ANDROID_AVD_HOME

# "yes" ends with an error once sdkmanager stops reading, which is fine.
(yes || true) | "$tools/sdkmanager" --licenses > /dev/null
"$tools/sdkmanager" emulator platform-tools "$image" > /dev/null
echo no | "$tools/avdmanager" create avd --force --name "$name" --package "$image" --device pixel_6

"$ANDROID_HOME/emulator/emulator" -avd "$name" -no-window -no-audio -no-boot-anim -no-snapshot \
    -gpu swiftshader_indirect -camera-back none &
emulator=$!
# The emulator writes files until its very end, so removing them too early can fail. That says nothing about the tests.
clean_up() {
    kill "$emulator" 2> /dev/null || true
    wait "$emulator" 2> /dev/null || true
    rm -rf "$ANDROID_AVD_HOME" || true
}
trap clean_up EXIT

deadline=$((SECONDS + 300))
until [ "$("$adb" shell getprop sys.boot_completed 2> /dev/null | tr -d '\r')" = 1 ]; do
    kill -0 "$emulator" 2> /dev/null || { echo "The emulator has stopped." >&2; exit 1; }
    [ "$SECONDS" -lt "$deadline" ] || { echo "The emulator did not start within 5 minutes." >&2; exit 1; }
    sleep 2
done
for setting in window_animation_scale transition_animation_scale animator_duration_scale; do
    "$adb" shell settings put global "$setting" 0
done

./gradlew :app:android:connectedDebugAndroidTest
