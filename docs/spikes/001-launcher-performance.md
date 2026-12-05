# Spike 001: launcher performance, hybrid vs native

Status: planned. Test device: the target TV (see [CONTEXT.md](../CONTEXT.md)).

## Question

Can a launcher whose UI is a locally stored web page (hybrid) feel as fast as the stock Google TV launcher on this BRAVIA? If not, does a fully native Kotlin launcher?

## Why it matters

The architecture choice drives everything else:

- **Hybrid** (small Kotlin shell + web UI bundled on the device): most UI changes can update silently from the server; it matches the web stack used by Dijo Games. Risk: WebView speed and D-pad focus handling.
- **Native** (Kotlin + Jetpack Compose for TV): smoothest D-pad handling by default. Cost: every change is an APK update, and a new stack under deadline.

Performance is the top requirement. A slower-than-stock launcher fails the gift.

## Scope

Build two **throwaway** prototypes that draw the same screen. They are deleted after the spike; nothing is reused as production code without review.

Screen (identical in both):

- Header: clock and date (live), weather (static fake data, no network).
- Row of real installed apps: query launchable TV apps from the package manager and show their real banners/icons (realistic image loading). Selecting a tile launches the app.
- Row of 3 static tiles: "Laptop", "PlayStation", "Games" (no action needed in the spike).
- Background image at TV resolution.
- D-pad focus with a visible focus state (scale + highlight), 60 fps target.

Prototypes:

- **H (hybrid):** a single-Activity Kotlin app hosting a WebView. Web assets bundled in the APK and served locally (e.g. `WebViewAssetLoader`); no network on the render path. A small JS bridge returns the app list and launches apps. Keyboard/D-pad focus handled in web code (spatial navigation).
- **N (native):** a single-Activity Kotlin app using Compose for TV (`androidx.tv`) components.

Out of scope: Home-button capture, boot behavior, HDMI input switching, remote updates, real weather. Those are later spikes; the Home-capture mechanism was already shown to work with Projectivy, and it is the same for both options.

## Method

Install via ADB from a laptop on the same network (Developer options + USB/network debugging enabled on the TV, with the owner's OK). Measure H, N, and the stock Google TV launcher as the baseline.

| Measure | How | Pass |
|---|---|---|
| Launch to fully drawn, cold | `adb shell am force-stop <pkg>` then `adb shell am start -W -n <pkg>/<activity>`; read `TotalTime`; 5 runs, median | ≤ 1.0 s |
| Launch to fully drawn, warm | Same without force-stop (app in background); 5 runs, median | ≤ 0.5 s, and no slower than stock |
| Remote press to screen (perceived) | Film the TV with a phone in slow motion; count frames from key press to full screen; compare with stock Home | No slower than stock |
| D-pad move latency and smoothness | `adb shell dumpsys gfxinfo <pkg> reset`, move through all tiles for 30 s, then `dumpsys gfxinfo <pkg>`; read janky frames %. Also slow-mo video | Janky frames < 5%; focus change looks instant |
| Row scroll | Hold right on a long row; slow-mo video | No visible stutter or jumps |
| Memory | `adb shell dumpsys meminfo <pkg>` after 2 minutes of use | Recorded (informs sizing, no hard pass line) |
| Gut check | Use each for 2 minutes back to back with stock | "He would choose this over Google TV" |

## Decision rule

- H passes → hybrid architecture.
- Only N passes → native architecture.
- Neither passes → stop and rethink before any more building.

## Results

_To fill in after testing: a table of the measures above for H, N and stock, plus notes and videos._
