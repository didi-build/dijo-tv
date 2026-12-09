# Lo-fi theme: design source

These files draw the Lo-fi home screen: an anime-style cozy room with a window. They are design work only. Nothing here is built into the app yet.

## What's locked

| Board | File | Status |
|---|---|---|
| Lo-fi D · Anime cozy room (base layout) | `boards/LofiAnimeRoom.dc.html` | Locked |
| Lo-fi · Time of day (dawn → day → dusk → night, 24 s loop) | `boards/LofiTimeOfDay.dc.html` | Locked |

The locked time-of-day board includes:
- the room lighting for each time of day
- the real moon phase
- shadows on the beanbag and the dog
- the beanbag blocking the window light on the floor
- the coffee steam
- the dog breathing

## Rebuilding the boards

Both scripts read the template board and write a finished board. The template is `boards/LofiPanorama.dc.html`.

```sh
python3 -I anime_room.py boards/LofiPanorama.dc.html boards/LofiAnimeRoom.dc.html
python3 -I tod.py        boards/LofiPanorama.dc.html boards/LofiTimeOfDay.dc.html
```

- `anime_room.py` draws the base room.
- `tod.py` is the base room plus time of day, lighting, shadows and the moon.

The random layout is seeded (`random.Random(7)`), so every run draws exactly the same room. Detail added later uses a separate seed (`Random(99)`), so it never shifts the locked layout.

## Checking renders

`check/` holds the Playwright scripts used to review the boards. Each one renders stills or a video of a board.

- `tod.js` renders a still for each time of day.
- `todvid.js` records one full loop as a video.

Run them from the folder that contains `project/`.

## Weather (in progress)

There are 12 weather boards, `boards/LofiWx*.dc.html`. Each one is the locked time-of-day loop plus one weather. The weather board had 15 looks. Here they become 12, because the room already loops through day and night. For example, Sun and Clear night become a single Clear look.

| Look | Open-Meteo codes |
|---|---|
| Clear | 0–1 |
| Partly cloudy | 2 |
| Cloudy | 3 |
| Fog | 45, 48 |
| Drizzle | 51–55 |
| Rain | 61, 63, 80, 81 |
| Heavy rain | 65, 82 |
| Thunderstorm | 95–99 |
| Sleet / freezing rain | 56–57, 66–67 |
| Flurries | 71, 77, 85 |
| Snow | 73 |
| Heavy snow | 75, 86 |

- `wx_block.py` holds the weather. A table at its top sets each look: cloud cover, how much sun gets through, direct light, room gloom, lamps, rain and snow, and the text on the clock line. The weather only turns the locked lighting up or down; it doesn't redraw the room.
- `make_weather.py` builds `weather.py` from `tod.py` plus `wx_block.py`. It never changes `tod.py`.

```sh
python3 -I make_weather.py
WEATHER=rain python3 -I weather.py boards/LofiPanorama.dc.html boards/LofiWxRain.dc.html
```

## Exporting the scene for the app

```sh
design/lofi/export/build.sh
```

This renders the room's layers from the design source into `feature/home/src/main/assets/lofi/`: WebP images plus a `manifest.json` that holds each layer's position and the scene's numbers (time-of-day values, stars, clouds, the weather table). It then puts the layers back together the way the app will and checks the result against the board. If they drift apart, the build fails. Running it twice gives identical files.

- **The room is split around the dog's body:** back, body and front. That way the app can make him breathe.
- **Light the weather changes has its own layers:** window light, the shadows it casts (pots apart from the soft contact shadows, because the weather weakens them differently), lamp glows and the daylight wash. The app turns these up or down.
- `KEEP_REFS=<dir> design/lofi/export/build.sh` also keeps the reference renders (the sky alone, the whole scene), to compare the app's screenshots against.
- **The sky is not exported.** The app draws it live: gradients, sun, moon, stars, clouds (one cloud image), rain, snow and fog.

It needs python3 with Pillow and numpy, and node with Playwright.

## Keeping the app's scene logic in step

```sh
design/lofi/export/parity.sh
```

This writes every weather look's time-of-day values, after the design's own weather adjustments, to `feature/home/src/test/resources/lofi/keyframes-by-weather.json`. The app's `LofiSceneTest` checks its own numbers against this file for all 12 looks at dawn, day, dusk and night. Run it after changing `wx_block.py` or `tod.py`, together with `build.sh`. It needs python3 only.
