"""Cut whole-bar loops: tempo fitted locally, end nudged (+-25 ms) to where the waveform matches the
start best, then the last 40 ms crossfaded into the start so the join is seamless."""
import sys, json, os
import numpy as np, librosa, soundfile as sf

SR = 44100
analysis = json.load(open(sys.argv[1])); raw, out = sys.argv[2], sys.argv[3]
os.makedirs(out, exist_ok=True)
report = []
for name, a in analysis.items():
    y, _ = librosa.load(os.path.join(raw, name), sr=SR, mono=False)
    if y.ndim == 1: y = np.vstack([y, y])
    mono = y.mean(axis=0)
    _, beats = librosa.beat.beat_track(y=mono, sr=SR, units='time', tightness=120, hop_length=256)
    for k, p in enumerate(a['picks'][:2]):
        near = beats[(beats > p['start'] - 4 * a['bar']) & (beats < p['end'] + 4 * a['bar'])]
        idx = np.arange(len(near)); period, _ = np.polyfit(idx, near, 1)
        s = near[np.argmin(abs(near - p['start']))]
        L = p['bars'] * 4 * period
        si, Li = int(round(s * SR)), int(round(L * SR))
        # Nudge the end: best match of the next 0.4 s after start vs after end, on a 4 ms envelope.
        env = lambda i: np.abs(mono[i:i + 176 * 100]).reshape(-1, 176).mean(axis=1)
        ref = env(si); best, bestc = 0, -2
        for d in range(-int(0.025 * SR), int(0.025 * SR) + 1, 44):
            c = np.corrcoef(ref, env(si + Li + d))[0, 1]
            if c > bestc: best, bestc = d, c
        Li += best
        xf = int(0.04 * SR)
        seg = y[:, si:si + Li + xf].copy()
        t = np.linspace(0, np.pi / 2, xf)
        seg[:, :xf] = seg[:, :xf] * np.sin(t) + seg[:, Li:Li + xf] * np.cos(t)  # tail fades into the head
        loop = seg[:, :Li]
        peak = np.abs(loop).max(); loop = loop * (0.89 / peak if peak > 0.89 else 1)
        tag = f"{os.path.splitext(name)[0]}-{k + 1}"
        sf.write(os.path.join(out, tag + ".wav"), loop.T, SR, subtype='PCM_16')
        report.append(dict(loop=tag, from_s=round(s, 2), length=round(Li / SR, 3), bars=p['bars'], bpm=round(60 / period, 2), nudge_ms=round(best / SR * 1000, 1), match=round(float(bestc), 3)))
print(json.dumps(report, indent=1))
