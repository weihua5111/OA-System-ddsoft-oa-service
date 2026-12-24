/**
 * D8 5000-concurrency load acceptance against the five D8 Action Mesh endpoints.
 *
 * Prerequisite: the application is running (front + API), and the admin account
 * can log in. Token is captured from the real frontend login flow, same as
 * load_gs02.mjs. Output: evidence/D8-PERF/e_perf.json.
 */
import { createRequire } from 'node:module';
import fs from 'node:fs';
import http from 'node:http';
import path from 'node:path';

const require = createRequire('D:/dev/ddsoft-oa-web/package.json');
const { chromium } = require('playwright');

const root = 'D:/dev/ddsoft-oa-service';
const front = process.env.E2E_BASE_URL || 'http://localhost:15180';
const host = process.env.E2E_API_HOST || 'localhost';
const port = Number(process.env.E2E_API_PORT || 8083);
const outDir = path.join(root, 'evidence/D8-PERF');
fs.mkdirSync(outDir, { recursive: true });

function arg(name, fallback) {
  const hit = process.argv.find(a => a.startsWith(`--${name}=`));
  return hit ? hit.slice(name.length + 3) : fallback;
}
const concurrency = Number(arg('concurrency', 5000));
const durationSec = Number(arg('duration', 60));
const thinkMs = Number(arg('think', 30000));
const chromePath = arg('chrome', 'C:/Program Files/Google/Chrome/Application/chrome.exe');

const endpoints = [
  { name: 'content', path: '/d8/content/list?contentType=NEWS', weight: 25 },
  { name: 'community', path: '/d8/community/list', weight: 20 },
  { name: 'qa', path: '/d8/qa/list', weight: 20 },
  { name: 'exam', path: '/d8/exam/list', weight: 15 },
  { name: 'knowledge', path: '/d8/knowledge/list', weight: 20 },
];
const totalWeight = endpoints.reduce((sum, e) => sum + e.weight, 0);
const budgets = ['d8-content-center', 'd8-community-moderation', 'd8-qa-bounty',
  'd8-exam-learning', 'd8-knowledge-policy'].map(s =>
  JSON.parse(fs.readFileSync(path.join(root, 'spec/perf', `${s}.json`), 'utf-8')));
const queryBudget = budgets.map(b => b.steps.find(s => s.name === 'query')).filter(Boolean);
const budgetP95 = Math.max(...queryBudget.map(s => s.p95_ms));
const budgetP99 = Math.max(...queryBudget.map(s => s.p99_ms));
const errorRateBudget = 0.001;

const agent = new http.Agent({ keepAlive: true, maxSockets: Math.max(concurrency * 2, 500) });

function request(urlPath, token) {
  return new Promise(resolve => {
    const started = process.hrtime.bigint();
    const headers = { Connection: 'keep-alive', Authorization: token };
    const req = http.request({ host, port, path: urlPath, method: 'GET', headers, agent, timeout: 30000 }, res => {
      let chunks = '';
      res.setEncoding('utf8');
      res.on('data', c => { chunks += c; });
      res.on('end', () => {
        const elapsed = Number(process.hrtime.bigint() - started) / 1e6;
        let json = null;
        try { json = JSON.parse(chunks); } catch {}
        const ok = res.statusCode === 200 && json && (json.code === 200 || json.code === 0);
        resolve({ ok, status: res.statusCode, ms: elapsed });
      });
    });
    req.on('timeout', () => req.destroy(new Error('timeout')));
    req.on('error', err => resolve({ ok: false, status: 0, ms: Number(process.hrtime.bigint() - started) / 1e6, error: err.message }));
    req.end();
  });
}

function percentile(values, ratio) {
  if (!values.length) return 0;
  const sorted = [...values].sort((a, b) => a - b);
  const idx = Math.min(sorted.length - 1, Math.max(0, Math.round((sorted.length - 1) * ratio)));
  return Number(sorted[idx].toFixed(3));
}
function stats(values) {
  const total = values.reduce((a, b) => a + b, 0);
  return {
    count: values.length,
    avgMs: values.length ? Number((total / values.length).toFixed(3)) : 0,
    p50Ms: percentile(values, 0.5),
    p95Ms: percentile(values, 0.95),
    p99Ms: percentile(values, 0.99),
    maxMs: values.length ? Number(Math.max(...values).toFixed(3)) : 0,
  };
}
const sleep = ms => new Promise(r => setTimeout(r, ms));

function pickEndpoint(seed) {
  let r = seed % totalWeight;
  for (const e of endpoints) {
    r -= e.weight;
    if (r < 0) return e;
  }
  return endpoints[0];
}

async function captureToken(browser) {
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
  return { ctx, page, token };
}

const browser = await chromium.launch({ headless: true, executablePath: chromePath });
const admin = await captureToken(browser);
if (!admin.token) {
  throw new Error('未能捕获 admin Authorization；请确认应用已启动且 admin/admin123 可登录');
}

const latencies = Object.fromEntries(endpoints.map(e => [e.name, []]));
const errors = Object.fromEntries(endpoints.map(e => [e.name, []]));
const startedAt = Date.now();
let totalRequests = 0;
let failedRequests = 0;
let peakInFlight = 0;
let inFlight = 0;

async function worker(workerId) {
  // 5000 VU 错峰进入，避免瞬时连接风暴；每个虚拟用户保持独立节奏
  await sleep((workerId / Math.max(1, concurrency)) * thinkMs);
  const deadline = startedAt + durationSec * 1000;
  while (Date.now() < deadline) {
    const ep = pickEndpoint(workerId + totalRequests);
    inFlight++;
    peakInFlight = Math.max(peakInFlight, inFlight);
    const res = await request(ep.path, admin.token);
    inFlight--;
    totalRequests++;
    latencies[ep.name].push(res.ms);
    if (!res.ok) {
      failedRequests++;
      if (errors[ep.name].length < 10) {
        errors[ep.name].push({ status: res.status, error: res.error || null });
      }
    }
    await sleep(thinkMs * (0.8 + Math.random() * 0.4));
  }
}

await Promise.all(Array.from({ length: concurrency }, (_, i) => worker(i)));
await browser.close();

const allLatencies = Object.values(latencies).flat();
const steps = endpoints.map(e => ({
  name: e.name,
  path: e.path,
  ...stats(latencies[e.name]),
  errorSamples: errors[e.name],
}));
const measuredErrorRate = totalRequests ? failedRequests / totalRequests : 1;
const passed = concurrency >= 5000 && totalRequests >= 5000
  && stats(allLatencies).p95Ms <= budgetP95
  && stats(allLatencies).p99Ms <= budgetP99
  && measuredErrorRate < errorRateBudget;

const report = {
  task: 'D8-PERF',
  check: 'E-PERF',
  status: passed ? 'passed' : 'failed',
  checkedAt: new Date().toISOString(),
  scenario: 'D8 five Action Mesh read endpoints under closed-loop virtual users',
  target: { host, port, front, endpoints: endpoints.map(e => e.path) },
  profile: { concurrency, durationSec, thinkMs, model: 'closed-loop virtual users with think time' },
  load: {
    virtualUsers: concurrency,
    totalRequests,
    peakInFlight,
    errors: failedRequests,
    errorRate: Number(measuredErrorRate.toFixed(6)),
    errorRateBudget: '<0.001',
    errorSamples: steps.flatMap(s => s.errorSamples.map(x => ({ endpoint: s.name, ...x }))).slice(0, 20),
  },
  steps,
  overall: stats(allLatencies),
  budgets: { p95Ms: budgetP95, p99Ms: budgetP99, errorRate: errorRateBudget },
  budgetFile: 'spec/perf/d8-*.json',
};
fs.writeFileSync(path.join(outDir, 'e_perf.json'), JSON.stringify(report, null, 2) + '\n', 'utf-8');
console.log(`[load-d8] ${report.status}: vus=${concurrency} requests=${totalRequests} ` +
  `p95=${report.overall.p95Ms}ms p99=${report.overall.p99Ms}ms errors=${failedRequests}`);
process.exit(passed ? 0 : 1);
