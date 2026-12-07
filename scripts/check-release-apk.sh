#!/usr/bin/env bash
# Checks a release APK before it is published: it is signed, and (once the release key exists)
# signed with *that* key. An update signed with any other key would download and then fail to
# install on the TV. Usage: check-release-apk.sh <apk> <expected-fingerprint-file>
set -euo pipefail
apk="$1"
expected_file="$2"

apksigner=$(ls -d "${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/opt/android-sdk}}"/build-tools/*/apksigner | sort -V | tail -1)
"$apksigner" verify "$apk"
actual=$("$apksigner" verify --print-certs "$apk" | sed -n 's/^Signer #1 certificate SHA-256 digest: //p' | tr -d ' :' | tr 'A-F' 'a-f')
echo "Signing certificate SHA-256: $actual"

if [[ ! -f "$expected_file" ]]; then
  echo "::warning::$expected_file is missing: the release key's fingerprint is not pinned yet (docs/RELEASING.md)"
  exit 0
fi
expected=$(grep -v '^#' "$expected_file" | tr -d ' :\n' | tr 'A-F' 'a-f')
if [[ "$actual" != "$expected" ]]; then
  echo "::error::Signed with the wrong key: got $actual, expected $expected"
  exit 1
fi
echo "Signed with the pinned release key."
