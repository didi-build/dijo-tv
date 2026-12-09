const { chromium } = require('playwright');
const fs = require('fs');
(async () => {
  const b = await chromium.launch();
  const p = await b.newPage({ viewport: { width: 1280, height: 720 } });
  let h = fs.readFileSync(`project/LofiAnimeRoom.dc.html`, 'utf8');
  h = h.replace(/<script src="\.\/support\.js"><\/script>/, '').replace(/\{\{ grain \}\}/g, '0.14').replace(/\{\{ textShadow \}\}/g, '0 2px 18px rgba(0,0,0,0.35)')
       .replace(/<script type="text\/x-dc"[\s\S]*?<\/script>/, '').replace(/<link[^>]*fonts[^>]*>/g, '');
  await p.setContent(h);
  const out = [];
  for (const t of [0, 1.75, 2.3, 3.5]) {
    await p.evaluate(t => document.getAnimations().filter(a => /breathe/.test(a.animationName)).forEach(a => { a.pause(); a.currentTime = t * 1000; }), t);
    const bb = await p.evaluate(() => { const e = [...document.querySelectorAll('ellipse')].find(e => e.getAttribute('rx') == '62'); const r = e.getBoundingClientRect(); return [r.top.toFixed(1), r.height.toFixed(1)]; });
    out.push([t, bb]);
    await p.screenshot({ path: `check/br_${t}.png`, clip: { x: 1020, y: 470, width: 200, height: 100 } });
  }
  console.log(JSON.stringify(out), (await p.evaluate(() => document.getAnimations().filter(a => /breathe/.test(a.animationName)).length)));
  await b.close();
})();
