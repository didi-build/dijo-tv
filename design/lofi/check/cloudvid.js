const { chromium } = require('playwright'); const fs = require('fs'); const { moonShape } = require('./tod.js');
(async () => {
  const b = await chromium.launch(); const m = moonShape('waxing gibbous');
  const src = fs.readFileSync('project/wx_partly.dc.html', 'utf8').replace(/<script src="\.\/support\.js"><\/script>/, '').replace(/\{\{ grain \}\}/g, '0.12')
    .replace(/\{\{ textShadow \}\}/g, '0 2px 24px rgba(8,16,36,0.55)').replace(/\{\{ delay \}\}/g, '-6s').replace(/\{\{ play \}\}/g, 'paused')
    .replace(/\{\{ moonPath \}\}/g, m.path).replace(/\{\{ moonGlow \}\}/g, m.glow).replace(/\{\{ moonLight \}\}/g, m.light)
    .replace(/<script type="text\/x-dc"[\s\S]*?<\/script>/, '').replace(/<link[^>]*fonts[^>]*>/g, '');
  const ctx = await b.newContext({ viewport: { width: 1280, height: 720 }, recordVideo: { dir: 'check/cloudvid', size: { width: 1280, height: 720 } } });
  const p = await ctx.newPage(); await p.setContent(src); await p.waitForTimeout(21000);
  await ctx.close(); await b.close();
})();
