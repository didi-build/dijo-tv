const { chromium } = require('playwright');
const { page } = require('./tod.js');
(async () => {
  const b = await chromium.launch();
  const ctx = await b.newContext({ viewport: { width: 1280, height: 720 }, recordVideo: { dir: 'check/vid', size: { width: 1280, height: 720 } } });
  const p = await ctx.newPage();
  await p.setContent(page(0, 'running', process.env.MOON || 'today'));
  await p.waitForTimeout(25000);
  await ctx.close(); await b.close();
})();
