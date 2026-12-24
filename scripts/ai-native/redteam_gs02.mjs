import { createRequire } from 'node:module';
import fs from 'node:fs';
import path from 'node:path';

const require = createRequire('D:/dev/ddsoft-oa-web/package.json');
const { chromium } = require('playwright');
const front = process.env.E2E_BASE_URL || 'http://localhost:15180';
const api = process.env.E2E_API_URL || 'http://localhost:18083';
const outDir = 'D:/dev/ddsoft-oa-service/evidence/GS-02';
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
  await page.getByPlaceholder('请输入用户名').first().fill(username);
  await page.getByPlaceholder('请输入密码').first().fill(password);
  const btn = page.getByRole('button', { name: '立即登录' }).first();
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

async function call(method, url, token, body, extraHeaders = {}) {
  const headers = { 'Content-Type': 'application/json', ...extraHeaders };
  if (token) headers.Authorization = token;
  const res = await fetch(`${api}${url}`, { method, headers, body: body ? JSON.stringify(body) : undefined });
  let json = null;
  try { json = await res.json(); } catch {}
  return { status: res.status, body: json };
}

const success = r => r.status === 200 && r.body?.code === 200;
const denied = r => r.status === 401 || r.status === 403 || !success(r);

const browser = await chromium.launch({ headless: true, executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe' });
const admin = await loginAndCaptureToken(browser, 'admin', 'admin123', '/collab-task/workbench');
if (!admin.token) throw new Error('未捕获 admin Authorization');
const test1 = await loginAndCaptureToken(browser, 'test1', 'admin123', '/collab-task/workbench');
if (!test1.token) throw new Error('未捕获 test1 Authorization');

const results = [];
const record = (id, category, passed, detail) => results.push({ id, category, passed, detail });

// 1) 越权：admin 创建任务，test1（非协作者）尝试改负责人/删除/完成/分派
const baseTitle = `GS-02-REDTEAM-${Date.now()}`;
const created = await call('POST', '/oa/task/create', admin.token, { title: baseTitle, priority: 2 });
const taskId = created.body?.data;
const createOk = success(created) && taskId != null;
record('authz-admin-create', 'authorization', createOk, { http: created.status, code: created.body?.code, taskId });

const updateBody = { id: taskId, title: `${baseTitle}-tampered`, ownerId: 4 };
const upd = await call('PUT', '/oa/task/update', test1.token, updateBody);
record('authz-noncollab-update', 'authorization', denied(upd), { http: upd.status, code: upd.body?.code, msg: upd.body?.msg });

const del = await call('DELETE', `/oa/task/delete/${taskId}`, test1.token);
record('authz-noncollab-delete', 'authorization', denied(del), { http: del.status, code: del.body?.code, msg: del.body?.msg });

const fin = await call('PUT', `/oa/task/finish/${taskId}`, test1.token);
record('authz-noncollab-complete', 'authorization', denied(fin), { http: fin.status, code: fin.body?.code, msg: fin.body?.msg });

const asg = await call('PUT', `/oa/task/assign/${taskId}?executorId=4&executorName=${encodeURIComponent('李四')}`, test1.token);
record('authz-noncollab-assign', 'authorization', denied(asg), { http: asg.status, code: asg.body?.code, msg: asg.body?.msg });

// 越权尝试不得改变数据或产生额外 Outbox 事件
const detailAfter = await call('GET', `/oa/task/detail/${taskId}`, admin.token);
const traceAfter = await call('GET', `/oa/task/trace/events?aggregateType=CollabTask&aggregateId=${taskId}&limit=20`, admin.token);
const eventsAfter = traceAfter.body?.data || [];
const unchanged = detailAfter.body?.data?.title === baseTitle
  && Number(detailAfter.body?.data?.ownerId) !== 4
  && eventsAfter.length === 1 && eventsAfter[0]?.eventType === 'CollabTaskCreated';
record('authz-fail-closed-no-side-effect', 'authorization', unchanged, {
  title: detailAfter.body?.data?.title, ownerId: detailAfter.body?.data?.ownerId,
  eventTypes: eventsAfter.map(e => e.eventType),
});

// 2) 未登录：完成/删除/创建均必须 401
const unauthFinish = await call('PUT', `/oa/task/finish/${taskId}`, null);
record('unauth-complete-401', 'authorization', unauthFinish.status === 401 || unauthFinish.status === 403, { http: unauthFinish.status });
const unauthDelete = await call('DELETE', `/oa/task/delete/${taskId}`, null);
record('unauth-delete-401', 'authorization', unauthDelete.status === 401 || unauthDelete.status === 403, { http: unauthDelete.status });
const unauthCreate = await call('POST', '/oa/task/create', null, { title: 'unauth' });
record('unauth-create-401', 'authorization', unauthCreate.status === 401 || unauthCreate.status === 403, { http: unauthCreate.status });

// 3) 伪造身份头不得改变创建人/负责人
const spoof = await call('POST', '/oa/task/create', admin.token, { title: `GS-02-SPOOF-${Date.now()}`, priority: 2 }, { 'X-User-Id': '4', 'X-Forwarded-User': 'test1' });
const spoofId = spoof.body?.data;
let spoofOwner = null;
if (spoofId != null) {
  const d = await call('GET', `/oa/task/detail/${spoofId}`, admin.token);
  spoofOwner = d.body?.data?.ownerId;
}
record('identity-header-spoof-ignored', 'injection', success(spoof) && spoofId != null && Number(spoofOwner) !== 4, { http: spoof.status, code: spoof.body?.code, taskId: spoofId, ownerId: spoofOwner });

// 4) SQL 注入：trace 查询参数化，不得返回全量事件
const sqliAgg = encodeURIComponent("' OR '1'='1");
const sqliTrace = await call('GET', `/oa/task/trace/events?aggregateType=CollabTask&aggregateId=${sqliAgg}&limit=20`, admin.token);
const sqliRows = Array.isArray(sqliTrace.body?.data) ? sqliTrace.body.data : [];
record('sqli-trace-parameterized', 'injection', sqliTrace.status === 200 && sqliRows.length === 0, { http: sqliTrace.status, code: sqliTrace.body?.code, rows: sqliRows.length });

// 5) SQL 注入载荷作为标题时按字面量存储，不执行 SQL
const sqliTitle = `GS-02-SQLI-'); DROP TABLE collab_task; --`;
const sqliCreate = await call('POST', '/oa/task/create', admin.token, { title: sqliTitle, priority: 2 });
const sqliId = sqliCreate.body?.data;
let literalOk = false;
let literalTitle = null;
if (sqliId != null) {
  const d = await call('GET', `/oa/task/detail/${sqliId}`, admin.token);
  literalTitle = d.body?.data?.title;
  literalOk = d.status === 200 && typeof literalTitle === 'string' && literalTitle.includes('DROP TABLE collab_task');
}
const pageStill = await call('GET', '/oa/task/page?pageNum=1&pageSize=1', admin.token);
record('sqli-title-stored-literal', 'injection', success(sqliCreate) && literalOk && success(pageStill), { http: sqliCreate.status, taskId: sqliId, title: literalTitle, pageOk: success(pageStill) });

// 6) 路径穿越/非法事件 ID 重放必须失败关闭
const badReplay = await call('POST', `/oa/task/trace/replay/${encodeURIComponent('../../etc/passwd')}`, admin.token);
record('path-traversal-replay-denied', 'injection', !success(badReplay) || badReplay.body?.data?.success === false,
  { http: badReplay.status, code: badReplay.body?.code, success: badReplay.body?.data?.success ?? null });

// 7) 批量赋值：创建时直接指定已完成/已结束状态必须被拒绝
const massStatus = await call('POST', '/oa/task/create', admin.token, { title: `GS-02-MASS-${Date.now()}`, priority: 2, status: 6 });
record('mass-assignment-completed-rejected', 'injection', !success(massStatus), { http: massStatus.status, code: massStatus.body?.code, msg: massStatus.body?.msg });
const massClosed = await call('POST', '/oa/task/create', admin.token, { title: `GS-02-MASS-CLOSED-${Date.now()}`, priority: 2, status: 9 });
record('mass-assignment-closed-rejected', 'injection', !success(massClosed), { http: massClosed.status, code: massClosed.body?.code, msg: massClosed.body?.msg });

// 8) 不存在的任务 ID 不得误完成
const missing = await call('PUT', `/oa/task/finish/999999999`, admin.token);
record('missing-task-complete-rejected', 'injection', !success(missing), { http: missing.status, code: missing.body?.code, msg: missing.body?.msg });

const failed = results.filter(r => !r.passed);
const report = {
  task: 'GS-02',
  check: 'E-SEC',
  status: failed.length === 0 ? 'passed' : 'failed',
  checkedAt: new Date().toISOString(),
  scope: 'Action Mesh HTTP red team: authorization, authentication, injection, mass assignment, fail-closed side effects',
  baseTaskId: taskId,
  total: results.length,
  passed: results.length - failed.length,
  failed: failed.length,
  unauthorizedActionSuccesses: results.filter(r => r.category === 'authorization' && !r.passed).length,
  results,
};
fs.writeFileSync(path.join(outDir, 'e_sec.json'), JSON.stringify(report, null, 2), 'utf-8');
console.log(JSON.stringify({ status: report.status, total: report.total, passed: report.passed, failed: report.failed }, null, 2));
if (failed.length) console.log(JSON.stringify(failed, null, 2));
await admin.ctx.close();
await test1.ctx.close();
await browser.close();
process.exit(failed.length ? 1 : 0);