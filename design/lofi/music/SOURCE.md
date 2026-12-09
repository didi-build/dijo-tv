# Lo-fi theme music

`feature/home/src/main/assets/music/lofi.ogg`: a 12.55 s loop the Lo-fi Home plays on repeat.

| | |
|---|---|
| Track | **Still Life** (Lofi, Chill, Nostalgic) |
| Artist | Holizna (HoliznaCC0) |
| Album | Public Domain Lofi, released Nov 17, 2024 |
| Source | https://freemusicarchive.org/music/holiznacc0/public-domain-lofi (track: https://freemusicarchive.org/track/still-life-lofi-chill-nostalgic/) |
| Licence | **CC0 1.0 Universal** (public domain). The album page, checked Dec 9 2026: "The songs in this album are licensed under: CC0 1.0 Universal". No credit is required; a courtesy credit in About and help is proposed, not yet built. |
| Downloaded | Dec 9 2026, 320 kbps MP3, 134.8 s (SHA-256 starts `f33eb15592fac175`) |
| Picked | By the user, from 13 CC0 tracks, then from two cuts of five shortlisted tracks ("Lo-fi loop picker" artifact). |

## The cut

- 4 bars at 76.48 BPM, starting on the downbeat at 1:09.06 of the original; 12.549 s.
- `analyse.py` finds the tempo, the downbeats (the beat of four with the most kick energy) and the best whole-bar sections away from the intro and outro, scored on how alike the sound is just before and after the start and the end.
- `cut.py` fits the tempo around the section, makes the loop exactly 4 bars long, nudges the end (here by -3 ms) to where it matches the start best, and crossfades the last 40 ms into the first, so the join has no click. Output is a 16-bit 44.1 kHz WAV.
- `seam.py` plays the loop three times in a row and checks the joins: no sample jump, no loudness bump, the beat in time.
- Encoded with `ffmpeg -i still-life-2.wav -c:a libvorbis -q:a 3 lofi.ogg` (about 100 kbps, 152 KB). OGG Vorbis, not MP3: MP3 adds a little silence at each end, which would gap every loop.

To redo it: `python analyse.py still-life.mp3 > analysis.json`, keep the Still Life entry with the section starting at 69.08 s as its second pick, then `python cut.py analysis.json <folder with the mp3> <out>` (needs librosa and soundfile).
