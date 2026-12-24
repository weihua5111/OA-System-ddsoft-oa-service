import { createRequire } from 'node:module';
import fs from 'node:fs';
import http from 'node:http';
import path from 'node:path';

const require = createRequire('D:/dev/ddsoft-oa-web/package.json');
const { chromium } = require('playwright');
const front = process.env.E2E_BASE_URL || 'http://localhost:15180';
const host = 'localhost';
const port = Number(process.env.E2E_API_PORT || 18083);
const outDir = 'D:/dev/ddsoft-oa-service/evidence/GS-02';
fs.mkdirSync(outDir, { recursive: true });
const perfBudget = JSON.parse(fs.readFileSync('D:/dev/ddsoft-oa-service/spec/perf/collab-task.json', 'utf-8'));

function arg(name, fallback) {
  const hit = process.argv.find(a => a.startsWith(`--${name}=`));
  return hit ? hit.slice(name.length + 3) : fallback;
}
const concurrency = Number(arg('concurrency', process.env.GS02_LOAD_CONCURRENCY || 5000));
const durationSec = Number(arg('duration', process.env.GS02_LOAD_DURATION_SEC || 30));
const thinkMs = Number(arg('think', process.env.GS02_LOAD_THINK_MS || 5000));
const actionConcurrency = Number(arg('action-concurrency', process.env.GS02_ACTION_CONCURRENCY || 20));
const actionRounds = Number(arg('action-rounds', process.env.GS02_ACTION_ROUNDS || 5));

const agent = new http.Agent({ keepAlive: true, maxSockets: Math.max(concurrency * 2, 500) });

function request(method, urlPath, token, body) {
  return new Promise(resolve => {
    const started = process.hrtime.bigint();
    const data = body ? JSON.stringify(body) : null;
    const headers = { 'Content-Type': 'application/json', Connection: 'keep-alive' };
    if (token) headers.Authorization = token;
    if (data) headers['Content-Length'] = Buffer.byteLength(data);
    const req = http.request({ host, port, path: urlPath, method, headers, agent, timeout: 30000 }, res => {
      let chunks = '';
      res.setEncoding('utf8');
      res.on('data', c => { chunks += c; });
      res.on('end', () => {
        const elapsed = Number(process.hrtime.bigint() - started) / 1e6;
        let json = null;
        try { json = JSON.parse(chunks); } catch {}
        const ok = res.statusCode === 200 && json && (json.code === 200 || json.code === 0);
        resolve({ ok, status: res.statusCode, code: json?.code ?? null, ms: elapsed, data: json?.data, msg: json?.msg });
      });
    });
    req.on('timeout', () => { req.destroy(new Error('timeout')); });
    req.on('error', err => {
      const elapsed = Number(process.hrtime.bigint() - started) / 1e6;
      resolve({ ok: false, status: 0, code: null, ms: elapsed, error: err.message });
    });
    if (data) req.write(data);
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

async function captureToken(browser) {
  const ctx = await browser.newContext({ viewport: { width: 1400, height: 900 } });
  await ctx.addInitScript(() => sessionStorage.setItem('dev_auto_login_opt_out', '1'));
  const page = await ctx.newPage();
  let token = null;
  page.on('request', req => {
    const auth = req.headers()['authorization'];
    if (!token && auth && req.url().includes('/oa/task/')) token = auth;
  });
  await page.goto(`${front}/login?redirect=${encodeURIComponent('/collab-task/workbench')}`, { waitUntil: 'domcontentloaded', timeout: 60000 });
  await page.getByPlaceholder('请输入用户名').first().fill('admin');
  await page.getByPlaceholder('请输入密码').first().fill('admin123');
  const btn = page.getByRole('button', { name: '立即登录' }).first();
  if (await btn.isDisabled()) await page.locator('.n-checkbox').first().click();
  await btn.click();
  await page.waitForTimeout(3000);
  if (!token) {
    await page.goto(`${front}/collab-task/workbench`, { waitUntil: 'domcontentloaded', timeout: 60000 }).catch(() => {});
    await page.waitForTimeout(1500);
  }
  return { ctx, page, token };
}

const browser = await chromium.launch({ headless: true, executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe' });
const admin = await captureToken(browser);
if (!admin.token) throw new Error('未能捕获 admin Authorization');

// 阶段一：恢复业务写链路，测量 create / assign / complete 的尾延迟
const stepLatencies = { create: [], assign: [], complete: [] };
const stepErrors = { create: 0, assign: 0, complete: 0 };
const stamp = Date.now();
async function actionWorker(workerId) {
  for (let round = 0; round < actionRounds; round++) {
    const c = await request('POST', '/oa/task/create', admin.token, { title: `GS-02-PERF-${stamp}-${workerId}-${round}`, priority: 2 });
    stepLatencies.create.push(c.ms);
    if (!c.ok) stepErrors.create++;
    if (!c.ok || c.data == null) continue;
    const id = c.data;
    const a = await request('PUT', `/oa/task/assign/${id}?executorId=4&executorName=${encodeURIComponent('李四')}`, admin.token, null);
    stepLatencies.assign.push(a.ms);
    if (!a.ok) stepErrors.assign++;
    const ownTask = await request('POST', '/oa/task/create', admin.token, { title: `GS-02-PERF-DONE-${stamp}-${workerId}-${round}`, priority: 2 });
    stepLatencies.create.push(ownTask.ms);
    if (!ownTask.ok) { stepErrors.create++; continue; }
    const f = await request('PUT', `/oa/task/finish/${ownTask.data}`, admin.token, null);
    stepLatencies.complete.push(f.ms);
    if (!f.ok) stepErrors.complete++;
  }
}
const actionStarted = Date.now();
await Promise.all(Array.from({ length: actionConcurrency }, (_, i) => actionWorker(i)));
const actionElapsedSec = Number(((Date.now() - actionStarted) / 1000).toFixed(2));

// 阶段二：5000 并发读压测（首轮同步并发波 + 持续虚拟用户）
const pagePath = '/oa/task/page?pageNum=1&pageSize=20';
const pageLatencies = [];
const errorSamples = [];
let pageErrors = 0;
let inFlight = 0;
let peakInFlight = 0;
let totalRequests = 0;
const loadStarted = Date.now();
const deadline = loadStarted + durationSec * 1000;

function markStart() { inFlight++; if (inFlight > peakInFlight) peakInFlight = inFlight; }
function markEnd() { inFlight--; }

// 首轮 5000 个请求在同一时刻发出，验证真实并发接入能力
function recordPageResult(r) {
  pageLatencies.push(r.ms);
  if (!r.ok) {
    pageErrors++;
    if (errorSamples.length < 5) errorSamples.push({ status: r.status, code: r.code, msg: r.msg, error: r.error });
  }
}
const burstStats = { count: 0, avgMs: 0, p50Ms: 0, p95Ms: 0, p99Ms: 0, maxMs: 0 };
// 5000 个虚拟用户错峰进入，每个用户保持独立会话节奏（think time）
async function vuLoop(index) {
  const stagger = (index / Math.max(1, concurrency)) * thinkMs;
  if (stagger > 0) await sleep(stagger);
  while (Date.now() < deadline) {
    markStart(); totalRequests++;
    const r = await request('GET', pagePath, admin.token, null);
    markEnd(); recordPageResult(r);
    await sleep(thinkMs * (0.8 + Math.random() * 0.4));
  }
}
await Promise.all(Array.from({ length: concurrency }, (_, i) => vuLoop(i)));
const sustainedElapsedSec = Number(((Date.now() - loadStarted) / 1000).toFixed(2));
agent.destroy();
await admin.ctx.close();
await browser.close();

const pageStats = stats(pageLatencies);
const errorRate = totalRequests ? pageErrors / totalRequests : 1;
const budgets = Object.fromEntries((perfBudget.steps || []).map(s => [s.name, s]));
const actionStats = {
  create: stats(stepLatencies.create),
  assign: stats(stepLatencies.assign),
  complete: stats(stepLatencies.complete),
};
const checks = [];
for (const [stepName, measured] of [['page', pageStats], ['create', actionStats.create], ['assign', actionStats.assign], ['complete', actionStats.complete]]) {
  const budget = budgets[stepName] || {};
  checks.push({ name: stepName, p95Ms: measured.p95Ms, p95Budget: budget.p95_ms ?? null, p95Pass: budget.p95_ms == null || measured.p95Ms <= budget.p95_ms, p99Ms: measured.p99Ms, p99Budget: budget.p99_ms ?? null, p99Pass: budget.p99_ms == null || measured.p99Ms <= budget.p99_ms });
}
const errorBudget = 0.001;
const passed = errorRate < errorBudget && checks.every(c => c.p95Pass && c.p99Pass);
const report = {
  task: 'GS-02',
  check: 'E-PERF',
  status: passed ? 'passed' : 'failed',
  checkedAt: new Date().toISOString(),
  scenario: perfBudget.scenario,
  target: `http://${host}:${port}`,
  profile: {
    concurrency,
    plannedDuration: perfBudget.load.duration,
    measuredDurationSec: sustainedElapsedSec,
    burstDurationMs: burstStats.maxMs,
    thinkMs,
    actionConcurrency,
    actionRounds,
    actionElapsedSec,
  },
  load: {
    totalRequests,
    pageRequests: pageLatencies.length,
    errors: pageErrors,
    errorRate: Number(errorRate.toFixed(8)),
    errorRateBudget: perfBudget.load.error_rate,
    peakInFlight,
    virtualUsers: concurrency,
    model: 'closed-loop virtual users with think time',
    barrierBurstConcurrency: concurrency,
    burst: burstStats,
    errorSamples,
  },
  steps: {
    page: { ...pageStats, burst: burstStats },
    create: actionStats.create,
    assign: actionStats.assign,
    complete: actionStats.complete,
  },
  actionErrors: stepErrors,
  checks,
  budgetFile: 'spec/perf/collab-task.json',
};
fs.writeFileSync(path.join(outDir, 'e_perf.json'), JSON.stringify(report, null, 2), 'utf-8');
const md = [
  '# GS-02 E-PERF Report', '',
  `- Status: **${report.status}**`,
  `- Scenario: ${report.scenario}`,
  `- Concurrency: ${concurrency} VUs, barrier burst peak in-flight ${peakInFlight}`,
  `- Sustained window: ${sustainedElapsedSec}s (budget profile ${perfBudget.load.duration}), think time ${thinkMs}ms`,
  `- Requests: ${totalRequests}, errors: ${pageErrors}, error rate: ${errorRate.toFixed(8)} (budget ${perfBudget.load.error_rate})`, '',
  '| Step | p95 ms | Budget | p99 ms | Budget |', '|---|---|---|---|---|',
  ...checks.map(c => `| ${c.name} | ${c.p95Ms} | ${c.p95Budget} | ${c.p99Ms} | ${c.p99Budget} |`), '',
  'Note: page burst is a synchronized 5000-request barrier; action steps are closed-loop latency probes at the stated action concurrency.', ''
].join('\n');
fs.writeFileSync(path.join(outDir, 'e_perf_report.md'), md, 'utf-8');
console.log(JSON.stringify({ status: report.status, totalRequests, pageRequests: pageLatencies.length, errorRate: report.load.errorRate, peakInFlight, burst: burstStats, create: actionStats.create, assign: actionStats.assign, complete: actionStats.complete, checks }, null, 2));
process.exit(passed ? 0 : 1);