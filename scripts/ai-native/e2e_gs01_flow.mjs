import { createRequire } from 'node:module';
import fs from 'node:fs';
import path from 'node:path';

const require = createRequire('D:/dev/ddsoft-oa-web/package.json');
const { chromium } = require('playwright');

const base = process.env.E2E_BASE_URL || 'http://localhost:15180';
const outDir = process.env.E2E_OUT_DIR || 'D:/dev/ddsoft-oa-service/evidence/GS-01';
fs.mkdirSync(outDir, { recursive: true });
const title = `GS-01-E2E-${Date.now()}`;
const steps = [];
const errors = [];
const record = (name, data = {}) => steps.push({ name, ok: true, ...data });

const browser = await chromium.launch({ headless: true, executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe' });
const context = await browser.newContext({ viewport: { width: 1600, height: 1000 } });
const page = await context.newPage();
page.on('console', msg => { if (msg.type() === 'error') errors.push(msg.text()); });
page.on('pageerror', err => errors.push(String(err)));

let createdId = null;
page.on('response', async resp => {
  if (resp.url().includes('/oa/task/create') && resp.request().method() === 'POST') {
    try { const j = await resp.json(); createdId = j?.data ?? createdId; } catch {}
  }
});

await page.goto(`${base}/collab-task/workbench`, { waitUntil: 'domcontentloaded', timeout: 60000 });
await page.waitForURL(/collab-task\/workbench/, { timeout: 60000 });
await page.waitForTimeout(1200);
record('open-workbench', { url: page.url() });

// 1) 传统页面创建任务
await page.getByRole('button', { name: /新建任务/ }).click();
const createModal = page.locator('.n-modal', { hasText: '新建任务' }).last();
await createModal.waitFor({ timeout: 10000 });
const titleInput = createModal.getByPlaceholder('任务标题');
await titleInput.click();
await titleInput.fill('');
await titleInput.pressSequentially(title, { delay: 5 });
await createModal.getByRole('button', { name: '保存' }).click();
await page.waitForTimeout(1600);
await page.screenshot({ path: path.join(outDir, 'e2e-after-create.png'), fullPage: true });
if (!createdId) throw new Error('未捕获创建任务响应 ID');
record('create-task', { createdId, title });

// 2) 在页面筛选并编辑任务，负责人改为李四
const search = page.getByPlaceholder('搜索标题 / 编号 / 负责人');
await search.fill(title);
await page.waitForTimeout(1000);
const row = page.locator('tbody tr', { hasText: title }).first();
await row.waitFor({ timeout: 10000 });
await row.getByRole('button', { name: '编辑' }).click();
await page.waitForTimeout(600);
const editModal = page.locator('.n-modal', { hasText: '编辑任务' }).last();
await editModal.waitFor({ timeout: 10000 });
await editModal.getByRole('button', { name: '选择' }).first().click();
const selector = page.locator('.n-modal').last();
await selector.waitFor({ timeout: 10000 });
const clearBtn = selector.getByRole('button', { name: '清空' });
if (await clearBtn.count()) await clearBtn.click();
const liSiItem = selector.locator('.contacts', { hasText: '李四' }).first();
await liSiItem.locator('.n-checkbox').first().click();
await selector.getByRole('button', { name: '确定' }).click();
await page.waitForTimeout(500);
await page.screenshot({ path: path.join(outDir, 'e2e-edit-owner.png'), fullPage: true });
const reasonInput = editModal.getByPlaceholder('截止时间/负责人/优先级变更需填写原因');
if (await reasonInput.count()) {
  await reasonInput.fill('GS-01 E2E 负责人分派验证');
}
await editModal.getByRole('button', { name: '保存' }).click();
await page.waitForTimeout(1600);
const assignedRowText = await page.locator('tbody tr', { hasText: title }).first().innerText();
if (!assignedRowText.includes('李四')) throw new Error(`负责人未更新为李四: ${assignedRowText}`);
await page.screenshot({ path: path.join(outDir, 'e2e-after-assign.png'), fullPage: true });
record('assign-task', { assignee: '李四' });

// 3) 以负责人李四登录进入任务详情页，将状态切换为已完成
const assigneeContext = await browser.newContext({ viewport: { width: 1600, height: 1000 } });
await assigneeContext.addInitScript(() => sessionStorage.setItem('dev_auto_login_opt_out', '1'));
const assigneePage = await assigneeContext.newPage();
assigneePage.on('console', msg => { if (msg.type() === 'error') errors.push(`[assignee] ${msg.text()}`); });
const detailUrl = `${base}/collab-task/report/detail/${createdId}`;
await assigneePage.goto(`${base}/login?redirect=${encodeURIComponent(`/collab-task/report/detail/${createdId}`)}`, { waitUntil: 'domcontentloaded', timeout: 60000 });
await assigneePage.getByPlaceholder('请输入用户名').fill('test1');
await assigneePage.getByPlaceholder('请输入密码').fill('admin123');
const loginButton = assigneePage.getByRole('button', { name: '立即登录' });
if (await loginButton.isDisabled()) {
  await assigneePage.locator('.n-checkbox').first().click();
}
await loginButton.click();
await assigneePage.waitForURL(/collab-task\/report\/detail/, { timeout: 30000 });
await assigneePage.waitForTimeout(1600);
await assigneePage.locator('[title="点击切换状态"]').first().click();
await assigneePage.waitForTimeout(400);
const doneOption = assigneePage.locator('.n-dropdown-option', { hasText: '已完成' }).first();
await doneOption.waitFor({ timeout: 5000 });
await doneOption.click();
await assigneePage.waitForTimeout(1600);
await assigneePage.screenshot({ path: path.join(outDir, 'e2e-completed.png'), fullPage: true });
const bodyText = await assigneePage.locator('body').innerText();
const completedVisible = bodyText.includes('已完成');
record('complete-task', { completedVisible, completedBy: 'test1' });
await assigneeContext.close();

const evidence = { task: 'GS-01', check: 'classic-page-e2e', status: completedVisible ? 'passed' : 'failed', title, createdId, steps, consoleErrors: errors };
fs.writeFileSync(path.join(outDir, 'classic_page_e2e.json'), JSON.stringify(evidence, null, 2), 'utf-8');
console.log(JSON.stringify(evidence, null, 2));
await browser.close();
if (!completedVisible) process.exit(1);