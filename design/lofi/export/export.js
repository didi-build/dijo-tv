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

function prepare(src, phaseAt) {
  return src.replace(/<script src="\.\/support\.js"><\/script>/, '')
    .replace(/\{\{ grain \}\}/g, '0').replace(/\{\{ textShadow \}\}/g, 'none')
    .replace(/\{\{ delay \}\}/g, `-${phaseAt}s`).replace(/\{\{ play \}\}/g, 'paused')
    .replace(/\{\{ moonPath \}\}/g, '').replace(/\{\{ moonGlow \}\}/g, '0').replace(/\{\{ moonLight \}\}/g, '1')
    .replace(/<script type="text\/x-dc"[\s\S]*?<\/script>/, '').replace(/<link[^>]*fonts[^>]*>/g, '');
}

// Shows one of the four picture layers (sky, room, lamplit, light) and, inside it, only what `show` selects
// (or everything except what `hide` selects). Clip paths, masks and gradients always stay usable.
async function setup(page, { layers, show, hide, black, bg, hideFromBody, hideUpToBody, css: extraCss }) {
  await page.evaluate(({ layers, show, hide, black, bg, hideFromBody, hideUpToBody, extraCss }) => {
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
      clipPath, clipPath *, mask, mask *, defs, defs * { visibility: visible !important; }` + (extraCss || '');
    document.head.appendChild(css);
    for (const svg of kids.filter((k, i) => on[i])) {
      if (show) { svg.classList.add('x-iso'); svg.querySelectorAll(show).forEach(e => e.classList.add('x-show')); }
      if (hide) svg.querySelectorAll(hide).forEach(e => e.classList.add('x-hide'));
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
  }, { layers, show, hide, black, bg, hideFromBody, hideUpToBody, extraCss });
}

async function shot(browser, src, phaseAt, opts, file) {
  const page = await browser.newPage({ viewport: { width: 1280, height: 720 }, deviceScaleFactor: 1.5 });
  await page.setContent(prepare(src, phaseAt));
  await setup(page, opts);
  await page.waitForTimeout(150);
  await page.locator('[style*="--lf-delay"]').screenshot({ path: path.join(outDir, file), omitBackground: !opts.black && !opts.bg });
  await page.close();
}

(async () => {
  fs.mkdirSync(path.join(outDir, 'ref'), { recursive: true });
  const clear = fs.readFileSync(path.join(boardsDir, 'clear.html'), 'utf8');
  const snow = fs.readFileSync(path.join(boardsDir, 'heavysnow.html'), 'utf8');
  const b = await chromium.launch();
  const sunHidden = byAnim([...SUN_BACK, ...SUN_TINT]);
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
