import { createRequire } from 'node:module';
const requireWeb = createRequire('D:/dev/ddsoft-oa-web/package.json');
const { chromium } = requireWeb('playwright');
const browser = await chromium.launch({ headless: true, executablePath: 'C:/Users/45113/AppData/Local/ms-playwright/chromium-1243/chrome-win64/chrome.exe', args: ['--disable-gpu', '--no-sandbox'] });
const ctx = await browser.newContext({ viewport: { width: 1440, height: 900 }, locale: 'en-US' });
const page = await ctx.newPage();
await page.goto('https://developer.mozilla.org/en-US/docs/Web/HTML/Reference/Elements/form', { waitUntil: 'load', timeout: 45000 });
await page.waitForTimeout(2000);
const res = await page.evaluate(() => {
  const all = Array.from(document.querySelectorAll('body *')).filter((el) => (el.textContent || '').trim().startsWith('This feature is well established') && el.children.length === 0);
  const out = [];
  for (const el of all.slice(0, 3)) {
    const cs = getComputedStyle(el); const r = el.getBoundingClientRect();
    const range = document.createRange(); range.selectNodeContents(el);
    const tr = range.getBoundingClientRect();
    const chain = []; let cur = el.parentElement; let d = 0;
    while (cur && cur !== document.body && d < 5) { const c2 = getComputedStyle(cur); const r2 = cur.getBoundingClientRect();
      chain.push({ tag: cur.tagName, cls: String(cur.className || '').slice(0, 40), rect: [Math.round(r2.left), Math.round(r2.top), Math.round(r2.width), Math.round(r2.height)], display: c2.display, justify: c2.justifyContent, align: c2.alignItems, gap: c2.gap, flex: c2.flex, padding: c2.padding });
      cur = cur.parentElement; d++; }
    out.push({ tag: el.tagName, cls: String(el.className || '').slice(0, 50), rect: [Math.round(r.left), Math.round(r.top), Math.round(r.width), Math.round(r.height)],
      rangeRect: [Math.round(tr.left), Math.round(tr.top), Math.round(tr.width), Math.round(tr.height)],
      display: cs.display, textAlign: cs.textAlign, padding: cs.padding, fs: cs.fontSize, chain });
  }
  return out;
});
console.log(JSON.stringify(res, null, 1).slice(0, 4500));
await browser.close();
