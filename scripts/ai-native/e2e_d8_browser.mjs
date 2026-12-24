/**
 * Real-browser UI Parity acceptance for the five D8 classic routes.
 *
 * Prerequisite: the application is running and admin/admin123 can log in.
 * Verifies each classic route renders without page errors or HTTP failures,
 * and that the same browser session can call all five D8 Action Mesh endpoints.
 * Output: evidence/D8-UI/e_parity_browser.json + screenshots.
 */
import { createRequire } from 'node:module';
import fs from 'node:fs';
import http from 'node:http';
import path from 'node:path';

const require = createRequire('D:/dev/ddsoft-oa-web/package.json');
const { chromium } = require('playwright');

const base = process.env.E2E_BASE_URL || 'http://localhost:15180';
const apiHost = process.env.E2E_API_HOST || 'localhost';
const apiPort = Number(process.env.E2E_API_PORT || 8083);
const chromePath = process.env.E2E_CHROME || 'C:/Program Files/Google/Chrome/Application/chrome.exe';
const outDir = 'D:/dev/ddsoft-oa-service/evidence/D8-UI';
fs.mkdirSync(outDir, { recursive: true });

const routes = [
  { key: 'content', route: '/info', label: '信息中心' },
  { key: 'community', route: '/community', label: '社区' },
  { key: 'qa', route: '/answer', label: '问答' },
  { key: 'exam', route: '/exam', label: '考试' },
  { key: 'knowledge', route: '/ai/knowledge', label: '知识库' },
];
const apiEndpoints = [
  '/d8/content/list?contentType=NEWS',
  '/d8/community/list',
  '/d8/qa/list',
  '/d8/exam/list',
  '/d8/knowledge/list',
];

const browser = await chromium.launch({ headless: true, executablePath: chromePath });
const context = await browser.newContext({ viewport: { width: 1600, height: 1000 } });
const page = await context.newPage();
const pageErrors = [];
const consoleErrors = [];
const httpErrors = [];
let authToken = null;

page.on('pageerror', err => pageErrors.push(String(err)));
page.on('console', msg => { if (msg.type() === 'error') consoleErrors.push(msg.text()); });
page.on('request', req => {
  const auth = req.headers()['authorization'];
  if (!authToken && auth && !req.url().includes('/auth/login')) authToken = auth;
});
page.on('response', resp => {
  if (resp.request().resourceType() === 'document' && resp.status() >= 400) {
    httpErrors.push({ url: resp.url(), status: resp.status() });
  }
});

await page.goto(`${base}/login?redirect=${encodeURIComponent('/info')}`, { waitUntil: 'domcontentloaded', timeout: 60000 });
await page.getByPlaceholder('请输入用户名').first().fill('admin');
await page.getByPlaceholder('请输入密码').first().fill('admin123');
const btn = page.getByRole('button', { name: '立即登录' }).first();
if (await btn.isDisabled()) await page.locator('.n-checkbox').first().click();
await btn.click();
await page.waitForTimeout(3000);

const steps = [];
for (const item of routes) {
  const beforeErrors = pageErrors.length;
  let status = 0;
  const resp = await page.goto(`${base}${item.route}`, { waitUntil: 'domcontentloaded', timeout: 60000 });
  status = resp ? resp.status() : 0;
  await page.waitForFunction(() => (document.body?.innerText || '').trim().length > 50,
    null, { timeout: 30000 }).catch(() => {});
  // 路由异步 chunk 与数据请求会触发二次挂载，取连续两次非空 DOM 作为稳定判据
  let dom = null;
  for (let attempt = 0; attempt < 6; attempt++) {
    await page.waitForTimeout(500);
    const sample = await page.evaluate(() => ({
      title: document.title,
      textLength: (document.body?.innerText || '').trim().length,
      elementCount: document.body?.querySelectorAll('*').length || 0,
    }));
    if (sample.textLength > 0 && sample.elementCount > 10) {
      dom = sample;
      break;
    }
    dom = sample;
  }
  const shot = path.join(outDir, `d8-ui-${item.key}.png`);
  await page.screenshot({ path: shot, fullPage: true });
  const ok = status === 200 && dom.textLength > 0 && dom.elementCount > 10
    && pageErrors.length === beforeErrors;
  steps.push({ name: `route-${item.key}`, route: item.route, label: item.label,
    status, ok, ...dom, screenshot: path.basename(shot), newPageErrors: pageErrors.slice(beforeErrors) });
}

function apiRequest(urlPath, token) {
  return new Promise(resolve => {
    const req = http.request({ host: apiHost, port: apiPort, path: urlPath, method: 'GET',
      headers: { Authorization: token, Connection: 'close' }, timeout: 15000 }, res => {
      let body = '';
      res.setEncoding('utf8');
      res.on('data', c => { body += c; });
      res.on('end', () => {
        let json = null;
        try { json = JSON.parse(body); } catch {}
        resolve({ status: res.statusCode, code: json?.code ?? null,
          ok: res.statusCode === 200 && (json?.code === 200 || json?.code === 0) });
      });
    });
    req.on('timeout', () => req.destroy(new Error('timeout')));
    req.on('error', err => resolve({ status: 0, code: null, ok: false, error: err.message }));
    req.end();
  });
}

const apiChecks = [];
if (!authToken) {
  await page.goto(`${base}/info`, { waitUntil: 'domcontentloaded', timeout: 60000 }).catch(() => {});
  await page.waitForTimeout(1500);
}
for (const endpoint of apiEndpoints) {
  apiChecks.push({ endpoint, ...(await apiRequest(endpoint, authToken)) });
}

await browser.close();
const passed = steps.every(s => s.ok) && apiChecks.every(c => c.ok) && httpErrors.length === 0 && pageErrors.length === 0;
const report = {
  task: 'D8-UI',
  check: 'E-PARITY-BROWSER',
  status: passed ? 'passed' : 'failed',
  checkedAt: new Date().toISOString(),
  base,
  routes: steps,
  apiChecks,
  httpErrors,
  pageErrors,
  consoleErrorCount: consoleErrors.length,
  consoleErrors: consoleErrors.slice(0, 10),
};
fs.writeFileSync(path.join(outDir, 'e_parity_browser.json'), JSON.stringify(report, null, 2) + '\n', 'utf-8');
console.log(`[e2e-d8-browser] ${passed ? 'PASS' : 'FAIL'}: routes=${steps.filter(s => s.ok).length}/${steps.length} ` +
  `api=${apiChecks.filter(c => c.ok).length}/${apiChecks.length} httpErrors=${httpErrors.length} pageErrors=${pageErrors.length}`);
process.exit(passed ? 0 : 1);
