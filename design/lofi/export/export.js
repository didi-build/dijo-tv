// Renders the Lo-fi scene's layers to PNG, one layer at a time, from the generated boards.
//   node export/export.js <boards-dir> <out-dir>
// <boards-dir> holds clear.html and heavysnow.html (written by export/build.sh). Every layer is rendered at
// 1920 x 1080 (the 1280 x 720 canvas at 1.5x). export/pack.py trims them, converts them to WebP and writes the
// manifest the app reads.
//
// The room is split around the dog's body, so the app can make him breathe:
//   back  = everything drawn before his body      body = his body alone      front = everything drawn after it
//   lamplit = the arm lamp's warm light on the beanbag and dog (overlay-blended, evening and night)
// Light that the weather turns up or down is kept out of the room images and exported on its own:
//   potshade = the pots' shadows from window light    sunshade = soft shadows under beanbag and dog    tint = the beanbag's shaded side by day
//   sunlight = window light on the floor (screen-blended)            lamps, wash = lamp glows, daylight wash
// The pieces that sway (curtains, plants) are exported on their own, so the app can turn them (sway.json says
// where they turn about and how fast). Pieces whose swing overlaps form a cluster; inside a cluster's box the room
// is split by drawing order: under = what is drawn before its first piece, seg_<piece> = what is drawn after that
// piece and before the cluster's next one (the last takes everything after). A slice that spans the dog's body is
// cut there, as the room is: seg_<piece> before the body, seg_<piece>_front after it, so the shadows under the dog go
// between them. Put back in order, the box is exact.
const { chromium } = require('playwright');
const fs = require('fs');
const path = require('path');

const [boardsDir, outDir] = process.argv.slice(2);
const PHASES = { dawn: 0, day: 6, dusk: 12, night: 18 };

// Sun shadows, split by how the weather weakens them: the pots' shadows fade with direct sun; the soft contact
// shadows under the beanbag and dog keep at least 35% under grey skies (wx_vals in wx_block.py).
const SUN_POTS = ['tod-pots-dawn', 'tod-pots-day', 'tod-pots-dusk'];
const SUN_CONTACT = ['tod-bshadow-dawn', 'tod-bshadow-day', 'tod-dshadow-dawn', 'tod-dshadow-day'];
const SUN_BACK = [...SUN_POTS, ...SUN_CONTACT];
const SUN_TINT = ['tod-shade-dawn'];
const SUN_LIGHT = ['tod-patch-dawn', 'tod-patch-day', 'tod-patch-dusk', 'tod-patch-night', 'tod-hi-win'];
const byAnim = names => names.map(n => `[style*="animation-name:${n}"]`).join(',');

// The swaying pieces, by the transform origin each one turns about (the design's lf-sway groups).
const SWAY = [
  ['curtain_left', '518px 12px'], ['pothos', '610px 0px'], ['bird', '110px 480px'], ['fiddle', '300px 500px'],
  ['curtain_right', '1042px 12px'], ['monstera', '415px 560px'], ['corner', '1250px 0px'],
];
const SWAY_DEG = 1.5;                       // lf-sway: rotate(-1.5deg) to rotate(1.5deg)
const swaySel = origin => `[style*="transform-origin: ${origin}; animation: lf-sway"]`;
const ALL_SWAY = '[style*="animation: lf-sway"]';

function prepare(src, phaseAt) {
  return src.replace(/<script src="\.\/support\.js"><\/script>/, '')
    .replace(/\{\{ grain \}\}/g, '0').replace(/\{\{ textShadow \}\}/g, 'none')
    .replace(/\{\{ delay \}\}/g, `-${phaseAt}s`).replace(/\{\{ play \}\}/g, 'paused')
    .replace(/\{\{ moonPath \}\}/g, '').replace(/\{\{ moonGlow \}\}/g, '0').replace(/\{\{ moonLight \}\}/g, '1')
    .replace(/<script type="text\/x-dc"[\s\S]*?<\/script>/, '').replace(/<link[^>]*fonts[^>]*>/g, '');
}

// Shows one of the four picture layers (sky, room, lamplit, light) and, inside it, only what `show` selects
// (or everything except what `hide` selects). Clip paths, masks and gradients always stay usable.
async function setup(page, { layers, show, hide, black, bg, hideFromBody, hideUpToBody, tops: topRange, css: extraCss }) {
  await page.evaluate(({ layers, show, hide, black, bg, hideFromBody, hideUpToBody, topRange, extraCss }) => {
    const root = document.querySelector('[style*="--lf-delay"]');
    const kids = [...root.children];
    const names = ['sky', 'room', 'lamplit', 'light'];
    // hidden layers stay in the page (invisible, not removed): the room's gradients are defined in the sky layer
    const on = kids.map((k, i) => i < 4 && layers.includes(names[i]));
    kids.forEach((k, i) => { if (i >= 4) k.style.display = 'none'; else k.style.visibility = on[i] ? '' : 'hidden'; });
    root.style.background = bg || (black ? '#000' : 'transparent');
    document.documentElement.style.background = document.body.style.background = black ? '#000' : 'transparent';
    const css = document.createElement('style');
    css.textContent = `
      [style*="animation: lf-"], [style*="animation: wx-"] { animation: none !important; }   /* rest pose: no sway, glow, breath or drift */
      [style*="lf-steam-rise"] { display: none !important; }               /* the app draws the steam live */
      .x-iso * { visibility: hidden; }
      .x-iso .x-show, .x-iso .x-show * { visibility: visible; }
      .x-hide, .x-hide * { visibility: hidden; }
      clipPath, clipPath *, mask, mask *, defs, defs *, linearGradient, linearGradient *, radialGradient, radialGradient * { visibility: visible !important; }` + (extraCss || '');
    document.head.appendChild(css);
    for (const svg of kids.filter((k, i) => on[i])) {
      if (show) { svg.classList.add('x-iso'); svg.querySelectorAll(show).forEach(e => e.classList.add('x-show')); }
      if (hide) svg.querySelectorAll(hide).forEach(e => e.classList.add('x-hide'));
    }
    // tops: [from, to): only the room's top-level elements drawn in that range (by drawing order) show
    if (topRange) {
      const room = kids[1];
      [...room.children].forEach((t, i) => {
        if (t.tagName === 'clipPath' || t.tagName === 'defs' || t.tagName === 'mask' || /Gradient$/.test(t.tagName)) return;
        if (i < topRange[0] || i >= topRange[1]) t.classList.add('x-hide');
      });
    }
    if (hideFromBody || hideUpToBody) {
      const room = kids[1];
      const body = room.querySelector('[style*="lf-breathe 4.6s"]');
      let top = body; while (top.parentNode !== room) top = top.parentNode;
      const tops = [...room.children], at = tops.indexOf(top);
      tops.forEach((t, i) => {
        if (t.tagName === 'clipPath' || t.tagName === 'defs' || t.tagName === 'mask' || /Gradient$/.test(t.tagName)) return;
        if ((hideFromBody && i >= at) || (hideUpToBody && i <= at)) t.classList.add('x-hide');
      });
    }
  }, { layers, show, hide, black, bg, hideFromBody, hideUpToBody, topRange, extraCss });
}

async function shot(browser, src, phaseAt, opts, file) {
  const page = await browser.newPage({ viewport: { width: 1280, height: 720 }, deviceScaleFactor: 1.5 });
  await page.setContent(prepare(src, phaseAt));
  await setup(page, opts);
  await page.waitForTimeout(150);
  await page.locator('[style*="--lf-delay"]').screenshot({ path: path.join(outDir, file), omitBackground: !opts.black && !opts.bg });
  await page.close();
}

// Where each swaying piece is in the drawing order, the box it can swing through (canvas px, rounded out to even
// px so the 1.5x export lands on whole pixels), and the clusters of pieces whose boxes overlap.
async function swayPlan(browser, src) {
  const page = await browser.newPage({ viewport: { width: 1280, height: 720 } });
  await page.setContent(prepare(src, PHASES.day));
  const found = await page.evaluate(({ SWAY }) => {
    const room = document.querySelector('[style*="--lf-delay"]').children[1];
    const tops = [...room.children];
    let body = room.querySelector('[style*="lf-breathe 4.6s"]'); while (body.parentNode !== room) body = body.parentNode;
    return { body: tops.indexOf(body), pieces: SWAY.map(([name, css]) => {
      const g = room.querySelector(`[style*="transform-origin: ${css}; animation: lf-sway"]`);
      let t = g; while (t.parentNode !== room) t = t.parentNode;
      if (t !== g) throw new Error(`${name} is not one of the room's top-level elements`);
      const r = g.getBBox();
      const period = parseFloat(/lf-sway ([\d.]+)s/.exec(g.getAttribute('style'))[1]);
      return { name, css, top: tops.indexOf(t), period, bbox: [r.x, r.y, r.x + r.width, r.y + r.height] };
    }) };
  }, { SWAY });
  await page.close();
  const rad = SWAY_DEG * Math.PI / 180;
  const pieces = found.pieces.map(p => {
    const [ox, oy] = p.css.split(' ').map(parseFloat);
    const xs = [], ys = [];
    for (const a of [-rad, 0, rad]) for (const [x, y] of [[p.bbox[0], p.bbox[1]], [p.bbox[2], p.bbox[1]], [p.bbox[0], p.bbox[3]], [p.bbox[2], p.bbox[3]]]) {
      xs.push(ox + (x - ox) * Math.cos(a) - (y - oy) * Math.sin(a)); ys.push(oy + (x - ox) * Math.sin(a) + (y - oy) * Math.cos(a));
    }
    const down = v => Math.max(0, Math.floor(v / 2) * 2), up = (v, max) => Math.min(max, Math.ceil(v / 2) * 2);
    const box = [down(Math.min(...xs) - 3), down(Math.min(...ys) - 3), up(Math.max(...xs) + 3, 1280), up(Math.max(...ys) + 3, 720)];
    return { name: p.name, css: p.css, top: p.top, period: p.period, origin: [ox, oy], degrees: SWAY_DEG, box };
  });
  // clusters: merge pieces whose boxes overlap, until no two cluster boxes do
  const overlap = (a, b) => a[0] < b[2] && b[0] < a[2] && a[1] < b[3] && b[1] < a[3];
  let clusters = pieces.map(p => ({ box: [...p.box], pieces: [p] }));
  for (let merged = true; merged;) {
    merged = false;
    outer: for (let i = 0; i < clusters.length; i++) for (let j = i + 1; j < clusters.length; j++) if (overlap(clusters[i].box, clusters[j].box)) {
      const a = clusters[i], c = clusters[j];
      a.box = [Math.min(a.box[0], c.box[0]), Math.min(a.box[1], c.box[1]), Math.max(a.box[2], c.box[2]), Math.max(a.box[3], c.box[3])];
      a.pieces.push(...c.pieces); clusters.splice(j, 1); merged = true; break outer;
    }
  }
  clusters = clusters.map(c => {
    const ps = c.pieces.sort((x, y) => x.top - y.top);
    return { name: ps[0].name, box: c.box, pieces: ps.map(p => p.name) };
  });
  return { body: found.body, pieces, clusters };
}

(async () => {
  fs.mkdirSync(path.join(outDir, 'ref'), { recursive: true });
  const clear = fs.readFileSync(path.join(boardsDir, 'clear.html'), 'utf8');
  const snow = fs.readFileSync(path.join(boardsDir, 'heavysnow.html'), 'utf8');
  const b = await chromium.launch();
  const sunHidden = byAnim([...SUN_BACK, ...SUN_TINT]);
  const sway = await swayPlan(b, clear);
  fs.writeFileSync(path.join(outDir, 'sway.json'), JSON.stringify(sway, null, 1));
  const still = `${sunHidden}, ${ALL_SWAY}`;
  for (const [ph, at] of Object.entries(PHASES)) {
    await shot(b, clear, at, { layers: ['room'], hide: sunHidden, hideFromBody: true }, `back_${ph}.png`);
    await shot(b, clear, at, { layers: ['room'], show: '[style*="lf-breathe 4.6s"]' }, `body_${ph}.png`);
    await shot(b, clear, at, { layers: ['room'], hide: sunHidden, hideUpToBody: true }, `front_${ph}.png`);
    // the arm lamp's warm light on the beanbag and dog: overlay-blended over everything, as on the board
    if (ph === 'dusk' || ph === 'night') await shot(b, clear, at, { layers: ['lamplit'] }, `lamplit_${ph}.png`);
    if (ph !== 'night') await shot(b, clear, at, { layers: ['room'], show: byAnim(SUN_POTS) }, `potshade_${ph}.png`);
    if (ph === 'dawn' || ph === 'day') await shot(b, clear, at, { layers: ['room'], show: byAnim(SUN_CONTACT) }, `sunshade_${ph}.png`);
    if (ph === 'dawn' || ph === 'day') await shot(b, clear, at, { layers: ['room'], show: byAnim(SUN_TINT) }, `tint_${ph}.png`);
    await shot(b, clear, at, { layers: ['light'], show: byAnim(SUN_LIGHT), black: true }, `sunlight_${ph}.png`);
    for (const p of sway.pieces) await shot(b, clear, at, { layers: ['room'], show: swaySel(p.css) }, `sway_${p.name}_${ph}.png`);
    // each piece in place, over what is drawn before it in its cluster, and that background alone: the room's
    // time-of-day filter brightens the room as a whole (1.22x by day), which a piece alone, clipped at white, cannot
    // show; pack.py uses these two to give the piece the strength it has in place
    for (const c of sway.clusters) for (let k = 0; k < c.pieces.length; k++) {
      const p = sway.pieces.find(q => q.name === c.pieces[k]);
      const later = sway.pieces.filter(q => !c.pieces.slice(0, k + 1).includes(q.name)).map(q => swaySel(q.css));
      const hide = [sunHidden, ...later].join(', ');
      await shot(b, clear, at, { layers: ['room'], hide, tops: [0, p.top + 1] }, `swayT_${p.name}_${ph}.png`);
      await shot(b, clear, at, { layers: ['room'], hide: `${hide}, ${swaySel(p.css)}`, tops: [0, p.top + 1] }, `swayU_${p.name}_${ph}.png`);
    }
    for (const c of sway.clusters) {
      const tops = c.pieces.map(n => sway.pieces.find(p => p.name === n).top);
      await shot(b, clear, at, { layers: ['room'], hide: still, tops: [0, tops[0]] }, `under_${c.name}_${ph}.png`);
      for (let k = 0; k < tops.length; k++) {
        const from = tops[k] + 1, to = k + 1 < tops.length ? tops[k + 1] : 1e9;
        const split = from <= sway.body && sway.body < to;
        await shot(b, clear, at, { layers: ['room'], hide: still, tops: [from, split ? sway.body : to] }, `seg_${c.pieces[k]}_${ph}.png`);
        if (split) await shot(b, clear, at, { layers: ['room'], hide: still, tops: [sway.body + 1, to] }, `seg_${c.pieces[k]}_front_${ph}.png`);
      }
    }
    // references for pack.py --verify: the sky alone, and the whole scene (no clock, no tiles)
    await shot(b, clear, at, { layers: ['sky'], bg: '#1A2542' }, `ref/sky_${ph}.png`);
    await shot(b, clear, at, { layers: ['sky', 'room', 'lamplit', 'light'], bg: '#1A2542' }, `ref/full_${ph}.png`);
  }
  await shot(b, clear, PHASES.night, { layers: ['light'], show: byAnim(['tod-lamps']), black: true }, 'lamps.png');
  await shot(b, clear, PHASES.day, { layers: ['light'], show: byAnim(['tod-wash']), black: true }, 'wash.png');
  await shot(b, clear, PHASES.day, { layers: ['sky'], show: byAnim(['tod-roofs']) }, 'roofs.png');
  await shot(b, clear, PHASES.night, { layers: ['sky'], show: byAnim(['tod-citylights']) }, 'citylights.png');
  // ungraded: the roofs' time-of-day and weather grade is applied by the app, as for the roofs themselves
  await shot(b, snow, PHASES.day, { layers: ['sky'], show: '#wx-caps-flat, #wx-caps-peaks',
                                    css: '[style*="animation-name:tod-roofs"] { animation: none !important; filter: none !important; }' }, 'roofcaps.png');
  await shot(b, clear, PHASES.day, { layers: ['room'], show: '[style*="lf-breathe-head"]' }, 'headmask.png');

  // one cloud, alone, at the largest size the scene uses (scale 1.25), centred in its own image
  const page = await b.newPage({ viewport: { width: 1280, height: 720 }, deviceScaleFactor: 1.5 });
  await page.setContent(prepare(clear, PHASES.day));
  const box = await page.evaluate(() => {
    const sky = document.querySelector('[style*="--lf-delay"] > svg');
    const inner = sky.querySelector('[style*="animation-name:tod-clouds"] g[transform^="translate"]');
    const defs = sky.querySelector('defs').outerHTML;
    const S = 1.25, X0 = -105, Y0 = -75, W = 240, H = 130;           // cloud extents at scale 1, with margin
    const g = inner.innerHTML;
    document.body.innerHTML = `<svg id="c" xmlns="http://www.w3.org/2000/svg" width="${W * S}" height="${H * S}" viewBox="${X0} ${Y0} ${W} ${H}" style="display:block">${defs}${g}</svg>`;
    document.documentElement.style.background = document.body.style.background = 'transparent';
    document.body.style.margin = '0';
    return { scale: S, x0: X0, y0: Y0, w: W, h: H };
  });
  await page.locator('#c').screenshot({ path: path.join(outDir, 'cloud.png'), omitBackground: true });
  fs.writeFileSync(path.join(outDir, 'cloud.json'), JSON.stringify(box));
  await page.close();
  await b.close();
})();
