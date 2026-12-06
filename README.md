# dijo-tv

A custom home screen (launcher) for a Sony BRAVIA Google TV, built as a personal gift. It replaces the Google TV home screen with a cleaner layout: most-used apps, input switching (laptop, PlayStation), widgets (time, date, weather, later notes and to-dos), and a tile that opens the Dijo Games party-game site. Updates are delivered remotely, so changes never need a visit to the TV.

Status: **architecture in review.** Native Kotlin + Compose for TV (decided by Spike 001). No production code yet.

## Related

- `dijo-games` (separate repo): the self-hosted Doot party-game server, relay and games launcher. This launcher only opens it.

## Docs

- [Context and decisions](docs/CONTEXT.md)
- [Architecture (draft)](docs/ARCHITECTURE.md)
- [Spike 001: launcher performance, hybrid vs native](docs/spikes/001-launcher-performance.md)
