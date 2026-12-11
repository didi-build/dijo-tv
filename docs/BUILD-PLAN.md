# dijo-tv build plan

Last updated: 2026-12-09 (revision 4: Settings theme design locked; M8 step 2 done). Deadline: 2026-12-25.

Sources of truth:

- **Architecture:** [ARCHITECTURE.md](ARCHITECTURE.md). How the app is built.
- **Design:** the dijo-tv design canvas (claude.ai artifact). What every screen looks like.
- **Decisions:** [CONTEXT.md](CONTEXT.md). What has been decided, and when.

When they disagree, the newest decision wins, and the older document is fixed in the same change.

## Decisions

| # | Decision | Status |
|---|---|---|
| D1 | Favorites are local; the config only seeds them | **Decided 2026-12-07** |
| D2 | No server: config raw from GitHub, updates on GitHub Releases, weather from Open-Meteo. Repo goes public. Signing key as a GitHub secret | **Decided 2026-12-07** |
| D3 | Dates at Kojo's TV: spike visit **Dec 7**, install day **Dec 20–23** | Spike visit decided 2026-12-07; install day open |
| D4 | Make `didi-build/dijo-tv` public | **Done 2026-12-07.** History checked first: no keys or passwords on any branch |

## Milestones

Each milestone ends with something you can see working. Order matters: each one builds on the last.

| | Milestone | Ends with | Depends on | Target |
|---|---|---|---|---|
| M0 | Docs match the design | Architecture describes the screens on the canvas | D1, D2 | Done Dec 7 |
| M1 | Foundation | Empty app builds in CI, design tokens in code | M0 | Done Dec 7 (signing key moved to M6) |
| M2 | Home screen (local data) | Home, All apps drawer and Edit favorites run on the emulator from a bundled config | M1 | Code done Dec 7 (remote checks on the TV list) |
| M3 | Config and resilience | Home renders from the cached GitHub config; offline state works | M2 | Done Dec 7 |
| M4 | Settings | Settings sheet, Network, About and help, Switch back and Come back screens | M3 | Done Dec 7 (remote checks on the TV list) |
| M5 | System integration | Home capture, input switching and background updates, built on spike results | M4, spike visit | Done Dec 8 (all three confirmed on the test TV) |
| M6 | Release pipeline | Pushing a tag publishes a signed release a device installs | M1, D4 | Done Dec 8 (every push to main releases; 1.0.0 → 1.0.3 installed on the TV) |
| M7 | Hardening and install | On-device checklist passed, installed on Kojo's TV, handover note | M5, M6 | Installed on Kojo's TV (confirmed Dec 8); on-device checks and handover note still open |
| M8 | Lo-fi theme | Theme row in Settings (Default or Lo-fi); the animated cozy room follows the real time of day and weather | M7 (installed: ships as a normal remote update) | Started Dec 8 |

Buffer: Dec 24. Nothing new ships on Christmas Day.

### M0. Docs match the design (done)

- ARCHITECTURE.md revision 2: screens from the canvas, local favorites, Dijo Games as a plain app, GitHub-hosted config and updates, no server.
- CONTEXT.md decision log and README updated.

### M1. Foundation (done)

- 12 Gradle modules from §5.1, configured through convention plugins in `build-logic/`.
- `checkModuleGraph` fails the build on a forbidden layer dependency (verified by adding one on purpose).
- `:core:designsystem`: colors, bundled Manrope, text roles and metrics from the canvas. Sizes are written in canvas pixels and scaled to the screen (`236.cdp`), so the TV matches the canvas whatever Sony's density is.
- App shell with a placeholder screen; `versionCode` derived from the release tag; release signing from environment variables only.
- GitHub Actions CI: module graph, unit tests (build rules and canvas scaling), debug APK artifact. Green on GitHub.
- The signing key moved to the start of M6, the first step that needs it.

### M2. Home screen (local data)

- Header: clock, date, weather text, and the weather effect behind the clock (snow, rain, sun, cloudy). *(Step 1, done Dec 7.)*
- Favorites row: real app banners from the TV, focus that remembers its position, apps and inputs (PlayStation) as favorites, stored locally (`:data:favorites`). *(Step 2, done Dec 7: row, banners, focus and launch. Kept in memory until Edit favorites adds DataStore; input switching waits on Spike 004.)*
- All apps drawer: Recent, A–Z grid, Inputs, and hold OK to add or remove a favorite. *(Step 3, done Dec 7: header buttons focusable, Back closes the drawer and returns focus to the All apps button. Recent is in memory until step 4; the Inputs list is a sample until the config (M3) and Spike 004.)*
- Edit favorites mode: iPhone-style jiggle, pick up / move / drop, remove, add favorite. *(Step 4, done Dec 7: changes are a draft until Back = Done; favorites and Recent are saved on the TV with DataStore.)*
- Data comes from a bundled sample config, so this milestone needs no server.
- **Done when:** on the emulator, every Home, drawer and edit board on the canvas can be reached with a remote's arrows, OK and Back. Warm Home renders in ≤ 300 ms (overlay from Spike 001).

### M3. Config and resilience

- `:core:model` schema v1 and validation (pure Kotlin, unit tested). Unknown types are skipped. *(Step 1, done Dec 7.)*
- `:data:config`: cache first, ETag, keeps the last good config. *(Step 2, done Dec 7: built-in copy in the APK, favorites seed and input names from the config. The TV can only fetch it once the repo is public, D4.)*
- `:core:network` connectivity state (Online, Limited, Offline). *(Step 3, done Dec 7: config checks pause offline, fetch when the network returns, back off while GitHub fails.)*
- Offline home: the pill and "3 h ago" weather. *(Step 4, done Dec 7: live Open-Meteo weather for High Park, cached, "3 h ago" after an hour, hidden after 12 h; 15 weather looks drawn and screenshot-checked against the canvas board. The live API call is first checked on the TV: this build sandbox cannot reach Open-Meteo.)*
- `tv-config/config.json` and its JSON Schema in this repo; CI validates the config on every push. *(Step 1, done Dec 7: checked by the JSON Schema and by the app's own parser.)*
- Tested against a fake HTTP server (MockWebServer). *(Done for config and weather.)*
- **Done when:** with the network off, the app opens instantly from cache, matches the Offline board, and recovers on its own when the network returns.

### M4. Settings

- Settings sheet: Network card, TV settings and About and help tiles, update footer (up to date, downloading, ready to install).
- Network page, online and offline, with Sync now / Try again and Wi-Fi settings.
- About and help page, Switch back confirm (Keep is the default), and the Come back screen.
- **Done when:** every Settings board on the canvas can be reached with the remote and matches the design.

**How it is built (planned Dec 7):**

- `:feature:settings` never depends on `:feature:home` (same layer). Home gets the sheet as a slot: `HomeRoute(deps, settings = { onClose -> SettingsRoute(...) })`, filled in by `:app`.
- What M5 delivers is behind interfaces now, with honest stand-ins: `UpdateStatus` (up to date, downloading, ready) comes from `:data:update`, which reports "up to date" until M5; `HomeCapture` (is it on, switch back, open Accessibility settings) comes from `:system:homecapture`, which reports "on" until M5. Screenshots cover every state from given values.
- Real now: Sony settings and Wi-Fi settings intents, the config and weather status, Sync now, the version and the device line.

**Steps:**

1. **Settings sheet.** Gear opens it over Home; Back closes it and focus returns to the gear. Network card (summary from connectivity), TV settings tile (opens Sony settings), About and help tile, update footer in all three states. Screenshots: Settings, Settings offline, downloading, ready to install. *(Done Dec 7: also a Limited state (amber dot, "Can't reach GitHub"), which the canvas does not draw. Check for updates works against the M5 stand-in, which honestly reports up to date.)*
2. **Network page.** Four rows (Internet, Home screen setup, Updates, Weather) with status from the real config, weather and connectivity state; Sync now (online) / Try again (offline) refreshes config and weather; Wi-Fi settings. Screenshots online and offline. *(Done Dec 7: also Limited and a rejected config file in amber; "last online 3 hours ago" counts from when the connection dropped; Sync now also runs the update check.)*
3. **About and help, Switch back, Come back.** Version, remote tips, device line; Switch back opens the confirm with Keep focused, then calls `HomeCapture.switchBack()`; the Come back screen shows when dijo-tv is opened while Home capture is off. Screenshots of all three. *(Done Dec 7: dialogs draw their own scrim (.6 and .7, as on the canvas) in a full-screen window; Back on the confirm means Keep. The device code is the first 4 hex digits of a SHA-256 of the Android ID, so the ID itself is never shown. Until M5 the stand-in always reports Home capture on, so Come back never shows on the TV and Switch back does nothing yet.)*

### M5. System integration (needs spike results)

- `:system:homecapture`: the Home capture method Spike 002 proves. Switch back calls `disableSelf()`. Come back opens Accessibility settings.
- `:system:tv`: input switching, as Spike 004 proves. If Sony blocks it, the fallback opens Sony's own input picker.
- `:data:update`: check every 12 h, download quietly in the background, verify the SHA-256, then show the gear dot and the Install card. The confirm dialog depends on what Spike 003 shows.
- **Done when:** on Kojo's TV (or the spike visit's notes), Home, inputs and one full update cycle work.

**How it is built (planned Dec 7):** ordered by how much each part depends on the spike results, so work never waits on the visit.

1. **Background updates** (`:data:update`). Replaces `NoReleasesYet`. Reads `update.json` (§10.2) from `releases/latest/download`, every 12 h and on Check for updates; downloads a newer APK quietly, checks its SHA-256, then reports Ready to install (gear dot, Install card). Install hands the APK to Android's `PackageInstaller`. The manifest format is fixed here, so M6 only has to produce it. Tested against a fake server: no update, newer version, bad checksum, failed download that retries on the next check. *Spike 003 only changes what Install looks like (system dialog or not).* *(Done Dec 7: no release yet (404) counts as up to date; the APK's checksum is checked again just before Install; a ready APK survives restarts; the checks run for the whole process, so a download carries on during a show; after an update dijo-tv reopens itself. A real update cycle needs the release key and pipeline (M6).)*
2. **Input switching** (`:system:tv`). Lists HDMI inputs from `TvInputManager` and switches with the passthrough channel intent; if Sony refuses, opens Sony's own input picker. Both paths built; *Spike 004 picks the default.* *(Done Dec 7: ports are matched by their label ("HDMI 3"), never guessed; the picker actions are reported by developers, not documented, so they are checked on the TV. If Spike 004 shows the TV ignores direct switching, `tryDirect = false` makes the picker the default. Confirmed on the TV Dec 8: input favorites switch directly.)*
3. **Home capture** (`:system:homecapture`). The accessibility service with the method *Spike 002 proves*; Switch back calls `disableSelf()`; Come back shows when the service is off. Replaces `HomeCaptureUntilM5`. Starts once the spike results are recorded. *(Built Dec 7. Spike 002 result, tested with Projectivy's accessibility service on the TV: catching Home works reliably; no Google TV flash coming out of standby, a short one after a full restart, which is accepted. Both triggers from the spike: the Home key (no flash, when the TV lets the service see it) and Google TV's home window (backstop), one launch per press. The service is listed as “dijo-tv home button”; it never reads screen content. Confirmed on the TV Dec 8: Home opens dijo-tv. The toggle first needed the restricted-settings unlock (see M7). Still to confirm: that it stays on across a self-update.)*

### M6. Release pipeline

- First: create the **release signing key**. Store it as GitHub Actions secrets **and** in a password manager plus one offline copy (secrets cannot be read back), never in the repo (§10.3).
- GitHub Actions workflow on tag `vX.Y.Z`: test, build, sign with the release key from secrets, compute SHA-256, generate `update.json`, publish a GitHub Release with both files.
- `versionCode` derived from the tag, so it always increases.
- Pre-releases for testing; only full releases reach the TV.
- **Done when:** pushing a tag produces a release, and an older build on a device downloads it in the background, shows the gear dot, and installs it.

**How it is built (planned Dec 7, moved ahead of M5 step 3):** remote updates only reach a dijo-tv installed with the release key, so the sooner a release-signed build is on the TV, the sooner every fix ships without a visit.

1. **Release workflow.** `release.yml` on tags `vX.Y.Z` (full release) and `vX.Y.Z-label` (pre-release, never "latest", so the TV never sees it): the same checks as CI, a release build signed with the key from secrets, the signature checked, `update.json` written by a tested Gradle task from the same version the APK carries, then a GitHub Release with both files. Fails with a clear message while the key is missing. Proven here with a throwaway key; never the real one. *(Done Dec 7.)*
2. **Release key.** Generated on your computer (never in a cloud session), saved in GitHub secrets, a password manager and one offline copy. Then a pre-release tag proves the pipeline end to end. *(Done Dec 7: key made with `scripts/new-release-key.ps1`; fingerprint `41c89b84…51c3f1` pinned and cross-checked between the backup and the APK GitHub built. `v1.0.0-rc1` found a bug in the signature check (GitHub's newer apksigner prints a different label), fixed and proven by `v1.0.0-rc2`. `v1.0.0` published as the first full release.)*
3. **First release and update cycle.** `v1.0.0` installed on the TV (with Kojo's OK), then `v1.0.1` published: the TV downloads it quietly, shows the dot, and installs it. This is also the first run of a release (shrunk) build on a real device.

### M7. Hardening and install

- On-device checklist (§12): Home capture, inputs, update install, unplug-the-router test, restart test.
- Uninstall the Spike 001 and 002–004 apps from the TV.
- Install the release build, turn on the accessibility service, and allow "Install unknown apps" once.
  - **Restricted settings unlock (needs a computer, once per TV).** dijo-tv is installed from a file, so Google TV blocks its accessibility toggle (it flips straight back to off, with no message). Found and fixed on the test TV on Dec 8:
    1. On the TV: Settings › System › About › select Build 7 times; in Developer options turn on Wireless debugging and pair the computer (the port is random, e.g. `192.168.x.x:42379`).
    2. `adb connect <TV-IP>:<port>`, then `adb shell appops set app.dijo.tv ACCESS_RESTRICTED_SETTINGS allow` (without `--uid`: that form does not clear the block). `adb shell appops get app.dijo.tv ACCESS_RESTRICTED_SETTINGS` must print `allow`.
    3. Settings › Accessibility › dijo-tv home button › On. It now stays on.
    4. Turn Wireless debugging and Developer options off again.
- One real remote update after install (push a tag, nothing else), to prove the path end to end.
- Handover note for Kojo: the escape hatch, what the blue dot means, and who to call.
- **Done when:** Kojo's TV boots into dijo-tv, and one remote update has installed without a visit.

### M8. Lo-fi theme

The design is locked on the canvas: the anime cozy room (base), its time-of-day loop and the 12 weather boards. The source that draws them lives in `design/lofi/` (see its README).

**Decisions (Dec 8):**

- **Kojo picks the theme in Settings, and the choice is saved on the TV,** like favorites. The default is built into the app: **Default** (the current orbs). The theme no longer comes from the GitHub config; its unused `theme` field is removed (step 4).
- **The room is pre-drawn; only the small moving parts are drawn live.** Blur and layered light would be too slow to draw live on the TV, so the room is exported as finished images from the design source. The app draws the sky, clouds, rain, snow, drops, steam, lightning and the breathing dog live, with no blur.
- **Real time, not a loop.** The room follows the clock, today's sunrise and sunset, and the real moon phase. *(Dec 9: sunrise and sunset are worked out on the TV from the date and the weather location, not fetched from Open-Meteo. It works offline, and the weather call does not change.)*
- **Music stays in the backlog.** Choosing a music source is its own decision.
- **The speed check on Kojo's TV happens later** (no visit needed to build). Lo-fi ships with Default selected, so nothing changes on his screen until someone picks it. Developer mode (step 5) gives real numbers at the next visit, or when Kojo tries it with his OK. *(Dec 9: the hidden speed readout became a visible Developer mode switch in About and help.)*

**Steps:**

1. **Export the room images.** `design/lofi/export/build.sh` renders 30 layers from the design source into `feature/home/src/main/assets/lofi/` (1.1 MB of WebP plus `manifest.json`), then puts them back together and checks the result against the board (mean difference under 1.5 of 255 for every time of day). The room is split around the dog's body (back, body, front) so he can breathe; light the weather changes (window light, sun shadows, lamps, daylight wash) is kept in separate layers. *(Done Dec 8. Not carried over: the gentle sway of the curtains and plants, which would need many more layers. The dog's breathing, steam, clouds and weather all stay animated.)*
2. **Scene logic** (pure Kotlin, unit tested): from the time, sunrise, sunset and weather code, work out how much of each time of day is showing, the sun's position, the moon phase and which of the 12 weather looks applies, with each look's settings from the manifest. *(Done Dec 9, in `feature/home/.../lofi/`:*
   - *`SunTimes`: NOAA's equations, within 2 minutes of the published Toronto times. It also handles midnight sun and polar night.*
   - *`DayCycle`: night eases into dawn over the hour before sunrise. Dawn holds 15 minutes, then eases into day over 75. Day eases into dusk over the 75 minutes before sunset. Dusk holds 15 minutes, then eases into night over 60. The easing curve is the design's.*
   - *`MoonPhase`: the design's formula, within a day of published new and full moons.*
   - *`LofiWeather`: the header's 15 conditions fold into the 12 looks. A test checks every weather code against the codes each board lists.*
   - *`LofiScene`: the design's weather adjustments ported, then blended by time of day. Every value is checked against the design source for all 12 looks at all four times of day (`design/lofi/export/parity.sh` writes the fixture).)*
3. **Draw the scene** in `:feature:home`: layers composed into a cached image that is redrawn only when the light changes, plus the live sky and moving parts. Screenshot tests against the canvas boards; smooth on the emulator.
   - *3a. The room (done Dec 9).* `RoomPlan` (pure Kotlin, unit tested) picks the images and their strength from the scene; `LofiRoom` draws them. The room behind the dog, in front of him, and the light go into three images, redrawn only when the plan changes; the dog's body is drawn live between them. Screenshots over the design's own sky match the board renders as closely as the export's check (mean difference 1.3 to 1.7 of 255). Night differs only where the design's real moonlight (5 to 30% by phase) replaces the export's full-strength placeholder. The sun shadows are now two layers, because the weather weakens the pots' shadows and the contact shadows differently. Not yet: the lamp light the weather adds by day (a small glow, not in any exported image).
   - *3b. The live sky (done Dec 9).* `LofiView` draws the room with its sky: the four sky gradients, the sun on its path, the moon in its real phase, twinkling stars, clouds drifting at their own speeds (coloured by the time of day with the design's CSS filters, as exact colour matrices), roofs and city lights. The design's blurred glows are drawn as radial gradients worked out to the same soft edge, so nothing is blurred live. The sky's colours, sun and moon are cached with the room; stars and clouds are drawn each frame. Screenshots match the board renders (mean difference in the window about 2 of 255 at dawn, day and dusk; at night the reference has no moon, the app draws it).
   - *3c. Weather in the window (done Dec 9).* Overcast sheet with drifting masses, the sun and moon glowing through, extra clouds, the storm's bolt and flash, snow on the roofs and sill, fog, rain, snow and sleet, drops on the glass and drops running down. Each look's shapes (every streak, flake and drop) are recorded from the design source by the export (`layout` in the manifest; recording leaves all 12 boards byte-identical), so the app draws the same picture. Screenshots match the design's boards at the same moment: mean difference in the window 1.4 to 3.7 of 255 across eight weather and time-of-day pairs. The roof snow is now exported ungraded, so the app's grade is not applied twice. Not carried over: the floor's light patches blur more under grey skies (small).
   - *3c (rest). Steam and the breathing dog (done Dec 9).* `RoomMotion` (pure Kotlin, unit tested) ports the design's breath (4.6 s: in, hold, out), the body's swell from the cushion, the head's lift and nod, and the four steam wisps (rise, widen, sway, fade, each on its own delay). The head is cut out of the front image with the exported mask and drawn on its own, so it moves with the breath. Steam is drawn live in the room's light. A screenshot 2 s in matches the design at the same moment (mean difference around the mug and dog 1.4 of 255); the design's wisps are slightly softer.
   - *3d. On Home behind a switch (done Dec 9, except the emulator check).* `HomeTheme` (Default or Lo-fi) reaches Home through `HomeDependencies.theme`; the app passes Default until the Settings row (step 4), so nothing changes on the TV. `LofiBackground` takes the clock, the weather location and the shown weather; `LofiMoment` rounds the light and moon so a new frame is drawn only when the picture would visibly change (about once a minute while the light changes, rarely otherwise). Frames (`LofiFrame`) are drawn off the main thread and swapped in when ready, so a rebuild never stalls the animation. The moving parts run on seconds since local midnight, so the clouds do not start over each time Home opens. Without a location the day runs from 7:00 to 19:00.
     - *Memory.* The first estimate (50 MB) was wrong: all images decoded came to 93 MB and the caches to 58 MB. Now a time of day's full-screen images are decoded only while it shows and let go after; the window's caches cover only the glass and the head's cache only the head. About 65 MB with one time of day on screen, about 85 MB while two cross-fade, plus one set of caches (about 30 MB) for a moment while a new frame replaces the old.
     - *Not done here: smoothness on the emulator.* This cloud session cannot run an Android emulator. Developer mode (step 5) gives the real numbers on the TV; an emulator run on the user's computer can come before that.
4. **Theme row in Settings,** saved on the TV with DataStore; remove the config's `theme` field and update ARCHITECTURE.md. *(Done Dec 9: `:data:preferences` saves the theme (a name this version does not know reads as Default); Home shows its plain background for the moment it takes to read. The row and page match the locked boards (text within a few px); the Lo-fi preview is the board's own picture. The config's `theme` field is gone from the model, the file and the schema; an older config that still has it loads as before, and the installed app reads a config without it as before.)* Design locked Dec 9 (canvas boards "Settings sheet · LOCKED Dec 9" and "Settings › Home screen theme · LOCKED Dec 9"; copies in `design/lofi/boards/SettingsTheme*.dc.html`):
   - A full-width **Home screen theme** row between the Network card and the two tiles: a small preview of the theme in use, its name large, a one-line description, and a chevron.
   - OK opens the **Home screen theme** page (like Network): one full-width row per theme with a large preview, name and description; the one in use has a check and a green "In use". OK switches at once, with no confirm, and Home changes live behind the sheet. Back returns to the theme row.
   - The sheet order becomes: Network card, theme row, TV settings and About and help, Use this TV's location, update footer. Everything fits without scrolling.
5. **Developer mode, then ship** with Default selected; check on the TV at the next visit.
   - A **Developer mode** switch in About and help, always visible, saved on the TV (DataStore), off by default. Design it on the canvas first (the switch in About, and the Home panel) and lock it.
   - On, a small see-through panel in a corner of Home, over either theme: frame rate, slowest frame and dropped frames over the last 10 s; the last Lo-fi frame's draw time and memory in use; the time-of-day mix and weather look; app version, theme, weather age, and where the location comes from (TV or config; the neighbourhood name, never coordinates).
   - It changes nothing else. If Kojo switching it on becomes a problem, hide it better then.
   - Design locked Dec 9 (`design/lofi/boards/SettingsAboutDev`, `HomeDevPanel`): the switch sits above Switch back; the panel sits top right, below the cast name.
   - Built in three pieces: (1) the switch, saved on the TV — **done**; (2) the panel on Home (frames over 10 s, memory, weather age, location source, app and theme) — **done**; (3) the Lo-fi numbers (draw time, memory, light mix) — **done**. At 1080p the room should report about 61 MB (images 32 · caches 29) for one time of day and 77 MB in a cross-fade; the panel's headline is the whole app's memory.
   - Done alongside: on Lo-fi the clock has no weather animation, since the window shows the weather.
   - *Shipped Dec 9 as v1.0.6* (merged to main; Default selected, Developer mode off). Waiting for the user to install it on Kojo's TV in person.

**Next:**

- **Theme music** (decided Dec 9, not started). One short clip per theme, built into the app, looped while that theme's Home shows. Lo-fi gets one; a future theme brings its own. Several clips per theme may come later, not now.
  1. *Pick the track* — **done Dec 9**: **Still Life** by Holizna (CC0), chosen by the user from 13 CC0 tracks Claude gathered from Free Music Archive and OpenGameArt.
  2. *Cut the loop* — **done Dec 9**: 4 bars, 12.55 s, crossfaded at the join, 152 KB OGG at `feature/home/src/main/assets/music/lofi.ogg`. Source, licence and how it was cut: `design/lofi/music/SOURCE.md`.
  3. *Play it* — **built Dec 9** (design locked Dec 9: canvas board "Home · theme music button · LOCKED Dec 9", copy in `design/lofi/boards/HomeMusic.dc.html`). `feature/home/.../music/`: the rules (`musicStatus`, unit tested), a gapless looping player with audio focus and fades (`ThemeMusicPlayer`; since Dec 10 the clip is decoded into memory and fed to an AudioTrack without a gap, as MediaPlayer left a silence at the join on the TV), and `rememberThemeMusic`, which follows Home's activity being in front. Up from the favorites goes to All apps, as before. *To check on the TV: the loop has no gap, the fades, stopping for apps and casting, and not starting over other sound.*
     - **A music button in the header,** just left of All apps, shown only on a theme that has music (Lo-fi). OK switches the music on or off; off, the icon has a line through it. Saved on the TV; **off by default**, so sound never starts by surprise.
     - **Plays** only while Home is on screen with that theme and nothing else is playing; it keeps playing while Settings or All apps is open over Home. *(May change with the media player widget.)*
     - **Stops** when an app or HDMI input opens, a phone casts, another app plays sound, or the screen turns off; it comes back on return to Home. It never competes with other sound.
     - **Volume:** about a third of the TV's own volume, so the remote still controls it. Fades in over 3 s when it starts and out over 1 s when it stops; no fade inside the loop.
     - **Credit** in About and help: "Music: Still Life by Holizna (CC0)".
     - **Developer mode** gets a Music row: playing, or why not.
- **Polish from Kojo's TV** (Dec 10, on site; each change released on its own so the user can install and check it there).
  - *Speed test passed* on v1.0.7, Lo-fi mid cross-fade (Dusk 77%, Day 23%): 60 fps, slowest frame 17 ms, 0 dropped in 10 s, room redraw 325 ms off the main thread, memory 152 MB (images 51, caches 29).
  - *Clouds and sun glide* (built Dec 10). Clouds were drawn at whole pixels and hopped one at a time; they keep the fraction now. The sun was baked into the sky image, redrawn about once a minute, so it jumped; it is now its own image placed every frame at the live time of day (`LofiView`'s `light`). *To check on the TV: clouds slide without stepping; the sun moves without jumps.*
  - *Slower sky* (built Dec 10): clouds and overcast masses drift at half the design's pace (`SkyMath.DRIFT_PACE`), at the user's request.
  - *Developer mode measures headroom and start-up* (built Dec 10). Two rows: **Frame work**, the average ms per frame on the app's threads and on the GPU against the screen's frame time (Android's frame metrics; fps alone stops at 60 so it cannot show the room to spare), and **Cold start**, from Android starting the app to the Lo-fi room's first frame, and how long ago (a fresh time after returning from an app means Android had closed the launcher). These decide whether the curtains and plants can sway again, and what to do about Home starting without its room.
  - *First readings of the new rows* (v1.0.9 on the TV, Lo-fi at dusk). Settled: 60 fps, Frame work 7.3 ms app and 10.9 ms GPU of 16.7, so the GPU is the tighter side, at about two thirds of a frame: there is not room for the sway. The first seconds after opening: 49 fps, 33 dropped, 20.9 ms app, the first room redraw 983 ms (325 ms later). Cold start read 19.6 s, but it was timed from the process starting, which the TV can do long before Home shows; it is now timed from Home asking for the room.
  - *Home never pops in after a cold start* (built Dec 10; follows "seamless over effects" in CONTEXT). Each time Home goes out of view (an app opens, the screen turns off), the room as it looked is saved on the TV as one JPEG (about 190 KB at 1080p, `RoomSnapshot`). On the next cold start that picture shows within a moment and the live room fades in over it in 0.9 s, instead of the plain background and a pop. Only the very first run has nothing to show. The Cold start row gives both times ("0.3 s, live 2.4 s"). *To check on the TV: turn the TV off and on (or let a big app close the launcher) and watch Home appear.* Next, if Cold start shows the launcher being closed often: let go of the room's memory while Home is hidden.
  - *Theme music loops without a gap* (built Dec 10). On the TV the loop had a short silence at the join: the cut was clean, the gap came from MediaPlayer restarting the file. Now the clip is decoded once into memory (about 2.2 MB) and a small thread feeds it to an AudioTrack, wrapping from the last sample straight to the first (`LoopFeed`, unit tested). *To check on the TV: no silence at the join (every 12.5 s).* A track like "Rose" (freetouse.com) comes later: its free licence covers videos with credit, apps only under the paid Commercial licence, so the plan is CC0 tracks that sound like it.
  - *Less GPU and memory: the room in one image* (built Dec 10, step 1 of 3 towards bringing back the sway). The room was copied as three full-screen layers each frame (behind the dog, in front of him, and its light). Now the whole room, lit, is one image; the light that falls through the window, where it also lies on the moving sky, is drawn live over the glass only; and the dog breathes inside a small patch (about 230 x 125 px at 1080p) holding the room's layers around him. Drops on the glass are skipped when there are none. The picture is unchanged (every Lo-fi screenshot within 4 of 255 of the previous version); the room's caches went from about 30 MB to 15 MB. *To check on the TV: Frame work's GPU number (10.9 ms before).* Next: (2) let go of the room's memory while Home is hidden, (3) the sway, a piece at a time, starting with the curtains and the plant hanging in the window.
  - *The room wakes up* (built Dec 10; board `design/lofi/boards/HomeWakeUp.dc.html`, locked). After a cold start, Home fades up from black in 0.6 s with the header and favorites (once per process, any theme). The still picture of the room holds, and OK already works, until the live room underneath has drawn steadily for about a second, at most 4 s after Home asked for it (`WakeHold`, unit tested). Then the live room cross-fades in: 0.9 s from the saved picture, 1.5 s from a built-in one. The first run, with no saved picture yet, shows one of four built-in pictures (dawn, day, dusk, night, about 150-200 KB each in `assets/wake/`), chosen by the clock (`BuiltInRoom`; re-rendered with `DIJO_RECORD_WAKE=1`). Every still has a blank sky, at the user's request: only its colours, with no sun, moon, stars, clouds or falling weather, so all of them fade in with the live room instead of jumping from where the still had them. *To check on the TV: a cold start fades up, holds still, then the room comes alive with no jump; the first run after a fresh install shows the built-in picture.*
  - *The curtains and plants sway again* (built Dec 11, after v1.0.14 read smooth on the TV: 55-60 fps, 4.2 ms GPU). All seven pieces the design sways (both curtains, the plant in the window, the bird of paradise, the fiddle-leaf fig, the monstera, the corner plant) turn ±1.5° about their own points, at the design's speeds (5 to 11 s each way, `RoomMotion.sway`). The export cuts each piece out and groups the ones whose swing overlaps into clusters (the left side is one; the right curtain and the corner plant stand alone). In a cluster's box the room keeps only what is behind the pieces, and the slices drawn between and in front of them (pots, the beanbag) are their own images, so every piece keeps its depth. The light is laid over each box live, because the pieces move under it. Put back together at rest, every time of day matches the board as well as before or better (`pack.py --verify`: day 1.36 of 255, was 1.44). The room's filter brightens it 1.22x by day, which a sheer curtain on its own cannot show, so `pack.py` gives each piece the strength it has in place. Memory: about 12 MB more (59 MB for one time of day at 1080p, 76 MB in a cross-fade). *To check on the TV: the pieces sway smoothly; Dropped stays near 0 and Frame work's GPU number stays well under 16.7 ms.* If the TV struggles, the cheapest cut is the light over the left box (about half a screen a frame), which could be baked into the pieces when the frame is built. Step 2 (letting go of the room's memory while Home is hidden) is still to do.
  - *The room lets go of its memory while Home is hidden* (built Dec 11, step 2). When Home goes out of view (an app opens, the screen turns off), the Lo-fi room saves its picture as before, then drops its images and caches there and then, and asks for a garbage collection so the memory goes back to the TV. Only the picture is kept (about 8 MB at 1080p), to cover the room when Home comes back: it shows at once and the live room wakes up over it, as after a cold start but without the fade from black. Compose stops recomposing while Home is hidden, so this cannot be done by leaving the composition: the room's heavy parts live in a small holder (`LiveRoom`) cleared straight from the lifecycle's stop, and the composition keeps only small values (`LiveRoomTest`). Developer mode's new **Memory away** row shows what the app held a moment after Home was last left (`RoomAway`). *To check on the TV: open an app, come back, and read Memory away against Memory; coming back shows the room at once, then it comes alive.*
  - *Quieter theme music* (Dec 11): a fifth of the TV's volume instead of a third (about 4 dB down; `MUSIC_VOLUME`), at the user's request. Sway readings on v1.0.15, settled at night: 60 fps, 0 dropped, 8.0 ms app and 11.6 ms GPU of 16.7.
  - *Memory readings on v1.0.16* (Dec 11): Memory 138 MB with Home showing, Memory away 73 MB, so leaving gives back about 65 MB. Coming back felt very smooth to the user: 40 ms of app work for about a second while the room is rebuilt under its picture, then 9.6 ms app and 11.2 ms GPU.
  - *Smoother first seconds* (built Dec 11). Home dropped frames as it opened (v1.0.15: 54 fps, 38 dropped, slowest 167 ms) before settling at 60 fps. Three likely causes, each fixed: (1) the room's decoding and drawing ran on the shared pools at normal priority, next to Home's own frames; it now runs on one thread of its own at a low priority (`RoomWork`). (2) The first frame to show the live room stopped to send about 30 MB of images to the GPU; each frame's images, and the covering picture, are now sent ahead in the background (`LofiFrame.prepareToDraw`). (3) The app's own code ran slowly until the JIT warmed up; a profile (`app/src/main/baseline-prof.txt`) has the TV compile it ahead of time, when it is idle after an update, so (3) shows only from the second day. The room may take a little longer to come alive under its picture. *To check on the TV: open Developer mode, leave Home for an app, come back, and read Dropped and Slowest frame in the first 10 s (38 and 167 ms before).*
  - *Readings on v1.0.18* (Dec 11): settled at night, 60 fps, 1 dropped, 8.5 ms app and 10.4 ms GPU; cold start 0.5 s, live 1.7 s (as before). Coming back from an app: 8-12 dropped, slowest 100 ms (38 and 167 ms before), all under the still picture, so it felt seamless; the room's redraw now takes 1.1-1.7 s at its low priority, hidden by the picture. Memory 140 MB showing, 70 MB away.
  - *Theme music: the track stays, quieter again* (Dec 11). The user listened to CC0 tracks like "Rose", then simpler ambient ones (the "Lo-fi loop picker" artifact, rounds 2-4), and chose to keep Still Life, at about an eighth of the TV's volume instead of a fifth (about 4.4 dB down; `MUSIC_VOLUME`).
  - *Fix: TV settings would not open* (Dec 11, found on v1.0.19; probably there since Home capture went on, Dec 8). Pressing TV settings did nothing: Sony's settings panel appeared only after many tries. The likely cause: as the panel opens, Google TV's home comes forward behind it, and Home capture took that for a Home press and brought dijo-tv straight back over the panel. Now dijo-tv tells Home capture when it opens a settings page itself, and Google TV's home is ignored for 3 s after (`HomeTrigger.leftOnPurpose`, unit tested); the Home key still works. The pages also open over dijo-tv in its own task, so Back returns to dijo-tv and dijo-tv is what shows behind a panel. Covers TV settings, Wi-Fi, location, this app's page and Accessibility. *To check on the TV: TV settings opens on the first press; Back returns to dijo-tv; Home from inside Sony's settings returns to dijo-tv.*
  - *Fix, take 2: Settings' sub-menus* (Dec 11). v1.0.20 opened TV settings, but opening a sub-menu went back to dijo-tv: Google TV's home flashes behind each page as it opens, not only the first. The 3 s grace is replaced: from the moment dijo-tv opens a page until dijo-tv is back in front, Google TV's home counts as a Home press only if it stays in front for 1.2 s with no other window after it (`HomeTrigger.Shown.WAIT`, `homeStayed`, unit tested). The Home key still works at once. *To check on the TV: open several sub-menus in TV settings; Home from inside them returns to dijo-tv.* If a sub-menu still jumps back, next is a Developer mode readout of the windows Home capture sees.
  - *Fix, take 3, with a readout* (Dec 11). v1.0.21 broke the main settings page again: Google TV's home is reported after the settings panel as it opens, so it looked as if it had stayed in front. Guessing stops here. While a page dijo-tv opened is up (until dijo-tv is back in front, or the Home key is pressed), Google TV's home window is ignored completely; Home from there relies on the Home key, which this TV is believed to let the service see. Developer mode gets two rows (`HomeCaptureLog`): **Home button**, how the last Home press was caught ("key" or "home screen") and when, and **Windows**, the last three windows Home capture saw ("settings › home·skip › dijo"). *To check on the TV: TV settings and its sub-menus stay open; Home from inside them returns to dijo-tv, and Home button then reads "key". If Home from settings lands on Google TV instead, the TV does not show the key to the service, and the Windows row tells what it does show.*
- **Media player widget** (backlog): what is playing, on Home. Needs access to the TV's media sessions, so a research spike comes first. After theme music.
- **Pixel-art Lo-fi** (closed Dec 10: the speed test passed, see Polish above; kept here for the record): revisit only if the speed test on Kojo's TV shows Lo-fi struggling. A Dec 9 test showed that shrinking the current room does not give the look (it turns blurry and the dog is lost at 320 px wide), so it would mean new art made at a small size. Inspiration: an Instagram reel by shanef3d (a pixel-art bell in a forest pool). Before that, the cheaper fix is drawing the room's large layers at 720p.

## How each task is run

Each milestone is broken into implementation-ready task prompts when it starts. Each prompt covers what, why, how, constraints, and done-when. Tests are written at the seam named in §12. CI must be green before a task counts as done.
