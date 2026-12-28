import { createRequire } from 'node:module';
const requireWeb = createRequire('D:/dev/ddsoft-oa-web/package.json');
const { chromium } = requireWeb('playwright');
const browser = await chromium.launch({ headless: true, executablePath: 'C:/Users/45113/AppData/Local/ms-playwright/chromium-1243/chrome-win64/chrome.exe', args: ['--disable-gpu', '--no-sandbox'] });
const ctx = await browser.newContext({ viewport: { width: 1440, height: 900 }, locale: 'en-US' });
const page = await ctx.newPage();
await page.goto('https://echarts.apache.org/examples/en/index.html', { waitUntil: 'load', timeout: 45000 });
await page.waitForTimeout(1500);
const res = await page.evaluate(() => {
  const el = document.querySelector('#left-chart-nav') || document.querySelector('#left-container');
  if (!el) return 'none';
  const out = [];
  let cur = el;
  let d = 0;
  while (cur && cur !== document.body && d < 6) {
    const cs = getComputedStyle(cur); const r = cur.getBoundingClientRect();
    out.push({ tag: cur.tagName, id: cur.id, cls: String(cur.className || '').slice(0, 50),
      rect: [Math.round(r.left), Math.round(r.top), Math.round(r.width), Math.round(r.height)],
      bg: cs.backgroundColor, border: cs.borderTopWidth + ' ' + cs.borderTopColor, radius: cs.borderTopLeftRadius,
      shadow: cs.boxShadow.slice(0, 50), pos: cs.position, overflow: cs.overflowX + '/' + cs.overflowY, children: cur.children.length });
    cur = cur.parentElement; d++;
  }
  const navKids = el ? Array.from(el.children).slice(0, 6).map((k) => { const r = k.getBoundingClientRect(); const cs = getComputedStyle(k);
    return { tag: k.tagName, id: k.id, cls: String(k.className || '').slice(0, 40), rect: [Math.round(r.left), Math.round(r.top), Math.round(r.width), Math.round(r.height)], bg: cs.backgroundColor, pos: cs.position, overflow: cs.overflowY, count: k.children.length }; }) : [];
  return { out, navKids };
});
console.log(JSON.stringify(res, null, 1).slice(0, 4000));
await browser.close();
