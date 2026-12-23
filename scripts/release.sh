#!/usr/bin/env bash
# Builds the signed release APK and checks it before anyone installs it. Publishes nothing.
#   scripts/release.sh        # writes build/release/nlauncher-<version>.apk
# The key and its password stay on the owner's Mac; docs/RELEASE.md says where and how to restore them.
set -euo pipefail

cd "$(dirname "$0")/.."

store="$HOME/.config/nlauncher/release.p12"
fail() { echo "release: $*" >&2; exit 1; }

[ -z "$(git status --porcelain)" ] || fail "uncommitted changes; a release is built from a commit"
[ -f "$store" ] || fail "no release key at $store (see docs/RELEASE.md)"
password="$(security find-generic-password -s nlauncher-release-key -w)" || fail "no nlauncher-release-key in the Keychain"
# Publishing makes the version's tag on GitHub, so this checkout may not have it yet.
git fetch --quiet --tags origin || fail "cannot read the released versions from origin"
sdk="${ANDROID_HOME:?release: set ANDROID_HOME}"
build_tools="$(printf '%s\n' "$sdk"/build-tools/* | sort -V | tail -1)"

# No configuration cache: it would write the password under .gradle/.
ORG_GRADLE_PROJECT_nlReleaseStoreFile="$store" ORG_GRADLE_PROJECT_nlReleasePassword="$password" \
  scripts/gate.sh :app:assembleRelease --no-configuration-cache

apk=app/build/outputs/apk/release/app-release.apk
expected="$(cat scripts/release-certificate.sha256)"
certificates="$("$build_tools/apksigner" verify --print-certs "$apk")" || fail "$apk is not signed correctly"
actual="$(sed -n 's/.*certificate SHA-256 digest: //p' <<< "$certificates")"
[ "$actual" = "$expected" ] || fail "signed by $actual, expected $expected"

badging="$("$build_tools/aapt2" dump badging "$apk")"
if grep -q '^application-debuggable' <<< "$badging"; then fail "$apk is debuggable"; fi
version="$(sed -n "s/^package:.* versionName='\([^']*\)'.*/\1/p" <<< "$badging")"
[ -n "$version" ] || fail "$apk has no version name"
if git rev-parse -q --verify "refs/tags/v$version" >/dev/null; then
  [ "$(git rev-parse "v$version^{commit}")" = "$(git rev-parse HEAD)" ] || fail "v$version is already tagged on another commit; raise the version"
fi

mkdir -p build/release
cp "$apk" "build/release/nlauncher-$version.apk"
echo "release: build/release/nlauncher-$version.apk"
grep '^package:' <<< "$badging"
