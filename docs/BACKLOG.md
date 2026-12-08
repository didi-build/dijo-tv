# Backlog

Ideas for after the launcher ships. Nothing here is approved or scheduled; approved decisions live in [CONTEXT.md](CONTEXT.md).

## PWA → Google TV APK converter

Captured 2026-12-07. Status: idea, to be designed in detail. Spike in progress: [005](spikes/005-pwa-tv-wrapper.md).

### Idea

A tool, used off the TV (ideally from a phone), that turns any PWA into its own Google TV app. Each PWA becomes a separate APK with its own package name, home-screen tile and icon, so it behaves like any other installed app (and the launcher shows it as one). The owner downloads the APK and installs it on the TV by hand.

### Why it is needed

Google TV cannot install PWAs: no Chrome, no "Add to Home screen", and the home screen only shows apps that declare a TV launcher entry (`LEANBACK_LAUNCHER`) and a banner. Existing converters (PWABuilder, Bubblewrap) produce Trusted Web Activities, which need a TWA-capable browser that Google TV usually lacks. A WebView wrapper works on every Google TV.

### Approach (recommended)

Every output APK is the same small Kotlin WebView wrapper, with these values filled in:

| Value | Source |
|---|---|
| App name, icon, theme colour | The PWA's `manifest.json`, fetched automatically |
| Start URL | Entered by the user |
| Package ID (e.g. `com.dijo.web.recipes`) | Generated from the name, then never changed, so updates install over the old version |
| TV banner (320×180) | Generated from icon and name, or uploaded |
| Signing | One key, held as a repo secret, so every app can be updated |

The tool itself: a **GitHub Actions workflow** started from the GitHub mobile app ("Run workflow" with a short form: URL, optional name). It builds and signs the APK and attaches it to a Release for download. This matches the project's existing constraints: no server, a release workflow, and signing keys in repo secrets. Building and signing on the phone itself is possible but much harder, so it is out of scope for a first version.

### Navigation fallback

The converter can make any PWA install, but not automatically usable with a remote. The wrapper injects a generic spatial-navigation script as a best-effort fallback, based on what the Tab key would select.

| Part | Behaviour |
|---|---|
| Which items | Exactly what Tab would select: focusable, visible, not disabled (links, buttons, inputs, `tabindex="0"`) |
| Arrow keys | Move to the nearest of those items in the direction pressed (Up goes to the item above) |
| Fallback | If nothing is in that direction, step through Tab order, so focus never gets stuck |
| OK button | Clicks the focused item |
| Back button | Goes back in the page's history; with no history, exits the app |
| Focus ring | Always visible, injected with CSS, because many sites hide it |
| Scrolling | Scrolls the focused item into view |
| Stay out of the way | If the PWA handles arrow keys itself (TV-aware apps, games), the script stays off |

Known limits:

- Elements that are clickable but not focusable (a `div` with a click handler and no `tabindex`) cannot be reached, just as with Tab.
- Custom popups and menus may not trap focus properly.

Success check: on a standard list page and a grid page, every focusable item can be reached and opened using only the remote.

### Open decisions

1. Load each PWA from its live URL (web updates show up instantly; needs internet) or bundle it into the APK (works offline; needs a rebuild for every change)? Leaning: live URL.
2. Should the launcher's GitHub Releases updater also update these apps, or will they be reinstalled by hand?
