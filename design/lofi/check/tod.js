const { chromium } = require('playwright');
const fs = require('fs');
const src = fs.readFileSync('project/LofiTimeOfDay.dc.html', 'utf8');
const fnSrc = src.match(/function moonShape[\s\S]*?\n}\n/)[0];
const moonShape = new Function(fnSrc + '; return moonShape;')();
function page(at, play, moon) {
  const m = moonShape(moon);
  return src.replace(/<script src="\.\/support\.js"><\/script>/, '').replace(/\{\{ grain \}\}/g, '0.12')
    .replace(/\{\{ textShadow \}\}/g, '0 2px 24px rgba(8,16,36,0.55)').replace(/\{\{ delay \}\}/g, `-${at}s`).replace(/\{\{ play \}\}/g, play)
    .replace(/\{\{ moonPath \}\}/g, m.path).replace(/\{\{ moonGlow \}\}/g, m.glow).replace(/\{\{ moonLight \}\}/g, m.light)
    .replace(/<script type="text\/x-dc"[\s\S]*?<\/script>/, '').replace(/<link[^>]*fonts[^>]*>/g, '');
}
module.exports = { page, moonShape };
if (require.main === module) (async () => {
  const today = moonShape('today'); console.log('today: p=', today.p.toFixed(3), 'lit=', today.lit.toFixed(2));
  const b = await chromium.launch();
  const p = await b.newPage({ viewport: { width: 1280, height: 720 } });
  for (const [name, at] of [['dawn', 0], ['day', 6], ['dusk', 12], ['night', 18]]) {
    await p.setContent(page(at, 'paused', 'today')); await p.waitForTimeout(400);
    await p.screenshot({ path: `check/tod_${name}.png` });
  }
  const phases = ['new', 'waxing crescent', 'first quarter', 'waxing gibbous', 'full', 'waning gibbous', 'last quarter', 'waning crescent'];
  const p2 = await b.newPage({ viewport: { width: 1280, height: 720 }, deviceScaleFactor: 2 });
  for (const [i, ph] of phases.entries()) {
    await p2.setContent(page(18, 'paused', ph)); await p2.waitForTimeout(250);
    await p2.screenshot({ path: `check/moon_${i}.png`, clip: { x: 745, y: 45, width: 90, height: 86 } });
  }
  const img = f => 'data:image/png;base64,' + fs.readFileSync(f).toString('base64');
  await p.setViewportSize({ width: 1300, height: 790 });
  await p.setContent(`<body style="margin:0;background:#0b0f1e;font:600 16px system-ui;color:#e6eaf3;display:grid;grid-template-columns:640px 640px;gap:8px 12px;padding:6px">
    ${['dawn','day','dusk','night'].map(f=>`<figure style="margin:0"><img src="${img(`check/tod_${f}.png`)}" style="width:640px;height:360px;display:block;border-radius:8px"><figcaption style="margin-top:2px">${f[0].toUpperCase()+f.slice(1)}</figcaption></figure>`).join('')}</body>`);
  await p.screenshot({ path: 'check/tod_grid.png' });
  await p.setViewportSize({ width: 1000, height: 170 });
  await p.setContent(`<body style="margin:0;background:#0b0f1e;font:600 12px system-ui;color:#e6eaf3;display:flex;gap:8px;padding:8px">
    ${phases.map((ph,i)=>`<figure style="margin:0;text-align:center"><img src="${img(`check/moon_${i}.png`)}" style="width:112px;height:107px;display:block;border-radius:6px"><figcaption style="margin-top:4px">${ph}</figcaption></figure>`).join('')}</body>`);
  await p.screenshot({ path: 'check/moon_strip.png' });
  await b.close();
})();
