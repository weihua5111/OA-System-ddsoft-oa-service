#!/usr/bin/env node
/**
 * STUDIO-AI-24-S1：为已验收的视觉样本集追加 2 个 kind=url 公开页面样本
 * （满足 STUDIO-AI-22 验收要求「AI-24 样本集 ≥10 个公开/已授权页面 URL」）。
 *
 * 做什么：
 *   1. 对 2 个公开/开源许可页面 URL 做只读 GET 截图（与 build_visual_samples.mjs 的 URL 抓取口径一致：
 *      fx-url-1440-light：1440×900 / DPR 1 / 禁动画 / 等待 document.fonts.ready + networkidle(容忍) / 遵守 robots.txt）；
 *   2. 只写入 2 个新资产 assets/<id>-v1.png（不触碰既有 24 个样本及资产）；
 *   3. 将 2 条新样本合并进 spec/studio/visual-samples/index.json（既有 24 条条目原样保留），
 *      同步 counts / coverage / generatedAt，整体原子替换写入（写临时文件再 rename）。
 *
 * 用法（仓库根目录）：
 *   node scripts/ai-native/visual-samples/add_url_samples_s1.mjs            # 抓图 + 合并
 *   node scripts/ai-native/visual-samples/add_url_samples_s1.mjs --capture  # 仅抓图，写 capture-raw.json
 *   node scripts/ai-native/visual-samples/add_url_samples_s1.mjs --merge    # 仅用已抓取的资产/证据合并 index
 *
 * 约束：不安装依赖、不改既有样本/资产、不改业务代码；失败即报错退出，不伪造截图或期望清单。
 */

import fs from 'node:fs';
import path from 'node:path';
import os from 'node:os';
import crypto from 'node:crypto';
import { fileURLToPath } from 'node:url';
import { createRequire } from 'node:module';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const REPO_ROOT = path.resolve(__dirname, '..', '..', '..');
const WEB_DIR = process.env.STUDIO_WEB_DIR || 'D:\\dev\\ddsoft-oa-web';
const SPEC_DIR = path.join(REPO_ROOT, 'spec', 'studio', 'visual-samples');
const ASSETS_DIR = path.join(SPEC_DIR, 'assets');
const INDEX_PATH = path.join(SPEC_DIR, 'index.json');
const EVIDENCE_DIR = path.join(REPO_ROOT, 'evidence', 'STUDIO-AI-24');
const RAW_EVIDENCE_PATH = path.join(EVIDENCE_DIR, 's1-capture-raw.json');
const CAPTURE_LOG_PATH = path.join(EVIDENCE_DIR, 's1-capture.log');

const CLI_ARGS = process.argv.slice(2);
const CAPTURE_MODE = !CLI_ARGS.includes('--merge');
const MERGE_MODE = !CLI_ARGS.includes('--capture');

const ASSET_VERSION = 'v1';
const VIEWPORT = { width: 1440, height: 900 };
const VIEWPORT_DPR = 1;
const ANIM_CSS =
  '*,*::before,*::after{animation:none!important;transition:none!important;animation-duration:0s!important;animation-delay:0s!important;transition-duration:0s!important;transition-delay:0s!important;scroll-behavior:auto!important}';

/* ------------------------------------------------------------------ *
 * 新增的 2 个 URL 样本（主题互补：表单/输入组件文档页 + 列表/表格组件文档页）
 * expectedComponents / expectedTexts 以真实页面首屏可见内容逐项核对后填入。
 * ------------------------------------------------------------------ */

const NEW_URL_SAMPLES = [
  {
    id: 'url-mui-text-field',
    name: 'MUI TextField 组件文档页',
    kind: 'url',
    archetype: 'form',
    sourceType: 'url',
    source: 'Material UI 文档：https://mui.com/material-ui/react-text-field/',
    sourceUrl: 'https://mui.com/material-ui/react-text-field/',
    license: 'MIT (Material UI / MUI 开源项目，仅作只读评测参考)',
    licenseUrl: 'https://github.com/mui/material-ui/blob/master/LICENSE',
    expectedComponents: ['page-shell', 'header', 'sidebar/nav', 'sidebar/toc', 'heading', 'text', 'input', 'button', 'code-block', 'link'],
    expectedTexts: ['Text Field', 'Basic TextField', 'Outlined', 'Filled', 'Standard', 'CONTENTS'],
    fixtureRef: 'fx-url-1440-light',
    notes: '组件库文档页（输入/表单控件示例密集，首屏可见 Outlined/Filled/Standard 输入框与代码块）：用于 URL→表单页复刻评测；仅内部评测用途。'
  },
  {
    id: 'url-chakra-table',
    name: 'Chakra UI Table 组件文档页',
    kind: 'url',
    archetype: 'crud-list',
    sourceType: 'url',
    source: 'Chakra UI 文档：https://chakra-ui.com/docs/components/table',
    sourceUrl: 'https://chakra-ui.com/docs/components/table',
    license: 'MIT (Chakra UI 开源项目，仅作只读评测参考)',
    licenseUrl: 'https://github.com/chakra-ui/chakra-ui/blob/main/LICENSE',
    expectedComponents: ['page-shell', 'header', 'sidebar/nav', 'sidebar/toc', 'heading', 'text', 'table', 'button', 'code-block', 'link'],
    expectedTexts: ['Table', 'Used to display data in a tabular format.', 'Product', 'Category', 'Price', 'Laptop', 'Preview'],
    fixtureRef: 'fx-url-1440-light',
    notes: '组件库文档页（表格示例在首屏可见，含 Product/Category/Price 数据行）：用于 URL→列表/表格页复刻评测；仅内部评测用途。'
  }
];

/* ------------------------------------------------------------------ *
 * 基础工具
 * ------------------------------------------------------------------ */

function ensureDir(dir) {
  fs.mkdirSync(dir, { recursive: true });
}

function sha256(buf) {
  return crypto.createHash('sha256').update(buf).digest('hex');
}

function pngInfo(buf) {
  if (!buf || buf.length < 24) return null;
  if (buf.slice(0, 8).toString('hex') !== '89504e470d0a1a0a') return null;
  return { width: buf.readUInt32BE(16), height: buf.readUInt32BE(20) };
}

// 为所有可能无限等待的页面操作加硬超时（例如 document.fonts.ready 在资源挂起时可能永不 resolve）
function withTimeout(promise, ms, label) {
  let timer = null;
  const timeout = new Promise((_, reject) => {
    timer = setTimeout(() => reject(new Error(`timeout(${ms}ms): ${label}`)), ms);
  });
  return Promise.race([promise, timeout]).finally(() => {
    if (timer) clearTimeout(timer);
  });
}

function logLine(line) {
  ensureDir(EVIDENCE_DIR);
  fs.appendFileSync(CAPTURE_LOG_PATH, `${line}\n`, 'utf8');
}

/* ------------------------------------------------------------------ *
 * 浏览器定位与截图（与 build_visual_samples.mjs 同口径）
 * ------------------------------------------------------------------ */

function numericSuffix(dir) {
  const m = /-(\d+)$/.exec(dir);
  return m ? parseInt(m[1], 10) : 0;
}

function findChromiumExecutable() {
  const envExe = process.env.PLAYWRIGHT_CHROMIUM_EXECUTABLE;
  if (envExe && fs.existsSync(envExe)) return envExe;
  const localAppData = process.env.LOCALAPPDATA || path.join(os.homedir(), 'AppData', 'Local');
  const pwDir = path.join(localAppData, 'ms-playwright');
  if (!fs.existsSync(pwDir)) return null;
  const dirs = fs.readdirSync(pwDir).filter(d => fs.statSync(path.join(pwDir, d)).isDirectory());
  const chromiumDirs = dirs.filter(d => /^chromium-\d+$/.test(d)).sort((a, b) => numericSuffix(b) - numericSuffix(a));
  for (const d of chromiumDirs) {
    for (const rel of ['chrome-win64/chrome.exe', 'chrome-win/chrome.exe', 'chrome-linux/chrome']) {
      const p = path.join(pwDir, d, rel);
      if (fs.existsSync(p)) return p;
    }
  }
  const shellDirs = dirs
    .filter(d => /^chromium_headless_shell-\d+$/.test(d))
    .sort((a, b) => numericSuffix(b) - numericSuffix(a));
  for (const d of shellDirs) {
    for (const rel of ['chrome-headless-shell-win64/chrome-headless-shell.exe', 'chrome-headless-shell-win64/headless_shell.exe']) {
      const p = path.join(pwDir, d, rel);
      if (fs.existsSync(p)) return p;
    }
  }
  return null;
}

function loadPlaywright() {
  const requireWeb = createRequire(path.join(WEB_DIR, 'package.json'));
  try {
    return requireWeb('playwright');
  } catch {
    return requireWeb('playwright-core');
  }
}

async function simpleRobotsCheck(urlStr) {
  const u = new URL(urlStr);
  try {
    const res = await fetch(`${u.origin}/robots.txt`, {
      signal: AbortSignal.timeout(8000),
      headers: { 'user-agent': 'StudioAI-VisualSamples/1.0 (internal evaluation fixture)' }
    });
    if (!res.ok) return { allowed: true, status: res.status, rule: null, note: 'robots.txt unavailable -> allow' };
    const text = await res.text();
    let applies = false;
    const rules = [];
    for (const raw of text.split(/\r?\n/)) {
      const line = raw.replace(/#.*$/, '').trim();
      if (!line) continue;
      const idx = line.indexOf(':');
      if (idx < 0) continue;
      const key = line.slice(0, idx).trim().toLowerCase();
      const val = line.slice(idx + 1).trim();
      if (key === 'user-agent') applies = val === '*';
      else if (applies && (key === 'disallow' || key === 'allow')) rules.push({ type: key, path: val });
    }
    const target = u.pathname + u.search;
    const toRegex = pattern => {
      const hasEnd = pattern.endsWith('$');
      const body = hasEnd ? pattern.slice(0, -1) : pattern;
      const escaped = body.replace(/[.+?^${}()|[\]\\]/g, '\\$&').replace(/\*/g, '.*');
      return new RegExp('^' + escaped + (hasEnd ? '$' : ''));
    };
    let matched = null;
    for (const r of rules) {
      if (!r.path) continue;
      let re;
      try {
        re = toRegex(r.path);
      } catch {
        continue;
      }
      if (re.test(target)) {
        const len = r.path.replace(/[*$]/g, '').length;
        if (!matched || len > matched.len) matched = { type: r.type, len, path: r.path };
      }
    }
    const allowed = !matched || matched.type === 'allow';
    return { allowed, status: res.status, rule: matched ? `${matched.type}: ${matched.path}` : 'no matching disallow', note: null };
  } catch (e) {
    return { allowed: true, status: null, rule: null, note: `robots fetch failed -> allow: ${e?.message || e}` };
  }
}

async function settlePage(page, { settleMs, networkIdleMs }) {
  if (networkIdleMs) {
    try {
      await page.waitForLoadState('networkidle', { timeout: networkIdleMs });
    } catch {
      /* networkidle timeout is tolerated (same as fx-url-1440-light) */
    }
  }
  try {
    await withTimeout(
      page.evaluate(() => (document.fonts && document.fonts.ready ? document.fonts.ready.then(() => true) : true)),
      5000,
      'document.fonts.ready'
    );
  } catch {
    /* 字体等待超时容忍（fx-url-1440-light 同口径） */
  }
  try {
    await withTimeout(
      page.evaluate(() => new Promise(r => requestAnimationFrame(() => requestAnimationFrame(() => r(true))))),
      3000,
      'double-requestAnimationFrame'
    );
  } catch {
    /* ignore */
  }
  if (settleMs) await page.waitForTimeout(settleMs);
}

function extractUrlMetaFromPage(page) {
  return withTimeout(page.evaluate(() => {
    const clean = s => String(s || '').replace(/\s+/g, ' ').trim();
    const headings = Array.from(document.querySelectorAll('h1,h2'))
      .map(e => clean(e.innerText))
      .filter(Boolean)
      .slice(0, 8);
    const h1 = clean(document.querySelector('h1')?.innerText || '');
    // 首屏视口（1440×900）内可见的标题/文本片段，用于逐项核对 expectedTexts
    const visibleTexts = [];
    const seen = new Set();
    const els = document.querySelectorAll('h1,h2,h3,h4,h5,p,li,a,button,label,th,td,legend,caption');
    for (const e of els) {
      const r = e.getBoundingClientRect();
      if (!(r.width > 0 && r.height > 0 && r.top < 900 && r.bottom > 0 && r.left < 1440 && r.right > 0)) continue;
      const t = clean(e.innerText);
      if (!t || t.length > 90) continue;
      const key = `${e.tagName}:${t}`;
      if (seen.has(key)) continue;
      seen.add(key);
      visibleTexts.push({ tag: e.tagName.toLowerCase(), text: t });
      if (visibleTexts.length >= 180) break;
    }
    const countSel = sel => document.querySelectorAll(sel).length;
    return {
      title: clean(document.title).slice(0, 160),
      h1: h1.slice(0, 140),
      headings,
      counts: {
        h1: countSel('h1'),
        h2: countSel('h2'),
        h3: countSel('h3'),
        input: countSel('input'),
        textarea: countSel('textarea'),
        select: countSel('select'),
        button: countSel('button'),
        table: countSel('table'),
        tr: countSel('tr'),
        th: countSel('th'),
        td: countSel('td'),
        nav: countSel('nav'),
        aside: countSel('aside'),
        pre: countSel('pre'),
        code: countSel('code'),
        a: countSel('a[href]'),
        img: countSel('img'),
        svg: countSel('svg'),
        checkbox: countSel('input[type=checkbox]'),
        roleTab: countSel('[role=tab]'),
        roleNavigation: countSel('[role=navigation]'),
        ariaHiddenFalseForm: countSel('form')
      },
      visibleTexts
    };
  }), 10000, 'extractUrlMetaFromPage');
}

async function captureOne(context, sample) {
  const t0 = Date.now();
  const assetPath = `assets/${sample.id}-${ASSET_VERSION}.png`;
  const absAsset = path.join(SPEC_DIR, assetPath);
  const result = {
    id: sample.id,
    sourceUrl: sample.sourceUrl,
    robots: null,
    captureEvidence: null,
    captureError: null,
    assetPath,
    assetBytes: 0,
    assetSha256: null,
    assetDimensions: null,
    diagnostics: null,
    durationMs: 0
  };
  const robots = await simpleRobotsCheck(sample.sourceUrl);
  result.robots = robots;
  if (!robots.allowed) {
    result.captureError = `robots.txt disallowed: ${robots.rule}`;
    result.durationMs = Date.now() - t0;
    return result;
  }
  const page = await withTimeout(context.newPage(), 15000, 'context.newPage');
  try {
    const resp = await withTimeout(
      page.goto(sample.sourceUrl, { waitUntil: 'domcontentloaded', timeout: 30000 }),
      35000,
      'page.goto'
    );
    const status = resp ? resp.status() : null;
    let loadTimedOut = false;
    try {
      await page.waitForLoadState('load', { timeout: 30000 });
    } catch {
      loadTimedOut = true;
    }
    await withTimeout(page.addStyleTag({ content: ANIM_CSS }), 10000, 'addStyleTag').catch(() => {});
    await settlePage(page, { settleMs: 700, networkIdleMs: 12000 });
    const meta = await extractUrlMetaFromPage(page);
    const png = await page.screenshot({ type: 'png', fullPage: false, animations: 'disabled', caret: 'hide', timeout: 30000 });
    const info = pngInfo(png);
    if (!info || info.width !== VIEWPORT.width || info.height !== VIEWPORT.height) {
      throw new Error(`unexpected png dimensions: ${JSON.stringify(info)}`);
    }
    if (status !== 200) throw new Error(`unexpected http status: ${status}`);
    fs.writeFileSync(absAsset, png);
    result.assetBytes = png.length;
    result.assetSha256 = sha256(png);
    result.assetDimensions = info;
    result.captureEvidence = {
      httpStatus: status,
      finalUrl: page.url(),
      title: meta.title,
      h1: meta.h1,
      headings: meta.headings,
      robots,
      loadTimedOut,
      engine: 'chromium-headless+playwright',
      screenshotAt: new Date().toISOString()
    };
    result.diagnostics = { counts: meta.counts, visibleTexts: meta.visibleTexts };
  } catch (e) {
    result.captureError = String(e?.message || e);
  } finally {
    await withTimeout(page.close(), 8000, 'page.close').catch(() => {});
  }
  result.durationMs = Date.now() - t0;
  return result;
}

async function runCapture() {
  ensureDir(ASSETS_DIR);
  ensureDir(EVIDENCE_DIR);
  // 防止重名覆盖既有样本资产
  for (const sample of NEW_URL_SAMPLES) {
    const absAsset = path.join(ASSETS_DIR, `${sample.id}-${ASSET_VERSION}.png`);
    if (fs.existsSync(absAsset)) throw new Error(`asset already exists (refuse to overwrite): ${absAsset}`);
  }
  const indexDoc = JSON.parse(fs.readFileSync(INDEX_PATH, 'utf8'));
  const existingIds = new Set(indexDoc.samples.map(s => s.id));
  for (const sample of NEW_URL_SAMPLES) {
    if (existingIds.has(sample.id)) throw new Error(`sample id already exists in index.json: ${sample.id}`);
  }

  const executablePath = findChromiumExecutable();
  if (!executablePath) throw new Error('no local chromium in ms-playwright cache');
  const { chromium } = loadPlaywright();
  const browser = await chromium.launch({
    executablePath,
    headless: true,
    args: ['--disable-gpu', '--no-sandbox', '--font-render-hinting=none', '--hide-scrollbars']
  });
  const context = await browser.newContext({
    viewport: { ...VIEWPORT },
    deviceScaleFactor: VIEWPORT_DPR,
    locale: 'en-US',
    timezoneId: 'Asia/Shanghai',
    colorScheme: 'light',
    reducedMotion: 'reduce',
    isMobile: false,
    hasTouch: false,
    userAgent:
      'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 StudioAI-VisualSamples/1.0'
  });

  const startedAt = new Date().toISOString();
  logLine(`[${startedAt}] STUDIO-AI-24-S1 capture start: chromium=${executablePath}`);
  const results = [];
  for (const sample of NEW_URL_SAMPLES) {
    const r = await captureOne(context, sample);
    results.push(r);
    if (r.captureError) {
      logLine(`[${new Date().toISOString()}] FAIL ${sample.id} ${sample.sourceUrl} :: ${r.captureError}`);
      process.stdout.write(`[FAIL] ${sample.id} :: ${r.captureError}\n`);
    } else {
      logLine(
        `[${new Date().toISOString()}] CAPTURED ${sample.id} -> ${r.assetPath} bytes=${r.assetBytes} sha256=${r.assetSha256} dims=${r.assetDimensions.width}x${r.assetDimensions.height} http=${r.captureEvidence.httpStatus} title=${JSON.stringify(r.captureEvidence.title)} loadTimedOut=${r.captureEvidence.loadTimedOut} durationMs=${r.durationMs}`
      );
      process.stdout.write(`[CAPTURED] ${sample.id} -> ${r.assetPath} (${r.assetBytes} bytes, ${r.durationMs}ms)\n`);
    }
  }
  await withTimeout(context.close(), 10000, 'context.close').catch(() => {});
  await withTimeout(browser.close(), 10000, 'browser.close').catch(() => {});

  const raw = {
    taskId: 'STUDIO-AI-24-S1',
    startedAt,
    finishedAt: new Date().toISOString(),
    viewport: VIEWPORT,
    deviceScaleFactor: VIEWPORT_DPR,
    fixtureRef: 'fx-url-1440-light',
    executablePath,
    results
  };
  fs.writeFileSync(RAW_EVIDENCE_PATH, JSON.stringify(raw, null, 2) + '\n', 'utf8');

  const failed = results.filter(r => r.captureError);
  if (failed.length) {
    throw new Error(`${failed.length} URL capture(s) failed: ${failed.map(f => `${f.id}: ${f.captureError}`).join('; ')}`);
  }
  return raw;
}

/* ------------------------------------------------------------------ *
 * 合并进 index.json（既有 24 条原样保留；原子替换写入）
 * ------------------------------------------------------------------ */

function buildFinalSample(def, rawResult) {
  if (!rawResult || rawResult.captureError) throw new Error(`no captured result for ${def.id}`);
  const absAsset = path.join(SPEC_DIR, rawResult.assetPath);
  const buf = fs.readFileSync(absAsset);
  const info = pngInfo(buf);
  if (!info || info.width !== VIEWPORT.width || info.height !== VIEWPORT.height) {
    throw new Error(`asset not a valid ${VIEWPORT.width}x${VIEWPORT.height} PNG: ${rawResult.assetPath}`);
  }
  const actualSha = sha256(buf);
  if (actualSha !== rawResult.assetSha256) throw new Error(`sha mismatch for ${rawResult.assetPath}: raw=${rawResult.assetSha256} actual=${actualSha}`);
  return {
    id: def.id,
    name: def.name,
    kind: 'url',
    archetype: def.archetype,
    sourceType: 'url',
    source: def.source,
    sourceUrl: def.sourceUrl,
    license: def.license,
    licenseUrl: def.licenseUrl,
    expectedComponents: def.expectedComponents,
    expectedTexts: def.expectedTexts,
    fixtureRef: def.fixtureRef,
    notes: def.notes,
    viewport: { ...VIEWPORT },
    expectedChartTypes: [],
    assetPath: rawResult.assetPath,
    assetType: 'screenshot-png',
    assetVersion: ASSET_VERSION,
    assetBytes: buf.length,
    assetSha256: actualSha,
    assetDimensions: { width: info.width, height: info.height },
    captureStatus: 'captured',
    capturedAt: rawResult.captureEvidence.screenshotAt,
    captureEvidence: rawResult.captureEvidence,
    robotsCheck: rawResult.robots
  };
}

function mergeIntoIndex(raw) {
  const indexDoc = JSON.parse(fs.readFileSync(INDEX_PATH, 'utf8'));
  const existingIds = new Set(indexDoc.samples.map(s => s.id));
  for (const def of NEW_URL_SAMPLES) {
    if (existingIds.has(def.id)) throw new Error(`sample id already exists in index.json: ${def.id}`);
  }
  const byId = new Map(raw.results.map(r => [r.id, r]));
  const newSamples = NEW_URL_SAMPLES.map(def => buildFinalSample(def, byId.get(def.id)));

  const finalSamples = [...indexDoc.samples, ...newSamples];
  const counts = {
    total: finalSamples.length,
    byKind: {},
    byArchetype: {},
    bySourceType: {},
    captureStatus: {},
    assetType: {},
    totalAssetBytes: 0
  };
  for (const s of finalSamples) {
    counts.byKind[s.kind] = (counts.byKind[s.kind] || 0) + 1;
    counts.byArchetype[s.archetype] = (counts.byArchetype[s.archetype] || 0) + 1;
    counts.bySourceType[s.sourceType] = (counts.bySourceType[s.sourceType] || 0) + 1;
    counts.captureStatus[s.captureStatus] = (counts.captureStatus[s.captureStatus] || 0) + 1;
    counts.assetType[s.assetType] = (counts.assetType[s.assetType] || 0) + 1;
    counts.totalAssetBytes += s.assetBytes;
  }
  const captured = counts.captureStatus.captured || 0;
  const nonCaptured = finalSamples.length - captured;
  const coverage = {
    ...indexDoc.coverage,
    urlSamples: counts.byKind.url || 0,
    capturedSamples: captured,
    nonCapturedSamples: nonCaptured
  };
  const next = { ...indexDoc, generatedAt: new Date().toISOString(), counts, coverage, samples: finalSamples };

  // 原子写：写临时文件 -> rename 覆盖，保证并发读者看到的 index.json 始终是完整 JSON
  const tmpPath = `${INDEX_PATH}.tmp-${process.pid}-${Date.now()}`;
  fs.writeFileSync(tmpPath, JSON.stringify(next, null, 2) + '\n', 'utf8');
  fs.renameSync(tmpPath, INDEX_PATH);

  // 立即回读校验可解析
  const check = JSON.parse(fs.readFileSync(INDEX_PATH, 'utf8'));
  if (check.samples.length !== finalSamples.length) throw new Error('index.json read-back sample count mismatch');
  return { counts, coverage, addedIds: newSamples.map(s => s.id) };
}

async function main() {
  let raw = null;
  if (CAPTURE_MODE) {
    raw = await runCapture();
  }
  if (MERGE_MODE) {
    if (!raw) {
      if (!fs.existsSync(RAW_EVIDENCE_PATH)) throw new Error(`missing capture evidence: ${RAW_EVIDENCE_PATH}`);
      raw = JSON.parse(fs.readFileSync(RAW_EVIDENCE_PATH, 'utf8'));
      // 期望字段以本脚本最新 SAMPLE_DEFS 为准（支持仅调整 expectedTexts 后 --merge 重合并）
    }
    const merged = mergeIntoIndex(raw);
    logLine(`[${new Date().toISOString()}] MERGED index.json: added=${merged.addedIds.join(',')} total=${merged.counts.total} byKind=${JSON.stringify(merged.counts.byKind)}`);
    process.stdout.write(`Merged: added=${merged.addedIds.join(',')} total=${merged.counts.total} byKind=${JSON.stringify(merged.counts.byKind)}\n`);
  }
}

main().catch(e => {
  process.stderr.write(`add_url_samples_s1 failed: ${e?.stack || e}\n`);
  if (CAPTURE_MODE && fs.existsSync(EVIDENCE_DIR)) {
    try {
      fs.appendFileSync(CAPTURE_LOG_PATH, `[${new Date().toISOString()}] ERROR ${String(e?.message || e)}\n`, 'utf8');
    } catch {
      /* ignore */
    }
  }
  process.exitCode = 1;
});
