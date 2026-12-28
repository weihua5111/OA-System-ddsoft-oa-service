import { createRequire } from 'node:module';
const requireWeb = createRequire('D:/dev/ddsoft-oa-web/package.json');
const { chromium } = requireWeb('playwright');
const browser = await chromium.launch({ headless: true, executablePath: 'C:/Users/45113/AppData/Local/ms-playwright/chromium-1243/chrome-win64/chrome.exe', args: ['--disable-gpu', '--no-sandbox'] });
const ctx = await browser.newContext({ viewport: { width: 1440, height: 900 }, locale: 'en-US' });
const page = await ctx.newPage();
await page.goto('https://developer.mozilla.org/en-US/docs/Web/HTML/Reference/Elements/form', { waitUntil: 'load', timeout: 45000 });
await page.waitForTimeout(2000);
const res = await page.evaluate(() => {
  const inp = document.querySelector('input[type="search"], input[aria-label*="Filter" i], input[placeholder*="Filter" i]');
  if (!inp) return 'no input';
  const out = []; let cur = inp; let d = 0;
  while (cur && cur !== document.body && d < 9) {
    const cs = getComputedStyle(cur); const r = cur.getBoundingClientRect();
    out.push({ tag: cur.tagName, cls: String(cur.className || '').slice(0, 40), pos: cs.position, bg: cs.backgroundColor,
      rect: [Math.round(r.left), Math.round(r.top), Math.round(r.width), Math.round(r.height)], overflow: cs.overflowX + '/' + cs.overflowY,
      border: cs.borderTopWidth + ' ' + cs.borderTopColor, radius: cs.borderTopLeftRadius });
    cur = cur.parentElement; d++;
  }
  return out;
});
console.log(JSON.stringify(res, null, 1));
await browser.close();
