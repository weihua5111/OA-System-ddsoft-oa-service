import { createRequire } from 'node:module';
const requireWeb = createRequire('D:/dev/ddsoft-oa-web/package.json');
const { chromium } = requireWeb('playwright');
const browser = await chromium.launch({ headless: true, executablePath: 'C:/Users/45113/AppData/Local/ms-playwright/chromium-1243/chrome-win64/chrome.exe', args: ['--disable-gpu','--no-sandbox'] });
const ctx = await browser.newContext({ viewport: { width: 1440, height: 900 }, locale: 'en-US' });
const page = await ctx.newPage();
await page.goto('https://mui.com/material-ui/react-text-field/', { waitUntil: 'load', timeout: 45000 });
await page.waitForTimeout(2000);
const res = await page.evaluate(() => {
  const pre = Array.from(document.querySelectorAll('pre')).find(el => { const r = el.getBoundingClientRect(); return r.top > 700 && r.top < 900; });
  if (!pre) return 'no pre';
  const chain = []; let e = pre;
  while (e && e !== document.body) { const cs = getComputedStyle(e); const r = e.getBoundingClientRect();
    chain.push({ tag: e.tagName, cls: String(e.className||'').slice(0,50), ariaHidden: e.getAttribute('aria-hidden'), display: cs.display, vis: cs.visibility, opacity: cs.opacity, rect: [Math.round(r.left),Math.round(r.top),Math.round(r.width),Math.round(r.height)], text: String(e.textContent||'').replace(/\s+/g,' ').trim().slice(0,50) });
    e = e.parentElement; }
  const ta = document.querySelector('textarea');
  const taChain = []; e = ta;
  while (e && e !== document.body && taChain.length < 5) { const r = e.getBoundingClientRect(); taChain.push({ tag: e.tagName, cls: String(e.className||'').slice(0,40), rect: [Math.round(r.left),Math.round(r.top),Math.round(r.width),Math.round(r.height)], value: e.value && e.value.slice(0,30), text: String(e.textContent||'').slice(0,30) }); e = e.parentElement; }
  return { chain, taChain };
});
console.log(JSON.stringify(res, null, 1).slice(0,4500));
await browser.close();
