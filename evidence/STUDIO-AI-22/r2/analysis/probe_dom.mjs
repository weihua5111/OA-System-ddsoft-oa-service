import { createRequire } from 'node:module';
import path from 'node:path';
const requireWeb = createRequire('D:/dev/ddsoft-oa-web/package.json');
const { chromium } = requireWeb('playwright');
const urls = process.argv.slice(2);
const browser = await chromium.launch({ headless: true, executablePath: 'C:/Users/45113/AppData/Local/ms-playwright/chromium-1243/chrome-win64/chrome.exe', args: ['--disable-gpu', '--no-sandbox'] });
for (const url of urls) {
  const ctx = await browser.newContext({ viewport: { width: 1440, height: 900 }, locale: 'en-US' });
  const page = await ctx.newPage();
  try {
    await page.goto(url, { waitUntil: 'load', timeout: 45000 });
    await page.waitForTimeout(2500);
    const info = await page.evaluate(() => {
      const vis = (el) => { const r = el.getBoundingClientRect(); const cs = getComputedStyle(el);
        return r.width > 0 && r.height > 0 && cs.display !== 'none' && cs.visibility !== 'hidden'; };
      const q = (sel) => Array.from(document.querySelectorAll(sel));
      const details = (sel, n) => q(sel).filter(vis).slice(0, n).map((el) => {
        const r = el.getBoundingClientRect();
        return { tag: el.tagName, role: el.getAttribute('role'), cls: String(el.className || '').slice(0, 80),
          rect: [Math.round(r.left), Math.round(r.top), Math.round(r.width), Math.round(r.height)],
          text: String(el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim().slice(0, 80) };
      });
      return {
        tabs: details('[role="tab"], [role="tablist"]', 12),
        tabClass: details('.ant-tabs, .ant-tabs-tab, .el-tabs, [class*="tablist"], [class*="tab-list"]', 12),
        selects: details('select', 8),
        radios: details('input[type="radio"]', 6),
        stats: details('.row > .col, [class*="stats"], [class*="kpi"]', 12),
        bodyBg: getComputedStyle(document.body).backgroundColor,
        htmlBg: getComputedStyle(document.documentElement).backgroundColor,
        bodyFont: getComputedStyle(document.body).fontFamily
      };
    });
    console.log('=== ' + url);
    console.log(JSON.stringify(info, null, 1).slice(0, 4000));
  } catch (e) {
    console.log('=== ' + url + ' ERROR ' + e.message);
  }
  await ctx.close();
}
await browser.close();
