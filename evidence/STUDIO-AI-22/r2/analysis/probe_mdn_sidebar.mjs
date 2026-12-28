import { createRequire } from 'node:module';
const requireWeb = createRequire('D:/dev/ddsoft-oa-web/package.json');
const { chromium } = requireWeb('playwright');
const browser = await chromium.launch({ headless: true, executablePath: 'C:/Users/45113/AppData/Local/ms-playwright/chromium-1243/chrome-win64/chrome.exe', args: ['--disable-gpu', '--no-sandbox'] });
const ctx = await browser.newContext({ viewport: { width: 1440, height: 900 }, locale: 'en-US' });
const page = await ctx.newPage();
await page.goto('https://developer.mozilla.org/en-US/docs/Web/HTML/Reference/Elements/form', { waitUntil: 'load', timeout: 45000 });
await page.waitForTimeout(2500);
const res = await page.evaluate(() => {
  const links = Array.from(document.querySelectorAll('a')).filter(a => /^<(dl|del|figcaption|form|fieldset)>$/.test((a.textContent || '').trim()));
  const out = [];
  for (const a of links.slice(0, 8)) {
    const r = a.getBoundingClientRect();
    const chain = []; let e = a.parentElement; let d = 0;
    while (e && e !== document.documentElement && d < 8) {
      const cs = getComputedStyle(e); const er = e.getBoundingClientRect();
      if (cs.overflowY !== 'visible' || cs.overflowX !== 'visible') {
        chain.push({ tag: e.tagName, cls: String(e.className || '').slice(0, 40),
          overflow: cs.overflowX + '/' + cs.overflowY,
          rect: [Math.round(er.left), Math.round(er.top), Math.round(er.width), Math.round(er.height)], scrollTop: e.scrollTop });
      }
      e = e.parentElement; d++;
    }
    out.push({ text: a.textContent.trim(),
      rect: [Math.round(r.left), Math.round(r.top), Math.round(r.width), Math.round(r.height)], chain });
  }
  return out;
});
console.log(JSON.stringify(res, null, 1).slice(0, 4500));
await browser.close();
