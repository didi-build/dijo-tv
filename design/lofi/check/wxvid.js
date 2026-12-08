// records each wx board for one 24 s loop at 640x360 into check/wxvid/<key>/, 4 at a time
const { chromium } = require('playwright'); const fs = require('fs'); const { moonShape } = require('./tod.js');
const keys = ['clear','partly','cloudy','fog','drizzle','rain','heavyrain','storm','sleet','flurries','snow','heavysnow'];
const m = moonShape('waxing gibbous');
const page = src => src.replace(/<script src="\.\/support\.js"><\/script>/, '').replace(/\{\{ grain \}\}/g, '0.12')
  .replace(/\{\{ textShadow \}\}/g, '0 2px 24px rgba(8,16,36,0.55)').replace(/\{\{ delay \}\}/g, '0s').replace(/\{\{ play \}\}/g, 'running')
  .replace(/\{\{ moonPath \}\}/g, m.path).replace(/\{\{ moonGlow \}\}/g, m.glow).replace(/\{\{ moonLight \}\}/g, m.light)
  .replace(/<script type="text\/x-dc"[\s\S]*?<\/script>/, '').replace(/<link[^>]*fonts[^>]*>/g, '');
(async () => {
  const b = await chromium.launch();
  const offs = {};
  for (const k of keys) {
    const t = Date.now();
    const ctx = await b.newContext({ viewport: { width: 1280, height: 720 }, recordVideo: { dir: `check/wxvid/${k}`, size: { width: 640, height: 360 } } });
    const p = await ctx.newPage();
    await p.setContent(page(fs.readFileSync(`project/wx_${k}.dc.html`, 'utf8')));
    await p.waitForTimeout(800);
    await p.evaluate(() => document.getAnimations().forEach(a => { a.currentTime = 0; }));   // restart every loop together
    offs[k] = (Date.now() - t) / 1000;
    await p.waitForTimeout(24500);
    await ctx.close();
  }
  fs.writeFileSync('check/wxvid/offsets.json', JSON.stringify(offs));
  await b.close();
})();
