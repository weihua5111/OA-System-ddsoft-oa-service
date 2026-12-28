// scratch diagnostic: load a URL and report visibility/structure for given text probes
import { createRequire } from 'node:module';
import fs from 'node:fs';
import path from 'node:path';
import os from 'node:os';

const url = process.argv[2];
const probes = (process.argv[3] || '').split('|').filter(Boolean);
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
await page.goto(url, { waitUntil: 'load', timeout: 30000 }).catch((e) => console.log('goto', e.message));
await page.waitForLoadState('networkidle', { timeout: 12000 }).catch(() => {});
await page.waitForTimeout(1200);
const info = await page.evaluate((probes) => {
  const out = { probes: {}, bodyDisplay: getComputedStyle(document.body).display, children: [] };
  const pick = (el) => {
    const cs = getComputedStyle(el);
    const r = el.getBoundingClientRect();
    return {
      tag: el.tagName, id: el.id, cls: String(el.className || '').slice(0, 80),
      display: cs.display, visibility: cs.visibility, opacity: cs.opacity,
      ariaHidden: el.getAttribute('aria-hidden'), rect: [Math.round(r.left), Math.round(r.top), Math.round(r.width), Math.round(r.height)],
      text: String(el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim().slice(0, 100)
    };
  };
  for (const p of probes) {
    const found = [];
    const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT);
    let n;
    while ((n = walker.nextNode())) {
      const t = (n.nodeValue || '').trim();
      if (!t) continue;
      if (t.toLowerCase().includes(p.toLowerCase())) {
        const el = n.parentElement;
        if (!el) continue;
        const chain = [];
        let cur = el;
        while (cur && cur !== document.body && chain.length < 6) { chain.push(pick(cur)); cur = cur.parentElement; }
        found.push({ text: t.slice(0, 80), chain });
        if (found.length >= 3) break;
      }
    }
    out.probes[p] = found;
  }
  out.children = Array.from(document.body.children).slice(0, 12).map(pick);
  return out;
}, probes);
console.log(JSON.stringify(info, null, 2));
await browser.close();
