// scratch diagnostic: inspect INTERACTIVE-EXAMPLE shadow tree and nested code hosts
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
  const out = { ie: [], nested: [] };
  const host = document.querySelector('interactive-example');
  if (!host || !host.shadowRoot) return { note: 'no interactive-example shadowRoot', tag: host ? host.tagName : null };
  const walk = (root, depth, prefix) => {
    const nodes = Array.from(root.querySelectorAll('*')).slice(0, 80);
    for (const el of nodes) {
      const cs = getComputedStyle(el);
      const r = el.getBoundingClientRect();
      const item = { path: prefix, depth, tag: el.tagName, cls: String(el.className || '').slice(0, 50), display: cs.display, rect: [Math.round(r.left + window.scrollX), Math.round(r.top + window.scrollY), Math.round(r.width), Math.round(r.height)], shadow: !!el.shadowRoot, text: String(el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim().slice(0, 60) };
      if (depth === 0) out.ie.push(item); else out.nested.push(item);
      if (el.shadowRoot && depth < 2) {
        out.nested.push({ path: prefix + '>shadow:' + el.tagName, note: 'shadowRoot enter', display: cs.display, rect: item.rect });
        walk(el.shadowRoot, depth + 1, prefix + '>' + el.tagName);
      }
    }
  };
  walk(host.shadowRoot, 0, 'ie');
  return out;
});
console.log(JSON.stringify(info, null, 2));
await browser.close();
