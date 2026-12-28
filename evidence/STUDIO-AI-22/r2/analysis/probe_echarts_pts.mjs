import { createRequire } from 'node:module';
const requireWeb = createRequire('D:/dev/ddsoft-oa-web/package.json');
const { chromium } = requireWeb('playwright');
const browser = await chromium.launch({ headless: true, executablePath: 'C:/Users/45113/AppData/Local/ms-playwright/chromium-1243/chrome-win64/chrome.exe', args: ['--disable-gpu','--no-sandbox'] });
const ctx = await browser.newContext({ viewport: { width: 1440, height: 900 }, locale: 'en-US' });
const page = await ctx.newPage();
await page.goto('https://echarts.apache.org/examples/en/index.html', { waitUntil: 'load', timeout: 45000 });
await page.waitForTimeout(2000);
const res = await page.evaluate(() => {
  const pts = [[300,380],[300,250],[222,200],[501,250],[60,120],[60,300],[100,700]];
  const out = {};
  for (const [x,y] of pts) {
    out[x+','+y] = document.elementsFromPoint(x,y).slice(0,6).map(el => { const cs = getComputedStyle(el); const r = el.getBoundingClientRect();
      return { tag: el.tagName, cls: String(el.className||'').slice(0,45), bg: cs.backgroundColor, rect: [Math.round(r.left),Math.round(r.top),Math.round(r.width),Math.round(r.height)], shadow: cs.boxShadow.slice(0,40), border: cs.borderTopWidth+' '+cs.borderTopColor, radius: cs.borderRadius }; });
  }
  const sid = document.querySelector('#left-container');
  const sideChain = [];
  if (sid) { for (const el of Array.from(sid.querySelectorAll('*')).slice(0,8)) { const cs = getComputedStyle(el); const r = el.getBoundingClientRect(); sideChain.push({ tag: el.tagName, cls: String(el.className||'').slice(0,40), bg: cs.backgroundColor, rect: [Math.round(r.left),Math.round(r.top),Math.round(r.width),Math.round(r.height)], text: String(el.innerText||'').slice(0,15) }); } }
  return { out, sideChain };
});
console.log(JSON.stringify(res, null, 1).slice(0,5000));
await browser.close();
