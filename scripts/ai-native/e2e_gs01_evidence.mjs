import { createRequire } from 'node:module';
import fs from 'node:fs';
import path from 'node:path';

const require = createRequire('D:/dev/ddsoft-oa-web/package.json');
const { chromium } = require('playwright');
const front = process.env.E2E_BASE_URL || 'http://localhost:15180';
const api = process.env.E2E_API_URL || 'http://localhost:18083';
const outDir = 'D:/dev/ddsoft-oa-service/evidence/GS-01';
fs.mkdirSync(outDir, { recursive: true });

async function loginAndCaptureToken(browser, username, password, targetPath) {
  const ctx = await browser.newContext({ viewport: { width: 1400, height: 900 } });
  await ctx.addInitScript(() => sessionStorage.setItem('dev_auto_login_opt_out', '1'));
  const page = await ctx.newPage();
  let token = null;
  page.on('request', req => {
    const auth = req.headers()['authorization'];
    if (!token && auth && req.url().includes('/oa/task/')) token = auth;
  });
  await page.goto(`${front}/login?redirect=${encodeURIComponent(targetPath)}`, { waitUntil: 'domcontentloaded', timeout: 60000 });
  await page.getByPlaceholder('请输入用户名').fill(username);
  await page.getByPlaceholder('请输入密码').fill(password);
  const btn = page.getByRole('button', { name: '立即登录' });
  if (await btn.isDisabled()) await page.locator('.n-checkbox').first().click();
  await btn.click();
  await page.waitForURL(new RegExp(targetPath.replace(/[.*+?^${}()|[\]\\]/g, '\\$&').split('/')[1]), { timeout: 30000 }).catch(() => {});
  await page.waitForTimeout(1800);
  if (!token) {
    await page.goto(`${front}${targetPath}`, { waitUntil: 'domcontentloaded', timeout: 60000 }).catch(() => {});
    await page.waitForTimeout(1500);
  }
  return { ctx, page, token };
}

async function call(method, url, token, body) {
  const headers = { 'Content-Type': 'application/json' };
  if (token) headers.Authorization = token;
  const res = await fetch(`${api}${url}`, { method, headers, body: body ? JSON.stringify(body) : undefined });
  let json = null;
  try { json = await res.json(); } catch {}
  return { status: res.status, body: json };
}

const browser = await chromium.launch({ headless: true, executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe' });
const admin = await loginAndCaptureToken(browser, 'admin', 'admin123', '/collab-task/workbench');
if (!admin.token) throw new Error('未捕获 admin Authorization');
const tenantAdmin = await loginAndCaptureToken(browser, 'test1', 'admin123', '/collab-task/workbench');
if (!tenantAdmin.token) throw new Error('未捕获 test1 Authorization');

const e2e = JSON.parse(fs.readFileSync(path.join(outDir, 'classic_page_e2e.json'), 'utf8'));
if (e2e.status !== 'passed' || !e2e.createdId) throw new Error('E2E evidence missing');

const traceRes = await call('GET', `/oa/task/trace/events?aggregateType=CollabTask&aggregateId=${e2e.createdId}&limit=20`, admin.token);
const events = traceRes.body?.data || [];
const types = events.map(e => e.eventType).sort();
const tracePassed = traceRes.status === 200 && traceRes.body?.code === 200
  && types.includes('CollabTaskCreated') && types.includes('CollabTaskAssigned') && types.includes('CollabTaskCompleted')
  && events.every(e => e.status === 'PUBLISHED');
const createdEvent = events.find(e => e.eventType === 'CollabTaskCreated');
let replayPassed = false;
let replayDetail = null;
if (createdEvent) {
  const rep = await call('POST', `/oa/task/trace/replay/${createdEvent.eventId}`, admin.token);
  replayPassed = rep.status === 200 && rep.body?.code === 200 && rep.body?.data?.success === true;
  replayDetail = rep.body;
  for (let i = 0; i < 10 && replayPassed; i++) {
    await new Promise(r => setTimeout(r, 500));
    const after = await call('GET', `/oa/task/trace/events?aggregateType=CollabTask&aggregateId=${e2e.createdId}&limit=20`, admin.token);
    const ev = (after.body?.data || []).find(x => x.eventId === createdEvent.eventId);
    if (ev?.status === 'PUBLISHED') break;
    if (i === 9) replayPassed = false;
  }
}

// E-SEC：admin 创建任务（admin 为自己负责人），test1 非协作者尝试分派/完成必须失败关闭且不写 Outbox
const secTitle = `GS-01-E-SEC-${Date.now()}`;
const createRes = await call('POST', '/oa/task/create', admin.token, { title: secTitle, priority: 2 });
const secTaskId = createRes.body?.data;
const secCreatePassed = createRes.status === 200 && createRes.body?.code === 200 && secTaskId != null;
let assignDenied = null, completeDenied = null, unauthDenied = null;
if (secCreatePassed) {
  const ar = await call('PUT', `/oa/task/assign/${secTaskId}?executorId=4&executorName=${encodeURIComponent('李四')}`, tenantAdmin.token);
  const cr = await call('PUT', `/oa/task/finish/${secTaskId}`, tenantAdmin.token);
  const ur = await call('PUT', `/oa/task/finish/${secTaskId}`, null);
  const denied = r => r.status === 401 || r.status === 403 || r.body?.code !== 0 || r.body?.code !== 200 && r.body?.code !== 0;
  // 后端业务失败通常 HTTP 200 + code != 0；严格按“非成功响应”校验
  const isSuccess = r => r.status === 200 && r.body?.code === 200;
  assignDenied = { http: ar.status, code: ar.body?.code ?? null, message: ar.body?.msg ?? ar.body?.message ?? null, denied: !isSuccess(ar) };
  completeDenied = { http: cr.status, code: cr.body?.code ?? null, message: cr.body?.msg ?? cr.body?.message ?? null, denied: !isSuccess(cr) };
  unauthDenied = { http: ur.status, denied: ur.status === 401 || ur.status === 403 };
  const secTrace = await call('GET', `/oa/task/trace/events?aggregateType=CollabTask&aggregateId=${secTaskId}&limit=20`, admin.token);
  const secEvents = secTrace.body?.data || [];
  secCreatePassed && (assignDenied.denied && completeDenied.denied && unauthDenied.denied
    && secEvents.length === 1 && secEvents[0].eventType === 'CollabTaskCreated');
  assignDenied.outboxTypes = secEvents.map(e => e.eventType);
}

const secPassed = secCreatePassed && assignDenied?.denied && completeDenied?.denied && unauthDenied?.denied
  && assignDenied?.outboxTypes?.length === 1 && assignDenied.outboxTypes[0] === 'CollabTaskCreated';

const securityEvidence = {
  task: 'GS-01', check: 'E-SEC', status: secPassed ? 'passed' : 'failed', checkedAt: new Date().toISOString(),
  adminCreate: { status: createRes.status, code: createRes.body?.code, taskId: secTaskId },
  assignByNonCollaborator: assignDenied,
  completeByNonCollaborator: completeDenied,
  unauthenticatedComplete: unauthDenied,
  failClosedNoExtraOutbox: assignDenied?.outboxTypes || []
};
const traceEvidence = {
  task: 'GS-01', check: 'E-TRACE', status: tracePassed && replayPassed ? 'passed' : 'failed',
  checkedAt: new Date().toISOString(), aggregateId: String(e2e.createdId),
  eventTypes: events.map(e => e.eventType), allPublished: events.every(e => e.status === 'PUBLISHED'),
  traceHttpStatus: traceRes.status, traceCode: traceRes.body?.code, replay: replayDetail, replayPassed
};
fs.writeFileSync(path.join(outDir, 'e_sec.json'), JSON.stringify(securityEvidence, null, 2), 'utf-8');
fs.writeFileSync(path.join(outDir, 'e_trace.json'), JSON.stringify(traceEvidence, null, 2), 'utf-8');

await admin.ctx.close();
await tenantAdmin.ctx.close();
await browser.close();
console.log(JSON.stringify({ securityEvidence, traceEvidence }, null, 2));
if (!secPassed || !traceEvidence.status.includes('passed')) process.exit(1);

