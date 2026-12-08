// Checks the agreed success criterion for the injected navigation script (docs/BACKLOG.md):
// on a list page and a grid page, every focusable item can be reached and opened with arrows + OK.
// Run: node test/tvnav.test.js   (uses the pre-installed Playwright + Chromium)
const { chromium } = require('playwright');
const fs = require('fs');
const path = require('path');
const assert = require('assert');

const script = fs.readFileSync(path.join(__dirname, '../src/main/assets/tvnav.js'), 'utf8');

const LIST = `<body style="margin:0;font:20px sans-serif">
  <nav><a href="#a" id="n1">Home</a> <a href="#b" id="n2">Shows</a></nav>
  ${Array.from({ length: 30 }, (_, i) => `<p><a href="#i${i}" id="l${i}">Item ${i}</a></p>`).join('')}
  <div id="custom" tabindex="0" onclick="this.dataset.clicked=1">Custom (div with tabindex)</div>
  <div id="skipped" tabindex="-1">Not in Tab order</div>
  <button id="disabled" disabled>Disabled</button>
</body>`;

const GRID = `<body style="margin:0">
  <div style="display:grid;grid-template-columns:repeat(4,200px);gap:20px;padding:20px">
  ${Array.from({ length: 12 }, (_, i) => `<button id="g${i}" style="height:120px" onclick="this.dataset.clicked=1">${i}</button>`).join('')}
  </div>
</body>`;

const OWN_KEYS = `<body><button id="b1">1</button><button id="b2">2</button>
  <script>addEventListener('keydown', e => { if (e.key.startsWith('Arrow')) { e.preventDefault(); document.body.dataset.handled = e.key; } }, true)</script>
</body>`;

async function page(browser, html) {
  const p = await browser.newPage({ viewport: { width: 960, height: 540 } });
  await p.setContent(html);
  await p.addScriptTag({ content: script });
  return p;
}

const focused = (p) => p.evaluate(() => document.activeElement && document.activeElement.id);

(async () => {
  const browser = await chromium.launch();
  try {
    // List: Down walks every row (n2 sits beside n1, so it is reached with Right, below), skipping tabindex=-1 and disabled.
    {
      const p = await page(browser, LIST);
      const seen = [];
      for (let i = 0; i < 40; i++) { await p.keyboard.press('ArrowDown'); seen.push(await focused(p)); }
      const expected = ['n1', ...Array.from({ length: 30 }, (_, i) => `l${i}`), 'custom'];
      for (const id of expected) assert(seen.includes(id), `list: never reached ${id}`);
      assert(!seen.includes('skipped') && !seen.includes('disabled'), 'list: reached a non-Tab item');
      // Right from the first nav link reaches the second (same row).
      await p.evaluate(() => document.getElementById('n1').focus());
      await p.keyboard.press('ArrowRight');
      assert.strictEqual(await focused(p), 'n2', 'list: Right in nav row');
      // OK clicks a div that Enter would not activate natively.
      await p.evaluate(() => document.getElementById('custom').focus());
      await p.keyboard.press('Enter');
      assert.strictEqual(await p.evaluate(() => document.getElementById('custom').dataset.clicked), '1', 'list: OK on custom item');
      // The focused item was scrolled into view.
      const inView = await p.evaluate(() => { const r = document.activeElement.getBoundingClientRect(); return r.top >= 0 && r.bottom <= innerHeight; });
      assert(inView, 'list: focused item scrolled into view');
      console.log('ok  list page: every item reachable, skips non-Tab items, OK clicks, scrolls');
    }

    // Grid: arrows move geometrically (Down goes to the item below, not the next in order).
    {
      const p = await page(browser, GRID);
      await p.keyboard.press('ArrowDown');
      assert.strictEqual(await focused(p), 'g0', 'grid: first press focuses first item');
      await p.keyboard.press('ArrowDown');
      assert.strictEqual(await focused(p), 'g4', 'grid: Down goes to the item below');
      await p.keyboard.press('ArrowRight');
      assert.strictEqual(await focused(p), 'g5', 'grid: Right');
      await p.keyboard.press('ArrowUp');
      assert.strictEqual(await focused(p), 'g1', 'grid: Up goes to the item above');
      await p.keyboard.press('ArrowLeft');
      assert.strictEqual(await focused(p), 'g0', 'grid: Left');
      // Fallback to Tab order: Right at the end of a row continues on the next row.
      await p.evaluate(() => document.getElementById('g3').focus());
      await p.keyboard.press('ArrowRight');
      assert.strictEqual(await focused(p), 'g4', 'grid: Right at row end falls back to Tab order');
      // Every cell reachable.
      const seen = new Set();
      await p.evaluate(() => document.getElementById('g0').focus());
      for (const k of ['ArrowRight', 'ArrowRight', 'ArrowRight', 'ArrowDown', 'ArrowLeft', 'ArrowLeft', 'ArrowLeft', 'ArrowDown', 'ArrowRight', 'ArrowRight', 'ArrowRight']) {
        await p.keyboard.press(k); seen.add(await focused(p));
      }
      seen.add('g0');
      assert.strictEqual(seen.size, 12, `grid: reached ${seen.size}/12 cells`);
      await p.keyboard.press('Enter');
      assert.strictEqual(await p.evaluate(() => document.activeElement.dataset.clicked), '1', 'grid: OK opens');
      console.log('ok  grid page: geometric arrows, Tab-order fallback, all 12 cells reachable, OK opens');
    }

    // Stay out of the way: a page that handles arrows itself keeps control.
    {
      const p = await page(browser, OWN_KEYS);
      await p.keyboard.press('ArrowDown');
      assert.strictEqual(await focused(p), '', 'own keys: script must not move focus');
      assert.strictEqual(await p.evaluate(() => document.body.dataset.handled), 'ArrowDown');
      console.log('ok  page with its own key handling: script stays out of the way');
    }
  } finally {
    await browser.close();
  }
})().catch((e) => { console.error('FAIL', e.message); process.exit(1); });
