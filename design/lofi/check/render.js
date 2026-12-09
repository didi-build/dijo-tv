const { chromium } = require('playwright');
const fs = require('fs');
(async () => {
  const b = await chromium.launch();
  const p = await b.newPage({ viewport: { width: 1280, height: 720 } });
  for (const f of ['LofiAnimeRoom']) {
    let h = fs.readFileSync(`project/${f}.dc.html`, 'utf8');
    h = h.replace(/<script src="\.\/support\.js"><\/script>/, '').replace(/\{\{ grain \}\}/g, '0.14').replace(/\{\{ textShadow \}\}/g, '0 2px 18px rgba(0,0,0,0.35)')
         .replace(/<script type="text\/x-dc"[\s\S]*?<\/script>/, '').replace(/<link[^>]*fonts[^>]*>/g, '');
    await p.setContent(h);
    await p.waitForTimeout(300);
    await p.screenshot({ path: `check/${f}.png` });
  }
  await b.close();
})();
