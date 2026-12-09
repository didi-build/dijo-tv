#!/usr/bin/env bash
# Rebuilds the Lo-fi scene assets the app draws from, and checks them against the design.
#   design/lofi/export/build.sh            (run from anywhere; needs python3 + Pillow + numpy, node + playwright)
# Writes feature/home/src/main/assets/lofi/ (WebP layers + manifest.json). Fails if the layers, put back together,
# no longer match the board.
set -euo pipefail
LOFI="$(cd "$(dirname "$0")/.." && pwd)"
REPO="$(cd "$LOFI/../.." && pwd)"
OUT="$REPO/feature/home/src/main/assets/lofi"
WORK="$(mktemp -d)"; trap 'rm -rf "$WORK"' EXIT
mkdir -p "$WORK/boards"
cd "$LOFI"
python3 -I make_weather.py >/dev/null
WEATHER=clear DUMP="$WORK/scene.json" python3 -I weather.py boards/LofiPanorama.dc.html "$WORK/boards/clear.html" >/dev/null
WEATHER=heavysnow python3 -I weather.py boards/LofiPanorama.dc.html "$WORK/boards/heavysnow.html" >/dev/null
# each weather's own shapes (rain, snow, drops, overcast masses, extra clouds), which the app draws live
mkdir -p "$WORK/wx"
for w in clear partly cloudy fog drizzle rain heavyrain storm sleet flurries snow heavysnow; do
  WEATHER=$w DUMP="$WORK/wx/$w.json" python3 -I weather.py boards/LofiPanorama.dc.html "$WORK/wx/$w.html" >/dev/null
done
node export/export.js "$WORK/boards" "$WORK/png"
rm -rf "$OUT"
python3 -I export/pack.py "$WORK/png" "$WORK/scene.json" "$OUT" --layouts "$WORK/wx" --verify "$WORK/png/ref"
# KEEP_REFS=<dir>: keep the reference renders (sky alone, whole scene), e.g. to compare the app against them
if [ -n "${KEEP_REFS:-}" ]; then mkdir -p "$KEEP_REFS" && cp "$WORK"/png/ref/*.png "$KEEP_REFS"/; fi
