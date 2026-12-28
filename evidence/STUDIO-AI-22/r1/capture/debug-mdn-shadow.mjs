// scratch diagnostic: find MDN try-it code container / shadow hosts
import { createRequire } from 'node:module';
import fs from 'node:fs';
import path from 'node:path';
import os from 'node:os';

const webDir = 'D:\\dev\\ddsoft-oa-web';
const requireWeb = createRequire(path.join(webDir, 'package.json'));
const { chromium } = requireWeb('playwright');
const localAppData = process.env.LOCALAPPDATA || path.join(os.homedir(), 'AppData', 'Local');
const pwDir = path.join(localAppData, 'ms-playwright');
const dirs = fs.readdirSync(pwDir).filter((d) => /^chromium-\d+$/.test(d)).sort().reverse();
let exe = null;
for (const d of dirs) {
  for (const rel of ['chrome-win64/chrome.exe', 'chrome-win/chrome.exe', 'chrome-linux/chrome']) {
    const p = path.join(pwDir, d, rel);
    if (fs.existsSync(p)) { exe = p; break; }
  }
  if (exe) break;
}
const browser = await chromium.launch({ headless: true, executablePath: exe, args: ['--disable-gpu', '--no-sandbox'] });
const context = await browser.newContext({ viewport: { width: 1440, height: 900 }, deviceScaleFactor: 1, locale: 'en-US' });
const page = await context.newPage();
await page.goto('https://developer.mozilla.org/en-US/docs/Web/HTML/Reference/Elements/form', { waitUntil: 'load', timeout: 30000 }).catch((e) => console.log('goto', e.message));
await page.waitForLoadState('networkidle', { timeout: 12000 }).catch(() => {});
await page.waitForTimeout(2000);
const info = await page.evaluate(() => {
  const out = { shadowHosts: [], nearTryIt: [], iframes: [], bigCode: [], textHasCode: false };
  const desc = (el) => {
    const cs = getComputedStyle(el);
    const r = el.getBoundingClientRect();
    return { tag: el.tagName, cls: String(el.className || '').slice(0, 60), display: cs.display, rect: [Math.round(r.left + window.scrollX), Math.round(r.top + window.scrollY), Math.round(r.width), Math.round(r.height)], text: String(el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim().slice(0, 80) };
  };
  for (const el of document.querySelectorAll('*')) {
    if (el.shadowRoot) {
      const sr = el.shadowRoot;
      out.shadowHosts.push({ host: desc(el), innerTags: sr.querySelectorAll('*').length, innerText: String(sr.textContent || '').replace(/\s+/g, ' ').trim().slice(0, 100) });
    }
    if (el.tagName === 'IFRAME') out.iframes.push({ src: el.getAttribute('src'), ...desc(el) });
  }
  // elements whose innerText contains 'form-example' and own text length is large
  for (const el of document.querySelectorAll('pre, code, textarea, .interactive, [class*=interactive], [class*=code]')) {
    const t = String(el.textContent || '');
    if (t.includes('form-example') || t.includes('Enter your name')) {
      out.bigCode.push(desc(el));
      if (out.bigCode.length > 12) break;
    }
  }
  out.textHasCode = String(document.body.innerText || '').includes('form-example');
  const h = Array.from(document.querySelectorAll('h2')).find((x) => String(x.textContent || '').trim() === 'Try it');
  if (h) {
    let cur = h;
    for (let i = 0; i < 4 && cur && cur !== document.body; i++) {
      out.nearTryIt.push({ level: i, ...desc(cur), childTags: Array.from(cur.children).slice(0, 6).map((c) => c.tagName + '.' + String(c.className || '').slice(0, 30)) });
      cur = cur.parentElement;
    }
  }
  return out;
});
console.log(JSON.stringify(info, null, 2));
await browser.close();
