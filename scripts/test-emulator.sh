#!/usr/bin/env bash
set -euo pipefail
# A fresh, offline emulator only. Never target a developer's phone.
if [[ "${LOCAL_CI_EMULATOR:-0}" == 1 ]]; then
  [[ "$(uname -s)" == Linux && -r /dev/kvm && -w /dev/kvm ]]
  RUNNER_TEMP=$(mktemp -d)
else
  [[ "${GITHUB_ACTIONS:-}" == true && "${RUNNER_OS:-}" == Linux ]]
fi
export ANDROID_SERIAL=emulator-5554
export PATH="$ANDROID_HOME/emulator:$ANDROID_HOME/platform-tools:$PATH"
if adb devices | grep -q '^emulator-5554'; then exit 1; fi
image='system-images;android-34;google_apis;x86_64'
# Use the stable AVD manager independently of the runner's bundled SDK tools.
# Tools 22 can fail looking for a devices.xml that this system image lacks.
if [[ "${LOCAL_CI_EMULATOR:-0}" != 1 ]]; then
  sdkmanager "cmdline-tools;19.0" "emulator" "$image" >/dev/null
  sudo setfacl -m "u:$(id -un):rw" /dev/kvm
fi
export ANDROID_AVD_HOME="$RUNNER_TEMP/avd"
mkdir -p "$ANDROID_AVD_HOME"
"$ANDROID_HOME/cmdline-tools/19.0/bin/avdmanager" create avd --force --name release-check --package "$image" --device pixel_5 <<<no
test -f "$ANDROID_AVD_HOME/release-check.ini"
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
adb logcat -b crash -c
if ! python3 scripts/check-onboarding.py; then
  adb logcat -b crash -d -t 100 | grep -E 'AndroidRuntime|FATAL|Caused by:|Kotlin|com.example|SIGABRT|signal [0-9]+' | head -80 || true
  adb shell dumpsys activity exit-info com.osquareapps.weather | head -20 || true
  exit 1
fi
