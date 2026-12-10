# Context and decisions

Last updated: 2026-12-08. Deadline: 2026-12-25 (Christmas).

## Goal

The TV's home screen becomes a custom launcher that is cleaner and easier than Google TV, without losing anything the TV already does. **Performance, look and feel come first: if it is not at least as fast as Google TV, the owner will prefer the stock launcher, and the gift fails.**

## Target device (verified on the TV)

| Item | Value |
|---|---|
| TV | Sony BRAVIA 4K AE2, label K-55XR8B (55") |
| OS | Google TV, Android TV OS 14 |
| Security patch | 2026-07-05 |
| Build | BRAVIA_AE2_NA-user 14 UKN4.250422.001 603100 release-keys |
| Region | Canada (Crave, Bell apps installed), so weather in °C |
| HDMI 1 | USB-C/HDMI dock, used for his laptop |
| HDMI 2 | Free |
| HDMI 3 (4K 120 Hz, eARC/ARC) | PlayStation |
| HDMI 4 (4K 120 Hz) | Free |
| Casting | Built-in Google Cast; no external dongle |
| On power-on today | Google TV Home |

Installed apps seen on the home screen: Netflix, Prime Video, a TV/inputs app, YouTube, Disney+, Crave, Paramount+, Bell, Tubi.

## Feasibility results (tested with Projectivy Launcher on the real TV, then switched off)

| Check | Result |
|---|---|
| Home button opens a third-party launcher (accessibility-service override) | Works |
| Full restart (Settings or power-button menu → Restart) opens the third-party launcher | Works; the Google TV logo shows first |
| Wake from standby (remote power button) | Resumes the last open app |

## Decisions

| Decision | Status |
|---|---|
| Platform: Android app on the existing Google TV. No rooting, no extra streaming box | Decided |
| The launcher is the real home screen (Home button), not just an app in a list | Decided |
| Wake from standby keeps Sony's resume-last-app behavior for v1 | Decided |
| Casting stays built-in Google Cast; available from every screen without a tile | Decided |
| Remote updates for the launcher: push to the cloud, "Check for updates" on the TV, install | Decided (goal); hosting = GitHub Releases |
| Most-used apps row is dynamic | Decided, nice-to-have |
| Nothing changes on the TV without the owner's OK | Decided |
| How the app is built: **native Kotlin + Compose for TV** (Spike 001: native felt clearly better on the TV) | Decided 2026-12-06 |
| Updates install remotely from inside the app (check → download → install), never by visiting or plugging in | Decided (requirement) |
| Updates download quietly in the background; Kojo only ever sees "ready to install" (a pulsing dot on the Settings gear, then an Install card in Settings) | Decided 2026-12-06 |
| ~~Everything the launcher shows comes from a configuration file on my server~~ | Superseded 2026-12-07 (no server, see below) |
| **No server of my own.** Config is a file in this repo (`tv-config/config.json`, fetched raw from GitHub); updates are GitHub Releases; weather is Open-Meteo called directly | Decided 2026-12-07 |
| The dijo-tv repo becomes **public**, so the TV downloads config and updates without credentials. Nothing secret is ever committed | Decided 2026-12-07 |
| The release signing key is stored as a GitHub Actions secret, plus a password-manager and offline backup (secrets cannot be read back) | Decided 2026-12-07 |
| Favorites are **local**: Kojo edits them on the TV; the config only seeds them on first run | Decided 2026-12-07 |
| Dijo Games is an ordinary installed app to the launcher (launched by package name; no WebView, no link, no special offline state). Designed in its own project | Decided 2026-12-07 |
| ~~Remotely configurable: inputs, weather location, theme and seed favorites come from the config file~~ | Superseded 2026-12-08 for the theme (see below); inputs, weather location and seed favorites still come from the config |
| **Lo-fi theme**: a second home-screen look, an animated anime-style cozy room whose window follows the real time of day (sunrise and sunset) and weather. Design locked on the canvas | Decided 2026-12-08 |
| **The theme is picked in Settings and saved on the TV**: Default (the orbs) or Lo-fi. The default is built into the app; the GitHub config no longer sets the theme | Decided 2026-12-08 |
| ~~Lo-fi music when nothing else is playing: wanted, source not chosen~~ | Superseded 2026-12-09 (see theme music below) |
| Lo-fi sunrise and sunset are worked out on the TV (date + weather location), not fetched from Open-Meteo: works offline, weather call unchanged | Decided 2026-12-09 |
| Settings theme design: a full-width "Home screen theme" row above the tiles opens its own page; OK switches at once, Home changes live behind | Decided 2026-12-09 |
| Lo-fi Home has no weather animation by the clock: the weather shows in the room's window (the date line still says it, e.g. "-3° Light snow") | Decided 2026-12-09 |
| **Developer mode**: a switch in About and help, visible (not hidden behind a gesture), saved on the TV, off by default. On, a small panel on Home shows speed, memory and Lo-fi and weather state; never coordinates. If Kojo turning it on becomes a problem, hide it better then. Replaces the planned hidden speed readout. Design locked Dec 9: the switch sits above Switch back; the panel sits top right, below the cast name | Decided 2026-12-09 |
| **Theme music**: one short clip per theme (about 15 s, looped), built into the app. Lo-fi gets one; future themes bring their own; several per theme maybe later. The user picks the track and its licence; how and when it plays is decided before building. Lo-fi's: **Still Life** by Holizna (CC0), a 12.55 s 4-bar loop (`assets/music/lofi.ogg`, 152 KB) | Decided 2026-12-09 |
| **Theme music playback**: a music button in the Home header left of All apps (only on a theme with music; a line through the icon when off), saved on the TV, off by default. Plays only on that theme's Home with nothing else playing; stops for apps, inputs, casting, other sound or screen off; a third of the TV's volume; 3 s fade in, 1 s fade out on stop; credit in About | Decided 2026-12-09 |
| Pixel-art Lo-fi: only if the speed test on Kojo's TV shows Lo-fi struggling (shrinking the current art does not give the look; it would be new art). Cheaper fix first: draw the large layers at 720p | Backlog 2026-12-09; **closed 2026-12-10**: speed test passed (60 fps, 0 dropped, mid cross-fade) |
| Media player widget (what is playing, on Home): after theme music; needs a media-session spike first | Backlog 2026-12-09 |
| **Seamless over effects.** The launcher should feel like part of the TV: Home appears at once and never pops in, and the room looks alive. When an effect (such as swaying curtains and plants) costs start-up time, memory or smoothness, the effect gives way. New work, including future themes, is checked against this | Decided 2026-12-10 |
| Network resilient: never waits on the network, renders from cache, shows a calm offline state and disables only what needs the internet | Decided 2026-12-06 |
| Weather location: High Park, Toronto (near Keele station), stored rounded to 43.66, -79.46 | Decided 2026-12-07 |
| Dijo Games is a regular app tile: shown only when installed, no special styling | Decided 2026-12-07 |
| Weather effects: 15 (snow, flurries, heavy snow, rain, drizzle, heavy rain, sleet, sun, clear night, partly cloudy day and night, clouds, cloudy night, fog, thunderstorm). Thunderstorm lights a single small bolt, never the whole screen. v1 picks the effect from the Open-Meteo weather code plus day/night only. Design: canvas board "Weather effects" | Decided 2026-12-07 |

## Backlog (not v1 priority)

- Always show the launcher on wake from standby.
- Widgets beyond time, date and weather: notes, to-dos, notifications.
- Weather effects from combined factors (e.g. windy snow from snow plus wind speed), beyond the weather code alone.
- Future custom TV apps hosted alongside the launcher.
