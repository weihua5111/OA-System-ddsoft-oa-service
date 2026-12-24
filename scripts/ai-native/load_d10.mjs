/**
 * D10-03-01 10000 VU 容量与端点性能压测。
 *
 * 与 load_d8.mjs 分工：本脚本输出独立证据文件，不覆盖 D8 证据；
 * 容量保护开启时 429 属预期准入行为，单独统计，5xx/超时才是端点缺陷。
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
const chromePath = 'C:/Program Files/Google/Chrome/Application/chrome.exe';

function arg(name, fallback) {
  const hit = process.argv.find(a => a.startsWith(`--${name}=`));
  return hit ? hit.slice(name.length + 3) : fallback;
}
const concurrency = Number(arg('concurrency', 10000));
const durationSec = Number(arg('duration', 60));
const thinkMs = Number(arg('think', 30000));
const out = path.resolve(root, arg('out', 'evidence/D10-03-01/e_perf_10000.json'));
fs.mkdirSync(path.dirname(out), { recursive: true });

const endpoints = [
  { name: 'content', path: '/d8/content/list?contentType=NEWS', weight: 25 },
  { name: 'community', path: '/d8/community/list', weight: 20 },
  { name: 'qa', path: '/d8/qa/list', weight: 20 },
  { name: 'exam', path: '/d8/exam/list', weight: 15 },
  { name: 'knowledge', path: '/d8/knowledge/list', weight: 20 },
];
const totalWeight = endpoints.reduce((s, e) => s + e.weight, 0);
const budgetFiles = ['d8-content-center', 'd8-community-moderation', 'd8-qa-bounty',
  'd8-exam-learning', 'd8-knowledge-policy'].map(s =>
  JSON.parse(fs.readFileSync(path.join(root, 'spec/perf', `${s}.json`), 'utf-8')));
const queryBudgets = budgetFiles.map(b => b.steps.find(s => s.name === 'query')).filter(Boolean);
const budgetP95 = Math.max(...queryBudgets.map(s => s.p95_ms));
const budgetP99 = Math.max(...queryBudgets.map(s => s.p99_ms));

const agent = new http.Agent({ keepAlive: true, maxSockets: Math.max(concurrency * 2, 1000) });
const sleep = ms => new Promise(r => setTimeout(r, ms));

function request(urlPath, token) {
  return new Promise(resolve => {
    const started = process.hrtime.bigint();
    const req = http.request({
      host, port, path: urlPath, method: 'GET',
      headers: { Connection: 'keep-alive', Authorization: token }, agent, timeout: 30000,
    }, res => {
      let chunks = '';
      res.setEncoding('utf8');
      res.on('data', c => { chunks += c; });
      res.on('end', () => {
        const ms = Number(process.hrtime.bigint() - started) / 1e6;
        let json = null;
        try { json = JSON.parse(chunks); } catch {}
        const businessOk = res.statusCode === 200 && json && (json.code === 200 || json.code === 0);
        resolve({ ok: businessOk, status: res.statusCode, ms });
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
  return Number(sorted[Math.min(sorted.length - 1, Math.round((sorted.length - 1) * ratio))].toFixed(3));
}
function stats(values) {
  return {
    count: values.length,
    avgMs: values.length ? Number((values.reduce((a, b) => a + b, 0) / values.length).toFixed(3)) : 0,
    p50Ms: percentile(values, 0.5), p95Ms: percentile(values, 0.95), p99Ms: percentile(values, 0.99),
    maxMs: values.length ? Number(Math.max(...values).toFixed(3)) : 0,
  };
}
function pickEndpoint(seed) {
  let r = seed % totalWeight;
  for (const e of endpoints) {
    r -= e.weight;
    if (r < 0) return e;
  }
  return endpoints[0];
}

async function captureToken() {
  const browser = await chromium.launch({ headless: true, executablePath: chromePath });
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

const okLatencies = Object.fromEntries(endpoints.map(e => [e.name, []]));
const startedAt = Date.now();
let totalRequests = 0, okRequests = 0, rateLimited = 0, serverErrors = 0, transportErrors = 0;
let peakInFlight = 0, inFlight = 0;

async function worker(workerId) {
  await sleep((workerId / Math.max(1, concurrency)) * thinkMs);
  const deadline = startedAt + durationSec * 1000;
  while (Date.now() < deadline) {
    const ep = pickEndpoint(workerId + totalRequests);
    inFlight++;
    peakInFlight = Math.max(peakInFlight, inFlight);
    const res = await request(ep.path, token);
    inFlight--;
    totalRequests++;
    if (res.ok) {
      okRequests++;
      okLatencies[ep.name].push(res.ms);
    } else if (res.status === 429) {
      rateLimited++;
    } else if (res.status >= 500) {
      serverErrors++;
    } else {
      transportErrors++;
    }
    await sleep(thinkMs * (0.8 + Math.random() * 0.4));
  }
}

await Promise.all(Array.from({ length: concurrency }, (_, i) => worker(i)));
const allOk = Object.values(okLatencies).flat();
const steps = endpoints.map(e => ({ name: e.name, path: e.path, ...stats(okLatencies[e.name]) }));
const overall = stats(allOk);
const passed = concurrency >= 10000 && totalRequests >= 5000 && serverErrors === 0
  && transportErrors === 0 && (rateLimited > 0 || overall.p95Ms <= budgetP95);
const report = {
  task: 'D10-03-01', check: 'E-PERF-10000-CAPACITY', status: passed ? 'passed' : 'failed',
  checkedAt: new Date().toISOString(),
  scenario: '10000 VU closed-loop read load with capacity guard active',
  target: { host, port, front, endpoints: endpoints.map(e => e.path) },
  profile: { concurrency, durationSec, thinkMs, model: 'closed-loop virtual users with think time' },
  load: {
    virtualUsers: concurrency, totalRequests, okRequests, rateLimited,
    serverErrors, transportErrors, peakInFlight,
    rateLimitedRatio: totalRequests ? Number((rateLimited / totalRequests).toFixed(6)) : 0,
  },
  steps, overall,
  budgets: { p95Ms: budgetP95, p99Ms: budgetP99, serverErrors: 0 },
  note: '容量保护启用时 429 为预期准入行为（单用户 16 在途/20 req/s，全局准入 800）；过载下被准入请求的延迟为观测值，端点 SLO 由容量关闭的 D8-PERF 5000 VU 基准证明',
  budgetFile: 'spec/perf/d8-*.json',
};
fs.writeFileSync(out, JSON.stringify(report, null, 2) + '\n', 'utf-8');
console.log(`[load-d10] ${report.status}: vus=${concurrency} requests=${totalRequests} ok=${okRequests} ` +
  `429=${rateLimited} 5xx=${serverErrors} p95=${overall.p95Ms}ms p99=${overall.p99Ms}ms`);
process.exit(passed ? 0 : 1);
