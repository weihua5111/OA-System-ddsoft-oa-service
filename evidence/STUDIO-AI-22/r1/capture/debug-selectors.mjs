// scratch diagnostic: load a URL and report counts/details for selectors + regex hits
import { createRequire } from 'node:module';
import fs from 'node:fs';
import path from 'node:path';
import os from 'node:os';

const url = process.argv[2];
const selectors = (process.argv[3] || '').split('|').filter(Boolean);
const regex = process.argv[4] || '';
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
await page.waitForTimeout(1500);
const info = await page.evaluate(({ selectors, regex }) => {
  const out = { counts: {}, samples: {}, regexHits: [] };
  const desc = (el) => {
    const cs = getComputedStyle(el);
    const r = el.getBoundingClientRect();
    return {
      tag: el.tagName, cls: String(el.className || '').slice(0, 80), role: el.getAttribute('role'),
      ariaLabel: el.getAttribute('aria-label'), title: el.getAttribute('title'), textContent: String(el.textContent || '').replace(/\s+/g, ' ').trim().slice(0, 60),
      display: cs.display, visibility: cs.visibility, opacity: cs.opacity,
      bgColor: cs.backgroundColor, bgImage: String(cs.backgroundImage || '').slice(0, 100),
      rect: [Math.round(r.left + window.scrollX), Math.round(r.top + window.scrollY), Math.round(r.width), Math.round(r.height)],
      text: String(el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim().slice(0, 80)
    };
  };
  for (const s of selectors) {
    let list = [];
    try { list = Array.from(document.querySelectorAll(s)); } catch (e) { /* ignore */ }
    const visible = list.filter((el) => {
      const cs = getComputedStyle(el);
      const r = el.getBoundingClientRect();
      return cs.display !== 'none' && cs.visibility !== 'hidden' && parseFloat(cs.opacity || '1') > 0 && r.width >= 1 && r.height >= 1;
    });
    out.counts[s] = { total: list.length, visible: visible.length };
    out.samples[s] = list.slice(0, 6).map(desc);
  }
  if (regex) {
    let re;
    try { re = new RegExp(regex, 'gi'); } catch (e) { out.regexError = String(e); }
    if (re) {
      const text = document.body ? document.body.innerText : '';
      let m;
      while ((m = re.exec(text)) && out.regexHits.length < 10) {
        out.regexHits.push(text.slice(Math.max(0, m.index - 40), m.index + 80).replace(/\s+/g, ' '));
      }
    }
  }
  return out;
}, { selectors, regex });
console.log(JSON.stringify(info, null, 2));
await browser.close();
