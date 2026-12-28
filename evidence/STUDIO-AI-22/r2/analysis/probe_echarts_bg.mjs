import { createRequire } from 'node:module';
const requireWeb = createRequire('D:/dev/ddsoft-oa-web/package.json');
const { chromium } = requireWeb('playwright');
const browser = await chromium.launch({ headless: true, executablePath: 'C:/Users/45113/AppData/Local/ms-playwright/chromium-1243/chrome-win64/chrome.exe', args: ['--disable-gpu','--no-sandbox'] });
const ctx = await browser.newContext({ viewport: { width: 1440, height: 900 }, locale: 'en-US' });
const page = await ctx.newPage();
await page.goto('https://echarts.apache.org/examples/en/index.html', { waitUntil: 'load', timeout: 45000 });
await page.waitForTimeout(2000);
const res = await page.evaluate(() => Array.from(document.querySelectorAll('body *')).filter(el => {
  const r = el.getBoundingClientRect(); const cs = getComputedStyle(el);
  return Math.round(r.left) === 0 && Math.round(r.top) === 50 && Math.round(r.width) === 200 && Math.round(r.height) >= 840 && Math.round(r.height) <= 860;
}).map(el => ({ tag: el.tagName, id: el.id, cls: String(el.className || ''), bg: getComputedStyle(el).backgroundColor,
  path: (() => { const p = []; let e = el; while (e && e !== document.body) { p.unshift(e.tagName + (e.id ? '#' + e.id : '') + (e.className ? '.' + String(e.className).split(' ').slice(0,2).join('.') : '')); e = e.parentElement; } return p.join(' > '); })() })));
console.log(JSON.stringify(res, null, 1));
await browser.close();
