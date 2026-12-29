#!/usr/bin/env bash
# Runs the instrumented tests on a fresh emulator. Needs ANDROID_HOME and, for bearable speed, KVM.
set -euo pipefail
cd "$(dirname "$0")/../.."

api=34
image="system-images;android-$api;google_apis;x86_64"
name=ci
tools="$ANDROID_HOME/cmdline-tools/latest/bin"
adb="$ANDROID_HOME/platform-tools/adb"

# "yes" ends with an error once sdkmanager stops reading, which is fine.
(yes || true) | "$tools/sdkmanager" --licenses > /dev/null
"$tools/sdkmanager" emulator platform-tools "$image" > /dev/null
echo no | "$tools/avdmanager" create avd --force --name "$name" --package "$image" --device pixel_6

"$ANDROID_HOME/emulator/emulator" -avd "$name" -no-window -no-audio -no-boot-anim -no-snapshot \
    -gpu swiftshader_indirect -camera-back none &
emulator=$!
trap 'kill "$emulator" 2> /dev/null || true' EXIT

timeout 300 "$adb" wait-for-device
timeout 300 bash -c "until [ \"\$('$adb' shell getprop sys.boot_completed | tr -d '\r')\" = 1 ]; do sleep 2; done"
for setting in window_animation_scale transition_animation_scale animator_duration_scale; do
    "$adb" shell settings put global "$setting" 0
done

./gradlew :app:android:connectedDebugAndroidTest
