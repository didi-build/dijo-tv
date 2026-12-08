# dijo-tv

A custom home screen (launcher) for a Sony BRAVIA Google TV, built as a personal gift. It replaces the Google TV home screen with a cleaner layout: a weather-aware clock, one row of favorites the owner edits on the TV, an All apps drawer with input switching (laptop, PlayStation), and its own settings sheet. Updates arrive remotely from GitHub Releases, so changes never need a visit to the TV. There is no server to run.

Status: **architecture approved (revision 2), build starting.** Native Kotlin + Compose for TV (decided by Spike 001). No production code yet.

## Related

- Dijo Games: a separate Android app with its own project. This launcher launches it like any other app.

## Docs

- [Context and decisions](docs/CONTEXT.md)
- [Architecture](docs/ARCHITECTURE.md)
- [Build plan](docs/BUILD-PLAN.md)
- [Spike 001: launcher performance, hybrid vs native](docs/spikes/001-launcher-performance.md)
- [Spike 005: one PWA as its own Google TV app](docs/spikes/005-pwa-tv-wrapper.md)
- [Backlog: ideas for after launch](docs/BACKLOG.md)
