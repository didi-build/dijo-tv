// node check/wx.js <key> [<key> ...] : renders project/wx_<key>.dc.html at dawn/day/dusk/night into check/wx_<key>_grid.png
const { chromium } = require('playwright');
const fs = require('fs');
const { moonShape } = require('./tod.js');
function page(src, at, moon) {
  const m = moonShape(moon);
  return src.replace(/<script src="\.\/support\.js"><\/script>/, '').replace(/\{\{ grain \}\}/g, '0.12')
    .replace(/\{\{ textShadow \}\}/g, '0 2px 24px rgba(8,16,36,0.55)').replace(/\{\{ delay \}\}/g, `-${at}s`).replace(/\{\{ play \}\}/g, 'paused')
    .replace(/\{\{ moonPath \}\}/g, m.path).replace(/\{\{ moonGlow \}\}/g, m.glow).replace(/\{\{ moonLight \}\}/g, m.light)
    .replace(/<script type="text\/x-dc"[\s\S]*?<\/script>/, '').replace(/<link[^>]*fonts[^>]*>/g, '');
}
(async () => {
  const b = await chromium.launch();
  const p = await b.newPage({ viewport: { width: 1280, height: 720 } });
  const img = f => 'data:image/png;base64,' + fs.readFileSync(f).toString('base64');
  for (const key of process.argv.slice(2)) {
    const src = fs.readFileSync(`project/wx_${key}.dc.html`, 'utf8');
    await p.setViewportSize({ width: 1280, height: 720 });
    for (const [name, at] of [['dawn', 0], ['day', 6], ['dusk', 12], ['night', 18]]) {
      await p.setContent(page(src, at, 'waxing gibbous')); await p.waitForTimeout(1200);
      await p.screenshot({ path: `check/wx_${key}_${name}.png` });
    }
    await p.setViewportSize({ width: 1300, height: 760 });
    await p.setContent(`<body style="margin:0;background:#0b0f1e;font:600 16px system-ui;color:#e6eaf3;display:grid;grid-template-columns:640px 640px;gap:6px 12px;padding:6px">
      ${['dawn','day','dusk','night'].map(f=>`<img src="${img(`check/wx_${key}_${f}.png`)}" style="width:640px;height:360px;display:block;border-radius:8px">`).join('')}</body>`);
    await p.screenshot({ path: `check/wx_${key}_grid.png` });
  }
  await b.close();
})();
