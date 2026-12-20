#!/usr/bin/env bash
# After a merge into an integration branch: does the merged head build, install and open Home?
#   scripts/merge-check.sh emulator-5554
# Runs the gate (scripts/gate.sh), installs the debug APK on the named emulator, starts the
# launcher, waits, and fails if the crash buffer names our package or the activity is not resumed.
# Saves a Home screenshot and prints its path. Emulators only: it refuses any other serial, so it
# can never touch the owner's phone.
set -euo pipefail

serial="${1:-}"
if [ -z "$serial" ]; then
  echo "usage: scripts/merge-check.sh <emulator serial>   (adb devices -l lists them)" >&2
  exit 64
fi
case "$serial" in
  emulator-*) ;;
  *) echo "merge-check: refusing $serial: only an emulator (emulator-NNNN) may be used" >&2; exit 64 ;;
esac

root="$(cd "$(dirname "$0")/.." && pwd)"
cd "$root"
package=com.vijayabaskar.nlauncher.debug
component="$package/com.vijayabaskar.nlauncher.LauncherActivity"
apk=app/build/outputs/apk/debug/app-debug.apk
adb_() { adb -s "$serial" "$@"; }

if ! adb_ get-state >/dev/null 2>&1; then
  echo "merge-check: $serial is not attached (adb devices -l)" >&2
  exit 1
fi

echo "== gate"
scripts/gate.sh

echo "== install on $serial"
adb_ install -r "$apk"

echo "== start the launcher"
adb_ logcat -b all -c
adb_ shell am force-stop "$package"
adb_ shell am start -W -n "$component" >/dev/null
sleep 5

failed=0
crash="$(adb_ logcat -b crash -d | grep -F -A20 "Process: $package" || true)"
if [ -n "$crash" ]; then
  echo "FAIL: the launcher crashed on start:" >&2
  echo "$crash" | head -40 >&2
  failed=1
fi
resumed="$(adb_ shell dumpsys activity activities | grep -E "topResumedActivity|mResumedActivity|ResumedActivity:" || true)"
if ! grep -qF "$component" <<<"$resumed"; then
  echo "FAIL: LauncherActivity is not resumed. Resumed now:" >&2
  echo "${resumed:-  (none)}" >&2
  failed=1
fi

shots="$root/build/merge-check"
mkdir -p "$shots"
shot="$shots/home-$serial-$(date +%Y%m%d-%H%M%S).png"
adb_ exec-out screencap -p > "$shot"
echo "Home screenshot: $shot"

if [ "$failed" -ne 0 ]; then
  echo "merge-check: FAILED on $(git rev-parse --short HEAD). Do not branch from this head." >&2
  exit 1
fi
echo "merge-check: passed on $(git rev-parse --short HEAD) ($serial)"
