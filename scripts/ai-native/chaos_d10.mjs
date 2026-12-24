/**
 * D10-03-01 混沌故障注入与恢复演练（真实 HTTP，只读端点，不写业务数据）。
 *
 * 场景：伪造鉴权、容量突发、畸形/注入输入、连接中断、恢复探测。
 * 判据：0 5xx、0 超时、失败关闭生效、故障结束后恢复探测全通过且 p95 达标。
 */
import { createRequire } from 'node:module';
import fs from 'node:fs';
import http from 'node:http';
import path from 'node:path';

const require = createRequire('D:/dev/ddsoft-oa-web/package.json');
const { chromium } = require('playwright');

const root = 'D:/dev/ddsoft-oa-service';
const front = process.env.E2E_BASE_URL || 'http://localhost:9527';
const host = process.env.E2E_API_HOST || 'localhost';
const port = Number(process.env.E2E_API_PORT || 8083);
const out = path.join(root, 'evidence/D10-03-01/e_chaos.json');
fs.mkdirSync(path.dirname(out), { recursive: true });

function request(urlPath, token, timeoutMs = 10000, abortAfterMs = 0) {
  return new Promise(resolve => {
    const started = process.hrtime.bigint();
    const req = http.request({
      host, port, path: urlPath, method: 'GET',
      headers: { Connection: 'close', ...(token ? { Authorization: token } : {}) }, timeout: timeoutMs,
    }, res => {
      let body = '';
      res.setEncoding('utf8');
      res.on('data', c => { body += c; });
      res.on('end', () => resolve({ status: res.statusCode, ms: Number(process.hrtime.bigint() - started) / 1e6, body }));
    });
    req.on('timeout', () => req.destroy(new Error('timeout')));
    req.on('error', err => resolve({ status: 0, ms: Number(process.hrtime.bigint() - started) / 1e6, error: err.message }));
    if (abortAfterMs) setTimeout(() => req.destroy(new Error('client_abort')), abortAfterMs);
    req.end();
  });
}

async function captureToken() {
  const browser = await chromium.launch({ headless: true, executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe' });
  const ctx = await browser.newContext({ viewport: { width: 1400, height: 900 } });
  await ctx.addInitScript(() => sessionStorage.setItem('dev_auto_login_opt_out', '1'));
  const page = await ctx.newPage();
  let token = null;
  page.on('request', req => {
    const auth = req.headers()['authorization'];
    if (!token && auth && !req.url().includes('/auth/login')) token = auth;
  });
  await page.goto(`${front}/login?redirect=${encodeURIComponent('/info')}`, { waitUntil: 'domcontentloaded', timeout: 60000 });
  await page.getByPlaceholder('请输入用户名').first().fill('admin');
  await page.getByPlaceholder('请输入密码').first().fill('admin123');
  const btn = page.getByRole('button', { name: '立即登录' }).first();
  if (await btn.isDisabled()) await page.locator('.n-checkbox').first().click();
  await btn.click();
  await page.waitForTimeout(3000);
  if (!token) {
    await page.goto(`${front}/info`, { waitUntil: 'domcontentloaded', timeout: 60000 }).catch(() => {});
    await page.waitForTimeout(1500);
  }
  await browser.close();
  return token;
}

const token = await captureToken();
if (!token) throw new Error('未能捕获 admin Authorization');
const scenarios = [];

// 1. 鉴权失败关闭：伪造/缺失 token 必须 401，不得 5xx
const authResults = await Promise.all(Array.from({ length: 40 }, (_, i) =>
  request('/d8/content/list?contentType=NEWS', i % 2 ? 'Bearer forged.invalid.token' : null)));
scenarios.push({
  name: 'auth-fail-closed', requests: authResults.length,
  unauthorized: authResults.filter(r => r.status === 401).length,
  serverErrors: authResults.filter(r => r.status >= 500).length,
  ok: authResults.every(r => r.status === 401),
});

// 2. 容量突发：瞬时并发触发自适应准入，校验不出现 5xx/超时
const burstResults = await Promise.all(Array.from({ length: 600 }, () =>
  request('/d8/community/list', token, 15000)));
scenarios.push({
  name: 'capacity-burst', requests: burstResults.length,
  accepted: burstResults.filter(r => r.status === 200).length,
  rateLimited: burstResults.filter(r => r.status === 429).length,
  serverErrors: burstResults.filter(r => r.status >= 500).length,
  transportErrors: burstResults.filter(r => r.status === 0).length,
  ok: burstResults.every(r => r.status === 200 || r.status === 429),
});

// 3. 畸形输入与 SQLi/XSS 探测：不得 5xx、不得泄漏堆栈
const payloads = [
  '/d8/content/list?contentType=%27%20OR%201%3D1--',
  `/d8/content/list?contentType=${encodeURIComponent('<script>alert(1)</script>')}`,
  '/d8/qa/list?keyword=' + 'A'.repeat(8192),
  '/d8/knowledge/list?ownerId=../../etc/passwd',
];
const injectionResults = (await Promise.all(payloads.flatMap(p => Array.from({ length: 10 }, () => request(p, token)))))
  .map(r => ({ ...r, body: undefined, stackLeak: /Exception\s+in\s+thread|org\.springframework|at\s+org\./i.test(r.body || '') }));
scenarios.push({
  name: 'malformed-and-injection', requests: injectionResults.length,
  serverErrors: injectionResults.filter(r => r.status >= 500).length,
  stackLeaks: injectionResults.filter(r => r.stackLeak).length,
  ok: injectionResults.every(r => r.status < 500 && !r.stackLeak),
});

// 4. 客户端中断：连接提前销毁后服务不受影响
const aborts = await Promise.all(Array.from({ length: 20 }, () => request('/d8/exam/list', token, 10000, 5)));
scenarios.push({
  name: 'client-abort', requests: aborts.length,
  aborted: aborts.filter(r => r.error === 'client_abort').length,
  ok: aborts.every(r => r.error === 'client_abort' || r.status === 200),
});

// 5. 恢复探测：以低于单用户 20 req/s 准入阈值的节奏连续探测，确认服务恢复且延迟达标
const recovery = [];
for (let i = 0; i < 30; i++) {
  recovery.push(await request('/d8/knowledge/list', token, 10000));
  await new Promise(r => setTimeout(r, 120));
}
const sorted = recovery.map(r => r.ms).sort((a, b) => a - b);
const p95 = sorted[Math.min(sorted.length - 1, Math.round((sorted.length - 1) * 0.95))];
scenarios.push({
  name: 'recovery-probe', requests: recovery.length,
  ok200: recovery.filter(r => r.status === 200).length,
  p95Ms: Number(p95.toFixed(3)), budgetP95Ms: 300,
  ok: recovery.every(r => r.status === 200) && p95 <= 300,
});

const passed = scenarios.every(s => s.ok);
const report = {
  task: 'D10-03-01', check: 'E-CHAOS', status: passed ? 'passed' : 'failed',
  checkedAt: new Date().toISOString(),
  target: `${host}:${port}`,
  scenarios,
  recoveryTimeNote: '故障场景均为无状态 HTTP 注入，恢复探测在注入结束后立即执行',
  failed: scenarios.filter(s => !s.ok).map(s => s.name),
};
fs.writeFileSync(out, JSON.stringify(report, null, 2) + '\n', 'utf-8');
console.log(`[chaos-d10] ${report.status}: ${scenarios.map(s => `${s.name}=${s.ok}`).join(' ')}`);
process.exit(passed ? 0 : 1);
