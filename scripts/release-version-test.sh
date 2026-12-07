#!/usr/bin/env bash
# Tests for release-version.sh. Run: scripts/release-version-test.sh
set -euo pipefail
here="$(dirname "$0")"
fail=0
check() { # expected, then arguments
  local expected="$1"; shift
  local actual; actual=$("$here/release-version.sh" "$@" 2>/dev/null | tr '\n' ' ' || echo "ERROR")
  if [[ "$actual" == "$expected" ]]; then echo "ok    $*"; else echo "FAIL  $*: got '$actual', expected '$expected'"; fail=1; fi
}
check "tag=v1.2.3 version=1.2.3 prerelease=false " tag v1.2.3
check "tag=v1.0.1-rc1 version=1.0.1 prerelease=true " tag v1.0.1-rc1
check "ERROR" tag release-1
check "tag=v1.0.1 version=1.0.1 prerelease=false " next v1.0.0 v1.0.0-rc1 v1.0.0-rc2
check "tag=v1.0.10 version=1.0.10 prerelease=false " next v1.0.9 v1.0.2
check "tag=v1.0.10 version=1.0.10 prerelease=false " next v1.0.9 v1.0.10-rc1
check "tag=v1.1.1 version=1.1.1 prerelease=false " next v1.0.12 v1.1.0
check "tag=v2.0.1 version=2.0.1 prerelease=false " next v1.9.999 v2.0.0
check "tag=v1.0.0 version=1.0.0 prerelease=false " next
check "tag=v1.0.8 version=1.0.8 prerelease=false " next v1.0.07 other-tag
check "ERROR" next v1.0.999
exit $fail
