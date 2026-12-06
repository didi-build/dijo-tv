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

No laptop or ADB needed. Each prototype measures itself and shows its numbers in an overlay at the bottom right of the screen:

- `last`: the most recent launch time, labeled `cold` (fresh process start), `create` (screen re-created in a running process) or `warm` (brought back from the background).
- `median ms`: the median of all recorded `cold` and `warm` launches (kept between runs).
- `since resume`: frames drawn, janky frames (Android JankStats) and the jank percentage since the screen was last shown, plus the display refresh rate.

The launch time ends when the UI thread finishes the first frame with real content (app banners decoded). The panel shows it one or two frames later, so the overlay slightly under-reads; slow-motion video is the ground truth for perceived speed.

Install: the **Downloader** app on the TV fetches each APK from a link. The first install asks to allow Downloader to install apps; turn that off again after the spike.

| Measure | How | Pass |
|---|---|---|
| Launch to fully drawn, cold | Settings → Apps → the spike app → Force stop, then open it from the Apps list. Read `last`. 5 runs; read the `cold` median | ≤ 1.0 s |
| Launch to fully drawn, warm | Open the spike app, press Home, open it again from the Apps list. 5 runs; read the `warm` median | ≤ 0.5 s |
| Remote press to screen (perceived) | Film the TV with a phone in slow motion; count frames from the button press to the full screen. Do the same for Google TV's own Home | No slower than stock |
| D-pad move smoothness | Open the app, then move through every tile for about 30 s (hold right on "Scroll test"). Read `since resume` | Janky frames < 5%; focus change looks instant |
| Row scroll | Hold right on "Scroll test"; slow-motion video | No visible stutter or jumps |
| Gut check | Use each for 2 minutes back to back with Google TV | "He would choose this over Google TV" |

Test order: N then H, or the other way round, but never both open at once (force stop the other one first) so they do not compete for memory.

## Decision rule

- H passes → hybrid architecture.
- Only N passes → native architecture.
- Neither passes → stop and rethink before any more building.

## Results

_To fill in after testing: a table of the measures above for H, N and stock, plus notes and videos._
