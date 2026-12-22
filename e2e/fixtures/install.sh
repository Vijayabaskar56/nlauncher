#!/usr/bin/env bash
# Builds the fixture app and installs it on one emulator: fixtures/install.sh <emulator serial>
set -euo pipefail

serial="${1:?usage: fixtures/install.sh <emulator serial>}"
case "$serial" in emulator-*) ;; *) echo "refusing $serial: not an emulator" >&2; exit 1 ;; esac

here="$(cd "$(dirname "$0")" && pwd)"
sdk="${ANDROID_HOME:?ANDROID_HOME is not set}"
tools="$(find "$sdk/build-tools" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -1)"
platform="$(find "$sdk/platforms" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -1)"
out="$(mktemp -d)"

"$tools/aapt2" link -I "$platform/android.jar" --manifest "$here/AndroidManifest.xml" -o "$out/unsigned.apk"
"$tools/zipalign" 4 "$out/unsigned.apk" "$out/fixture.apk"
# A key for this one build, so no machine's debug keystore is needed; the old copy goes first, since its key differs.
keytool -genkeypair -keystore "$out/key.jks" -storepass fixture -alias fixture -keyalg RSA -dname "CN=fixture" 2>/dev/null
"$tools/apksigner" sign --ks "$out/key.jks" --ks-pass pass:fixture "$out/fixture.apk"
adb -s "$serial" uninstall com.vijayabaskar.nlauncher.fixture >/dev/null 2>&1 || true
adb -s "$serial" install "$out/fixture.apk"
