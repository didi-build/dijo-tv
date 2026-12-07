#!/usr/bin/env bash
# Checks a release APK before it is published: it is signed, and (once the release key exists)
# signed with *that* key. An update signed with any other key would download and then fail to
# install on the TV. Usage: check-release-apk.sh <apk> <expected-fingerprint-file>
set -euo pipefail
apk="$1"
expected_file="$2"

apksigner=$(ls -d "${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/opt/android-sdk}}"/build-tools/*/apksigner | sort -V | tail -1)
"$apksigner" verify "$apk"
echo "Using $apksigner"
certs=$("$apksigner" verify --print-certs "$apk")
# The label differs between apksigner versions ("Signer #1 certificate SHA-256 digest:",
# "Signer (minSdkVersion=...) certificate SHA-256 digest:"), so match only its end.
actual=$(printf '%s\n' "$certs" | grep -i 'certificate SHA-256 digest:' | head -1 | sed 's/.*[Dd]igest:[[:space:]]*//' | tr -d ' :' | tr 'A-F' 'a-f' || true)
if [[ ! "$actual" =~ ^[0-9a-f]{64}$ ]]; then
  echo "::error::Could not read the signing certificate's SHA-256. apksigner said:"
  printf '%s\n' "$certs"
  exit 1
fi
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
