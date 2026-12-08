# Spike 005: one PWA as its own Google TV app

Status: **in progress.** APK template and converter prototype built; waiting for a test on the TV. Backlog context: [BACKLOG.md](../BACKLOG.md), "PWA → Google TV APK converter".

## Question

Can a small WebView wrapper turn an existing PWA into a usable Google TV app with its own home-screen tile, and do the three protections and the Tab-based navigation hold up on a real site with a real remote?

## What was built

`spikes/pwa-wrapper/` is a standalone Gradle project, not part of the launcher build.

| Part | What it does |
|---|---|
| `prepare.py <url>` | Converter prototype. Follows redirects, reads the web app manifest for name and icon, draws the 320×180 TV banner, downloads the ad/tracker list, writes `build/pwa/`. If the site cannot be reached from the build machine, it continues with the URL alone (letter icon, name from the domain) |
| `MainActivity.kt` | The template: full-screen WebView with TV launcher entry and banner |
| Layer A | Pop-ups refused (`window.open`, new windows), with a brief "Pop-up blocked" notice |
| Layer B | Top page can only navigate within the PWA's domains; redirects during the first load are followed (site moved) |
| Layer C | Requests to ~80,000 ad/tracker hosts (StevenBlack list) get an empty response; the PWA's own domains are never blocked |
| `assets/tvnav.js` | The agreed navigation fallback: Tab's items, arrows by direction, Tab-order fallback, OK clicks, visible focus ring, stays off when the page handles keys |
| Back button | Leaves fullscreen video, then a focused player iframe, then page history, then exits |
| `test/tvnav.test.js` | Headless-browser check of the navigation success criterion (list page, grid page, page with its own key handling). Passes |

Build (from `spikes/pwa-wrapper/`):

```
python3 prepare.py https://example.org
ANDROID_HOME=<sdk> ../../gradlew -p . assembleRelease
```

Output: `build/outputs/apk/release/pwa-wrapper-release.apk` (about 2.3 MB). Signed with the build machine's debug key: a later spike build may need the earlier one uninstalled first.

## Test on the TV

Install the APK, then check:

| # | Check | Pass line |
|---|---|---|
| 1 | Tile | The app appears in the TV's app list with its banner and name |
| 2 | Loads | The site opens full screen; logging in (if any) survives closing and reopening the app |
| 3 | Navigation | Every link/button on the main pages can be reached and opened with arrows + OK; the focus ring is always visible |
| 4 | Back | Back goes to the previous page; on the first page it exits the app |
| 5 | Pop-ups | No pop-up windows or redirects to other sites; note any "Blocked: …" notices and whether a wanted feature broke |
| 6 | Ads | Fewer ads than on a phone browser; note ads that still show |
| 7 | Video (if the site has it) | Plays; fullscreen works; Back leaves fullscreen, then the player |
| 8 | Feel | Scrolling and moving focus feel acceptable on the TV |

## Results

_To be filled in after the TV test._

## Known limits going in

- Clickable elements that are not focusable cannot be reached (same as Tab).
- A page that handles arrow keys only for some keys, without `preventDefault`, may get both behaviours.
- Video players inside cross-origin iframes get their own key handling once focused; Back is the way out.
