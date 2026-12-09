"""Tempo, downbeats and the most seamless whole-bar loops of about 15 s, per track."""
import sys, json
import numpy as np, librosa

def analyse(path):
    y, sr = librosa.load(path, sr=22050, mono=True)
    tempo, beats = librosa.beat.beat_track(y=y, sr=sr, units='frames', tightness=120)
    tempo = float(np.atleast_1d(tempo)[0])
    bt = librosa.frames_to_time(beats, sr=sr)
    # Downbeat phase: the beat position (of 4) with the most low-end (kick) onset energy.
    S = np.abs(librosa.stft(y, n_fft=2048, hop_length=512))
    low = S[:int(150 / (sr / 2048))].sum(axis=0)
    flux = np.maximum(0, np.diff(low, prepend=low[0]))
    energy = [flux[beats[p::4]].mean() for p in range(4)]
    phase = int(np.argmax(energy))
    down = bt[phase::4]
    bar = float(np.median(np.diff(down)))
    # Features for seam matching: chroma + MFCC per frame.
    chroma = librosa.feature.chroma_cqt(y=y, sr=sr, hop_length=512)
    mfcc = librosa.feature.mfcc(y=y, sr=sr, n_mfcc=13, hop_length=512)
    F = np.vstack([librosa.util.normalize(chroma, axis=0), librosa.util.normalize(mfcc, axis=0)])
    rms = librosa.feature.rms(y=y, hop_length=512)[0]
    fr = lambda t: int(librosa.time_to_frames(t, sr=sr, hop_length=512))
    dur = len(y) / sr
    win = fr(bar) // 2  # half a bar of context each side of the seam
    out = []
    for nbars in (4, 8):
        L = nbars * bar
        if not (10.5 <= L <= 21.5):
            continue
        for i in range(len(down) - nbars):
            s, e = down[i], down[i + nbars]
            if s < 8 or e > dur - 8:
                continue  # skip intros and outros
            a, b = fr(s), fr(e)
            if b + win >= F.shape[1] or a - win < 0:
                continue
            after = np.mean(np.sum(F[:, a:a + win] * F[:, b:b + win], axis=0))   # what follows the start ~ what follows the end
            before = np.mean(np.sum(F[:, a - win:a] * F[:, b - win:b], axis=0))  # what precedes them
            level = 1 - abs(rms[a:a + win].mean() - rms[b:b + win].mean()) / (rms.mean() + 1e-9)
            loud = rms[a:b].mean() / (rms.mean() + 1e-9)
            score = after + before + 2 * level + 0.5 * min(loud, 1.2) - abs(L - 15) * 0.15
            out.append(dict(start=round(float(s), 3), end=round(float(e), 3), bars=nbars, length=round(float(e - s), 2), score=round(float(score), 3)))
    out.sort(key=lambda c: -c['score'])
    picks = []
    for c in out:  # three far-apart sections
        if all(abs(c['start'] - p['start']) > 20 for p in picks):
            picks.append(c)
        if len(picks) == 3:
            break
    return dict(tempo=round(tempo, 1), bar=round(bar, 3), downbeat_phase=phase, duration=round(dur, 1), picks=picks)

res = {p.split('/')[-1]: analyse(p) for p in sys.argv[1:]}
print(json.dumps(res, indent=1))
