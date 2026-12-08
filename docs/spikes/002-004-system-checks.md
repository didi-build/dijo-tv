# Spikes 002–004: Home capture, self-update, HDMI inputs

Status: built, ready to test (2026-12-06). Test device: the target TV (see [CONTEXT.md](../CONTEXT.md)). Code: branch `spike/002-004-system-checks`.

One throwaway test app, **Spike 2-4**, answers three questions from [ARCHITECTURE.md §11](../ARCHITECTURE.md#11-spikes-before-and-during-the-build). Every result is written to an on-screen log that survives restarts and updates, so no laptop is needed: photograph each log section.

The screen shows a colored bar with the running version: **blue = v1, orange = v2, green = v3**.

## Questions

| # | Question | Pass |
|---|---|---|
| 002 | Does our own accessibility service catch Home on this TV? Which method (A: react to Google TV's home window, B: catch the Home key, C: declare a Home app) works best? Does the process stay warm? | Home opens our screen every time, in ≤ 500 ms, with no or a barely visible Google TV flash; later presses show "warm" |
| 003 | Can the app update itself from inside? Does the second update skip the confirmation dialog? | v1 → v2 → v3 all succeed without a laptop; the dialog result is recorded either way |
| 004 | Can a third-party app list the HDMI inputs and switch to one? | The PlayStation and laptop inputs are listed, and pressing one switches the TV to it |

## Install

1. Optional: uninstall Spike H and Spike N (Settings → Apps).
2. Send `spike-2-4-v1.apk` to the TV with Send Files to TV and install it.
3. Open **Spike 2-4** from the Apps row.

## 002: Home capture

1. Press **Accessibility settings**, turn on **Spike 2-4 Home capture**, accept the warning, then go back to the app. The `home` log should say "service connected" and name the Google TV home package.
2. **What the TV delivers (capture off).** With Capture OFF, press Home once, then reopen Spike 2-4 from Apps. In the log, look for "HOME key seen by service" and "home window shown". Photo.
3. **Method A.** Select **Method A**, press **Capture: turn ON**. Open YouTube, then press Home. Note: did Google TV flash first, and for how long? Repeat 3 times. The log shows "Home → our screen drawn in … ms". Photo.
4. **Method B.** Select **Method B** and repeat step 3.
5. **Warm check.** Leave the TV in standby for 30+ minutes (or overnight). Turn it on, open any app, press Home. The new log line says COLD or warm. Photo.
6. **Method C (optional).** Press **Method C: ON**, then press Home. Does a "choose a home app" prompt appear, and what happens? Turn **Method C: OFF** afterwards.
7. Note which method felt best.

## 003: Self-update

1. Press **Allow installs**, allow Spike 2-4 to install apps, go back.
2. Press **Install v2**. If a confirmation dialog appears, choose Update. The screen should come back **orange (v2)**; if not, open Spike 2-4 from Apps. The `update` log says "updated WITH/WITHOUT confirmation dialog".
3. Press **Install v3**. Does a dialog appear this time? The screen should come back **green (v3)**. Photo of the log.
4. Check the Home capture still works on v3 (press Home once).

## 004: HDMI inputs

1. Photograph the list of inputs.
2. Press **Switch:** on the PlayStation input (HDMI 3), then on the laptop dock input (HDMI 1). Does the TV switch? Press Home to come back.
3. Photo of the `inputs` log.

## Clean up

- Turn **Capture OFF** and turn the accessibility service off (Settings → Accessibility), or uninstall Spike 2-4. The TV returns to Google TV.
- Turn off "install unknown apps" for Send Files to TV if it is no longer needed.

## Results

- **002 (Dec 7):** tested with Projectivy, which takes over Home through an accessibility service the same way. Catching Home works reliably on this TV. Coming out of standby there is no Google TV flash; after a full restart the Google TV logo shows briefly, which is accepted (no app runs that early). dijo-tv's own service ships in v1.0.3. Confirmed working on the TV Dec 8, after the one-time restricted-settings unlock over adb (Google TV blocks accessibility for apps installed from a file; see BUILD-PLAN M7).
- **003:** proven by the real app instead: v1.0.0 → 1.0.1 → 1.0.2 installed from inside dijo-tv and reopened itself.
- **004 (Dec 8):** confirmed in the real app (v1.0.3): selecting an input favorite switches the TV to that HDMI input. Direct switching stays the default (`tryDirect = true`); Sony's input picker remains the fallback.
