# dijo-tv build plan

Last updated: 2026-12-07. Deadline: 2026-12-25.

Sources of truth:

- **Architecture:** [ARCHITECTURE.md](ARCHITECTURE.md). How the app is built.
- **Design:** the dijo-tv design canvas (claude.ai artifact). What every screen looks like.
- **Decisions:** [CONTEXT.md](CONTEXT.md). What has been decided, and when.

When they disagree, the newest decision wins, and the older document is fixed in the same change.

## Decisions needed before the build

| # | Decision | Recommendation | Blocks |
|---|---|---|---|
| D1 | **Who owns the favorites row?** The design lets Kojo add, remove and reorder favorites on the TV. The architecture says favorites come from the server config. | The config **seeds** the favorites on first run. Once Kojo edits them on the TV, his list wins and is stored on the TV. The config can force a reset by bumping `favoritesVersion` (rarely, and only with his OK). Everything else (Games link, inputs, weather, theme, update URL) stays server-owned. | M2, M3 |
| D2 | **Domain and server** (shared with Dijo Games). | Decide in the games session. dijo-tv only needs two static files and a token check. | M6 |
| D3 | **Dates at Kojo's TV:** one visit for Spikes 002–004, one for install day. | Spike visit by **Dec 12**. Install day **Dec 20–23**, leaving buffer before Christmas. | M5, M7 |

## Milestones

Each milestone ends with something you can see working. Order matters: each one builds on the last.

| | Milestone | Ends with | Depends on | Target |
|---|---|---|---|---|
| M0 | Docs match the design | Architecture describes the screens on the canvas | D1 | Dec 7 |
| M1 | Foundation | Empty app builds in CI, design tokens in code, release key made | M0 | Dec 8–9 |
| M2 | Home screen (local data) | Home, All apps drawer and Edit favorites run on the emulator from a bundled config | M1 | Dec 9–11 |
| M3 | Config and resilience | Home renders from the cached server config; offline state works | M2 | Dec 11–13 |
| M4 | Settings | Settings sheet, Network, About and help, Switch back and Come back screens | M3 | Dec 13–15 |
| M5 | System integration | Home capture, input switching and background updates, built on spike results | M4, spike visit | Dec 15–17 |
| M6 | Server side | `config.json` and `update.json` served with the device token | D2 | Dec 14–17 (parallel) |
| M7 | Hardening and install | On-device checklist passed, installed on Kojo's TV, handover note | M5, M6 | Dec 18–23 |

Buffer: Dec 24. Nothing new ships on Christmas Day.

### M0. Docs match the design

- Update ARCHITECTURE.md §5.2, §5.3, §7.1 and §8.2 to the canvas:
  - one favorites row fixed to the bottom
  - All apps drawer (Recent, A–Z, Inputs)
  - Settings sheet with Network and About and help pages
  - Edit favorites mode
  - pulsing gear dot for updates
  - Switch back and Come back screens
- Record D1 in CONTEXT.md.
- Rewrite the config schema example (§8.2) for the new layout: `favorites.seed`, `favoritesVersion`, `inputs`, `games`, `weather`, `updates`. No `rows`.
- **Done when:** someone reading only ARCHITECTURE.md would build what the canvas shows.

### M1. Foundation

- Gradle modules from §5.1, with empty implementations and the dependency directions enforced.
- `:core:designsystem`, with tokens taken from the canvas:
  - colors: `#0B0F1A` background, `#121726` sheet, `#8EA8FF` update blue, `#5BD6A5` online
  - type: Manrope, bundled
  - shapes: 14 px tiles, 18 px cards, 28 px round buttons
  - focus style: 3 px white border with lift
- GitHub Actions: unit tests and a debug APK build on every push.
- Create the **release signing key**. Store it in a password manager plus one offline backup, never in the repo (§10.3).
- **Done when:** CI is green on an empty app, and the key exists in two places.

### M2. Home screen (local data)

- Header: clock, date, weather text, and the weather effect behind the clock (snow, rain, sun, cloudy).
- Favorites row: real app banners from the TV, focus that remembers its position, Dijo Games and PlayStation tiles.
- All apps drawer: Recent, A–Z grid, Inputs, and hold OK to add or remove a favorite.
- Edit favorites mode: iPhone-style jiggle, pick up / move / drop, remove, add favorite.
- Data comes from a bundled sample config, so this milestone needs no server.
- **Done when:** on the emulator, every Home, drawer and edit board on the canvas can be reached with a remote's arrows, OK and Back. Warm Home renders in ≤ 300 ms (overlay from Spike 001).

### M3. Config and resilience

- `:core:model` schema v1 and validation (pure Kotlin, unit tested). Unknown types are skipped.
- `:data:config`: cache first, ETag, keeps the last good config.
- `:core:network` connectivity state (Online, Limited, Offline).
- Offline home: the pill, "3 h ago" weather, and the Games tile showing "Needs internet".
- Tested against a fake server (MockWebServer).
- **Done when:** with the network off, the app opens instantly from cache, matches the Offline board, and recovers on its own when the network returns.

### M4. Settings

- Settings sheet: Network card, TV settings and About and help tiles, update footer (up to date, downloading, ready to install).
- Network page, online and offline, with Sync now / Try again and Wi-Fi settings.
- About and help page, Switch back confirm (Keep is the default), and the Come back screen.
- **Done when:** every Settings board on the canvas can be reached with the remote and matches the design.

### M5. System integration (needs spike results)

- `:system:homecapture`: the Home capture method Spike 002 proves. Switch back calls `disableSelf()`. Come back opens Accessibility settings.
- `:system:tv`: input switching, as Spike 004 proves. If Sony blocks it, the fallback opens Sony's own input picker.
- `:data:update`: check every 12 h, download quietly in the background, verify the SHA-256, then show the gear dot and the Install card. The confirm dialog depends on what Spike 003 shows.
- **Done when:** on Kojo's TV (or the spike visit's notes), Home, inputs and one full update cycle work.

### M6. Server side

- `tv-config/` folder holding `config.json`, `update.json`, a JSON Schema and a deploy script (open question 2: recommend this repo).
- Caddy route with the `X-Dijo-Device` token check and ETag.
- **Done when:** `curl` with the token gets the config, without it gets 401, and the app on the emulator syncs from it.

### M7. Hardening and install

- On-device checklist (§12): Home capture, inputs, update install, unplug-the-router test, restart test.
- Uninstall the Spike 001 and 002–004 apps from the TV.
- Install the release build, turn on the accessibility service, and allow "Install unknown apps" once.
- One real remote update after install, to prove the path end to end.
- Handover note for Kojo: the escape hatch, what the blue dot means, and who to call.
- **Done when:** Kojo's TV boots into dijo-tv, and one remote update has installed without a visit.

## How each task is run

Each milestone is broken into implementation-ready task prompts when it starts. Each prompt covers what, why, how, constraints, and done-when. Tests are written at the seam named in §12. CI must be green before a task counts as done.
