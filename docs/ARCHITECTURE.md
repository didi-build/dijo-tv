# dijo-tv architecture

Status: **approved, revision 2** (2026-12-07). No production code exists yet. Decisions marked _To verify_ depend on a spike listed in [Spikes](#11-spikes).

Read [CONTEXT.md](CONTEXT.md) first for the target TV, the feasibility results and the decision log. The screens are drawn on the dijo-tv design canvas; this document describes how to build them.

Revision 2 changes: **no server of my own**. Updates and the configuration are hosted on GitHub; favorites live on the TV; Dijo Games is treated as an ordinary installed app.

## 1. Summary

dijo-tv is a native Android TV app (Kotlin + Jetpack Compose for TV) that becomes the home screen of one Sony BRAVIA Google TV. It catches the Home button and shows a calm screen: a clock that reflects the weather, and **one row of favorites** fixed to the bottom. Every other app and the HDMI inputs live in an **All apps drawer**; dijo-tv's own settings live in a **Settings sheet**.

**Kojo owns his favorites**: he adds, removes and reorders them on the TV. **Everything else it needs comes from a small configuration file hosted on GitHub**: the HDMI input labels, the weather location and the starting favorites. The home screen theme is picked on the TV, in Settings. It caches what it has, so it **always opens instantly and works offline**. It **updates itself remotely** from GitHub Releases: it downloads new versions quietly in the background and installs them when Kojo presses Install.

There is **no server to run**. The only network services are GitHub (config and updates) and Open-Meteo (weather), both free.

## 2. Goals and non-goals

### Goals (v1)

1. **Fast and smooth first.** Warm Home press to a fully drawn screen in ≤ 300 ms target (≤ 500 ms hard limit). Janky frames < 2% while navigating. If it is not as good as Google TV, it has failed.
2. **The real home screen.** The Home button opens dijo-tv. Wake from standby keeps Sony's resume-last-app behavior (decided for v1).
3. **Remotely configurable.** Inputs, weather location and starting favorites come from a configuration file I edit in git. Changing them needs no app update.
4. **Network resilient.** No screen ever waits for the network. With no connection, the launcher renders from cache, marks itself offline, and disables only what truly needs the internet.
5. **Remote updates.** Code changes ship as signed APKs on GitHub Releases, installed from inside the app. No visit, no cable.
6. **Nothing lost.** Built-in Google Cast, Sony settings, inputs and every installed app stay reachable.
7. **No server.** Nothing for me to host, patch or pay for.

### Non-goals (v1)

- Replacing Google TV's content recommendations, profiles or Gemini.
- Showing the launcher on wake from standby (backlog).
- Notes, to-dos and notifications widgets (backlog; the widget system allows adding them).
- A web admin UI for the configuration (v1 edits a JSON file in git).
- Play Store distribution.
- Anything inside Dijo Games. It is a separate app with its own design; dijo-tv only launches it.

## 3. System context

```mermaid
flowchart LR
    subgraph TV["Sony BRAVIA (Google TV, Android 14)"]
        L["dijo-tv launcher app"]
        A["Installed apps<br/>(Netflix, YouTube, Dijo Games, ...)"]
        I["HDMI inputs<br/>(laptop, PlayStation)"]
        G["Google TV + Sony system<br/>(Cast, Settings, Accessibility)"]
    end
    subgraph GH["GitHub (public repo didi-build/dijo-tv)"]
        C["tv-config/config.json<br/>(raw file on main)"]
        U["Releases<br/>update.json + signed APK"]
    end
    W["Open-Meteo<br/>(weather, no key)"]

    L -- "fetch config (ETag)" --> C
    L -- "check + download update" --> U
    L -- "weather for the configured location" --> W
    L -- "launch" --> A
    L -- "switch input" --> I
    L -. "Home capture via<br/>accessibility service" .-> G
```

- The launcher talks to three hosts only: `raw.githubusercontent.com` (config), `github.com` and its download host (updates), and `api.open-meteo.com` (weather).
- The repository is **public**, so the TV downloads without credentials. Nothing secret lives in the repo, the config or the APK.
- Dijo Games is an installed Android app like Netflix. It appears in favorites and All apps by its package name.

## 4. Principles

| Principle | What it means in practice |
|---|---|
| Never block on the network | First frame always comes from local data: the cached config, or the default config bundled in the APK. Network results arrive later and update the screen in place. |
| Last known good | A config, weather result or app list is only replaced by a newer **valid** one. A failed or invalid fetch keeps the old one and records the error. |
| Config decides what, app decides how | The config says which inputs and location to use. The app owns layout, focus, animation and performance. The config cannot inject code or arbitrary UI. |
| Kojo's choices are local | Favorites and their order, and the home screen theme, are stored on the TV and never overwritten silently. |
| Small modules, clear seams | Pure-Kotlin modules for config, resilience and update logic, tested on the JVM without a TV. Android-specific code stays at the edges. |
| No ops | No server, no accounts, no database, no push service. Static files on GitHub plus polling are enough for one TV. |

## 5. App structure

### 5.1 Gradle modules

```mermaid
flowchart TB
    app[":app<br/>Activity, navigation, wiring"]
    home[":feature:home<br/>home, drawer, edit favorites"]
    settings[":feature:settings<br/>settings sheet and pages"]
    capture[":system:homecapture<br/>accessibility service"]
    tvsys[":system:tv<br/>apps, inputs, launching"]
    favs[":data:favorites<br/>local favorites + launch log"]
    prefs[":data:preferences<br/>home screen theme"]
    update[":data:update<br/>check, download, install"]
    config[":data:config<br/>fetch, validate, cache"]
    weather[":data:weather"]
    net[":core:network<br/>HTTP client, connectivity state"]
    model[":core:model<br/>config schema, pure Kotlin"]
    ds[":core:designsystem<br/>colors, type, tiles, sheets, focus"]

    app --> home & settings & capture
    home --> config & weather & tvsys & favs & update & ds
    settings --> update & config & weather & prefs & net & capture & ds
    app --> prefs
    prefs --> model
    favs --> config & model
    update --> net & model
    config --> net & model
    weather --> net & model
    tvsys --> model
```

| Module | Type | Responsibility |
|---|---|---|
| `:core:model` | Pure Kotlin | Config schema (data classes), validation rules, schema version, update manifest model. No Android imports. |
| `:core:network` | Android library | One shared HTTP client (OkHttp), timeouts, ETag support, and the connectivity state (`Online`, `Limited`, `Offline`) as a `StateFlow`. |
| `:core:designsystem` | Android library | Tokens from the canvas (colors, Manrope type, shapes), tiles, round icon buttons, the right-hand sheet, the focus style, the offline pill, the pulsing dot. |
| `:data:config` | Android library | Fetches, validates and caches the configuration; exposes it as a `StateFlow<ConfigState>`. |
| `:data:favorites` | Android library | Kojo's favorites list and order (DataStore), seeded from config on first run; the local launch log behind "Recent". |
| `:data:preferences` | Android library | Choices made in Settings that are not favorites: the home screen theme (DataStore). Default until Kojo picks another; a value the app does not know reads as Default. |
| `:data:weather` | Android library | Fetches and caches weather for the configured location. |
| `:data:update` | Android library | Checks the update manifest, downloads and verifies the APK in the background, hands it to `PackageInstaller`, and exposes the update state (`UpToDate`, `Downloading`, `ReadyToInstall`). |
| `:system:tv` | Android library | Lists installed TV apps with banners, lists HDMI inputs, builds launch and input-switch intents. |
| `:system:homecapture` | Android library | The accessibility service that brings dijo-tv forward on Home; reports whether it is on; turns itself off for "Switch back". |
| `:feature:home` | Android library | Home screen and its theme (the orbs, or the Lo-fi room), All apps drawer, Edit favorites mode, offline state. |
| `:feature:settings` | Android library | Settings sheet, Home screen theme page, Network page, About and help page, Switch back confirm, Come back screen. |
| `:app` | Application | Single Activity, navigation, dependency wiring. |

Dependency injection: plain constructor injection with one small manual container in `:app`. No framework until the app is big enough to need one.

### 5.2 Screens

One Activity. The home screen is always underneath; drawers and sheets slide over it from the right. Back always closes the top layer.

| Screen | How it opens | What it shows |
|---|---|---|
| Home | Home button, or app start | Clock (with a weather effect on the Default theme), date and weather text, top-right Offline pill (only when offline), a music button on a theme with music (Lo-fi; a line through it when off, off by default), All apps and Settings icons, favorites row fixed to the bottom. The Settings icon carries a pulsing blue dot when an update is ready. With Developer mode on, a see-through panel of numbers sits top right under the cast name (frame rate over 10 s, memory, weather age, location source and place name, app version and theme). |
| Edit favorites | Hold OK on a favorite | Favorites jiggle. OK picks up and drops, ◀ ▶ moves, ▲ selects remove, an "Add favorite" tile at the end. Back finishes. |
| All apps drawer | Grid icon (top right) | Right-hand sheet: Recent, All apps (A–Z grid), Inputs. Hold OK on any app or input to add it to or remove it from favorites. |
| Settings sheet | Gear icon (top right) | Network card, the Home screen theme row (the theme in use, with a preview), TV settings and About and help tiles, Use this TV's location, and the update footer (up to date, downloading, or ready to install). |
| Settings › Home screen theme | Home screen theme row | One row per theme (Default, Lo-fi) with a preview; the one in use is checked. OK switches at once, and Home changes behind the sheet. |
| Settings › Network | Network card | What depends on the network (Internet, Home screen setup, Updates, Weather) with status; Sync now / Try again; Wi-Fi settings. |
| Settings › About and help | About and help tile | Version, remote tips, the Developer mode switch (saved on the TV, off by default), Switch back to Google TV, device line for support, and the music credit. |
| Switch back confirm | Switch back to Google TV | Dialog; Keep dijo-tv is focused by default. |
| Come back | dijo-tv opened from Google TV's apps while Home capture is off | Two-step card that opens Accessibility settings. |

### 5.3 Home screen layout (v1)

```
┌───────────────────────────────────────────────────────────────┐
│ 6:06   (weather effect behind)          [Offline] (▦) (⚙•)   │  header; pill only when offline; • = update ready
│ Saturday, December 6 · Light snow −3°                         │
│                                                               │
│                                                               │
│                                                               │
│ [Netflix] [YouTube] [Dijo Games] [PlayStation] [Crave] [Prime]│  favorites row, fixed to the bottom
└───────────────────────────────────────────────────────────────┘
```

Favorites can hold apps and inputs (for example PlayStation on HDMI 3).

## 6. Home button capture

The feasibility test showed a third-party launcher can take over the Home button on this TV through an **accessibility service**, and that it opens after a full restart. dijo-tv implements its own service in `:system:homecapture`.

- The service watches for the Google TV home screen coming to the foreground (window-state events for the Google TV launcher package) and immediately brings dijo-tv's Activity to the front. An alternative is filtering the Home key event directly. _To verify (Spike 002): which technique works on this TV, how visible the stock screen flash is, and whether both are needed._
- Because an accessibility service is bound by the system, the app's process stays alive, so Home presses should be **warm** launches (~0.2 s measured in Spike 001), not cold ones (~1.6 s). _To verify (Spike 002)._
- Setup is a one-time step on the TV: Settings → Accessibility → dijo-tv → On.
- **Switch back to Google TV** (About and help) calls `AccessibilityService.disableSelf()`, so Home goes to Google TV again. dijo-tv stays installed and keeps the favorites.
- **Come back:** Android does not let an app turn its own accessibility service on. When dijo-tv is opened from Google TV's apps and the service is off, it shows the Come back card, whose button opens Accessibility settings (`Settings.ACTION_ACCESSIBILITY_SETTINGS`). _To verify (Spike 002 add-on): which page that opens on this Sony._
- Risk: a Google TV update could break the override (reported for Projectivy on some devices). If that happens, dijo-tv still opens as a normal app from Google TV's apps row; nothing is lost.

## 7. Features

### 7.1 Favorites and apps

- `:system:tv` lists apps that declare the TV launcher category, with their banners (or the icon on a tile if there is no banner). Lists refresh on package-change broadcasts.
- **Favorites** are an ordered list of items, each an app (package name) or an input (HDMI port), stored on the TV by `:data:favorites`.
- **First run:** the list is seeded from `favorites.seed` in the config. After that, the TV's list is the source of truth. Kojo's edits are never overwritten by a config sync.
- **Reset (rare, and only with Kojo's OK):** if the config's `favoritesVersion` is higher than the one the TV last applied, the seed is applied again. Normally this number never changes.
- Favorites whose app is uninstalled are hidden, not deleted, so they come back if the app is reinstalled.
- **Recent** in the drawer comes from dijo-tv's own launch log, which needs no special permission.

### 7.2 Inputs

- Inputs are defined in config by a label and an HDMI port number (laptop = HDMI 1, PlayStation = HDMI 3), mapped to Android TV input IDs via `TvInputManager`.
- They appear in the drawer's Inputs section and can be favorited like apps.
- Selecting one switches with the standard passthrough-input intent (`TvContract.buildChannelUriForPassthroughInput`).
- The input for a port is the HDMI port (not a device behind it) whose label names that port, such as "HDMI 3" or "HDMI 3/ARC". When no label does, dijo-tv opens the picker rather than guess.
- _To verify (Spike 004): that Sony allows a third-party app to list and switch HDMI inputs this way on this TV._ Fallback: open the TV's input picker: Sony's (`com.sony.dtv.tvx.inputselect.intent.action.SHOW`), else the generic Android TV one (`com.android.tv.action.VIEW_INPUTS`). Neither action is documented; both are reported by developers, so only one the TV resolves is started. _To verify on the TV._

### 7.3 Weather

- The config sets the location (latitude, longitude, display name; neighborhood-level, not an exact address), units (°C) and refresh interval.
- **Use this TV's location** (Settings switch, off by default): asks Android for the approximate-location permission, then uses the TV's Wi-Fi based location from `:system:location`, rounded to 2 decimals (about 1 km) before it is stored or sent. The last location found is kept, so one failed lookup does not jump the weather back. Off, or before the TV is found, the config's location is used. Turning it on leads straight to the fix it needs: Android's prompt, the TV's location page, or the app's settings page once the prompt was refused for good.
- **Open-Meteo**, called directly from the TV. Free for non-commercial use, no account, no API key, so nothing to protect or host. The base URL lives in config, so the provider can change without an app update.
- Drives the clock's weather effect and the header text: 15 looks (canvas board "Weather effects"), chosen from the Open-Meteo weather code plus day or night only (`WeatherCodes` in `:core:model`). The thunderstorm lights a single small bolt, never the screen.
- Cached with a timestamp, location and unit (`:data:weather`). Shown as stale ("3 h ago") after 2 × the refresh interval, hidden after 12 h, and never shown for an old location or unit. Fetched when the last reading is a refresh interval old, with backoff on failure, never while offline.

### 7.4 Dijo Games

Dijo Games is an installed Android app, designed in its own project. dijo-tv treats it exactly like any other app: it is in the seed favorites by package name and launches with a normal launch intent. dijo-tv does not know or show whether Dijo Games needs the internet.

### 7.5 Casting

No tile needed. Google Cast is built into the TV and works from phones at any time, including while dijo-tv is on screen.

### 7.6 Widgets

- v1 widgets: clock, date, weather (in the header).
- The config has a `widgets` list with a `type` field. The app renders only the types it knows and ignores unknown ones, so the config can be ahead of the app without breaking it.
- Backlog types: notes and to-dos, notifications (needs research on what Google TV exposes).

## 8. Configuration

### 8.1 Delivery

- One JSON file in this repository: `tv-config/config.json` on `main`, fetched from `https://raw.githubusercontent.com/didi-build/dijo-tv/main/tv-config/config.json`.
- Editing it is a git commit: reviewed, versioned and revertible. A change reaches the TV within about 5 minutes of the push (GitHub's cache) plus the next scheduled fetch.
- `ETag` / `If-None-Match`, so an unchanged config costs one tiny 304 response.
- Nothing in it is secret. The repo is public.
- When it fetches: on app start, on every return to Home if the last check is older than 5 minutes, every 30 minutes while the screen is visible, when connectivity comes back, and on "Sync now" in Settings › Network.

### 8.2 Schema (v1)

```json
{
  "schemaVersion": 1,
  "configVersion": "2026-12-20.1",
  "favorites": {
    "favoritesVersion": 1,
    "seed": [
      { "app": "com.netflix.ninja" },
      { "app": "com.google.android.youtube.tv" },
      { "app": "<dijo-games package>" },
      { "input": 3 },
      { "app": "ca.bellmedia.cravetv" },
      { "app": "com.amazon.amazonvideo.livingroom" }
    ]
  },
  "inputs": [
    { "label": "PlayStation", "hdmiPort": 3 },
    { "label": "Laptop", "hdmiPort": 1 }
  ],
  "weather": { "provider": "open-meteo", "url": "https://api.open-meteo.com/v1/forecast",
               "lat": 0.0, "lon": 0.0, "label": "Home", "units": "celsius", "refreshMinutes": 30 },
  "widgets": [],
  "updates": { "manifestUrl": "https://github.com/didi-build/dijo-tv/releases/latest/download/update.json",
               "checkHours": 12 }
}
```

The live file is [`tv-config/config.json`](../tv-config/config.json), with its rules in [`config.schema.json`](../tv-config/config.schema.json) and in `:core:model` (`ConfigParser`). The Dijo Games package and the weather coordinates are still placeholders there.

### 8.3 Validation and versioning

- `schemaVersion` is the contract. The app supports a known range; a config outside it is rejected and the last good one stays.
- Validation runs in `:core:model` (pure Kotlin): required fields, URL formats, port ranges. Unknown widget types and unknown keys are **skipped, not fatal** (a `theme` key from configs before M8 is ignored; the theme is now picked in Settings). Anything structurally wrong rejects the whole file.
- A JSON Schema file next to the config (`tv-config/config.schema.json`) lets an editor and CI catch mistakes before a push reaches the TV.
- Breaking schema changes bump `schemaVersion`. The old file stays in place until the TV runs an app version that supports the new one (for example `config.v2.json` alongside `config.json`).

## 9. Network resilience

### 9.1 States

```mermaid
stateDiagram-v2
    [*] --> Offline: no network at start
    [*] --> Online: network validated
    Online --> Limited: network up, but GitHub unreachable or failing
    Limited --> Online: next fetch succeeds
    Online --> Offline: network lost
    Limited --> Offline: network lost
    Offline --> Online: network back + fetch succeeds
    Offline --> Limited: network back, GitHub still failing
```

- `Online`: Android reports a validated network and the last config or update call succeeded.
- `Limited`: the network is up but GitHub is unreachable or erroring. Apps and Cast are unaffected.
- `Offline`: Android reports no validated network.

Source: Android's connectivity callbacks plus the outcome of the last fetch, combined in `:core:network`.

### 9.2 Behavior by state

| Element | Online | Limited | Offline |
|---|---|---|---|
| Home screen | Normal | Normal, from cache | Normal, from cache |
| Status pill in header | Hidden | Hidden (shown in Settings › Network only) | "Offline" (subtle) |
| Weather | Live | Live if Open-Meteo answers, else last value | Last value with "3 h ago", hidden after 12 h |
| Apps, inputs, TV Settings | Work | Work | Work (apps may show their own offline errors) |
| Config and update checks | On schedule | Retry with backoff | Paused; run when the network returns |
| Check for updates button | Enabled | Enabled | Dimmed |

### 9.3 Rules

- First frame never waits on the network (config, favorites, weather and banners all come from disk first).
- HTTP timeouts: connect 5 s, read 10 s. Retries use exponential backoff with jitter (30 s, 1, 2, 5, 15 min, then every 30 min).
- Every cached item stores when it was fetched, so the UI can say how fresh it is.
- First-ever start with no network: the bundled default config renders a usable home screen. Weather waits for the first sync.
- No error dialogs for network problems. Failures show only as the status pill and in Settings › Network.

## 10. Remote updates

### 10.1 Flow

```mermaid
sequenceDiagram
    participant D as Me (git tag)
    participant CI as GitHub Actions
    participant R as GitHub Releases
    participant L as dijo-tv
    participant P as Android PackageInstaller
    participant K as Kojo (remote)

    D->>CI: push tag v1.1.0
    CI->>CI: test, build, sign with release key, SHA-256
    CI->>R: release with dijo-tv-1.1.0.apk + update.json
    L->>R: GET releases/latest/download/update.json (every 12 h, or "Check for updates")
    R-->>L: { versionCode, versionName, apkUrl, sha256, notes }
    alt newer versionCode
        L->>R: download APK quietly in the background
        L->>L: verify SHA-256 and signing certificate
        L->>K: pulsing dot on the Settings gear, Install card in Settings
        K->>L: selects Install
        L->>P: install session
        P->>K: system confirmation dialog (if Android still asks)
        K->>P: Update
        P-->>L: app restarts on the new version
    end
```

### 10.2 Details

- **Hosting:** GitHub Releases on the public `didi-build/dijo-tv` repo. `releases/latest/download/<file>` always points at the newest full release. Drafts and pre-releases are never "latest", so a release can be staged and tested before the TV sees it.
- **Manifest:** `update.json` holds `versionCode`, `versionName`, `apkUrl`, `sha256` and release notes. CI generates it; nobody edits it by hand.
- **Install permission:** dijo-tv declares `REQUEST_INSTALL_PACKAGES`. On install day, "Install unknown apps" is allowed for dijo-tv once.
- **Confirmation:** Android 12+ can skip the system dialog when an app updates itself and it was the previous installer (`USER_ACTION_NOT_REQUIRED`). _To verify (Spike 003): whether that works on this TV after the first self-update._
- **Verification:** the APK is installed only if its SHA-256 matches the manifest, checked after the download and again just before Install. Android also refuses any APK not signed with the same key. The host does not need to be trusted.
- **No release yet:** while the manifest URL answers 404 (before the first release), a check counts as up to date.
- **Quiet download:** a newer version downloads and verifies in the background with no prompt. Kojo never presses "Download". If he opens Settings mid-download, he sees passive progress only. A failed download retries on the next check, still silently.
- **Ready signal:** a small pulsing blue dot on the Settings gear; inside Settings, an Install card at the bottom of the sheet. No card or popup on Home.
- **No auto-install while in use:** v1 waits for Kojo to choose Install. A "silent update at 4 AM" option is backlog and depends on Spike 003.
- **Rollback:** Android does not allow installing a lower `versionCode` over a higher one. To roll back, publish the old code with a **higher** `versionCode`.

### 10.3 Signing key (critical)

- A dedicated release key is created before the first real install. **If it is lost, the app can never be updated again** without uninstalling it on the TV (an in-person visit).
- The keystore and its passwords are stored as **GitHub Actions secrets**, so releases can be made from anywhere.
- GitHub secrets cannot be read back out, so they are **not a backup**. The keystore and passwords are also kept in a password manager plus one offline copy.
- Never committed. Builds that go to the TV are signed with this key only. The spike apps are uninstalled from the TV before the real install.

### 10.4 Release process (v1)

1. Merge to `main` with CI green.
2. Push a tag `vX.Y.Z`. CI derives `versionCode` from it, builds, signs, and publishes the release with the APK and `update.json`.
3. On the TV: the download happens at the next check (≤ 12 h, or Settings → Check for updates), then the gear dot appears.

## 11. Spikes

| # | Spike | Question | Blocks |
|---|---|---|---|
| 001 | Launcher performance | Hybrid or native? | **Done: native** |
| 002 | Home capture | Does our own accessibility service reliably catch Home on this TV, and does the process stay warm? Which page does the Accessibility settings link open? | Everything; do first |
| 003 | Self-update | Does the in-app install flow work end to end on this TV? Can later updates skip the dialog? | Updates |
| 004 | HDMI inputs | Can a third-party app list and switch Sony's HDMI inputs? | Inputs |

Spikes 002–004 are one test build: see [the test plan](spikes/002-004-system-checks.md).

## 12. Testing and verification

| Level | What | Where |
|---|---|---|
| Unit (JVM) | Config parsing and validation, unknown-type skipping, schema range checks, favorites seeding and reset rules, resilience state transitions, backoff timing, update manifest comparison and hash checks | `:core:model`, `:core:network`, `:data:*`, run on every push |
| Integration (JVM/Robolectric) | Config fetch with ETag/304, last-good-on-failure, cache-first startup; update download and verification | Against a fake HTTP server (OkHttp MockWebServer) |
| UI (Compose tests) | Home, drawer, edit mode and settings render from given state; focus moves and remembers its position; offline pill; update dot | Robolectric where possible; emulator optional |
| Performance | Warm Home ≤ 300 ms target, jank < 2% | The metrics overlay from Spike 001, kept as a debug-only option |
| On-device checklist | Home capture, switch back and come back, input switching, update install, unplug-the-router test, restart test | Manual, on the TV, before install day |

Continuous verification: a GitHub Actions workflow runs unit and integration tests, validates `tv-config/config.json` against its schema, and builds the APK on every push. Baseline profiles are added once the home screen is stable.

## 13. Open questions

1. **Weather location:** a neighborhood-level latitude and longitude.
2. **Seed favorites:** confirm the six on the canvas and get Dijo Games' package name from its project.
3. **Handover:** a one-page note for Kojo covering the blue dot, Switch back and Come back.

## 14. Backlog

- Show the launcher on wake from standby.
- Notes, to-dos and notifications widgets.
- Web admin UI for the configuration.
- Silent overnight updates (if Spike 003 shows the dialog can be skipped).
- Additional custom TV apps reusing `:core:*` modules.
