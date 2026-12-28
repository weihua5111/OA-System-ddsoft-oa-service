import { createRequire } from 'node:module';
const requireWeb = createRequire('D:/dev/ddsoft-oa-web/package.json');
const { chromium } = requireWeb('playwright');
const browser = await chromium.launch({ headless: true, executablePath: 'C:/Users/45113/AppData/Local/ms-playwright/chromium-1243/chrome-win64/chrome.exe', args: ['--disable-gpu', '--no-sandbox'] });
const ctx = await browser.newContext({ viewport: { width: 1440, height: 900 }, locale: 'en-US' });
const page = await ctx.newPage();
await page.goto('https://getbootstrap.com/docs/5.3/examples/dashboard/', { waitUntil: 'load', timeout: 45000 });
await page.waitForTimeout(1500);
const res = await page.evaluate(() => {
  const rows = Array.from(document.querySelectorAll('table tbody tr')).slice(0, 5);
  const out = rows.map((tr) => {
    const td = tr.querySelector('td');
    const cs = getComputedStyle(td);
    const trcs = getComputedStyle(tr);
    return { text: (td.textContent || '').trim(), td_bg: cs.backgroundColor, td_shadow: cs.boxShadow.slice(0, 120),
      tr_bg: trcs.backgroundColor, tr_shadow: trcs.boxShadow.slice(0, 120), cssVar: cs.getPropertyValue('--bs-table-bg-type'),
      accent: cs.getPropertyValue('--bs-table-accent-bg') };
  });
  return out;
});
console.log(JSON.stringify(res, null, 1));
await browser.close();
