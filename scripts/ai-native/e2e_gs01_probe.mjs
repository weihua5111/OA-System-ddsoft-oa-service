import { createRequire } from 'node:module';
import fs from 'node:fs';
import path from 'node:path';

const require = createRequire('D:/dev/ddsoft-oa-web/package.json');
const { chromium } = require('playwright');

const base = process.env.E2E_BASE_URL || 'http://localhost:15180';
const outDir = process.env.E2E_OUT_DIR || 'D:/dev/ddsoft-oa-service/evidence/GS-01';
fs.mkdirSync(outDir, { recursive: true });

const browser = await chromium.launch({ headless: true, executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe' });
const context = await browser.newContext({ viewport: { width: 1600, height: 1000 } });
const page = await context.newPage();
const errors = [];
page.on('console', msg => { if (msg.type() === 'error') errors.push(msg.text()); });
page.on('pageerror', err => errors.push(String(err)));
page.on('response', async resp => {
  if (resp.url().includes('/auth/login')) {
    try { errors.push(`LOGIN ${resp.status()} ${resp.url()} ${(await resp.text()).slice(0,400)}`); } catch {}
  }
});
page.on('request', req => {
  if (req.url().includes('/auth/login')) errors.push(`REQ ${req.method()} ${req.url()} ${req.postData()?.slice(0,300)}`);
});
await page.goto(`${base}/collab-task/workbench`, { waitUntil: 'domcontentloaded', timeout: 60000 });
await page.waitForTimeout(8000);
const url = page.url();
const bodyText = (await page.locator('body').innerText().catch(() => '')).slice(0, 1200);
await page.screenshot({ path: path.join(outDir, 'e2e-initial.png'), fullPage: true });
console.log(JSON.stringify({ url, title: await page.title(), bodyText, errors }, null, 2));
await browser.close();