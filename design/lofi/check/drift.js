const { chromium } = require('playwright'); const fs = require('fs');
(async () => {
  const b = await chromium.launch(); const p = await b.newPage({ viewport: { width: 1280, height: 720 } });
  const src = fs.readFileSync('project/wx_partly.dc.html', 'utf8').replace(/<script src="\.\/support\.js"><\/script>/, '').replace(/\{\{ [a-zA-Z]+ \}\}/g, '0').replace(/<script type="text\/x-dc"[\s\S]*?<\/script>/, '');
  await p.setContent(src);
  const anims = await p.evaluate(() => document.getAnimations().filter(a => /drift/.test(a.animationName)).map(a => [a.animationName, (a.effect.getTiming().duration/1000).toFixed(0)+'s']));
  console.log(anims.length, JSON.stringify(anims.slice(0, 8)));
  const pos = async () => p.evaluate(() => [...document.querySelectorAll('g[style*="drift"]')].slice(0, 4).map(g => g.getBoundingClientRect().x.toFixed(0)));
  console.log('t0', await pos()); await p.waitForTimeout(5000); console.log('t5', await pos());
  await b.close();
})();
