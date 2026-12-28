import { createRequire } from 'node:module';
const requireWeb = createRequire('D:/dev/ddsoft-oa-web/package.json');
const { chromium } = requireWeb('playwright');
const browser = await chromium.launch({ headless: true, executablePath: 'C:/Users/45113/AppData/Local/ms-playwright/chromium-1243/chrome-win64/chrome.exe', args: ['--disable-gpu', '--no-sandbox'] });
const ctx = await browser.newContext({ viewport: { width: 1440, height: 900 }, locale: 'en-US' });
const page = await ctx.newPage();
await page.goto('https://echarts.apache.org/examples/en/index.html', { waitUntil: 'load', timeout: 45000 });
await page.waitForTimeout(1500);
const res = await page.evaluate(() => {
  const a = Array.from(document.querySelectorAll('a')).find((x) => (x.textContent || '').trim() === 'Docs');
  if (!a) return 'no docs link';
  const r = a.getBoundingClientRect();
  const chain = []; let cur = a.parentElement; let d = 0;
  while (cur && cur !== document.documentElement && d < 12) {
    const cs = getComputedStyle(cur); const cr = cur.getBoundingClientRect();
    if (/(hidden|clip|auto|scroll)/.test(cs.overflowX) || /(hidden|clip|auto|scroll)/.test(cs.overflowY)) {
      chain.push({ tag: cur.tagName, id: cur.id, cls: String(cur.className || '').slice(0, 40), ox: cs.overflowX, oy: cs.overflowY,
        rect: [Math.round(cr.left), Math.round(cr.top), Math.round(cr.width), Math.round(cr.height)] });
    }
    cur = cur.parentElement; d++;
  }
  return { rect: [Math.round(r.left), Math.round(r.top), Math.round(r.width), Math.round(r.height)], chain };
});
console.log(JSON.stringify(res, null, 1));
await browser.close();
