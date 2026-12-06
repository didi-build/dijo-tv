#!/usr/bin/env bash
# Builds v3, then v2 (carrying v3), then v1 (carrying v2), all signed with one throwaway spike key.
# Output: out/spike-2-4-v1.apk is the one to install on the TV; it contains the next versions.
set -euo pipefail
cd "$(dirname "$0")"
KS="${KEYSTORE:-$PWD/spike.jks}"
if [ ! -f "$KS" ]; then
  keytool -genkeypair -keystore "$KS" -storepass spike-only -keypass spike-only -alias spike \
    -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=dijo spike" >/dev/null 2>&1
fi
mkdir -p out app/src/main/assets
rm -f app/src/main/assets/next.apk
for v in 3 2 1; do
  gradle --no-daemon -q --max-workers=1 :app:assembleRelease -PspikeVersion=$v -PkeystorePath="$KS"
  cp app/build/outputs/apk/release/app-release.apk "out/spike-2-4-v$v.apk"
  cp "out/spike-2-4-v$v.apk" app/src/main/assets/next.apk
done
rm -f app/src/main/assets/next.apk
ls -la out
