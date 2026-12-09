"""Play each loop three times in a row and check the joins: a click (sample jump), a loudness bump,
and whether the beat keeps time across the join."""
import sys, glob, os
import numpy as np, librosa
for f in sorted(glob.glob(os.path.join(sys.argv[1], '*.wav'))):
    y, sr = librosa.load(f, sr=22050, mono=True)
    n = len(y); yy = np.tile(y, 3)
    jump = abs(y[0] - y[-1]) / (np.abs(np.diff(y)).mean() + 1e-9)          # sample step at the join vs typical step
    on = librosa.onset.onset_strength(y=yy, sr=sr)
    j = librosa.time_to_frames(n / sr, sr=sr); j2 = librosa.time_to_frames(2 * n / sr, sr=sr)
    bump = max(on[j - 2:j + 3].max(), on[j2 - 2:j2 + 3].max()) / (np.percentile(on, 95) + 1e-9)
    _, bt = librosa.beat.beat_track(onset_envelope=on, sr=sr, units='time')
    ibi = np.diff(bt); med = np.median(ibi)
    near = [abs(i - med) / med for t, i in zip(bt[1:], ibi) if abs(t - n / sr) < 1.5 * med or abs(t - 2 * n / sr) < 1.5 * med]
    drift = max(near) * 100 if near else float('nan')
    print(f"{os.path.basename(f):22s} step {jump:4.1f}x  onset at join {bump:4.2f} of loud  beat gap off by {drift:4.1f}%")
