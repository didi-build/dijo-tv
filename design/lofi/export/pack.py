"""Packs the exported layers for the app, and proves the split is faithful.

    python3 -I export/pack.py <png-dir> <scene.json> <assets-dir> [--verify <ref-dir>]

- Trims every layer to its visible box and saves it as WebP; the manifest records each box in canvas pixels
  (1280 x 720), so the app places layers without knowing the export scale.
- Writes manifest.json: layer boxes plus the scene numbers (time-of-day keyframes, stars, clouds, weather table).
  --layouts <dir>: each weather's own shapes (from DUMP runs), stored under its entry as `layout`.
- The swaying pieces (sway.json from export.js): each piece trimmed; each cluster's `under` and `seg_<piece>`
  layers cropped to the cluster's box first, so nothing outside it is kept. The manifest's `sway` section says how
  each piece turns and which cluster it belongs to.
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

def in_place(piece, shown, behind):
    """The piece, strengthened where on its own it falls short of how it looks in place (`shown`, over `behind`).

    The room's filter brightens the room after it is put together, so a pale see-through piece (a sheer curtain by
    day) brightens what is behind it more than a picture of the piece alone can, clipped at white. Where that is so,
    the piece's opacity is raised just enough, and its colour set, that drawn over `behind` it gives `shown`.
    """
    p = np.asarray(piece).astype(np.float32) / 255
    t4 = np.asarray(shown).astype(np.float32) / 255
    u4 = np.asarray(behind).astype(np.float32) / 255
    t, u = t4[..., :3], u4[..., :3]
    a = p[..., 3:4]
    made = a * p[..., :3] + (1 - a) * u
    need = np.where(t > u, (t - u) / np.maximum(1 - u, 1e-3), (u - t) / np.maximum(u, 1e-3)).max(axis=2, keepdims=True)
    # only over the solid room: in the window the room is clear, and the piece is drawn over the live sky
    solid = (u4[..., 3:4] == 1) & (t4[..., 3:4] == 1)
    off = solid & (np.abs(made - t).max(axis=2, keepdims=True) > 2 / 255) & (a > 0) & (need > a)
    a2 = np.where(off, np.clip(need, 0, 1), a)
    c2 = np.where(off, np.clip(u + (t - u) / np.maximum(a2, 1e-3), 0, 1), p[..., :3])
    return Image.fromarray((np.concatenate([c2, a2], axis=2) * 255).round().astype(np.uint8), 'RGBA')

def main():
    png, scene_path, assets = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2]), pathlib.Path(sys.argv[3])
    verify = pathlib.Path(sys.argv[sys.argv.index('--verify') + 1]) if '--verify' in sys.argv else None
    layouts = pathlib.Path(sys.argv[sys.argv.index('--layouts') + 1]) if '--layouts' in sys.argv else None
    assets.mkdir(parents=True, exist_ok=True)
    layers, images = {}, {}
    sway = json.loads((png / 'sway.json').read_text())

    def put(name, img, blend='normal', black=False, within=None):
        if within:                                         # canvas-px box: keep only what is inside it
            x0, y0, x1, y1 = (round(v * SCALE) for v in within)
            keep = Image.new('RGBA', img.size, (0, 0, 0, 0))
            keep.paste(img.crop((x0, y0, x1, y1)), (x0, y0))
            img = keep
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
        for piece in sway['pieces']:
            n = piece['name']
            put(f'sway_{n}_{ph}', in_place(load(png / f'sway_{n}_{ph}.png'), load(png / f'swayT_{n}_{ph}.png'), load(png / f'swayU_{n}_{ph}.png')))
        for c in sway['clusters']:
            put(f'under_{c["name"]}_{ph}', load(png / f'under_{c["name"]}_{ph}.png'), within=c['box'])
            for n in c['pieces']:
                for part in (f'seg_{n}', f'seg_{n}_front'):
                    if (png / f'{part}_{ph}.png').exists():
                        put(f'{part}_{ph}', load(png / f'{part}_{ph}.png'), within=c['box'])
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
                    weathers=scene['weathers'], tones=scene['tones'], panes=scene['panes'],
                    sway=dict(pieces=[{k: p[k] for k in ('name', 'origin', 'period', 'degrees', 'box')} for p in sway['pieces']],
                              clusters=sway['clusters']))
    (assets / 'manifest.json').write_text(json.dumps(manifest, indent=1, ensure_ascii=False))

    if verify:
        worst = 0
        for i, ph in enumerate(PHASES):
            kf = lambda n: scene['keyframes'][n]['values'][i] if n in scene['keyframes'] else 0
            sky = load(verify / f'sky_{ph}.png')
            out = Image.new('RGBA', sky.size, (0, 0, 0, 0))      # the room first, as the app builds it, then over the sky
            def over(name, alpha=1.0, box=None):
                nonlocal out
                if name not in images or alpha <= 0:
                    return
                layer = images[name]
                if alpha < 1 or box:
                    a = np.asarray(layer).astype(np.float32)
                    a[..., 3] *= alpha
                    if box:
                        m = np.zeros(a.shape[:2], np.float32); x0, y0, x1, y1 = (round(v * SCALE) for v in box); m[y0:y1, x0:x1] = 1
                        a[..., 3] *= m
                    layer = Image.fromarray(a.clip(0, 255).round().astype(np.uint8), 'RGBA')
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
            # each sway cluster's box, rebuilt from its own layers at rest, as the app draws it: the room behind the
            # pieces (with the pots' shadows), then each piece and what is drawn after it; where that is cut at the dog's
            # body, the contact shadows and the body go in the cut, as in the room; the beanbag's tint last
            for c in sway['clusters']:
                x0, y0, x1, y1 = (round(v * SCALE) for v in c['box'])
                a = np.asarray(out).copy(); a[y0:y1, x0:x1] = 0; out = Image.fromarray(a, 'RGBA')
                over(f'under_{c["name"]}_{ph}'); over(f'potshade_{ph}', box=c['box'])
                cut = any(f'seg_{n}_front_{ph}' in images for n in c['pieces'])
                if not cut:
                    over(f'sunshade_{ph}', box=c['box'])
                for n in c['pieces']:
                    over(f'sway_{n}_{ph}', box=c['box']); over(f'seg_{n}_{ph}')
                    if f'seg_{n}_front_{ph}' in images:
                        over(f'sunshade_{ph}', box=c['box']); over(f'body_{ph}', box=c['box']); over(f'seg_{n}_front_{ph}')
                over(f'tint_{ph}', box=c['box'])
            out = Image.alpha_composite(sky, out)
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
