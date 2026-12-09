#!/usr/bin/env bash
# Writes the test fixture that keeps the app's scene logic in step with the design:
# every weather look's time-of-day keyframes, after the design's own weather adjustments (wx_vals).
#   design/lofi/export/parity.sh           (needs python3 only)
# Output: feature/home/src/test/resources/lofi/keyframes-by-weather.json, checked by LofiSceneTest.
set -euo pipefail
LOFI="$(cd "$(dirname "$0")/.." && pwd)"
REPO="$(cd "$LOFI/../.." && pwd)"
OUT="$REPO/feature/home/src/test/resources/lofi/keyframes-by-weather.json"
WORK="$(mktemp -d)"; trap 'rm -rf "$WORK"' EXIT
cd "$LOFI"
python3 -I make_weather.py >/dev/null
for w in clear partly cloudy fog drizzle rain heavyrain storm sleet flurries snow heavysnow; do
  WEATHER=$w DUMP="$WORK/$w.json" python3 -I weather.py boards/LofiPanorama.dc.html "$WORK/$w.html" >/dev/null
done
mkdir -p "$(dirname "$OUT")"
python3 -I - "$WORK" "$OUT" <<'PY'
import json, sys, os
work, out = sys.argv[1], sys.argv[2]
keys = ['clear', 'partly', 'cloudy', 'fog', 'drizzle', 'rain', 'heavyrain', 'storm', 'sleet', 'flurries', 'snow', 'heavysnow']
res = {k: json.load(open(os.path.join(work, k + '.json')))['keyframes'] for k in keys}
json.dump(res, open(out, 'w'), indent=1, ensure_ascii=False)
PY
echo "wrote $OUT"
