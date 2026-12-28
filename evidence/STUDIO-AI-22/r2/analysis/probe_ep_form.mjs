import { createRequire } from 'node:module';
const requireWeb = createRequire('D:/dev/ddsoft-oa-web/package.json');
const { chromium } = requireWeb('playwright');
const browser = await chromium.launch({
  headless: true,
  executablePath: 'C:/Users/45113/AppData/Local/ms-playwright/chromium-1243/chrome-win64/chrome.exe',
  args: ['--disable-gpu', '--no-sandbox']
});
const ctx = await browser.newContext({ viewport: { width: 1440, height: 900 }, locale: 'en-US' });
const page = await ctx.newPage();
await page.goto('https://element-plus.org/en-US/component/form.html', { waitUntil: 'load', timeout: 45000 });
await page.waitForTimeout(2500);
const out = await page.evaluate(() => {
  const vis = (el) => {
    const r = el.getBoundingClientRect();
    const cs = getComputedStyle(el);
    return r.width > 0 && r.height > 0 && cs.display !== 'none' && cs.visibility !== 'hidden';
  };
  const preEls = Array.from(document.querySelectorAll('pre')).map((el) => {
    const r = el.getBoundingClientRect();
    const cs = getComputedStyle(el);
    const chain = [];
    let e = el;
    let depth = 0;
    while (e && e !== document.body && depth < 10) {
      const ecs = getComputedStyle(e);
      const er = e.getBoundingClientRect();
      chain.push({
        tag: e.tagName,
        cls: String(e.className || '').slice(0, 70),
        rect: [Math.round(er.left), Math.round(er.top), Math.round(er.width), Math.round(er.height)],
        overflow: ecs.overflow, contentVisibility: ecs.contentVisibility,
        detailsOpen: e.tagName === 'DETAILS' ? e.open : undefined,
      });
      e = e.parentElement;
      depth++;
    }
    return {
      cls: String(el.className || '').slice(0, 70),
      textHead: (el.innerText || '').trim().slice(0, 60).replace(/\n/g, ' | '),
      len: (el.innerText || '').length,
      rect: [Math.round(r.left), Math.round(r.top), Math.round(r.width), Math.round(r.height)],
      vis: vis(el),
      chain,
    };
  });
  const arrayable = Array.from(document.querySelectorAll('*')).filter((el) =>
    el.children.length === 0 && (el.textContent || '').includes('Arrayable<T> = T | T[]'));
  return {
    preCount: preEls.length,
    preWithArrayable: preEls.filter((p) => p.textHead.includes('Arrayable')),
    preVisible: preEls.filter((p) => p.vis).slice(0, 12),
    arrayableLeaf: arrayable.slice(0, 2).map((el) => {
      const r = el.getBoundingClientRect();
      return {
        tag: el.tagName, text: (el.textContent || '').slice(0, 80),
        rect: [Math.round(r.left), Math.round(r.top), Math.round(r.width), Math.round(r.height)],
        parentChain: (() => {
          const c = []; let e = el; let d = 0;
          while (e && e !== document.body && d < 8) { c.push(e.tagName + '.' + String(e.className || '').slice(0, 40)); e = e.parentElement; d++; }
          return c;
        })(),
      };
    }),
  };
});
console.log(JSON.stringify(out, null, 1).slice(0, 9000));
await browser.close();
