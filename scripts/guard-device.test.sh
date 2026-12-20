#!/bin/bash
# Run: bash scripts/guard-device.test.sh  (prints FAIL lines and a summary; exit 1 on any failure)
# Uses a fresh lock dir, never the real /tmp locks.
set -u
HERE="$(cd "$(dirname "$0")" && pwd)"
HOOK="$HERE/guard-device.sh"
ROOT="$(dirname "$HERE")"
NLAUNCHER_DEVICE_LOCK_DIR="$(mktemp -d)"
export NLAUNCHER_DEVICE_LOCK_DIR
L="$NLAUNCHER_DEVICE_LOCK_DIR"
fails=0; total=0
# t <session> <command> <expected exit> [cwd]
t() {
  total=$((total + 1))
  printf '%s' "{\"session_id\":\"$1\",\"tool_input\":{\"command\":$(printf '%s' "$2" | jq -Rs .)},\"cwd\":\"${4:-$ROOT}\"}" \
    | bash "$HOOK" 2>/dev/null
  got=$?
  if [ "$got" != "$3" ]; then fails=$((fails + 1)); echo "FAIL got=$got want=$3 [$1] :: $2"; fi
}
holder() { cat "$L/nlauncher-device-$1.lock/session" 2>/dev/null; }
check() {
  total=$((total + 1))
  if [ "$(holder "$1")" != "$2" ]; then fails=$((fails + 1)); echo "FAIL holder of $1 is '$(holder "$1")', want '$2'"; fi
}
age() { echo $(( $(date +%s) - $2 )) > "$L/nlauncher-device-$1.lock/time"; }

APK=app/build/outputs/apk/debug/app-debug.apk
# Reads never take or need a lock
t A 'adb -s emulator-5554 exec-out screencap -p > /tmp/x.png' 0
t A 'adb -s emulator-5554 shell dumpsys window | grep mCurrentFocus' 0
t A 'adb -s emulator-5554 logcat -d -b crash' 0
t A 'adb -s emulator-5554 shell getprop ro.build.version.sdk' 0
t A 'adb devices -l' 0
t A 'pgrep -fl "adb -s emulator-5554 install"' 0
check emulator-5554 ""
# Session A takes the emulator with an install
t A "adb -s emulator-5554 install -r $APK" 0
check emulator-5554 A
# Session B is blocked from every judged command while A holds it
t B "adb -s emulator-5554 install -r $APK" 2
t B 'adb -s emulator-5554 uninstall com.vijayabaskar.nlauncher.debug' 2
t B 'adb -s emulator-5554 shell input tap 100 200' 2
t B 'adb -s emulator-5554 shell "am start -n x/.Y"' 2
t B 'adb -d -s emulator-5554 shell cmd package set-home-activity x/.Y' 2
t B 'adb -s emulator-5554 shell pm clear com.vijayabaskar.nlauncher.debug' 2
t B 'cd e2e && npx e2e run tests/smoke.e2e.ts' 2
t B 'npm test' 2 "$ROOT/e2e"
t B 'scripts/merge-check.sh emulator-5554' 2
t B 'ANDROID_SERIAL=emulator-5554 adb shell input keyevent 3' 2
# ...but may still read it, and may drive another device
t B 'adb -s emulator-5554 shell dumpsys activity activities' 0
t B 'adb -s emulator-5556 shell input tap 1 1' 0
check emulator-5556 B
# A keeps using its own device
t A 'adb -s emulator-5554 shell input tap 1 1' 0
t A 'cd e2e && npx e2e run tests/home.e2e.ts' 0
# A heredoc body is text, not a command
t B $'cat > notes.md <<\'EOF\'\nDon\'t run this:\nadb -s emulator-5554 install -r app.apk\nEOF' 0
t B $'cat > notes.md <<EOF\nhi\nEOF\nadb -s emulator-5554 install -r app.apk' 2
# A changing adb call that names no device is refused
t A 'adb install -r app.apk' 2
t A 'adb shell input tap 1 1' 2
# A lock idle for 20 minutes is taken over; one used 19 minutes ago is not
age emulator-5554 $((19 * 60))
t B 'adb -s emulator-5554 shell input tap 1 1' 2
age emulator-5554 $((21 * 60))
t B 'adb -s emulator-5554 shell input tap 1 1' 0
check emulator-5554 B
# steal marks the lock idle, so the stealing session's next command takes it
bash "$HERE/device.sh" steal emulator-5554 >/dev/null
t A 'adb -s emulator-5554 install -r app.apk' 0
check emulator-5554 A
# release frees it for anyone
bash "$HERE/device.sh" release emulator-5554 >/dev/null
check emulator-5554 ""
t C 'adb -s emulator-5554 install -r app.apk' 0
check emulator-5554 C

for serial in emulator-5554 emulator-5556; do [ ! -d "$L/nlauncher-device-$serial.lock" ] || bash "$HERE/device.sh" release "$serial" >/dev/null; done
rmdir "$L"
echo "$((total - fails))/$total passed"
[ "$fails" -eq 0 ]
