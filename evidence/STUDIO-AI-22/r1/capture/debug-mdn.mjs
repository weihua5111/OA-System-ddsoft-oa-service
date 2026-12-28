// scratch diagnostic: inspect MDN page ancestors visibility and structure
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
await page.waitForTimeout(1500);
const diag = await page.evaluate(() => {
  const out = { sections: [], ancestors: [], scroll: { x: window.scrollX, y: window.scrollY }, bodyChildren: [] };
  const sec = document.querySelector('.content-section');
  out.foundSection = !!sec;
  if (sec) {
    let cur = sec;
    while (cur && cur !== document.body && out.ancestors.length < 15) {
      const cs = getComputedStyle(cur);
      const r = cur.getBoundingClientRect();
      out.ancestors.push({
        tag: cur.tagName, id: cur.id, cls: String(cur.className || '').slice(0, 80),
        display: cs.display, visibility: cs.visibility, opacity: cs.opacity,
        contentVisibility: cs.contentVisibility, ariaHidden: cur.getAttribute('aria-hidden'),
        rect: [Math.round(r.left), Math.round(r.top), Math.round(r.width), Math.round(r.height)],
        scrollTop: cur.scrollTop, overflow: cs.overflow, position: cs.position
      });
      cur = cur.parentElement;
    }
  }
  out.sections = Array.from(document.querySelectorAll('section')).slice(0, 6).map((s) => {
    const cs = getComputedStyle(s);
    const r = s.getBoundingClientRect();
    return { cls: String(s.className || '').slice(0, 60), display: cs.display, rect: [Math.round(r.left), Math.round(r.top), Math.round(r.width), Math.round(r.height)], textLen: (s.innerText || '').length };
  });
  out.bodyChildren = Array.from(document.body.children).map((el) => {
    const cs = getComputedStyle(el);
    const r = el.getBoundingClientRect();
    return { tag: el.tagName, id: el.id, cls: String(el.className || '').slice(0, 60), display: cs.display, rect: [Math.round(r.left), Math.round(r.top), Math.round(r.width), Math.round(r.height)] };
  });
  return out;
});
console.log(JSON.stringify(diag, null, 2));
await browser.close();
