#!/usr/bin/env bash
set -euo pipefail
# A fresh, offline emulator only. Never target a developer's phone.
[[ "${GITHUB_ACTIONS:-}" == true && "${RUNNER_OS:-}" == Linux ]]
export ANDROID_SERIAL=emulator-5554
export PATH="$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$PATH"
if adb devices | grep -q '^emulator-5554'; then exit 1; fi
image='system-images;android-34;google_apis;x86_64'
sdkmanager "emulator" "$image" >/dev/null
sudo setfacl -m "u:$(id -un):rw" /dev/kvm
echo no | avdmanager create avd --name release-check --package "$image" --device pixel_5
emulator -avd release-check -port 5554 -no-snapshot -no-window -noaudio -no-boot-anim \
  -gpu swiftshader_indirect -no-metrics -cores 2 > "$RUNNER_TEMP/boot.log" 2>&1 &
pid=$!
trap 'kill "$pid" 2>/dev/null || true' EXIT
for attempt in {1..100}; do
  if ! kill -0 "$pid" 2>/dev/null; then tail -30 "$RUNNER_TEMP/boot.log"; exit 1; fi
  if [[ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" == 1 ]]; then break; fi
  sleep 3
done
[[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" == 1 ]]
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell cmd connectivity airplane-mode enable
adb shell svc wifi disable
adb shell svc data disable
adb install -t app/build/outputs/apk/standard/debug/*.apk
python3 scripts/check-onboarding.py
