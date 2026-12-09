"""Packs the exported layers for the app, and proves the split is faithful.

    python3 -I export/pack.py <png-dir> <scene.json> <assets-dir> [--verify <ref-dir>]

- Trims every layer to its visible box and saves it as WebP; the manifest records each box in canvas pixels
  (1280 x 720), so the app places layers without knowing the export scale.
- Writes manifest.json: layer boxes plus the scene numbers (time-of-day keyframes, stars, clouds, weather table).
  --layouts <dir>: each weather's own shapes (from DUMP runs), stored under its entry as `layout`.
- --verify: recomposites each time of day from the layers, the way the app will, and compares it with a
  render of the whole board. Fails if any phase differs by more than a small tolerance.
"""
import json, sys, pathlib
from PIL import Image, ImageChops
import numpy as np

SCALE = 1.5                     # export pixels per canvas pixel
PHASES = ['dawn', 'day', 'dusk', 'night']

def load(p):
    return Image.open(p).convert('RGBA')

def trim(img, black=False):
    """Crops to the visible box. Screen layers (black = nothing) get alpha from brightness for the bbox only."""
    probe = img.convert('L') if black else img.getchannel('A')
    box = probe.point(lambda v: 255 if v > (2 if black else 0) else 0).getbbox()
    if box is None:
        return None, None
    return img.crop(box), box

def main():
    png, scene_path, assets = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2]), pathlib.Path(sys.argv[3])
    verify = pathlib.Path(sys.argv[sys.argv.index('--verify') + 1]) if '--verify' in sys.argv else None
    layouts = pathlib.Path(sys.argv[sys.argv.index('--layouts') + 1]) if '--layouts' in sys.argv else None
    assets.mkdir(parents=True, exist_ok=True)
    layers, images = {}, {}

    def put(name, img, blend='normal', black=False):
        crop, box = trim(img, black)
        if crop is None:
            return
        if black:
            crop = crop.convert('RGB')                     # screen layers: black is "no light", no alpha needed
        crop.save(assets / f'{name}.webp', 'WEBP', quality=88, method=6, **({} if black else {'exact': True}))
        x0, y0, x1, y1 = box
        # verify against what the app will decode, not the lossless source
        back = Image.new('RGBA', img.size, (0, 0, 0, 255 if black else 0))
        back.paste(Image.open(assets / f'{name}.webp').convert('RGBA'), (x0, y0))
        images[name] = back
        layers[name] = dict(file=f'{name}.webp', blend=blend,
                            x=round(x0 / SCALE, 2), y=round(y0 / SCALE, 2), w=round((x1 - x0) / SCALE, 2), h=round((y1 - y0) / SCALE, 2))

    for ph in PHASES:
        for part in ('back', 'body', 'front'):
            put(f'{part}_{ph}', load(png / f'{part}_{ph}.png'))
        if (png / f'lamplit_{ph}.png').exists():
            put(f'lamplit_{ph}', load(png / f'lamplit_{ph}.png'), 'overlay')
        for shade in ('potshade', 'sunshade'):
            if (png / f'{shade}_{ph}.png').exists():
                put(f'{shade}_{ph}', load(png / f'{shade}_{ph}.png'))
        if (png / f'tint_{ph}.png').exists():
            put(f'tint_{ph}', load(png / f'tint_{ph}.png'))
        put(f'sunlight_{ph}', load(png / f'sunlight_{ph}.png'), 'screen', black=True)
    put('lamps', load(png / 'lamps.png'), 'screen', black=True)
    put('wash', load(png / 'wash.png'), 'screen', black=True)
    for n in ('roofs', 'citylights', 'roofcaps', 'headmask'):
        put(n, load(png / f'{n}.png'))
    cloud = load(png / 'cloud.png')
    cloud.save(assets / 'cloud.webp', 'WEBP', quality=90, method=6, exact=True)
    layers['cloud'] = dict(file='cloud.webp', blend='normal', **json.loads((png / 'cloud.json').read_text()))

    scene = json.loads(scene_path.read_text())
    if layouts:
        # each look's own shapes; its clouds beyond the clear sky's four are the extra ones it adds
        base = len(scene['clouds'])
        for key, wx in scene['weathers'].items():
            dump = json.loads((layouts / f'{key}.json').read_text())
            assert dump['clouds'][:base] == scene['clouds'], f'{key}: the first clouds must be the clear sky\'s'
            wx['layout'] = dict(dump['layout'], clouds=dump['clouds'][base:])
    manifest = dict(version=1, canvas=dict(w=1280, h=720), layers=layers,
                    keyframes=scene['keyframes'], stars=scene['stars'], clouds=scene['clouds'],
                    weathers=scene['weathers'], tones=scene['tones'], panes=scene['panes'])
    (assets / 'manifest.json').write_text(json.dumps(manifest, indent=1, ensure_ascii=False))

    if verify:
        worst = 0
        for i, ph in enumerate(PHASES):
            kf = lambda n: scene['keyframes'][n]['values'][i] if n in scene['keyframes'] else 0
            out = load(verify / f'sky_{ph}.png')
            def over(name, alpha=1.0):
                nonlocal out
                if name not in images or alpha <= 0:
                    return
                layer = images[name]
                if alpha < 1:
                    a = np.asarray(layer).astype(np.float32); a[..., 3] *= alpha
                    layer = Image.fromarray(a.clip(0, 255).astype(np.uint8), 'RGBA')
                out = Image.alpha_composite(out, layer)
            def overlay(name, alpha=1.0):
                nonlocal out
                if name not in images or alpha <= 0:
                    return
                b = np.asarray(out).astype(np.float32) / 255
                s_ = np.asarray(images[name]).astype(np.float32) / 255
                sa = s_[..., 3:4] * alpha
                bl = np.where(b[..., :3] <= .5, 2 * b[..., :3] * s_[..., :3], 1 - 2 * (1 - b[..., :3]) * (1 - s_[..., :3]))
                b[..., :3] = b[..., :3] * (1 - sa) + bl * sa
                out = Image.fromarray((b * 255).round().astype(np.uint8), 'RGBA')
            def screen(name, alpha=1.0):
                nonlocal out
                if name not in images or alpha <= 0:
                    return
                b = np.asarray(out).astype(np.float32) / 255
                s = np.asarray(images[name].convert('RGB')).astype(np.float32) / 255 * alpha
                b[..., :3] = 1 - (1 - b[..., :3]) * (1 - s)
                out = Image.fromarray((b * 255).round().astype(np.uint8), 'RGBA')
            # the sun-shadow and tint images already carry their phase's keyframe opacity
            over(f'back_{ph}'); over(f'potshade_{ph}'); over(f'sunshade_{ph}'); over(f'body_{ph}'); over(f'front_{ph}'); over(f'tint_{ph}')
            overlay(f'lamplit_{ph}')
            screen(f'sunlight_{ph}'); screen('lamps', kf('tod-lamps')); screen('wash', kf('tod-wash'))
            ref = load(verify / f'full_{ph}.png')
            diff = np.abs(np.asarray(out).astype(int)[..., :3] - np.asarray(ref).astype(int)[..., :3])
            mean, p99 = diff.mean(), np.percentile(diff, 99)
            worst = max(worst, mean)
            ImageChops.difference(out.convert('RGB'), ref.convert('RGB')).point(lambda v: min(255, v * 8)).save(verify / f'diff_{ph}.png')
            out.convert('RGB').save(verify / f'recomposed_{ph}.png')
            print(f'{ph:5s}  mean diff {mean:.2f}  99th pct {p99:.0f} (of 255)')
        if worst > 2.0:
            sys.exit(f'recomposited scene differs from the board (mean {worst:.2f} > 2.0)')
    print(f'{len(layers)} layers -> {assets}')

if __name__ == '__main__':
    main()
