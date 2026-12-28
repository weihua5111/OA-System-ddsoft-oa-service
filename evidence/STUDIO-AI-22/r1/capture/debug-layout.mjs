// scratch diagnostic: computed layout props for selectors
import { createRequire } from 'node:module';
import fs from 'node:fs';
import path from 'node:path';
import os from 'node:os';

const url = process.argv[2];
const selectors = (process.argv[3] || '').split('|').filter(Boolean);
const webDir = 'D:\\dev\\ddsoft-oa-web';
const requireWeb = createRequire(path.join(webDir, 'package.json'));
const { chromium } = requireWeb('playwright');
const localAppData = process.env.LOCALAPPDATA || path.join(os.homedir(), 'AppData', 'Local');
const pwDir = path.join(localAppData, 'ms-playwright');
const dirs = fs.readdirSync(pwDir).filter((d) => /^chromium-\d+$/.test(d)).sort().reverse();
let exe = null;
for (const d of dirs) {
  for (const rel of ['chrome-win64/chrome.exe', 'chrome-win/chrome/chrome.exe', 'chrome-win/chrome.exe']) {
    const p = path.join(pwDir, d, rel);
    if (fs.existsSync(p)) { exe = p; break; }
  }
  if (exe) break;
}
const browser = await chromium.launch({ headless: true, executablePath: exe, args: ['--disable-gpu', '--no-sandbox'] });
const context = await browser.newContext({ viewport: { width: 1440, height: 900 }, deviceScaleFactor: 1, locale: 'en-US' });
const page = await context.newPage();
await page.goto(url, { waitUntil: 'load', timeout: 30000 }).catch((e) => console.log('goto', e.message));
await page.waitForLoadState('networkidle', { timeout: 12000 }).catch(() => {});
await page.waitForTimeout(1500);
const info = await page.evaluate(({ selectors }) => {
  const out = {};
  for (const s of selectors) {
    let list = [];
    try { list = Array.from(document.querySelectorAll(s)); } catch (e) { /* ignore */ }
    out[s] = list.slice(0, 4).map((el) => {
      const cs = getComputedStyle(el);
      const r = el.getBoundingClientRect();
      const kids = Array.from(el.children).slice(0, 10).map((k) => k.getBoundingClientRect());
      return {
        tag: el.tagName, cls: String(el.className || '').slice(0, 80),
        display: cs.display, columnCount: cs.columnCount, columnWidth: cs.columnWidth,
        flexWrap: cs.flexWrap, gridTemplateColumns: cs.gridTemplateColumns,
        rect: [Math.round(r.left + window.scrollX), Math.round(r.top + window.scrollY), Math.round(r.width), Math.round(r.height)],
        children: el.children.length,
        childRects: kids.map((k) => [Math.round(k.left), Math.round(k.top), Math.round(k.width), Math.round(k.height)])
      };
    });
  }
  return out;
}, { selectors });
console.log(JSON.stringify(info, null, 2));
await browser.close();
