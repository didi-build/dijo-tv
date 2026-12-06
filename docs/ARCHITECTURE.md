# dijo-tv architecture

Status: **draft for review** (2026-12-06). No production code exists yet. Decisions marked _To verify_ depend on a spike listed in [Spikes](#11-spikes-before-and-during-the-build).

Read [CONTEXT.md](CONTEXT.md) first for the target TV, the feasibility results and the decision log.

## 1. Summary

dijo-tv is a native Android TV app (Kotlin + Jetpack Compose for TV) that becomes the home screen of one Sony BRAVIA Google TV. It catches the Home button, shows a clean screen of apps, input tiles, widgets and a Games tile, and gets **everything it shows from a configuration file on my server**. It caches the last good configuration, so it **always opens instantly and works offline**, showing a calm "offline" state where the network is needed. It **updates itself remotely**: it checks my server, downloads a new signed APK, and installs it after one confirmation on the TV.

## 2. Goals and non-goals

### Goals (v1)

1. **Fast and smooth first.** Warm Home press to a fully drawn screen in ≤ 300 ms target (≤ 500 ms hard limit). Janky frames < 2% while navigating. If it is not as good as Google TV, it has failed.
2. **The real home screen.** The Home button opens dijo-tv. Wake from standby keeps Sony's resume-last-app behavior (decided for v1).
3. **Server-driven.** Rows, tiles, app order, widgets, the Games link and visual settings come from my server's configuration. Changing what the TV shows needs no app update.
4. **Network resilient.** No screen ever waits for the network. With no connection, the launcher renders from cache, marks itself offline, and disables only what truly needs the internet.
5. **Remote updates.** Code changes ship as APK updates delivered from my server and installed from inside the app. No visit, no cable.
6. **Nothing lost.** Built-in Google Cast, Sony settings, inputs and every installed app stay reachable.

### Non-goals (v1)

- Replacing Google TV's content recommendations, profiles or Gemini.
- Showing the launcher on wake from standby (backlog).
- Notes, to-dos and notifications widgets (backlog; the widget system is designed so they can be added).
- A web admin UI for the configuration (v1 edits a JSON file; see [8.4](#84-editing-the-configuration)).
- Play Store distribution.

## 3. System context

```mermaid
flowchart LR
    subgraph TV["Sony BRAVIA (Google TV, Android 14)"]
        L["dijo-tv launcher app"]
        A["Installed apps<br/>(Netflix, YouTube, ...)"]
        I["HDMI inputs<br/>(laptop, PlayStation)"]
        G["Google TV + Sony system<br/>(Cast, Settings)"]
    end
    subgraph S["My server (behind Caddy, HTTPS)"]
        C["/tv/v1/config.json<br/>configuration"]
        U["/tv/v1/update.json + APKs<br/>updates"]
        D["Dijo Games<br/>(separate repo)"]
    end
    W["Weather API<br/>(Open-Meteo, no key)"]

    L -- "fetch config (ETag)" --> C
    L -- "check + download update" --> U
    L -- "Games tile opens<br/>in-app WebView" --> D
    L -- "weather for a configured location" --> W
    L -- "launch" --> A
    L -- "switch input" --> I
    L -. "Home capture via<br/>accessibility service" .-> G
```

- The launcher talks only to my server, plus a weather API whose URL and location come from the configuration (see [7.3](#73-weather)).
- Dijo Games is a separate system. The launcher only opens its host page.
- Google TV has **no built-in web browser**, so the Games tile opens Dijo Games in a full-screen WebView screen inside the launcher.

## 4. Principles

| Principle | What it means in practice |
|---|---|
| Never block on the network | First frame always comes from local data: the cached config, or the default config bundled in the APK. Network results arrive later and update the screen in place. |
| Last known good | A config, weather result or app list is only replaced by a newer **valid** one. A failed or invalid fetch keeps the old one and records the error. |
| Server decides what, app decides how | The config says which rows, tiles and widgets exist and in what order. The app owns layout, focus, animation and performance. The config cannot inject code or arbitrary UI. |
| Small modules, clear seams | Pure-Kotlin modules for config, resilience and update logic, so they are tested on the JVM without a TV. Android-specific code stays at the edges. |
| One device, simple ops | No accounts, no database server, no push service. Static files on my server plus polling are enough for one TV. |

## 5. App structure

### 5.1 Gradle modules

```mermaid
flowchart TB
    app[":app<br/>Activity, navigation, wiring"]
    home[":feature:home<br/>home screen UI"]
    games[":feature:games<br/>WebView screen"]
    settings[":feature:settings<br/>about, check for updates, diagnostics"]
    capture[":system:homecapture<br/>accessibility service"]
    tvsys[":system:tv<br/>apps, inputs, launching"]
    update[":data:update<br/>update check, download, install"]
    config[":data:config<br/>fetch, validate, cache"]
    weather[":data:weather"]
    net[":core:network<br/>HTTP client, connectivity state"]
    model[":core:model<br/>config schema, pure Kotlin"]
    ds[":core:designsystem<br/>colors, type, cards, focus"]

    app --> home & games & settings & capture
    home --> config & weather & tvsys & ds
    games --> config & net
    settings --> update & config & net & ds
    update --> net & model
    config --> net & model
    weather --> net & model
    tvsys --> model
```

| Module | Type | Responsibility |
|---|---|---|
| `:core:model` | Pure Kotlin | Config schema (data classes), validation rules, schema version. No Android imports. |
| `:core:network` | Android library | One shared HTTP client (OkHttp), timeouts, ETag support, and the connectivity state (`Online`, `Offline`, `Limited`) as a `StateFlow`. |
| `:core:designsystem` | Android library | Theme, typography, card and focus styles, the offline pill. One place to change the look. |
| `:data:config` | Android library | Fetches, validates and caches the configuration; exposes it as a `StateFlow<ConfigState>`. |
| `:data:weather` | Android library | Fetches and caches weather for the configured location. |
| `:data:update` | Android library | Checks the update manifest, downloads and verifies the APK, and hands it to Android's `PackageInstaller`. |
| `:system:tv` | Android library | Lists installed TV apps, lists HDMI inputs, builds launch intents. |
| `:system:homecapture` | Android library | The accessibility service that brings dijo-tv forward on Home. |
| `:feature:home` | Android library | The home screen: header, widgets, rows, offline state. |
| `:feature:games` | Android library | Full-screen WebView for Dijo Games, with its own offline screen. |
| `:feature:settings` | Android library | Version, "Check for updates", config status, last sync time, diagnostics. |
| `:app` | Application | Single Activity, navigation between the three screens, dependency wiring. |

Dependency injection: plain constructor injection with one small manual container in `:app`. No framework until the app is big enough to need one.

### 5.2 Screens

| Screen | Purpose |
|---|---|
| Home | Header (clock, date, weather, connection status), widget area, rows from config. |
| Games | Full-screen WebView showing the Dijo Games host page from config. Back returns Home. |
| Settings (dijo-tv's own) | App version, config version and last sync, "Check for updates", "Refresh now", links to the TV's own Settings. Reached from a tile on Home. |

### 5.3 Home screen layout (v1)

```
┌───────────────────────────────────────────────────────────────┐
│ 6:06                                         ❄ −3°C  ● Offline │  header: clock, date, weather, status pill
│ Saturday, December 6                           Light snow     │
│                                                               │
│ [ widget area: v1 = none beyond the header; later notes etc ] │
│                                                               │
│ Favorites   [Netflix] [YouTube] [Crave] [Prime] [Disney+] ... │  row: apps (pinned by config, then recent)
│ Play        [Games ▶] [PlayStation] [Laptop]                  │  row: games tile + input tiles
│ All apps    [ ... every installed TV app, A–Z ... ]           │  row: generated
│ System      [TV Settings] [dijo-tv Settings]                  │  row: system tiles
└───────────────────────────────────────────────────────────────┘
```

Row names, order and contents come from the config. The sketch shows the default config.

## 6. Home button capture

The feasibility test showed a third-party launcher can take over the Home button on this TV through an **accessibility service**, and that it opens after a full restart. dijo-tv implements its own service in `:system:homecapture`.

- The service watches for the Google TV home screen coming to the foreground (window-state events for the Google TV launcher package) and immediately brings dijo-tv's Activity to the front. An alternative is filtering the Home key event directly. _To verify (Spike 002): which technique works on this TV, how visible the stock screen flash is, and whether both are needed._
- Because an accessibility service is bound by the system, the app's process stays alive, so Home presses should be **warm** launches (~0.2 s measured in Spike 001), not cold ones (~1.6 s). _To verify (Spike 002)._
- Setup is a one-time step on the TV: Settings → Accessibility → dijo-tv → On. The Settings screen shows whether the service is on and how to turn it on.
- Escape hatch: if dijo-tv ever misbehaves, turning the accessibility service off returns the TV to Google TV immediately. This is documented in the handover note for Kojo.
- Risk: a Google TV update could break the override (reported for Projectivy on some devices). If that happens, dijo-tv still opens as a normal app from Google TV's Apps row; nothing is lost.

## 7. Features

### 7.1 Apps rows

- `:system:tv` lists apps that declare the TV launcher category, with their banners (or icon on a tile if no banner).
- A **Favorites** row is built from config: `pinned` package names first, in config order, then the most recently launched apps. Recency is tracked by dijo-tv itself (a small local launch log), which needs no special permission. Packages in config that are not installed are skipped silently.
- An **All apps** row lists every installed TV app A–Z, so a newly installed app always appears without a config change.
- App lists refresh when packages are added or removed (package-change broadcasts).

### 7.2 Input tiles

- Tiles for HDMI inputs, defined in config by a label and an HDMI port number (laptop = HDMI 1, PlayStation = HDMI 3), mapped to Android TV input IDs via `TvInputManager`.
- Selecting a tile switches to that input with the standard passthrough-input intent (`TvContract.buildChannelUriForPassthroughInput`).
- _To verify (Spike 004): that Sony allows a third-party app to list and switch HDMI inputs this way on this TV._ Fallback: a tile that opens Sony's own input picker.

### 7.3 Weather

- The config sets the location (latitude, longitude, display name), units (°C) and refresh interval.
- Recommendation: call **Open-Meteo** directly. It is free and needs no API key, so there is no secret to protect and no server code to write. The URL lives in config, so it can later point at a proxy on my server without an app update.
- Cached with a timestamp. Shown as stale ("updated 3 h ago") after 2 × the refresh interval, hidden after 12 h.

### 7.4 Games tile

- Config holds the Dijo Games host URL, **including the gate secret**. Rotating the secret means editing the config. The stick-link idea from the old PRD moves here.
- Opens `:feature:games`, a full-screen WebView with JavaScript and WebSockets enabled. Phones join as before.
- Offline: the tile shows "Needs internet" and opens a friendly offline screen instead of a broken page.
- _To verify (Spike 005, after the Dijo Games server exists): that a Doot game runs smoothly in this WebView on the TV._

### 7.5 Casting

No tile needed. Google Cast is built into the TV and works from phones at any time, including while dijo-tv is on screen. v1 adds nothing here.

### 7.6 Widgets

- v1 widgets: clock, date, weather (in the header).
- The config has a `widgets` list with a `type` field. The app renders only the types it knows and ignores unknown ones, so the server can be ahead of the app without breaking it.
- Backlog types: notes and to-dos (text from the config or a small server endpoint), notifications (needs research on what Google TV exposes).

## 8. Configuration

### 8.1 Delivery

- One JSON file per device: `GET https://<domain>/tv/v1/config.json`, served as a static file by Caddy on my server.
- Requests send a device token header (`X-Dijo-Device`). Caddy rejects requests without it. This keeps the config, which contains the Games gate secret, out of public reach. The token ships in the APK; that is acceptable at this scale (one private device), and the token can be rotated with an app update.
- `ETag` / `If-None-Match`, so an unchanged config costs one tiny 304 response.
- When it fetches: on app start, on every return to Home if the last check is older than 5 minutes, every 30 minutes while the screen is visible, when connectivity comes back, and on "Refresh now" in Settings.

### 8.2 Schema (v1, illustrative)

```json
{
  "schemaVersion": 1,
  "configVersion": "2026-12-20.1",
  "theme": { "background": "aurora", "accent": "#F7971E" },
  "header": {
    "weather": { "provider": "open-meteo", "url": "https://api.open-meteo.com/v1/forecast",
                 "lat": 0.0, "lon": 0.0, "label": "Home", "units": "celsius", "refreshMinutes": 30 }
  },
  "rows": [
    { "id": "favorites", "title": "Favorites", "type": "apps",
      "pinned": ["com.netflix.ninja", "com.google.android.youtube.tv"], "fillWithRecent": true, "max": 10 },
    { "id": "play", "title": "Play", "type": "tiles", "tiles": [
        { "type": "games", "label": "Games", "url": "https://<domain>/host?k=<secret>" },
        { "type": "input", "label": "PlayStation", "hdmiPort": 3 },
        { "type": "input", "label": "Laptop", "hdmiPort": 1 } ] },
    { "id": "all", "title": "All apps", "type": "allApps" },
    { "id": "system", "title": "System", "type": "tiles", "tiles": [
        { "type": "tvSettings", "label": "TV Settings" },
        { "type": "launcherSettings", "label": "dijo-tv" } ] }
  ],
  "widgets": [],
  "updates": { "manifestUrl": "https://<domain>/tv/v1/update.json", "checkHours": 12 }
}
```

The real package names and coordinates are filled in during the build; the values above are placeholders.

### 8.3 Validation and versioning

- `schemaVersion` is the contract. The app supports a known range; a config outside it is rejected and the last good one stays.
- Validation runs in `:core:model` (pure Kotlin): required fields, known row types, URL formats, colors. Unknown row, tile or widget types are **skipped, not fatal**. Anything structurally wrong rejects the whole file.
- Breaking schema changes bump `schemaVersion`. The server keeps serving the old version until the TV has updated to an app that supports the new one (the update manifest can state a `minAppVersion` per schema).

### 8.4 Editing the configuration

v1: the config is a JSON file in a small `tv-config/` folder deployed to the server (from git, so every change is reviewed and revertible). A JSON Schema file in the same folder lets an editor catch mistakes before deploy. A web admin UI is backlog.

Where `tv-config/` lives (this repo or the server's deploy repo) is an open question; see [13](#13-open-questions).

## 9. Network resilience

### 9.1 States

```mermaid
stateDiagram-v2
    [*] --> Offline: no network at start
    [*] --> Online: network validated
    Online --> Limited: network up, but my server unreachable or failing
    Limited --> Online: next fetch succeeds
    Online --> Offline: network lost
    Limited --> Offline: network lost
    Offline --> Online: network back + fetch succeeds
    Offline --> Limited: network back, server still failing
```

- `Online`: Android reports a validated network and the last call to my server succeeded.
- `Limited`: the network is up but my server is unreachable or erroring. The internet may still work, so apps and Cast are unaffected.
- `Offline`: Android reports no validated network.

Source: Android's connectivity callbacks plus the outcome of the last server call, combined in `:core:network`.

### 9.2 Behavior by state

| Element | Online | Limited | Offline |
|---|---|---|---|
| Home screen | Normal | Normal, from cache | Normal, from cache |
| Status pill in header | Hidden | "Can't reach server" (subtle) | "Offline" (subtle) |
| Weather | Live | Last value, then "updated X ago" | Last value, then "updated X ago", hidden after 12 h |
| Apps, inputs, TV Settings | Work | Work | Work (apps may show their own offline errors) |
| Games tile | Opens | Opens, may show the game's own error | Dimmed, "Needs internet"; opens an offline screen |
| Config and update checks | On schedule | Retry with backoff | Paused; run when the network returns |

### 9.3 Rules

- First frame never waits on the network (config, weather and images all come from disk first).
- HTTP timeouts: connect 5 s, read 10 s. Retries use exponential backoff with jitter (30 s, 1, 2, 5, 15 min, then every 30 min).
- Every cached item stores when it was fetched, so the UI can say how fresh it is.
- First-ever start with no network: the bundled default config renders a usable home screen (apps, inputs, settings). Games and weather wait for the first sync.
- No error dialogs for network problems. Failures show only as the status pill and in Settings → Diagnostics.

## 10. Remote updates

### 10.1 Flow

```mermaid
sequenceDiagram
    participant L as dijo-tv
    participant S as My server
    participant P as Android PackageInstaller
    participant K as Kojo (remote)

    L->>S: GET update.json (every 12 h, or "Check for updates")
    S-->>L: { versionCode, apkUrl, sha256, notes, minSchema }
    alt newer versionCode
        L->>S: download APK (resumable, Wi-Fi or Ethernet)
        L->>L: verify SHA-256 and signing certificate
        L->>K: dot on the Settings gear, Install card in Settings
        K->>L: selects Install
        L->>P: install session
        P->>K: system confirmation dialog
        K->>P: Update
        P-->>L: app restarts on the new version
    end
```

### 10.2 Details

- **Manifest:** `update.json` holds `versionCode`, `versionName`, `apkUrl`, `sha256`, release notes, and an optional `minConfigSchema`. Same device-token protection as the config.
- **Install permission:** dijo-tv declares `REQUEST_INSTALL_PACKAGES`. On first setup, Kojo (or I, on install day) allows "Install unknown apps" for dijo-tv once.
- **Confirmation:** each update shows Android's system confirmation dialog; one click. Android 12+ can skip the dialog when an app updates itself and it was the previous installer. _To verify (Spike 003): whether that works on this TV after the first self-update._
- **Verification:** the APK is installed only if its SHA-256 matches the manifest and Android confirms the same signing certificate (Android enforces the certificate anyway; the hash catches corrupt or swapped downloads early).
- **Quiet download:** when `update.json` shows a newer version, the APK downloads and is verified in the background with no prompt. Nothing is shown until it is ready. Kojo never presses "Download". If he opens Settings mid-download, he sees passive progress only. A failed or interrupted download retries on the next check, still silently.
- **Ready signal:** a small pulsing blue dot on the Settings gear on Home; inside Settings, an "Install" card at the bottom of the sheet. No card or popup on Home.
- **No auto-install while in use:** v1 waits for Kojo to choose Install. A "silent update at 4 AM" option is backlog and depends on Spike 003.
- **Rollback:** Android does not allow installing a lower `versionCode` over a higher one. To roll back, publish the old code with a **higher** `versionCode`.

### 10.3 Signing key (critical)

- A dedicated release key is created before the first real install. **If it is lost, the app can never be updated again** without uninstalling it on the TV (an in-person visit).
- The keystore and its passwords live outside the repo: in a password manager plus one offline backup. Never committed.
- Builds that go to the TV are signed with this key only. The Spike 001 apps (debug-signed) are uninstalled from the TV before the real install.

### 10.4 Release process (v1)

1. Bump `versionCode`, build a signed release APK.
2. Upload the APK and an updated `update.json` to the server.
3. On the TV: wait for the next check (≤ 12 h) or open Settings → Check for updates.

Later: a GitHub Actions workflow builds and signs on tag push. Needs the key as a CI secret, so it is a deliberate later decision.

## 11. Spikes before and during the build

| # | Spike | Question | Blocks |
|---|---|---|---|
| 001 | Launcher performance | Hybrid or native? | **Done: native** |
| 002 | Home capture | Does our own accessibility service reliably catch Home on this TV, and does the process stay warm? | Everything; do first |
| 003 | Self-update | Does the in-app install flow work end to end on this TV? Can later updates skip the dialog? | Updates |
| 004 | HDMI input tiles | Can a third-party app list and switch Sony's HDMI inputs? | Input tiles |
| 005 | Games WebView | Does a Doot game run smoothly in an in-app WebView on this TV? | Games tile; needs the Dijo Games server |

Spikes 002–004 are one test build: see [the test plan](spikes/002-004-system-checks.md).

## 12. Testing and verification

| Level | What | Where |
|---|---|---|
| Unit (JVM) | Config parsing and validation, unknown-type skipping, schema range checks, resilience state transitions, backoff timing, update manifest comparison and hash checks | `:core:model`, `:core:network`, `:data:*`, run on every push |
| Integration (JVM/Robolectric) | Config fetch with ETag/304, last-good-on-failure, cache-first startup; update download and verification | Against a fake HTTP server (OkHttp MockWebServer) |
| UI (Compose tests) | Rows render from a given config; focus moves and remembers its column; offline pill and disabled Games tile in offline state | Robolectric where possible; emulator optional |
| Performance | Warm Home ≤ 300 ms target, jank < 2% | The on-screen metrics overlay from Spike 001, kept as a debug-only option in Settings → Diagnostics |
| On-device checklist | Home capture, input switching, update install, unplug-the-router test | Manual, on the TV, before install day |

Continuous verification: a GitHub Actions workflow runs unit and integration tests and builds the APK on every push. Baseline profiles (Android's startup optimization) are added once the home screen is stable.

## 13. Open questions

1. **Domain and server.** Shared with the Dijo Games track. Needed before the config URL is fixed.
2. **Where `tv-config/` lives:** in this repo (simple, reviewed with the app) or with the server's deploy files (one deploy path). Recommendation: this repo, deployed by a small script.
3. **Weather location:** a neighborhood-level location, not an exact address.
4. **Default rows and favorites:** confirm the v1 rows above and which apps are pinned.
5. **Handover:** how Kojo learns the escape hatch (turn the accessibility service off) and the update flow. A one-page note or a "Help" tile.

## 14. Backlog

- Show the launcher on wake from standby.
- Notes, to-dos and notifications widgets.
- Web admin UI for the configuration.
- Silent overnight updates (if Spike 003 shows the dialog can be skipped).
- CI-signed releases.
- Additional custom TV apps reusing `:core:*` modules.
