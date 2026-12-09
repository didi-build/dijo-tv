const { chromium } = require('playwright'); const fs = require('fs'); const { moonShape } = require('./tod.js');
(async () => {
  const b = await chromium.launch(); const p = await b.newPage({ viewport: { width: 1280, height: 720 } });
  const m = moonShape('waxing gibbous');
  const src = fs.readFileSync('project/wx_storm.dc.html', 'utf8').replace(/<script src="\.\/support\.js"><\/script>/, '').replace(/\{\{ grain \}\}/g, '0.12')
    .replace(/\{\{ textShadow \}\}/g, '0 2px 24px rgba(8,16,36,0.55)').replace(/\{\{ delay \}\}/g, '-18s').replace(/\{\{ play \}\}/g, 'paused')
    .replace(/\{\{ moonPath \}\}/g, m.path).replace(/\{\{ moonGlow \}\}/g, m.glow).replace(/\{\{ moonLight \}\}/g, m.light)
    .replace(/<script type="text\/x-dc"[\s\S]*?<\/script>/, '').replace(/<link[^>]*fonts[^>]*>/g, '');
  await p.setContent(src); await p.waitForTimeout(500);
  await p.evaluate(() => document.getAnimations().filter(a => /wx-bolt|wx-flash/.test(a.animationName)).forEach(a => { a.pause(); a.currentTime = 2000 + 0.887 * 9000; }));
  await p.waitForTimeout(100);
  await p.screenshot({ path: 'check/storm_bolt.png', clip: { x: 480, y: 10, width: 640, height: 440 } });
  await b.close();
})();
