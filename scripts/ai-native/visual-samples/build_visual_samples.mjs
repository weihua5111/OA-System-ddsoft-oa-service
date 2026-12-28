#!/usr/bin/env node
/**
 * STUDIO-AI-24：视觉参考样本集构建与截图脚本（P2 前置，AI-21/22/23 共用）。
 *
 * 做什么：
 *   1. 通过 esbuild 读取 ddsoft-oa-web 的 12 类页面原型 DSL（core/layout/dsl/prototypes.ts），
 *      用本脚本内置的确定性 HTML 渲染器渲染为 1440×900 静态页面，使用本机 ms-playwright 缓存中的
 *      Chromium（不安装任何依赖）截图为 PNG 落盘到 spec/studio/visual-samples/assets/；
 *   2. 生成 4 个自有图表参考页（内联 SVG，无外网资源）并截图；
 *   3. 对 10 个公开/开源许可页面 URL 做只读 GET 截图（遵守 robots.txt，失败则降级为占位资产 pending）；
 *   4. 写入 spec/studio/visual-samples/index.json 与 fixtures.json（含资产 sha256 / 尺寸 / 版本）。
 *
 * 用法（仓库根目录）：
 *   node scripts/ai-native/visual-samples/build_visual_samples.mjs
 *     [--skip-url]            跳过 URL 抓取（URL 样本全部落占位资产 + pending）
 *     [--force-placeholder]   全部样本落确定性占位 SVG + pending（无浏览器调试用）
 *     [--evidence-dir <dir>]  写入 capture-report.json 的目录（默认 evidence/STUDIO-AI-24）
 *
 * 约束：不安装依赖、不写 docs/ai-native、不触碰仓库其他文件；环境变量 STUDIO_WEB_DIR 可覆盖前端仓库路径。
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
const CLI_ARGS = process.argv.slice(2);
const SKIP_URL = CLI_ARGS.includes('--skip-url');
const FORCE_PLACEHOLDER = CLI_ARGS.includes('--force-placeholder');
const EVIDENCE_DIR = (() => {
  const i = CLI_ARGS.indexOf('--evidence-dir');
  return i >= 0 && CLI_ARGS[i + 1] ? path.resolve(CLI_ARGS[i + 1]) : path.join(REPO_ROOT, 'evidence', 'STUDIO-AI-24');
})();

const SAMPLE_SET_VERSION = '1.0.0';
const FIXTURE_SET_VERSION = '1.0.0';
const ASSET_VERSION = 'v1';
const VIEWPORT = { width: 1440, height: 900 };
const VIEWPORT_DPR = 1;
const ANIM_CSS =
  '*,*::before,*::after{animation:none!important;transition:none!important;animation-duration:0s!important;animation-delay:0s!important;transition-duration:0s!important;transition-delay:0s!important;scroll-behavior:auto!important}';

const CANONICAL_ARCHETYPES = [
  'login',
  'workbench',
  'dashboard',
  'crud-list',
  'tree-table',
  'detail',
  'form',
  'approval',
  'calendar',
  'kanban',
  'report',
  'settings'
];
const CHART_TYPES = ['line', 'bar', 'pie', 'area', 'scatter', 'radar', 'gauge', 'funnel', 'heatmap', 'treemap', 'sankey', 'graph'];
const PALETTE = ['#2563eb', '#0ea5e9', '#f59e0b', '#10b981', '#8b5cf6', '#ef4444'];

/* ------------------------------------------------------------------ *
 * 基础工具
 * ------------------------------------------------------------------ */

const esc = s =>
  String(s ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]);
const escXml = esc;

function ensureDir(dir) {
  fs.mkdirSync(dir, { recursive: true });
}

function sha256(buf) {
  return crypto.createHash('sha256').update(buf).digest('hex');
}

function pngInfo(buf) {
  if (buf.length < 24) return null;
  if (buf.slice(0, 8).toString('hex') !== '89504e470d0a1a0a') return null;
  return { width: buf.readUInt32BE(16), height: buf.readUInt32BE(20) };
}

function css(obj) {
  return Object.entries(obj)
    .filter(([, v]) => v !== undefined && v !== null && v !== '')
    .map(([k, v]) => `${k}:${v}`)
    .join(';');
}

function padCss(p) {
  if (p == null) return undefined;
  if (typeof p === 'number') return `${p}px`;
  return `${p.top ?? 0}px ${p.right ?? 0}px ${p.bottom ?? 0}px ${p.left ?? 0}px`;
}

const ALIGN = {
  start: 'flex-start',
  center: 'center',
  end: 'flex-end',
  stretch: 'stretch',
  'space-between': 'space-between',
  'space-around': 'space-around',
  around: 'space-around',
  between: 'space-between'
};

/* ------------------------------------------------------------------ *
 * 1) 读取原型 DSL（esbuild 打包 ddsoft-oa-web 的 prototypes.ts）
 * ------------------------------------------------------------------ */

function loadPrototypeModule() {
  const pkgPath = path.join(WEB_DIR, 'package.json');
  if (!fs.existsSync(pkgPath)) throw new Error(`前端仓库不存在: ${WEB_DIR}`);
  const requireWeb = createRequire(pkgPath);
  const esbuild = requireWeb('esbuild');
  const protoAbs = path.join(WEB_DIR, 'src', 'views', 'studio', 'core', 'layout', 'dsl', 'prototypes.ts').replace(/\\/g, '/');
  if (!fs.existsSync(protoAbs)) throw new Error(`原型 DSL 文件不存在: ${protoAbs}`);
  const result = esbuild.buildSync({
    stdin: {
      contents: `export { PAGE_PROTOTYPES, collectDslTypes } from ${JSON.stringify(protoAbs)};\n`,
      resolveDir: WEB_DIR.replace(/\\/g, '/'),
      loader: 'ts'
    },
    bundle: true,
    platform: 'node',
    format: 'cjs',
    target: 'node18',
    write: false,
    logLevel: 'silent'
  });
  const code = result.outputFiles[0].text;
  const tmpFile = path.join(os.tmpdir(), `studio-ai24-prototypes-${process.pid}-${Date.now()}.cjs`);
  fs.writeFileSync(tmpFile, code, 'utf8');
  try {
    return createRequire(tmpFile)(tmpFile);
  } finally {
    try {
      fs.unlinkSync(tmpFile);
    } catch {
      /* ignore */
    }
  }
}

/* ------------------------------------------------------------------ *
 * 2) DSL 期望组件 / 期望文本提取
 * ------------------------------------------------------------------ */

function componentKeyOf(node) {
  if (node.type === 'widget') return `widget:${node.component ?? ''}`;
  if (node.type === 'chart') return `chart(${node.props?.chartType ?? 'line'})`;
  if (node.type === 'grid') return `grid(${node.columns ?? 2}col)`;
  if (node.type === 'page') return 'page-shell';
  if (node.type === 'split') return 'two-column(split)';
  return node.type;
}

function collectExpectedComponents(root) {
  const counts = {};
  const walk = node => {
    if (!node || typeof node !== 'object') return;
    const key = componentKeyOf(node);
    counts[key] = (counts[key] || 0) + 1;
    if (Array.isArray(node.children)) node.children.forEach(walk);
  };
  walk(root);
  return { expectedComponents: Object.keys(counts), componentCounts: counts };
}

function collectExpectedTexts(root) {
  const out = [];
  const seen = new Set();
  const add = v => {
    if (typeof v !== 'string') return;
    const t = v.trim();
    if (!t || seen.has(t)) return;
    seen.add(t);
    out.push(t);
  };
  const walk = node => {
    if (!node || typeof node !== 'object') return;
    const p = node.props || {};
    switch (node.type) {
      case 'text':
        add(node.text ?? p.text);
        break;
      case 'button':
        add(node.text ?? p.text);
        break;
      case 'card':
        add(node.title);
        add(node.desc);
        break;
      case 'chart':
        add(p.title);
        break;
      case 'image':
        add(p.alt);
        break;
      case 'input':
      case 'select':
      case 'textarea':
        add(p.label);
        add(p.value);
        add(p.placeholder);
        break;
      case 'date':
        add(p.placeholder);
        add(p.value);
        break;
      case 'switch':
        add(p.label ?? node.name);
        break;
      case 'checkbox':
        if (Array.isArray(p.options)) p.options.forEach(add);
        else add(p.text);
        break;
      case 'table':
        (node.cells || []).forEach(row => (Array.isArray(row) ? row : []).forEach(add));
        break;
      case 'tree':
        (p.treeData || []).forEach(it => add(it && it.label));
        break;
      case 'steps':
        (p.items || []).forEach(it => add(typeof it === 'string' ? it : it?.label ?? it?.title));
        break;
      case 'timeline':
        (p.items || []).forEach(it => {
          add(it?.time);
          add(it?.title);
        });
        break;
      case 'tag':
        add(node.text ?? p.text);
        break;
      case 'avatar':
        add(p.text ?? node.text);
        break;
      case 'tabs':
        (node.items || []).forEach(it => add(it && (it.text ?? it.label)));
        break;
      default:
        break;
    }
    if (Array.isArray(node.children)) node.children.forEach(walk);
  };
  walk(root);
  return out;
}

/* ------------------------------------------------------------------ *
 * 3) 确定性 HTML 渲染器（自有 CSS + 内联 SVG，无外链资源）
 * ------------------------------------------------------------------ */

const BASE_CSS = `
*{box-sizing:border-box}
html,body{margin:0;padding:0}
body{width:1440px;min-height:900px;background:#f5f7fa;color:#111827;font-family:"PingFang SC","Microsoft YaHei","Noto Sans SC","Segoe UI",Arial,sans-serif;-webkit-font-smoothing:antialiased;font-size:14px;line-height:1.5}
.page{width:1440px;min-height:900px;display:flex;flex-direction:column;background:#f5f7fa;padding:24px;gap:16px}
.btn{height:36px;padding:0 16px;border-radius:6px;font-size:14px;display:inline-flex;align-items:center;justify-content:center;white-space:nowrap;flex:none}
.btn-primary{background:#2563eb;color:#fff;border:1px solid #2563eb}
.btn-default{background:#fff;color:#374151;border:1px solid #d1d5db}
.card{background:#fff;border:1px solid #e5e7eb;border-radius:12px;padding:16px;display:flex;flex-direction:column;gap:12px}
.card-title{font-size:15px;font-weight:600;color:#111827;line-height:22px}
.card-desc{font-size:12px;color:#6b7280}
.field{display:flex;flex-direction:column;gap:6px;min-width:0}
.label{font-size:12px;color:#4b5563}
.control{height:36px;border:1px solid #d1d5db;border-radius:6px;padding:0 10px;display:flex;align-items:center;background:#fff;color:#9ca3af;font-size:13px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;min-width:0}
.control.has-value{color:#374151}
.control.is-disabled{background:#f3f4f6;color:#374151}
.control.ta{height:auto;min-height:72px;padding:8px 10px;align-items:flex-start;white-space:pre-wrap}
.control .arrow{margin-left:auto;color:#9ca3af;font-size:11px;padding-left:8px}
`;

function textStyle(node) {
  const st = node.style || {};
  const o = {
    'font-size': `${st.fontSize ?? 14}px`,
    color: st.color ?? '#374151'
  };
  if (st.fontWeight != null) o['font-weight'] = String(st.fontWeight);
  if (st.textAlign) o['text-align'] = st.textAlign;
  if (st.fontStyle) o['font-style'] = st.fontStyle;
  if (st.lineHeight != null) o['line-height'] = String(st.lineHeight);
  if (st.textDecoration) o['text-decoration'] = st.textDecoration;
  if (st.letterSpacing != null) o['letter-spacing'] = `${st.letterSpacing}px`;
  if (st.backgroundColor) o['background-color'] = st.backgroundColor;
  return o;
}

function baseStyle(node, { includeGrow = true } = {}) {
  const o = {};
  if (node.width != null) o.width = `${node.width}px`;
  if (includeGrow && node.grow) o.flex = '1 1 0';
  if (node.opacity != null && node.opacity < 1) o.opacity = String(node.opacity);
  if (typeof node.radius === 'number' && node.type !== 'avatar') o['border-radius'] = `${node.radius}px`;
  return o;
}

function strokeStyle(o, node, fallback = '#e5e7eb', width = 1) {
  if (node.stroke && node.stroke.color) o.border = `${node.stroke.width ?? width}px solid ${node.stroke.color}`;
  else if (fallback) o.border = `${width}px solid ${fallback}`;
}

function fieldCtlText(p) {
  if (p.value != null && String(p.value) !== '') return String(p.value);
  return p.placeholder != null ? String(p.placeholder) : '';
}

function renderLeaf(node) {
  const p = node.props || {};
  switch (node.type) {
    case 'text': {
      const o = { ...baseStyle(node), ...textStyle(node) };
      if (node.height != null) o['min-height'] = `${node.height}px`;
      return `<div style="${css(o)}">${esc(node.text ?? p.text ?? '')}</div>`;
    }
    case 'button': {
      const tone = p.tone === 'default' ? 'btn-default' : 'btn-primary';
      const o = baseStyle(node);
      return `<div class="btn ${tone}" style="${css(o)}">${esc(node.text ?? p.text ?? '')}</div>`;
    }
    case 'input':
    case 'select':
    case 'date': {
      const o = { ...baseStyle(node) };
      const hasValue = p.value != null && String(p.value) !== '';
      const disabled = p.disabled ? ' is-disabled' : '';
      const text = fieldCtlText(p);
      const arrow = node.type === 'select' || node.type === 'date' ? '<span class="arrow">▾</span>' : '';
      const label = p.label ? `<div class="label">${esc(p.label)}</div>` : '';
      return `<div class="field" style="${css(o)}">${label}<div class="control${hasValue ? ' has-value' : ''}${disabled}">${esc(text)}${arrow}</div></div>`;
    }
    case 'textarea': {
      const o = { ...baseStyle(node) };
      const hasValue = p.value != null && String(p.value) !== '';
      const disabled = p.disabled ? ' is-disabled' : '';
      const minH = node.height ?? 72;
      const label = p.label ? `<div class="label">${esc(p.label)}</div>` : '';
      return `<div class="field" style="${css(o)}">${label}<div class="control ta${hasValue ? ' has-value' : ''}${disabled}" style="min-height:${minH}px">${esc(fieldCtlText(p))}</div></div>`;
    }
    case 'switch': {
      const checked = p.checked !== false;
      const label = p.label ?? node.name ?? '';
      const o = { ...baseStyle(node), display: 'flex', 'align-items': 'center', 'justify-content': 'space-between', gap: '12px', 'min-height': '36px' };
      const pill = `<div style="width:40px;height:22px;border-radius:11px;background:${checked ? '#2563eb' : '#d1d5db'};position:relative;flex:none"><div style="width:18px;height:18px;border-radius:9px;background:#fff;position:absolute;top:2px;left:${checked ? '20px' : '2px'}"></div></div>`;
      return `<div style="${css(o)}"><div style="font-size:14px;color:#374151">${esc(label)}</div>${pill}</div>`;
    }
    case 'checkbox': {
      const opts = Array.isArray(p.options) && p.options.length ? p.options : [p.text ?? ''];
      const checked = Array.isArray(p.checked) ? p.checked : [];
      const items = opts
        .map((opt, i) => {
          const on = checked[i] === true || checked[i] === 1;
          const box = `<span style="width:16px;height:16px;border-radius:3px;border:1px solid ${on ? '#2563eb' : '#d1d5db'};background:${on ? '#2563eb' : '#fff'};color:#fff;font-size:11px;line-height:14px;text-align:center;flex:none">${on ? '✓' : ''}</span>`;
          return `<span style="display:inline-flex;align-items:center;gap:8px;font-size:14px;color:#374151">${box}${esc(opt)}</span>`;
        })
        .join('');
      const o = { ...baseStyle(node), display: 'flex', 'align-items': 'center', gap: p.gap != null ? `${p.gap}px` : '8px' };
      return `<div style="${css(o)}">${items}</div>`;
    }
    case 'image': {
      const w = node.width ?? 160;
      const h = node.height ?? 96;
      const o = {
        width: `${w}px`,
        height: `${h}px`,
        flex: 'none',
        'border-radius': typeof node.radius === 'number' ? `${node.radius}px` : '8px',
        border: '1px dashed #c3ccd9',
        background: 'linear-gradient(135deg,#eef2f7 25%,#e3e9f1 25%,#e3e9f1 50%,#eef2f7 50%,#eef2f7 75%,#e3e9f1 75%)',
        'background-size': '16px 16px',
        display: 'flex',
        'align-items': 'center',
        'justify-content': 'center',
        color: '#6b7280',
        'font-size': '12px',
        'text-align': 'center',
        padding: '4px'
      };
      if (node.grow) o.flex = '1 1 0';
      return `<div style="${css(o)}" data-placeholder="image">${esc(p.alt ?? '图片占位')}</div>`;
    }
    case 'table':
      return renderTable(node);
    case 'chart':
      return renderChartLeaf(node);
    case 'tree':
      return renderTree(node);
    case 'tag': {
      const o = {
        ...baseStyle(node),
        display: 'inline-flex',
        'align-items': 'center',
        height: '24px',
        padding: '0 10px',
        'border-radius': '999px',
        background: '#eff6ff',
        color: '#2563eb',
        'font-size': '12px',
        'white-space': 'nowrap',
        'align-self': 'center'
      };
      return `<div style="${css(o)}">${esc(node.text ?? p.text ?? '')}</div>`;
    }
    case 'avatar': {
      const w = node.width ?? 32;
      const h = node.height ?? 32;
      const radius = typeof node.radius === 'number' ? node.radius : Math.round(Math.min(w, h) / 2);
      const o = {
        width: `${w}px`,
        height: `${h}px`,
        'border-radius': `${radius}px`,
        background: '#dbeafe',
        color: '#2563eb',
        'font-weight': '600',
        display: 'flex',
        'align-items': 'center',
        'justify-content': 'center',
        'font-size': `${Math.max(11, Math.round(w * 0.4))}px`,
        flex: 'none'
      };
      return `<div style="${css(o)}">${esc(p.text ?? node.text ?? '')}</div>`;
    }
    case 'steps':
      return renderSteps(node);
    case 'timeline':
      return renderTimeline(node);
    case 'widget':
      if (node.component === 'biz-calendar') return renderCalendarWidget(node);
      return `<div class="card" style="${css({ ...baseStyle(node), 'min-height': node.height ? `${node.height}px` : undefined })}">${esc(`widget:${node.component ?? ''}`)}</div>`;
    default:
      return `<div style="${css(baseStyle(node))}">${esc(node.text ?? '')}</div>`;
  }
}

function renderTable(node) {
  const cells = node.cells || [];
  const header = node.props?.header !== false;
  const widths = node.props?.colWidths;
  const nCols = Math.max(1, ...cells.map(r => (Array.isArray(r) ? r.length : 0)));
  const cols = Array.isArray(widths) && widths.length === nCols ? widths : Array.from({ length: nCols }, () => 1 / nCols);
  const colgroup = `<colgroup>${cols.map(w => `<col style="width:${(w * 100).toFixed(2)}%">`).join('')}</colgroup>`;
  const rows = cells
    .map((row, ri) => {
      const isHead = header && ri === 0;
      const tds = (Array.isArray(row) ? row : [])
        .map(
          c =>
            `<td style="padding:10px 12px;border-bottom:1px solid #f0f2f5;font-size:13px;color:${isHead ? '#374151' : '#4b5563'};font-weight:${isHead ? 600 : 400};text-align:left;overflow:hidden;text-overflow:ellipsis;white-space:nowrap">${esc(c)}</td>`
        )
        .join('');
      return `<tr style="${isHead ? 'background:#f9fafb' : ''}">${tds}</tr>`;
    })
    .join('');
  const wrap = {
    ...baseStyle(node),
    width: node.width != null ? `${node.width}px` : '100%',
    border: '1px solid #e5e7eb',
    'border-radius': '8px',
    overflow: 'hidden',
    background: '#fff'
  };
  if (node.height != null) wrap['min-height'] = `${node.height}px`;
  return `<div style="${css(wrap)}"><table style="width:100%;border-collapse:collapse;table-layout:fixed">${colgroup}<tbody>${rows}</tbody></table></div>`;
}

function renderTree(node) {
  const data = node.props?.treeData || [];
  const expanded = new Set(node.props?.expanded || []);
  const rows = data
    .map((it, i) => {
      const sel = i === 0;
      const caret = expanded.has(i) ? '▾' : '▸';
      return `<div style="display:flex;align-items:center;gap:6px;height:34px;padding:0 10px;border-radius:6px;background:${sel ? '#eff6ff' : 'transparent'};color:${sel ? '#2563eb' : '#374151'};font-size:13px"><span style="font-size:11px;color:${sel ? '#2563eb' : '#9ca3af'}">${caret}</span><span>${esc(it?.label ?? '')}</span></div>`;
    })
    .join('');
  const o = { ...baseStyle(node), display: 'flex', 'flex-direction': 'column', gap: '4px' };
  if (node.height != null) o['min-height'] = `${node.height}px`;
  return `<div style="${css(o)}">${rows}</div>`;
}

function renderSteps(node) {
  const items = node.props?.items || [];
  const current = Number.isFinite(node.props?.current) ? node.props.current : 0;
  const parts = [];
  items.forEach((it, i) => {
    const label = typeof it === 'string' ? it : it?.label ?? it?.title ?? '';
    const done = i < current;
    const active = i === current;
    const circle = done
      ? 'background:#2563eb;color:#fff;border:1px solid #2563eb'
      : active
        ? 'background:#fff;color:#2563eb;border:2px solid #2563eb'
        : 'background:#f3f4f6;color:#6b7280;border:1px solid #d1d5db';
    parts.push(
      `<div style="display:flex;align-items:center;gap:8px;flex:none"><div style="width:28px;height:28px;border-radius:14px;display:flex;align-items:center;justify-content:center;font-size:13px;font-weight:600;${circle}">${done ? '✓' : i + 1}</div><div style="font-size:13px;font-weight:${active ? 600 : 400};color:${active ? '#111827' : done ? '#374151' : '#6b7280'};white-space:nowrap">${esc(label)}</div></div>`
    );
    if (i < items.length - 1) {
      parts.push(`<div style="flex:0 1 auto;width:96px;height:2px;background:${i < current ? '#2563eb' : '#e5e7eb'}"></div>`);
    }
  });
  return `<div style="display:flex;align-items:center;gap:6px;width:100%;padding:6px 8px">${parts.join('')}</div>`;
}

function renderTimeline(node) {
  const items = node.props?.items || [];
  const rows = items
    .map(
      (it, i) =>
        `<div style="display:flex;gap:12px;align-items:stretch;min-height:34px"><div style="font-size:12px;color:#6b7280;width:48px;flex:none;padding-top:2px">${esc(it?.time ?? '')}</div><div style="display:flex;flex-direction:column;align-items:center;width:10px;flex:none"><div style="width:8px;height:8px;border-radius:4px;background:#2563eb;margin-top:5px"></div>${i < items.length - 1 ? '<div style="flex:1;width:1px;background:#e5e7eb;margin:2px 0"></div>' : ''}</div><div style="font-size:13px;color:#111827;padding-bottom:10px">${esc(it?.title ?? '')}</div></div>`
    )
    .join('');
  const o = { ...baseStyle(node), display: 'flex', 'flex-direction': 'column' };
  if (node.height != null) o['min-height'] = `${node.height}px`;
  return `<div style="${css(o)}">${rows}</div>`;
}

function renderCalendarWidget(node) {
  const o = { ...baseStyle(node), display: 'flex', 'flex-direction': 'column', gap: '8px' };
  if (node.height != null) o['min-height'] = `${node.height}px`;
  const weekdays = ['日', '一', '二', '三', '四', '五', '六'];
  const firstDay = new Date(2026, 11, 1).getDay(); // 2026-12-01 -> 2 (Tuesday)
  const daysInMonth = 31;
  const cells = [];
  for (let i = 0; i < firstDay; i++) cells.push(null);
  for (let d = 1; d <= daysInMonth; d++) cells.push(d);
  while (cells.length % 7 !== 0) cells.push(null);
  const eventDays = new Set([8, 15, 22, 28]);
  const today = 27;
  const head = `<div style="display:flex;align-items:center;justify-content:space-between"><div style="font-size:15px;font-weight:600;color:#111827">2026 年 12 月</div><div style="display:flex;gap:10px;color:#6b7280;font-size:14px"><span>‹</span><span>›</span></div></div>`;
  const wd = `<div style="display:grid;grid-template-columns:repeat(7,1fr);gap:4px">${weekdays
    .map(w => `<div style="text-align:center;font-size:12px;color:#6b7280;padding:4px 0">${w}</div>`)
    .join('')}</div>`;
  const body = `<div style="display:grid;grid-template-columns:repeat(7,minmax(0,1fr));gap:4px;flex:1">${cells
    .map(d => {
      if (!d) return '<div style="border:1px solid #f1f3f5;border-radius:6px;min-height:54px;background:#fafbfc"></div>';
      const isToday = d === today;
      const hasEvt = eventDays.has(d);
      return `<div style="border:${isToday ? '1.5px solid #2563eb' : '1px solid #eef0f3'};border-radius:6px;min-height:54px;padding:4px 6px;background:${isToday ? '#eff6ff' : '#fff'};display:flex;flex-direction:column;gap:3px"><div style="font-size:12px;font-weight:${isToday ? 600 : 400};color:${isToday ? '#2563eb' : '#374151'}">${d}</div>${
        hasEvt ? '<div style="font-size:10px;color:#fff;background:#3b82f6;border-radius:3px;padding:1px 4px;white-space:nowrap;overflow:hidden">会议预约</div>' : ''
      }</div>`;
    })
    .join('')}</div>`;
  return `<div style="${css(o)}" data-widget="biz-calendar">${head}${wd}${body}</div>`;
}

/* ---------------------------- SVG 图表 ---------------------------- */

function niceMax(v) {
  if (!(v > 0)) return 10;
  const exp = Math.pow(10, Math.floor(Math.log10(v)));
  const f = v / exp;
  const nf = f <= 1 ? 1 : f <= 2 ? 2 : f <= 5 ? 5 : 10;
  return nf * exp;
}

function svgGrid(parts, { w, h, padL, padR, padT, padB, max }) {
  const plotW = w - padL - padR;
  const plotH = h - padT - padB;
  for (let g = 0; g <= 4; g++) {
    const yy = padT + (plotH * g) / 4;
    parts.push(`<line x1="${padL}" y1="${yy.toFixed(1)}" x2="${padL + plotW}" y2="${yy.toFixed(1)}" stroke="#eef0f3" stroke-width="1"/>`);
    parts.push(
      `<text x="${padL - 8}" y="${(yy + 4).toFixed(1)}" font-size="10" fill="#9ca3af" text-anchor="end">${Math.round((max * (4 - g)) / 4)}</text>`
    );
  }
  return { plotW, plotH };
}

function svgLegend(parts, series, w, { padR = 18, y = 12, maxItems = 4 } = {}) {
  let rx = w - padR;
  const list = series.slice(0, maxItems);
  for (let i = list.length - 1; i >= 0; i--) {
    const s = list[i];
    const color = s.color || PALETTE[i % PALETTE.length];
    const label = s.name || `系列${i + 1}`;
    const tw = label.length * 12 + 24;
    rx -= tw;
    parts.push(`<rect x="${rx}" y="${y - 8}" width="10" height="10" rx="2" fill="${color}"/>`);
    parts.push(`<text x="${rx + 14}" y="${y + 1}" font-size="11" fill="#6b7280">${escXml(label)}</text>`);
  }
}

function svgTitle(parts, title) {
  if (title) parts.push(`<text x="12" y="20" font-size="12" font-weight="600" fill="#374151">${escXml(title)}</text>`);
}

function svgLine({ w = 560, h = 240, categories, series, area = false, title = '' }) {
  const padL = 44;
  const padR = 18;
  const padT = title ? 34 : 18;
  const padB = 30;
  const max = niceMax(Math.max(...series.flatMap(s => s.values), 1) * 1.15);
  const parts = [];
  const { plotW, plotH } = svgGrid(parts, { w, h, padL, padR, padT, padB, max });
  const x = i => padL + (categories.length <= 1 ? plotW / 2 : (plotW * i) / (categories.length - 1));
  const y = v => padT + plotH - (v / max) * plotH;
  categories.forEach((c, i) =>
    parts.push(`<text x="${x(i).toFixed(1)}" y="${h - 10}" font-size="10" fill="#9ca3af" text-anchor="middle">${escXml(c)}</text>`)
  );
  series.forEach((s, si) => {
    const color = s.color || PALETTE[si % PALETTE.length];
    const pts = s.values.map((v, i) => `${x(i).toFixed(1)},${y(v).toFixed(1)}`);
    if (area && si === 0) {
      parts.push(
        `<polygon points="${padL},${padT + plotH} ${pts.join(' ')} ${w - padR},${padT + plotH}" fill="${color}" fill-opacity="0.14" stroke="none"/>`
      );
    }
    parts.push(`<polyline points="${pts.join(' ')}" fill="none" stroke="${color}" stroke-width="2.4" stroke-linejoin="round" stroke-linecap="round"/>`);
    s.values.forEach((v, i) =>
      parts.push(`<circle cx="${x(i).toFixed(1)}" cy="${y(v).toFixed(1)}" r="3" fill="#fff" stroke="${color}" stroke-width="2"/>`)
    );
  });
  if (series.length > 1) svgLegend(parts, series, w, { padR });
  svgTitle(parts, title);
  return `<svg viewBox="0 0 ${w} ${h}" width="100%" height="100%" preserveAspectRatio="xMidYMid meet" xmlns="http://www.w3.org/2000/svg" role="img">${parts.join('')}</svg>`;
}

function svgBar({ w = 560, h = 240, categories, series, title = '' }) {
  const padL = 44;
  const padR = 18;
  const padT = title ? 40 : 18;
  const padB = 30;
  const max = niceMax(Math.max(...series.flatMap(s => s.values), 1) * 1.15);
  const parts = [];
  const { plotW, plotH } = svgGrid(parts, { w, h, padL, padR, padT, padB, max });
  const groupW = plotW / categories.length;
  const innerW = groupW * 0.62;
  const barW = innerW / series.length;
  categories.forEach((c, ci) => {
    series.forEach((s, si) => {
      const v = s.values[ci] ?? 0;
      const bh = (v / max) * plotH;
      const bx = padL + groupW * ci + (groupW - innerW) / 2 + barW * si;
      const by = padT + plotH - bh;
      const color = s.color || PALETTE[si % PALETTE.length];
      const bw = Math.max(barW - 4, 2);
      parts.push(
        `<rect x="${bx.toFixed(1)}" y="${by.toFixed(1)}" width="${bw.toFixed(1)}" height="${Math.max(bh, 0).toFixed(1)}" rx="3" fill="${color}"/>`
      );
    });
    const cx = padL + groupW * ci + groupW / 2;
    parts.push(`<text x="${cx.toFixed(1)}" y="${h - 10}" font-size="10" fill="#9ca3af" text-anchor="middle">${escXml(c)}</text>`);
  });
  if (series.length > 1) svgLegend(parts, series, w, { padR });
  svgTitle(parts, title);
  return `<svg viewBox="0 0 ${w} ${h}" width="100%" height="100%" preserveAspectRatio="xMidYMid meet" xmlns="http://www.w3.org/2000/svg" role="img">${parts.join('')}</svg>`;
}

function svgPie({ w = 560, h = 240, items, title = '', donut = false }) {
  const parts = [];
  const cx = w * 0.32;
  const cy = h / 2 + (title ? 10 : 0);
  const r = Math.min(h / 2 - (title ? 34 : 20), w * 0.22);
  const total = items.reduce((a, b) => a + b.value, 0) || 1;
  let angle = -Math.PI / 2;
  const polar = (a, rad) => [cx + Math.cos(a) * rad, cy + Math.sin(a) * rad];
  items.forEach((it, i) => {
    const frac = it.value / total;
    const a2 = angle + frac * Math.PI * 2;
    const color = it.color || PALETTE[i % PALETTE.length];
    if (frac >= 0.999) {
      parts.push(`<circle cx="${cx.toFixed(1)}" cy="${cy.toFixed(1)}" r="${r.toFixed(1)}" fill="${color}"/>`);
    } else {
      const [x1, y1] = polar(angle, r);
      const [x2, y2] = polar(a2, r);
      const large = frac > 0.5 ? 1 : 0;
      parts.push(
        `<path d="M ${cx.toFixed(1)} ${cy.toFixed(1)} L ${x1.toFixed(1)} ${y1.toFixed(1)} A ${r.toFixed(1)} ${r.toFixed(1)} 0 ${large} 1 ${x2.toFixed(1)} ${y2.toFixed(1)} Z" fill="${color}" stroke="#fff" stroke-width="2"/>`
      );
    }
    angle = a2;
  });
  if (donut) {
    // 环形图：中心留白圆，避免额外文本进入期望文本清单
    parts.push(`<circle cx="${cx.toFixed(1)}" cy="${cy.toFixed(1)}" r="${(r * 0.55).toFixed(1)}" fill="#fff"/>`);
  }
  const lx = cx + r + 34;
  const rowH = 24;
  const startY = cy - (items.length * rowH) / 2 + 14;
  items.forEach((it, i) => {
    const yy = startY + i * rowH;
    const color = it.color || PALETTE[i % PALETTE.length];
    const pct = ((it.value / total) * 100).toFixed(1);
    parts.push(`<rect x="${lx.toFixed(1)}" y="${(yy - 10).toFixed(1)}" width="10" height="10" rx="2" fill="${color}"/>`);
    parts.push(`<text x="${(lx + 16).toFixed(1)}" y="${yy.toFixed(1)}" font-size="11" fill="#4b5563">${escXml(it.name)}</text>`);
    parts.push(`<text x="${(w - 18).toFixed(1)}" y="${yy.toFixed(1)}" font-size="11" fill="#6b7280" text-anchor="end">${pct}%</text>`);
  });
  svgTitle(parts, title);
  return `<svg viewBox="0 0 ${w} ${h}" width="100%" height="100%" preserveAspectRatio="xMidYMid meet" xmlns="http://www.w3.org/2000/svg" role="img">${parts.join('')}</svg>`;
}

function svgRadar({ w = 560, h = 280, axes, series, title = '' }) {
  const parts = [];
  const cx = w * 0.36;
  const cy = h / 2 + (title ? 10 : 0);
  const r = Math.min(h / 2 - 44, w * 0.24);
  const n = axes.length;
  const point = (i, frac) => {
    const a = -Math.PI / 2 + (Math.PI * 2 * i) / n;
    return [cx + Math.cos(a) * r * frac, cy + Math.sin(a) * r * frac];
  };
  [0.25, 0.5, 0.75, 1].forEach(lvl => {
    const pts = axes.map((_, i) => point(i, lvl).map(v => v.toFixed(1)).join(',')).join(' ');
    parts.push(`<polygon points="${pts}" fill="none" stroke="#e5e7eb" stroke-width="1"/>`);
  });
  axes.forEach((ax, i) => {
    const [px, py] = point(i, 1);
    parts.push(`<line x1="${cx.toFixed(1)}" y1="${cy.toFixed(1)}" x2="${px.toFixed(1)}" y2="${py.toFixed(1)}" stroke="#e5e7eb" stroke-width="1"/>`);
    const [lx, ly] = point(i, 1.16);
    const anchor = Math.abs(lx - cx) < 6 ? 'middle' : lx > cx ? 'start' : 'end';
    parts.push(`<text x="${lx.toFixed(1)}" y="${(ly + 4).toFixed(1)}" font-size="11" fill="#6b7280" text-anchor="${anchor}">${escXml(ax)}</text>`);
  });
  series.forEach((s, si) => {
    const color = s.color || PALETTE[si % PALETTE.length];
    const pts = s.values.map((v, i) => point(i, Math.max(0, Math.min(100, v)) / 100).map(x => x.toFixed(1)).join(',')).join(' ');
    parts.push(`<polygon points="${pts}" fill="${color}" fill-opacity="0.16" stroke="${color}" stroke-width="2"/>`);
    s.values.forEach((v, i) => {
      const [px, py] = point(i, Math.max(0, Math.min(100, v)) / 100);
      parts.push(`<circle cx="${px.toFixed(1)}" cy="${py.toFixed(1)}" r="2.8" fill="${color}"/>`);
    });
  });
  svgLegend(parts, series, w, { padR: 18 });
  svgTitle(parts, title);
  return `<svg viewBox="0 0 ${w} ${h}" width="100%" height="100%" preserveAspectRatio="xMidYMid meet" xmlns="http://www.w3.org/2000/svg" role="img">${parts.join('')}</svg>`;
}

function svgGauge({ w = 560, h = 260, value = 76.5, label = '完成率', title = '' }) {
  const parts = [];
  const cx = w / 2;
  const cy = h * 0.66;
  const r = Math.min(h * 0.46, w * 0.28);
  const arcPath = (from, to) => {
    const x1 = cx + Math.cos(from) * r;
    const y1 = cy + Math.sin(from) * r;
    const x2 = cx + Math.cos(to) * r;
    const y2 = cy + Math.sin(to) * r;
    const large = to - from > Math.PI ? 1 : 0;
    return `M ${x1.toFixed(1)} ${y1.toFixed(1)} A ${r.toFixed(1)} ${r.toFixed(1)} 0 ${large} 1 ${x2.toFixed(1)} ${y2.toFixed(1)}`;
  };
  parts.push(`<path d="${arcPath(Math.PI, Math.PI * 2)}" fill="none" stroke="#e5e7eb" stroke-width="18" stroke-linecap="round"/>`);
  const frac = Math.max(0, Math.min(100, value)) / 100;
  if (frac > 0.005) {
    parts.push(`<path d="${arcPath(Math.PI, Math.PI + Math.PI * frac)}" fill="none" stroke="#2563eb" stroke-width="18" stroke-linecap="round"/>`);
  }
  parts.push(
    `<text x="${cx.toFixed(1)}" y="${(cy - 10).toFixed(1)}" font-size="34" font-weight="700" fill="#111827" text-anchor="middle">${value}%</text>`
  );
  parts.push(`<text x="${cx.toFixed(1)}" y="${(cy + 22).toFixed(1)}" font-size="14" fill="#6b7280" text-anchor="middle">${escXml(label)}</text>`);
  svgTitle(parts, title);
  return `<svg viewBox="0 0 ${w} ${h}" width="100%" height="100%" preserveAspectRatio="xMidYMid meet" xmlns="http://www.w3.org/2000/svg" role="img">${parts.join('')}</svg>`;
}

function renderChartLeaf(node) {
  const chartType = node.props?.chartType || 'line';
  const title = node.props?.title || '';
  const h = node.height ?? 240;
  const w = 560;
  let svg;
  if (chartType === 'bar') {
    svg = svgBar({
      w,
      h,
      title,
      categories: ['研发中心', '产品部', '财务部', '人力资源部', '行政部', '市场部'],
      series: [
        { name: '应出勤', values: [22, 22, 22, 22, 22, 22], color: PALETTE[0] },
        { name: '实出勤', values: [21, 20, 22, 21, 22, 19], color: PALETTE[1] }
      ]
    });
  } else if (chartType === 'pie') {
    svg = svgPie({
      w,
      h,
      title,
      items: [
        { name: '办公用品', value: 38 },
        { name: '电子设备', value: 26 },
        { name: '耗材', value: 18 },
        { name: '服务', value: 12 },
        { name: '其他', value: 6 }
      ]
    });
  } else if (chartType === 'area') {
    svg = svgLine({
      w,
      h,
      title,
      area: true,
      categories: ['1月', '2月', '3月', '4月', '5月', '6月'],
      series: [{ name: '销售额', values: [82, 96, 88, 112, 104, 126], color: PALETTE[0] }]
    });
  } else {
    svg = svgLine({
      w,
      h,
      title,
      categories: ['1月', '2月', '3月', '4月', '5月', '6月'],
      series: [{ name: '销售额', values: [82, 96, 88, 112, 104, 126], color: PALETTE[0] }]
    });
  }
  const o = { width: '100%', height: `${h}px`, display: 'flex', 'align-items': 'stretch' };
  if (node.grow) o.flex = '1 1 0';
  return `<div style="${css(o)}" data-chart-type="${esc(chartType)}">${svg}</div>`;
}

/* ---------------------------- DSL 节点渲染 ---------------------------- */

function renderNode(node, ctx = {}) {
  if (!node || typeof node !== 'object' || node.visible === false) return '';
  const type = node.type;

  if (type === 'page') {
    const o = {
      ...baseStyle(node, { includeGrow: false }),
      width: `${node.width ?? 1440}px`,
      'min-height': `${node.height ?? 900}px`,
      padding: padCss(node.padding ?? 24),
      gap: node.gap != null ? `${node.gap}px` : '16px',
      'flex-direction': 'column',
      'align-items': 'stretch',
      background: node.background ?? '#f5f7fa'
    };
    const kids = (node.children || []).map(c => renderNode(c)).join('');
    return `<div class="page" style="${css(o)}">${kids}</div>`;
  }

  if (type === 'stack') {
    const o = {
      ...baseStyle(node),
      display: 'flex',
      'flex-direction': 'column',
      gap: node.gap != null ? `${node.gap}px` : undefined,
      padding: padCss(node.padding),
      'align-items': ALIGN[node.cross ?? 'stretch'] ?? 'stretch',
      'justify-content': ALIGN[node.primary ?? 'start'] ?? 'flex-start'
    };
    if (node.background) o.background = node.background;
    strokeStyle(o, node, null);
    if (node.height != null) o['min-height'] = `${node.height}px`;
    const kids = (node.children || []).map(c => renderNode(c)).join('');
    return `<div style="${css(o)}">${kids}</div>`;
  }

  if (type === 'row') {
    const o = {
      ...baseStyle(node),
      display: 'flex',
      'flex-direction': 'row',
      gap: node.gap != null ? `${node.gap}px` : undefined,
      padding: padCss(node.padding),
      'align-items': ALIGN[node.cross ?? 'center'] ?? 'center',
      'justify-content': ALIGN[node.primary ?? 'start'] ?? 'flex-start',
      'flex-wrap': 'nowrap'
    };
    if (node.background) o.background = node.background;
    strokeStyle(o, node, null);
    if (node.height != null) o.height = `${node.height}px`;
    const kids = (node.children || []).map(c => renderNode(c)).join('');
    return `<div style="${css(o)}">${kids}</div>`;
  }

  if (type === 'grid') {
    const cols = Math.max(1, node.columns ?? 2);
    const o = {
      ...baseStyle(node),
      display: 'grid',
      'grid-template-columns': `repeat(${cols}, minmax(0, 1fr))`,
      gap: node.gap != null ? `${node.gap}px` : '12px',
      'align-items': 'start'
    };
    if (o.width == null) o.width = '100%';
    const kids = (node.children || []).map(c => renderNode(c)).join('');
    return `<div style="${css(o)}">${kids}</div>`;
  }

  if (type === 'split') {
    const gap = node.gap ?? 16;
    const ratio = Math.min(0.95, Math.max(0.05, node.ratio ?? 0.65));
    const kids = node.children || [];
    const left = kids[0] ? renderNode(kids[0]) : '';
    const right = kids[1] ? renderNode(kids[1]) : '';
    const leftFlex = `flex:0 0 calc(${(ratio * 100).toFixed(2)}% - ${(gap * (1 - ratio)).toFixed(1)}px)`;
    const o = { ...baseStyle(node), display: 'flex', gap: `${gap}px`, 'align-items': 'stretch', width: node.width != null ? `${node.width}px` : '100%' };
    return `<div style="${css(o)}"><div style="${leftFlex};min-width:0;display:flex;flex-direction:column">${left}</div><div style="flex:1 1 0;min-width:0;display:flex;flex-direction:column">${right}</div></div>`;
  }

  if (type === 'card') {
    const titleHtml =
      node.title || node.desc
        ? `<div style="display:flex;flex-direction:column;gap:4px">${node.title ? `<div class="card-title">${esc(node.title)}</div>` : ''}${node.desc ? `<div class="card-desc">${esc(node.desc)}</div>` : ''}</div>`
        : '';
    const o = {
      ...baseStyle(node),
      gap: node.gap != null ? `${node.gap}px` : '12px',
      padding: padCss(node.padding ?? 16),
      'border-radius': typeof node.radius === 'number' ? `${node.radius}px` : '12px'
    };
    if (node.height != null) o['min-height'] = `${node.height}px`;
    const kids = (node.children || []).map(c => renderNode(c)).join('');
    return `<div class="card" style="${css(o)}">${titleHtml}${kids}</div>`;
  }

  if (type === 'tabs') {
    const items = node.items || [];
    const active = node.active ?? 0;
    const bar = items
      .map((it, i) => {
        const label = typeof it === 'string' ? it : it?.text ?? it?.label ?? '';
        const on = i === active;
        return `<div style="padding:8px 2px;font-size:14px;font-weight:${on ? 600 : 400};color:${on ? '#2563eb' : '#4b5563'};border-bottom:2px solid ${on ? '#2563eb' : 'transparent'};margin-bottom:-1px">${esc(label)}</div>`;
      })
      .join('');
    const kids = (node.children || []).map(c => renderNode(c)).join('');
    const o = {
      ...baseStyle(node),
      background: '#fff',
      border: '1px solid #e5e7eb',
      'border-radius': '12px',
      padding: padCss(node.padding ?? 12),
      gap: node.gap != null ? `${node.gap}px` : '12px',
      display: 'flex',
      'flex-direction': 'column'
    };
    return `<div style="${css(o)}"><div style="display:flex;gap:20px;border-bottom:1px solid #e5e7eb">${bar}</div><div style="display:flex;flex-direction:column;gap:12px">${kids}</div></div>`;
  }

  // 叶子
  const leaf = renderLeaf(node);
  // 容器型叶子渲染器不处理 children 的兜底
  if (Array.isArray(node.children) && node.children.length && !['text', 'button', 'table', 'chart', 'image', 'steps', 'timeline', 'tree', 'tag', 'avatar'].includes(type)) {
    return `${leaf}${node.children.map(c => renderNode(c)).join('')}`;
  }
  return leaf;
}

function htmlDoc(title, bodyHtml) {
  return `<!DOCTYPE html><html lang="zh-CN"><head><meta charset="utf-8"><title>${esc(title)}</title><style>${BASE_CSS}</style></head><body>${bodyHtml}</body></html>`;
}

/* ------------------------------------------------------------------ *
 * 4) 图表参考页（自有、确定性、内联 SVG）
 * ------------------------------------------------------------------ */

function headerHtml(title, subtitle, action) {
  return `<div style="display:flex;align-items:center;gap:12px"><div style="flex:1 1 0;display:flex;flex-direction:column;gap:4px"><div style="font-size:20px;font-weight:600;color:#111827">${esc(title)}</div><div style="font-size:12px;color:#6b7280">${esc(subtitle)}</div></div>${action ? `<div class="btn btn-primary">${esc(action)}</div>` : ''}</div>`;
}

function statsHtml(items) {
  return `<div style="display:flex;gap:12px">${items
    .map(
      it =>
        `<div class="card" style="flex:1 1 0;gap:8px"><div class="card-title">${esc(it.label)}</div><div style="font-size:24px;font-weight:600;color:#111827">${esc(it.value)}</div><div style="font-size:12px;color:#6b7280">${esc(it.label)}</div></div>`
    )
    .join('')}</div>`;
}

function chartCard(title, svg, height = 300) {
  return `<div class="card"><div class="card-title">${esc(title)}</div><div style="width:100%;height:${height}px">${svg}</div></div>`;
}

function buildChartSamples() {
  const samples = [];

  // 1) 折线 + 面积图
  {
    const months = ['1月', '2月', '3月', '4月', '5月', '6月', '7月', '8月', '9月', '10月', '11月', '12月'];
    const sales = [82, 96, 88, 112, 104, 126, 118, 132, 124, 141, 136, 152];
    const target = [90, 95, 100, 105, 110, 115, 120, 125, 130, 135, 140, 145];
    const areaSvg = svgLine({
      w: 600,
      h: 320,
      title: '月度销售额（面积图）',
      area: true,
      categories: months,
      series: [{ name: '销售额', values: sales, color: PALETTE[0] }]
    });
    const lineSvg = svgLine({
      w: 600,
      h: 320,
      title: '销售额与目标额（折线图）',
      categories: months,
      series: [
        { name: '销售额', values: sales, color: PALETTE[0] },
        { name: '目标额', values: target, color: PALETTE[2] }
      ]
    });
    const body = `<div class="page">
      ${headerHtml('销售趋势分析', '2026 年度 · 月度销售额与目标额对比', '导出数据')}
      ${statsHtml([
        { label: '年度销售额', value: '¥1,268 万' },
        { label: '目标完成率', value: '92.4%' },
        { label: '同比增长', value: '+12.5%' },
        { label: '峰值月份', value: '12 月' }
      ])}
      <div style="display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:16px">
        ${chartCard('销售额趋势（面积图）', areaSvg, 340)}
        ${chartCard('销售额与目标额（折线图）', lineSvg, 340)}
      </div>
      <div class="card" style="padding:14px 16px"><div style="font-size:12px;color:#6b7280">说明：本页为 STUDIO-AI-24 自有图表参考样本（内联 SVG，无外网资源）；数据为演示用确定性数据。</div></div>
    </div>`;
    samples.push({
      id: 'chart-sales-trend',
      name: '折线图与面积图：月度销售趋势',
      kind: 'chart',
      archetype: 'chart',
      sourceType: 'chart',
      source: 'scripts/ai-native/visual-samples/build_visual_samples.mjs#buildChartSamples/chart-sales-trend（自有图表参考页，内联 SVG）',
      license: 'Project-owned (ddsoft-oa-service 仓库脚本生成，无第三方素材)',
      expectedChartTypes: ['line', 'area'],
      expectedComponents: ['page-shell', 'header', 'stats-row', 'grid(2col)', 'card', 'chart(area)', 'chart(line)', 'legend', 'button'],
      expectedTexts: [
        '销售趋势分析',
        '年度销售额',
        '目标完成率',
        '同比增长',
        '峰值月份',
        '销售额趋势（面积图）',
        '销售额与目标额（折线图）',
        '销售额',
        '目标额',
        '1月',
        '12月'
      ],
      fixtureRef: 'fx-chart-1440-light',
      html: htmlDoc('折线图与面积图：月度销售趋势', body),
      notes: '自有图表参考页：双图表卡（面积图 + 双系列折线图），用于含图表页面复刻与图表识别评测。'
    });
  }

  // 2) 分组柱状图 + 明细表
  {
    const depts = ['研发中心', '产品部', '财务部', '人力资源部', '行政部', '市场部'];
    const barSvg = svgBar({
      w: 1000,
      h: 340,
      title: '部门出勤对比（分组柱状图）',
      categories: depts,
      series: [
        { name: '应出勤', values: [22, 22, 22, 22, 22, 22], color: PALETTE[0] },
        { name: '实出勤', values: [21, 20, 22, 21, 22, 19], color: PALETTE[1] }
      ]
    });
    const tableHtml = `<div class="card"><div class="card-title">部门明细</div><div style="width:100%;border:1px solid #e5e7eb;border-radius:8px;overflow:hidden;background:#fff"><table style="width:100%;border-collapse:collapse;table-layout:fixed"><colgroup><col style="width:24%"><col style="width:19%"><col style="width:19%"><col style="width:19%"><col style="width:19%"></colgroup><tbody>
      <tr style="background:#f9fafb"><td style="padding:10px 12px;font-size:13px;font-weight:600;color:#374151">部门</td><td style="padding:10px 12px;font-size:13px;font-weight:600;color:#374151">应出勤</td><td style="padding:10px 12px;font-size:13px;font-weight:600;color:#374151">实出勤</td><td style="padding:10px 12px;font-size:13px;font-weight:600;color:#374151">出勤率</td><td style="padding:10px 12px;font-size:13px;font-weight:600;color:#374151">迟到次数</td></tr>
      <tr><td style="padding:10px 12px;font-size:13px;color:#4b5563">研发中心</td><td style="padding:10px 12px;font-size:13px;color:#4b5563">22</td><td style="padding:10px 12px;font-size:13px;color:#4b5563">21</td><td style="padding:10px 12px;font-size:13px;color:#4b5563">95.5%</td><td style="padding:10px 12px;font-size:13px;color:#4b5563">3</td></tr>
      <tr><td style="padding:10px 12px;font-size:13px;color:#4b5563">产品部</td><td style="padding:10px 12px;font-size:13px;color:#4b5563">22</td><td style="padding:10px 12px;font-size:13px;color:#4b5563">20</td><td style="padding:10px 12px;font-size:13px;color:#4b5563">90.9%</td><td style="padding:10px 12px;font-size:13px;color:#4b5563">4</td></tr>
      <tr><td style="padding:10px 12px;font-size:13px;color:#4b5563">财务部</td><td style="padding:10px 12px;font-size:13px;color:#4b5563">22</td><td style="padding:10px 12px;font-size:13px;color:#4b5563">22</td><td style="padding:10px 12px;font-size:13px;color:#4b5563">100%</td><td style="padding:10px 12px;font-size:13px;color:#4b5563">0</td></tr>
      <tr><td style="padding:10px 12px;font-size:13px;color:#4b5563">市场部</td><td style="padding:10px 12px;font-size:13px;color:#4b5563">22</td><td style="padding:10px 12px;font-size:13px;color:#4b5563">19</td><td style="padding:10px 12px;font-size:13px;color:#4b5563">86.4%</td><td style="padding:10px 12px;font-size:13px;color:#4b5563">5</td></tr>
    </tbody></table></div></div>`;
    const body = `<div class="page">
      ${headerHtml('部门出勤对比分析', '2026 年 12 月 · 各部门出勤与迟到统计', '导出报表')}
      ${statsHtml([
        { label: '应出勤人次', value: '132' },
        { label: '实出勤人次', value: '128' },
        { label: '出勤率', value: '96.5%' },
        { label: '迟到次数', value: '12' }
      ])}
      ${chartCard('部门出勤对比', barSvg, 360)}
      ${tableHtml}
    </div>`;
    samples.push({
      id: 'chart-dept-compare',
      name: '柱状图：部门出勤对比',
      kind: 'chart',
      archetype: 'chart',
      sourceType: 'chart',
      source: 'scripts/ai-native/visual-samples/build_visual_samples.mjs#buildChartSamples/chart-dept-compare（自有图表参考页，内联 SVG）',
      license: 'Project-owned (ddsoft-oa-service 仓库脚本生成，无第三方素材)',
      expectedChartTypes: ['bar'],
      expectedComponents: ['page-shell', 'header', 'stats-row', 'card', 'chart(bar)', 'legend', 'table', 'button'],
      expectedTexts: [
        '部门出勤对比分析',
        '应出勤人次',
        '实出勤人次',
        '出勤率',
        '迟到次数',
        '部门出勤对比',
        '部门出勤对比（分组柱状图）',
        '应出勤',
        '实出勤',
        '研发中心',
        '产品部',
        '财务部',
        '人力资源部',
        '行政部',
        '市场部',
        '部门明细'
      ],
      fixtureRef: 'fx-chart-1440-light',
      html: htmlDoc('柱状图：部门出勤对比', body),
      notes: '自有图表参考页：分组柱状图 + 明细表格，用于图表识别与表格/统计卡组合评测。'
    });
  }

  // 3) 饼图 / 环形图
  {
    const items = [
      { name: '办公用品', value: 32 },
      { name: '电子设备', value: 24 },
      { name: '耗材', value: 16 },
      { name: '服务', value: 12 },
      { name: '礼品', value: 9 },
      { name: '其他', value: 7 }
    ];
    const donutSvg = svgPie({ w: 600, h: 320, title: '品类销售占比（环形图）', items, donut: true });
    const pieSvg = svgPie({ w: 600, h: 320, title: '品类销售占比（饼图）', items, donut: false });
    const body = `<div class="page">
      ${headerHtml('品类销售占比分析', '2026 年度 · 销售品类结构', '导出数据')}
      ${statsHtml([
        { label: '总销售额', value: '¥1,268,000' },
        { label: '品类数', value: '6' },
        { label: '头部品类占比', value: '32%' }
      ])}
      <div style="display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:16px">
        ${chartCard('品类销售占比（环形图）', donutSvg, 340)}
        ${chartCard('品类销售占比（饼图）', pieSvg, 340)}
      </div>
    </div>`;
    samples.push({
      id: 'chart-category-share',
      name: '饼图与环形图：品类销售占比',
      kind: 'chart',
      archetype: 'chart',
      sourceType: 'chart',
      source: 'scripts/ai-native/visual-samples/build_visual_samples.mjs#buildChartSamples/chart-category-share（自有图表参考页，内联 SVG）',
      license: 'Project-owned (ddsoft-oa-service 仓库脚本生成，无第三方素材)',
      expectedChartTypes: ['pie'],
      expectedComponents: ['page-shell', 'header', 'stats-row', 'grid(2col)', 'card', 'chart(pie)', 'legend', 'button'],
      expectedTexts: [
        '品类销售占比分析',
        '总销售额',
        '品类数',
        '头部品类占比',
        '品类销售占比（环形图）',
        '品类销售占比（饼图）',
        '办公用品',
        '电子设备',
        '耗材',
        '服务',
        '礼品',
        '其他'
      ],
      fixtureRef: 'fx-chart-1440-light',
      html: htmlDoc('饼图与环形图：品类销售占比', body),
      notes: '自有图表参考页：环形图 + 饼图双卡，用于饼图/环形图识别与图例文本评测。'
    });
  }

  // 4) 雷达图 + 仪表盘
  {
    const radarSvg = svgRadar({
      w: 600,
      h: 340,
      title: '能力维度评估（雷达图）',
      axes: ['进度', '质量', '成本', '风险', '协作', '交付'],
      series: [
        { name: '当前项目', values: [86, 78, 72, 66, 90, 82], color: PALETTE[0] },
        { name: '基准线', values: [75, 75, 75, 75, 75, 75], color: PALETTE[2] }
      ]
    });
    const gaugeSvg = svgGauge({
      w: 600,
      h: 340,
      title: '整体完成度（仪表盘）',
      value: 76.5,
      label: '完成率'
    });
    const body = `<div class="page">
      ${headerHtml('项目健康度评估', '2026 年第四季度 · 项目交付健康度', '导出报告')}
      <div style="display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:16px">
        ${chartCard('能力维度评估（雷达图）', radarSvg, 360)}
        ${chartCard('整体完成度（仪表盘）', gaugeSvg, 360)}
      </div>
      ${statsHtml([
        { label: '当前项目', value: '86 分' },
        { label: '基准线', value: '75 分' },
        { label: '完成率', value: '76.5%' }
      ])}
    </div>`;
    samples.push({
      id: 'chart-radar-gauge',
      name: '雷达图与仪表盘：项目健康度',
      kind: 'chart',
      archetype: 'chart',
      sourceType: 'chart',
      source: 'scripts/ai-native/visual-samples/build_visual_samples.mjs#buildChartSamples/chart-radar-gauge（自有图表参考页，内联 SVG）',
      license: 'Project-owned (ddsoft-oa-service 仓库脚本生成，无第三方素材)',
      expectedChartTypes: ['radar', 'gauge'],
      expectedComponents: ['page-shell', 'header', 'grid(2col)', 'card', 'chart(radar)', 'chart(gauge)', 'legend', 'stats-row', 'button'],
      expectedTexts: [
        '项目健康度评估',
        '能力维度评估（雷达图）',
        '整体完成度（仪表盘）',
        '进度',
        '质量',
        '成本',
        '风险',
        '协作',
        '交付',
        '当前项目',
        '基准线',
        '完成率',
        '76.5%'
      ],
      fixtureRef: 'fx-chart-1440-light',
      html: htmlDoc('雷达图与仪表盘：项目健康度', body),
      notes: '自有图表参考页：雷达图（双系列）+ 仪表盘，用于雷达/仪表识别与多图表组合评测。'
    });
  }

  return samples;
}

/* ------------------------------------------------------------------ *
 * 5) URL 参考样本（公开/开源许可页面，只读 GET，遵守 robots.txt）
 * ------------------------------------------------------------------ */

const URL_SAMPLES = [
  {
    id: 'url-httpbin-form-post',
    name: 'HttpBin 表单页（公开测试服务）',
    kind: 'url',
    archetype: 'form',
    sourceType: 'url',
    source: 'HttpBin 公开表单示例页：https://httpbin.org/forms/post',
    sourceUrl: 'https://httpbin.org/forms/post',
    license: 'MIT (httpbin 开源项目，公开演示服务；仅作只读评测参考，不转存为产品素材)',
    licenseUrl: 'https://github.com/postmanlabs/httpbin/blob/master/LICENSE',
    expectedComponents: ['page-shell', 'form', 'input', 'textarea', 'radio', 'checkbox', 'select', 'button'],
    expectedTexts: ['Customer name', 'Telephone', 'E-mail address', 'Pizza Size', 'Pizza Toppings', 'Submit order'],
    fixtureRef: 'fx-url-1440-light',
    notes: '公开测试表单页：覆盖文本框/单选/复选/下拉/提交按钮，用于 URL→表单页复刻评测。'
  },
  {
    id: 'url-mdn-form-reference',
    name: 'MDN <form> 元素参考页',
    kind: 'url',
    archetype: 'detail',
    sourceType: 'url',
    source: 'MDN Web Docs：https://developer.mozilla.org/en-US/docs/Web/HTML/Reference/Elements/form',
    sourceUrl: 'https://developer.mozilla.org/en-US/docs/Web/HTML/Element/form',
    license: 'CC-BY-SA-2.5 (MDN 文档内容；仅作只读评测参考，截图不用于再分发)',
    licenseUrl: 'https://developer.mozilla.org/en-US/docs/MDN/Writing_guidelines/Attrib_copyright_license',
    expectedComponents: ['page-shell', 'header', 'sidebar/toc', 'heading', 'text', 'code-block', 'table', 'link'],
    expectedTexts: ['<form>', 'Try it', 'Attributes', 'Examples', 'Browser compatibility'],
    fixtureRef: 'fx-url-1440-light',
    notes: '文档详情页：左侧导航 + 正文文档 + 代码块/表格；仅内部评测用途，保留 MDN 署名与许可说明。'
  },
  {
    id: 'url-playwright-docs-intro',
    name: 'Playwright 文档 Introduction 页',
    kind: 'url',
    archetype: 'detail',
    sourceType: 'url',
    source: 'Playwright 官方文档：https://playwright.dev/docs/intro',
    sourceUrl: 'https://playwright.dev/docs/intro',
    license: 'Apache-2.0 (Playwright 文档站点，仅作只读评测参考)',
    licenseUrl: 'https://github.com/microsoft/playwright/blob/main/LICENSE',
    expectedComponents: ['page-shell', 'header', 'sidebar/toc', 'heading', 'text', 'code-block', 'link', 'button'],
    expectedTexts: ['Playwright', 'Installation', 'Documentation', 'Getting started'],
    fixtureRef: 'fx-url-1440-light',
    notes: '技术文档门户页：顶部导航 + 左侧目录 + 正文；仅内部评测用途。'
  },
  {
    id: 'url-antd-table',
    name: 'Ant Design Table 组件文档页',
    kind: 'url',
    archetype: 'crud-list',
    sourceType: 'url',
    source: 'Ant Design 文档：https://ant.design/components/table/',
    sourceUrl: 'https://ant.design/components/table',
    license: 'MIT (Ant Design，仅作只读评测参考)',
    licenseUrl: 'https://github.com/ant-design/ant-design/blob/master/LICENSE',
    expectedComponents: ['page-shell', 'header', 'sidebar/nav', 'heading', 'table', 'tabs', 'button', 'pagination', 'link'],
    expectedTexts: ['Table', 'Basic Usage', 'API'],
    fixtureRef: 'fx-url-1440-light',
    notes: '组件库文档页（表格示例密集）：用于 URL→列表/表格页复刻评测；页面较大，只截首屏 1440×900。'
  },
  {
    id: 'url-element-plus-form',
    name: 'Element Plus Form 组件文档页',
    kind: 'url',
    archetype: 'form',
    sourceType: 'url',
    source: 'Element Plus 文档：https://element-plus.org/en-US/component/form.html',
    sourceUrl: 'https://element-plus.org/en-US/component/form.html',
    license: 'MIT (Element Plus，仅作只读评测参考)',
    licenseUrl: 'https://github.com/element-plus/element-plus/blob/dev/LICENSE',
    expectedComponents: ['page-shell', 'header', 'sidebar/nav', 'heading', 'form', 'input', 'select', 'switch', 'button', 'code-block'],
    expectedTexts: ['Form', 'Basic usage', 'API'],
    fixtureRef: 'fx-url-1440-light',
    notes: '组件库文档页（表单示例密集）：用于 URL→表单页复刻评测。'
  },
  {
    id: 'url-element-plus-calendar',
    name: 'Element Plus Calendar 组件文档页',
    kind: 'url',
    archetype: 'calendar',
    sourceType: 'url',
    source: 'Element Plus 文档：https://element-plus.org/en-US/component/calendar.html',
    sourceUrl: 'https://element-plus.org/en-US/component/calendar.html',
    license: 'MIT (Element Plus，仅作只读评测参考)',
    licenseUrl: 'https://github.com/element-plus/element-plus/blob/dev/LICENSE',
    expectedComponents: ['page-shell', 'header', 'sidebar/nav', 'heading', 'biz-calendar/calendar', 'button', 'code-block'],
    expectedTexts: ['Calendar', 'Basic usage', 'API'],
    fixtureRef: 'fx-url-1440-light',
    notes: '组件库文档页（日历示例）：用于 URL→日历页复刻评测。'
  },
  {
    id: 'url-echarts-examples',
    name: 'Apache ECharts 示例画廊页',
    kind: 'url',
    archetype: 'report',
    sourceType: 'url',
    source: 'Apache ECharts 示例页：https://echarts.apache.org/examples/en/index.html',
    sourceUrl: 'https://echarts.apache.org/examples/en/index.html',
    license: 'Apache-2.0 (Apache ECharts，仅作只读评测参考)',
    licenseUrl: 'https://github.com/apache/echarts/blob/master/LICENSE',
    expectedComponents: ['page-shell', 'header', 'sidebar/nav', 'grid', 'card', 'chart(canvas)', 'link'],
    expectedTexts: ['Examples', 'Line', 'Bar', 'Pie'],
    fixtureRef: 'fx-url-1440-light',
    notes: '图表画廊页（canvas 图表列表）：用于 URL→图表页/报表页复刻评测，canvas 图表在 SIR 中需显式标记（见 §4.9）。'
  },
  {
    id: 'url-bootstrap-dashboard',
    name: 'Bootstrap Dashboard 示例页',
    kind: 'url',
    archetype: 'dashboard',
    sourceType: 'url',
    source: 'Bootstrap 示例页：https://getbootstrap.com/docs/5.3/examples/dashboard/',
    sourceUrl: 'https://getbootstrap.com/docs/5.3/examples/dashboard/',
    license: 'MIT (Bootstrap 代码) / CC-BY-3.0 (文档)，仅作只读评测参考',
    licenseUrl: 'https://github.com/twbs/bootstrap/blob/main/LICENSE',
    expectedComponents: ['page-shell', 'sidebar/nav', 'header', 'stats-row', 'card', 'chart(canvas/svg)', 'table', 'link'],
    expectedTexts: ['Dashboard', 'Overview', 'Weekly', 'Monthly'],
    fixtureRef: 'fx-url-1440-light',
    notes: '后台仪表盘示例页：侧栏 + 顶栏 + 统计卡 + 图表 + 表格，是 URL 复刻的高价值样本；仅内部评测用途。'
  },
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
 * 6) 占位 SVH（确定性：同一输入字节一致）
 * ------------------------------------------------------------------ */

function placeholderSvg(sample) {
  const lines = [];
  lines.push(`<text x="72" y="120" font-size="40" font-weight="700" fill="#111827">${escXml(sample.name)}</text>`);
  lines.push(`<text x="72" y="164" font-size="20" fill="#6b7280">${escXml(`id: ${sample.id} · archetype: ${sample.archetype} · kind: ${sample.kind}`)}</text>`);
  lines.push(
    `<text x="72" y="200" font-size="20" fill="#b45309">captureStatus: pending / placeholder asset（未真实截图）</text>`
  );
  const src = String(sample.sourceUrl || sample.source || '').slice(0, 96);
  lines.push(`<text x="72" y="248" font-size="16" fill="#6b7280">source: ${escXml(src)}</text>`);
  lines.push(`<text x="72" y="278" font-size="16" fill="#6b7280">license: ${escXml(String(sample.license || '').slice(0, 90))}</text>`);
  lines.push(`<text x="72" y="336" font-size="18" font-weight="600" fill="#374151">expectedComponents</text>`);
  const comps = (sample.expectedComponents || []).slice(0, 14);
  comps.forEach((c, i) => {
    const col = i % 3;
    const row = Math.floor(i / 3);
    const x = 72 + col * 440;
    const y = 374 + row * 38;
    lines.push(`<rect x="${x}" y="${y - 22}" width="410" height="30" rx="6" fill="#eef2f7" stroke="#d7dee8"/>`);
    lines.push(`<text x="${x + 12}" y="${y}" font-size="15" fill="#374151">${escXml(String(c).slice(0, 42))}</text>`);
  });
  const textTop = 374 + Math.ceil(comps.length / 3) * 38 + 36;
  lines.push(`<text x="72" y="${textTop}" font-size="18" font-weight="600" fill="#374151">expectedTexts（节选）</text>`);
  (sample.expectedTexts || []).slice(0, 12).forEach((t, i) => {
    const col = i % 3;
    const row = Math.floor(i / 3);
    const x = 72 + col * 440;
    const y = textTop + 38 + row * 34;
    lines.push(`<text x="${x}" y="${y}" font-size="15" fill="#4b5563">• ${escXml(String(t).slice(0, 38))}</text>`);
  });
  lines.push(
    `<text x="72" y="852" font-size="14" fill="#9ca3af">viewer: 1440×900 · DPR 1 · fixtureRef: ${escXml(sample.fixtureRef || '')} · 确定性占位资产（非截图）</text>`
  );
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="1440" height="900" viewBox="0 0 1440 900"><rect width="1440" height="900" fill="#f5f7fa"/>${lines.join('')}</svg>`;
  return svg + '\n';
}

/* ------------------------------------------------------------------ *
 * 7) 浏览器定位与截图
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
  const chromiumDirs = dirs
    .filter(d => /^chromium-\d+$/.test(d))
    .sort((a, b) => numericSuffix(b) - numericSuffix(a));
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

async function launchBrowser() {
  if (FORCE_PLACEHOLDER) return { browser: null, executablePath: null, reason: '--force-placeholder' };
  let executablePath = findChromiumExecutable();
  if (!executablePath) return { browser: null, executablePath: null, reason: 'no local chromium in ms-playwright cache' };
  try {
    const { chromium } = loadPlaywright();
    const browser = await chromium.launch({
      executablePath,
      headless: true,
      args: ['--disable-gpu', '--no-sandbox', '--font-render-hinting=none', '--hide-scrollbars']
    });
    return { browser, executablePath, reason: null };
  } catch (e) {
    return { browser: null, executablePath, reason: `launch failed: ${e?.message || e}` };
  }
}

async function settlePage(page, { settleMs, networkIdleMs }) {
  if (networkIdleMs) {
    try {
      await page.waitForLoadState('networkidle', { timeout: networkIdleMs });
    } catch {
      /* networkidle timeout is tolerated and recorded in report notes */
    }
  }
  try {
    await page.evaluate(() => (document.fonts && document.fonts.ready ? document.fonts.ready.then(() => true) : true));
  } catch {
    /* ignore */
  }
  try {
    await page.evaluate(() => new Promise(r => requestAnimationFrame(() => requestAnimationFrame(() => r(true)))));
  } catch {
    /* ignore */
  }
  if (settleMs) await page.waitForTimeout(settleMs);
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

function extractUrlMetaFromPage(page) {
  return page.evaluate(() => {
    const clean = s => String(s || '').replace(/\s+/g, ' ').trim();
    const headings = Array.from(document.querySelectorAll('h1,h2'))
      .map(e => clean(e.innerText))
      .filter(Boolean)
      .slice(0, 8);
    const h1 = clean(document.querySelector('h1')?.innerText || '');
    return { title: clean(document.title).slice(0, 160), h1: h1.slice(0, 140), headings };
  });
}

/* ------------------------------------------------------------------ *
 * 8) 夹具与指标口径（与 §3.1.1 / §4.9 一致）
 * ------------------------------------------------------------------ */

function buildMetrics(kind) {
  const isUrl = kind === 'url';
  return {
    sourceRef: {
      doc: 'docs/ai-native/STUDIO-AI-FREE-GENERATION-PLAN.md',
      taskId: 'STUDIO-AI-24',
      sections: ['§3.1.1', '§4.9', '§3.2'],
      profile: kind
    },
    componentMappingCoverage: {
      operator: '>=',
      threshold: isUrl ? 0.9 : 0.85,
      unit: 'ratio',
      definition: '生成的 UI Document 命中参考样本期望组件清单的组件数 / 期望组件总数（§3.1.1）'
    },
    textAccuracy: {
      operator: '>=',
      threshold: isUrl ? 0.98 : 0.95,
      unit: 'ratio',
      definition: '生成页面文本与参考文本（URL 以 DOM textContent 为准、图片以 OCR + VLM 校验为准）的匹配准确率（§3.1.1）'
    },
    chartRecognition: {
      operator: '>=',
      threshold: 0.9,
      unit: 'ratio',
      definition: '图表类型与系列识别准确率；对含图表样本（dashboard/report/chart/URL 图表页）必测（§3.1.1）'
    },
    blockStructureConsistency: {
      operator: '>=',
      threshold: isUrl ? 0.92 : 0.9,
      unit: 'ratio',
      definition: '生成页面与参考页的布局区块结构/顺序一致率（§3.1.1）'
    },
    ssim: {
      operator: '>=',
      threshold: isUrl ? 0.85 : 0.8,
      unit: 'ratio',
      range: [0, 1],
      definition: '参考图 vs 后端 Playwright 渲染草稿预览截图（1440×900/DPR1/禁动画/字体就绪）的灰度结构相似度 SSIM（§3.1.1、§4.9）'
    },
    pixelDiff: {
      unit: 'ratio',
      auxiliary: true,
      threshold: null,
      definition: '像素差比例，辅助诊断指标（不单独作为门禁；门禁口径以 SSIM 与结构/文本指标为准，§4.9）'
    },
    diffIterations: {
      maxRounds: 3,
      metric: 'convergenceRate',
      operator: '>=',
      threshold: 0.85,
      unit: 'ratio',
      definition: '视觉 diff 迭代 ≤3 轮收敛率（最多 3 轮、收敛或指标不再提升即早停，只产出定点 patch，§3.1.1、§4.9）'
    },
    manualAcceptance: {
      operator: '>=',
      threshold: 0.85,
      unit: 'ratio',
      definition: '人工验收通过率（§3.1.1）'
    },
    interactiveElementMapping: isUrl
      ? {
          operator: '>=',
          threshold: 0.9,
          unit: 'ratio',
          appliesTo: ['url'],
          definition: '按钮/链接/表单映射为占位事件的比例（URL 输入口径，§3.1.1）'
        }
      : {
          appliesTo: ['url'],
          definition: '仅 URL 输入口径（§3.1.1），图片输入不适用'
        }
  };
}

const COMMON_FIXTURE_FIELDS = {
  viewport: { width: VIEWPORT.width, height: VIEWPORT.height },
  deviceScaleFactor: VIEWPORT_DPR,
  isMobile: false,
  hasTouch: false,
  colorScheme: 'light',
  reducedMotion: 'reduce',
  animations: {
    mode: 'disabled',
    screenshotOption: 'disabled',
    injectCss: ANIM_CSS,
    note: '固定禁用动画/过渡/平滑滚动；截图时 Playwright animations=disabled、caret=hide'
  },
  fontPolicy: {
    strategy: 'system-font-stack + wait-document-fonts-ready',
    waitExpression: 'document.fonts.ready',
    fallbackStack: ['PingFang SC', 'Microsoft YaHei', 'Noto Sans SC', 'Segoe UI', 'Arial', 'sans-serif'],
    allowRemoteFonts: null,
    note: ''
  },
  screenshot: {
    type: 'png',
    fullPage: false,
    viewportClip: { width: VIEWPORT.width, height: VIEWPORT.height },
    animations: 'disabled',
    caret: 'hide'
  }
};

function buildFixtures() {
  const prototypeFixture = {
    id: 'fx-prototype-1440-light',
    name: '12 类页面原型（本地 DSL 确定性渲染）固定夹具',
    appliesTo: ['prototype'],
    ...COMMON_FIXTURE_FIELDS,
    locale: 'zh-CN',
    timezoneId: 'Asia/Shanghai',
    fontPolicy: {
      ...COMMON_FIXTURE_FIELDS.fontPolicy,
      allowRemoteFonts: false,
      note: '本地 HTML 渲染器仅使用系统字体栈，不加载任何外网字体/图片/脚本'
    },
    screenshotWait: {
      conditions: ['load', 'document.fonts.ready', 'double-requestAnimationFrame', 'settle-delay-120ms'],
      navigationTimeoutMs: 30000,
      networkIdle: { required: false, timeoutMs: 0 },
      settleDelayMs: 120
    },
    metrics: buildMetrics('prototype'),
    adaptations: {
      sourceMode: 'local-dsl-render',
      renderer: 'scripts/ai-native/visual-samples/build_visual_samples.mjs 内置确定性 HTML 渲染器（读取 ddsoft-oa-web core/layout/dsl/prototypes.ts 的 DSL 输出）',
      archetypes: CANONICAL_ARCHETYPES,
      sampleIdPattern: 'proto-<archetype>',
      notes: '渲染器无外链资源；2026-12-27 日期/日历为确定性演示数据；占位图（image 组件）为虚线占位框。'
    }
  };

  const chartFixture = {
    id: 'fx-chart-1440-light',
    name: '自有图表参考页（内联 SVG）固定夹具',
    appliesTo: ['chart'],
    ...COMMON_FIXTURE_FIELDS,
    locale: 'zh-CN',
    timezoneId: 'Asia/Shanghai',
    fontPolicy: {
      ...COMMON_FIXTURE_FIELDS.fontPolicy,
      allowRemoteFonts: false,
      note: '内联 SVG 图表 + 系统字体栈，不加载外网资源'
    },
    screenshotWait: {
      conditions: ['load', 'document.fonts.ready', 'double-requestAnimationFrame', 'settle-delay-180ms'],
      navigationTimeoutMs: 30000,
      networkIdle: { required: false, timeoutMs: 0 },
      settleDelayMs: 180
    },
    metrics: buildMetrics('chart'),
    adaptations: {
      sourceMode: 'local-inline-svg-chart',
      renderer: 'scripts/ai-native/visual-samples/build_visual_samples.mjs#buildChartSamples',
      chartTypesAllowed: CHART_TYPES,
      sampleIdPattern: 'chart-*',
      notes: '每个图表样本在 index.json 中提供 expectedChartTypes（∈ 12 类 chartType 白名单），图表识别指标必测。'
    }
  };

  const urlFixture = {
    id: 'fx-url-1440-light',
    name: '公开/已授权 URL 只读 GET 抓取夹具',
    appliesTo: ['url'],
    ...COMMON_FIXTURE_FIELDS,
    locale: 'en-US',
    timezoneId: 'Asia/Shanghai',
    fontPolicy: {
      ...COMMON_FIXTURE_FIELDS.fontPolicy,
      allowRemoteFonts: true,
      note: 'URL 参考页允许站点自身字体/样式加载；截图前等待 document.fonts.ready + networkidle（超时容忍）'
    },
    screenshotWait: {
      conditions: ['load', 'networkidle(tolerated,12s)', 'document.fonts.ready', 'double-requestAnimationFrame', 'settle-delay-700ms'],
      navigationTimeoutMs: 30000,
      networkIdle: { required: false, timeoutMs: 12000 },
      settleDelayMs: 700
    },
    networkPolicy: {
      method: 'GET-only',
      respectRobotsTxt: true,
      blockPrivateNetworksDefault: true,
      maxRedirects: 5,
      timeoutMs: 30000,
      noCredentialFill: true,
      noExternalHotlinkInGeneratedPage: true,
      note: '抓取仅用于生成参考截图；AI-22 运行时仍须按 §4.9 做 SSRF 拦截/白名单/只读渲染/审计（本夹具只固化视口与等待口径）'
    },
    metrics: buildMetrics('url'),
    adaptations: {
      sourceMode: 'public-url-readonly-get',
      sampleIdPattern: 'url-*',
      licenseRequirement: '每个 URL 样本必须带 sourceUrl 与 license 说明；失败降级为 pending + 占位 SVG'
    }
  };

  return {
    schemaVersion: 'studio.visual-fixtures/v1',
    fixtureSetVersion: FIXTURE_SET_VERSION,
    generatedAt: new Date().toISOString(),
    planRef: {
      doc: 'docs/ai-native/STUDIO-AI-FREE-GENERATION-PLAN.md',
      taskId: 'STUDIO-AI-24',
      card: '§5 STUDIO-AI-24（P2 前置，AI-21/22/23 共用）',
      metricSections: ['§3.1.1', '§4.9', '§3.2']
    },
    defaultFixtureId: 'fx-prototype-1440-light',
    fixtureAssignment: {
      prototype: 'fx-prototype-1440-light',
      chart: 'fx-chart-1440-light',
      url: 'fx-url-1440-light'
    },
    kindAdaptations: {
      prototype: {
        fixtureId: 'fx-prototype-1440-light',
        archetypes: CANONICAL_ARCHETYPES,
        source: 'ddsoft-oa-web/src/views/studio/core/layout/dsl/prototypes.ts（STUDIO-AI-04 12 类页面原型）',
        notes: '12 类原型逐一真实渲染（1440×900）；渲染失败时降级为确定性占位 SVG 并标 pending'
      },
      chart: {
        fixtureId: 'fx-chart-1440-light',
        chartTypes: CHART_TYPES,
        source: 'scripts/ai-native/visual-samples/build_visual_samples.mjs#buildChartSamples（自有内联 SVG）',
        notes: '含图表页面样本：line/area/bar/pie/radar/gauge 共 4 个样本'
      },
      url: {
        fixtureId: 'fx-url-1440-light',
        source: '公开/开源许可页面 URL（见 index.json samples[].sourceUrl / license）',
        notes: '只读 GET 首屏 1440×900 截图；遵守 robots.txt；失败 → captureStatus=pending + 占位资产'
      }
    },
    fixtures: {
      [prototypeFixture.id]: prototypeFixture,
      [chartFixture.id]: chartFixture,
      [urlFixture.id]: urlFixture
    }
  };
}

/* ------------------------------------------------------------------ *
 * 9) 主流程
 * ------------------------------------------------------------------ */

async function main() {
  ensureDir(SPEC_DIR);
  ensureDir(ASSETS_DIR);
  ensureDir(EVIDENCE_DIR);

  const startedAt = new Date().toISOString();
  const buildReport = {
    taskId: 'STUDIO-AI-24',
    startedAt,
    finishedAt: null,
    repoRoot: REPO_ROOT,
    webDir: WEB_DIR,
    args: { skipUrl: SKIP_URL, forcePlaceholder: FORCE_PLACEHOLDER },
    browser: { executablePath: null, launched: false, reason: null },
    assetsDir: path.relative(REPO_ROOT, ASSETS_DIR).replace(/\\/g, '/'),
    results: []
  };

  // 1) 加载原型 DSL
  const protoMod = loadPrototypeModule();
  const PAGE_PROTOTYPES = protoMod.PAGE_PROTOTYPES;
  if (!Array.isArray(PAGE_PROTOTYPES) || PAGE_PROTOTYPES.length !== 12) {
    throw new Error(`预期 12 类页面原型，实际 ${Array.isArray(PAGE_PROTOTYPES) ? PAGE_PROTOTYPES.length : typeof PAGE_PROTOTYPES}`);
  }

  // 2) 构造全部样本
  const prototypeSamples = PAGE_PROTOTYPES.map(spec => {
    const dsl = spec.build();
    const comp = collectExpectedComponents(dsl);
    const texts = collectExpectedTexts(dsl);
    const chartTypes = Array.from(
      new Set(
        (function walk(n, acc) {
          if (!n) return acc;
          if (n.type === 'chart' && n.props?.chartType) acc.push(n.props.chartType);
          if (Array.isArray(n.children)) n.children.forEach(c => walk(c, acc));
          return acc;
        })(dsl, [])
      )
    );
    return {
      id: `proto-${spec.id}`,
      name: spec.name,
      kind: 'prototype',
      archetype: spec.id,
      prototypeId: spec.id,
      prototypeIndex: spec.index,
      instruction: spec.instruction,
      sourceType: 'prototype',
      source: `ddsoft-oa-web/src/views/studio/core/layout/dsl/prototypes.ts#build${spec.id
        .split('-')
        .map(s => s.charAt(0).toUpperCase() + s.slice(1))
        .join('')}Prototype（STUDIO-AI-04 页面原型 DSL，demo: ${spec.instruction}）`,
      license: 'Project-owned (ddsoft-oat-web 自有原型 DSL 渲染)'.replace('ddsoft-oat-web', 'ddsoft-oa-web'),
      expectedChartTypes: chartTypes,
      expectedComponents: comp.expectedComponents,
      componentCounts: comp.componentCounts,
      expectedTexts: texts,
      fixtureRef: 'fx-prototype-1440-light',
      html: htmlDoc(spec.name, renderNode(dsl)),
      notes: `第 ${spec.index}/12 类页面原型；由 Layout DSL 经确定性 HTML 渲染器生成参考截图（1440×900/DPR1）。指令：${spec.instruction}`
    };
  });

  const chartSamples = buildChartSamples();
  const urlSamples = URL_SAMPLES.map(u => ({
    ...u,
    viewport: { ...VIEWPORT },
    expectedChartTypes: u.expectedChartTypes || [],
    notes: u.notes
  }));

  const allSamples = [...prototypeSamples, ...chartSamples, ...urlSamples];

  // 3) 启动浏览器（失败则全部降级占位）
  const { browser, executablePath, reason: launchReason } = await launchBrowser();
  buildReport.browser = { executablePath, launched: !!browser, reason: launchReason };
  let protoContext = null;
  let urlContext = null;
  if (browser) {
    protoContext = await browser.newContext({
      viewport: { ...VIEWPORT },
      deviceScaleFactor: VIEWPORT_DPR,
      locale: 'zh-CN',
      timezoneId: 'Asia/Shanghai',
      colorScheme: 'light',
      reducedMotion: 'reduce',
      isMobile: false,
      hasTouch: false
    });
    urlContext = await browser.newContext({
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
  }

  const finalSamples = [];

  for (const sample of allSamples) {
    const t0 = Date.now();
    const base = { ...sample };
    delete base.html;
    const assetBase = `${sample.id}-${ASSET_VERSION}`;
    const result = {
      id: sample.id,
      kind: sample.kind,
      assetPath: null,
      assetType: null,
      captureStatus: 'pending',
      assetBytes: 0,
      assetSha256: null,
      assetDimensions: null,
      captureError: null,
      captureEvidence: null,
      durationMs: 0
    };

    let buf = null;
    let ext = 'png';

    if (sample.kind === 'prototype' || sample.kind === 'chart') {
      if (browser && protoContext) {
        const page = await protoContext.newPage();
        try {
          // 固定 lang / 去除脚本（本渲染器输出本身不含 script）
          const html = sample.html;
          await page.setContent(html, { waitUntil: 'load', timeout: 30000 });
          await page.addStyleTag({ content: ANIM_CSS });
          await settlePage(page, { settleMs: sample.kind === 'chart' ? 180 : 120, networkIdleMs: 0 });
          const png = await page.screenshot({ type: 'png', fullPage: false, animations: 'disabled', caret: 'hide' });
          const meta = await page.evaluate(() => ({
            title: document.title,
            scrollHeight: document.documentElement.scrollHeight,
            scrollWidth: document.documentElement.scrollWidth
          }));
          if (!pngInfo(png) || pngInfo(png).width !== VIEWPORT.width || pngInfo(png).height !== VIEWPORT.height) {
            throw new Error(`unexpected png dimensions: ${JSON.stringify(pngInfo(png))}`);
          }
          buf = png;
          const info = pngInfo(png);
          result.assetDimensions = info;
          result.captureEvidence = { ...meta, engine: 'chromium-headless+deterministic-html', screenshotAt: new Date().toISOString() };
        } catch (e) {
          result.captureError = String(e?.message || e);
        } finally {
          await page.close().catch(() => {});
        }
      } else {
        result.captureError = `browser unavailable: ${launchReason || 'unknown'}`;
      }
      if (!buf) {
        ext = 'svg';
        buf = Buffer.from(placeholderSvg(base), 'utf8');
        result.assetType = 'placeholder-svg';
        result.captureStatus = 'pending';
      } else {
        result.assetType = 'screenshot-png';
        result.captureStatus = 'captured';
      }
    } else if (sample.kind === 'url') {
      if (SKIP_URL) {
        result.captureError = 'skipped: --skip-url';
      } else if (!browser || !urlContext) {
        result.captureError = `browser unavailable: ${launchReason || 'unknown'}`;
      } else {
        const robots = await simpleRobotsCheck(sample.sourceUrl);
        result.robots = robots;
        if (!robots.allowed) {
          result.captureError = `robots.txt disallowed: ${robots.rule}`;
        } else {
          const page = await urlContext.newPage();
          try {
            const resp = await page.goto(sample.sourceUrl, { waitUntil: 'domcontentloaded', timeout: 30000 });
            const status = resp ? resp.status() : null;
            let loadTimedOut = false;
            try {
              await page.waitForLoadState('load', { timeout: 30000 });
            } catch {
              loadTimedOut = true;
            }
            await page.addStyleTag({ content: ANIM_CSS }).catch(() => {});
            await settlePage(page, { settleMs: 700, networkIdleMs: 12000 });
            const meta = await extractUrlMetaFromPage(page);
            const png = await page.screenshot({ type: 'png', fullPage: false, animations: 'disabled', caret: 'hide', timeout: 30000 });
            const info = pngInfo(png);
            if (!info || info.width !== VIEWPORT.width || info.height !== VIEWPORT.height) {
              throw new Error(`unexpected png dimensions: ${JSON.stringify(info)}`);
            }
            buf = png;
            result.assetDimensions = info;
            result.assetType = 'screenshot-png';
            result.captureStatus = 'captured';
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
          } catch (e) {
            result.captureError = String(e?.message || e);
          } finally {
            await page.close().catch(() => {});
          }
        }
      }
      if (!buf) {
        ext = 'svg';
        buf = Buffer.from(placeholderSvg(base), 'utf8');
        result.assetType = 'placeholder-svg';
        result.captureStatus = 'pending';
      }
    }

    const fileName = `${assetBase}.${ext}`;
    const absPath = path.join(ASSETS_DIR, fileName);
    fs.writeFileSync(absPath, buf);
    result.assetPath = `assets/${fileName}`;
    result.assetBytes = buf.length;
    result.assetSha256 = sha256(buf);
    result.durationMs = Date.now() - t0;

    const finalSample = {
      ...base,
      viewport: { ...VIEWPORT },
      assetPath: result.assetPath,
      assetType: result.assetType,
      assetVersion: ASSET_VERSION,
      assetBytes: result.assetBytes,
      assetSha256: result.assetSha256,
      assetDimensions: result.assetDimensions,
      captureStatus: result.captureStatus,
      capturedAt: result.captureStatus === 'captured' ? new Date().toISOString() : null,
      ...(result.captureError ? { captureError: result.captureError } : {}),
      ...(result.captureEvidence ? { captureEvidence: result.captureEvidence } : {}),
      ...(result.robots ? { robotsCheck: result.robots } : {})
    };
    finalSamples.push(finalSample);
    buildReport.results.push(result);
    const statusText = result.captureStatus === 'captured' ? 'CAPTURED' : 'PENDING ';
    process.stdout.write(`[${statusText}] ${sample.id} -> ${result.assetPath} (${result.assetBytes} bytes, ${result.durationMs}ms)\n`);
  }

  if (protoContext) await protoContext.close().catch(() => {});
  if (urlContext) await urlContext.close().catch(() => {});
  if (browser) await browser.close().catch(() => {});

  // 4) 清理资产目录中未被本次索引引用的旧版本资产（同一 sample id 的 -vN.png/.svg 残留）
  const keepAssets = new Set(finalSamples.map(s => s.assetPath));
  const removedStaleAssets = [];
  for (const f of fs.readdirSync(ASSETS_DIR)) {
    const rel = `assets/${f}`;
    if (!keepAssets.has(rel) && /^[a-z0-9-]+-v\d+\.(png|svg)$/.test(f)) {
      try {
        fs.unlinkSync(path.join(ASSETS_DIR, f));
        removedStaleAssets.push(rel);
      } catch {
        /* ignore */
      }
    }
  }
  buildReport.removedStaleAssets = removedStaleAssets;

  // 5) 写 index.json
  const byKind = {};
  const byArchetype = {};
  const bySourceType = {};
  const captureStatusCounts = {};
  const assetTypeCounts = {};
  let totalAssetBytes = 0;
  for (const s of finalSamples) {
    byKind[s.kind] = (byKind[s.kind] || 0) + 1;
    byArchetype[s.archetype] = (byArchetype[s.archetype] || 0) + 1;
    bySourceType[s.sourceType] = (bySourceType[s.sourceType] || 0) + 1;
    captureStatusCounts[s.captureStatus] = (captureStatusCounts[s.captureStatus] || 0) + 1;
    assetTypeCounts[s.assetType] = (assetTypeCounts[s.assetType] || 0) + 1;
    totalAssetBytes += s.assetBytes;
  }
  const prototypeArchetypeCoverage = {};
  for (const a of CANONICAL_ARCHETYPES) {
    prototypeArchetypeCoverage[a] = finalSamples.some(s => s.kind === 'prototype' && s.archetype === a);
  }
  const capturedCount = captureStatusCounts.captured || 0;
  const pendingCount = captureStatusCounts.pending || 0;

  const index = {
    schemaVersion: 'studio.visual-samples/v1',
    sampleSetVersion: SAMPLE_SET_VERSION,
    generatedAt: new Date().toISOString(),
    taskId: 'STUDIO-AI-24',
    planRef: {
      doc: 'docs/ai-native/STUDIO-AI-FREE-GENERATION-PLAN.md',
      card: '§5 STUDIO-AI-24 视觉参考样本集与评测夹具（P2 前置，AI-21/22/23 共用）',
      metricSections: ['§3.1.1', '§4.9', '§3.2']
    },
    generator: 'scripts/ai-native/visual-samples/build_visual_samples.mjs',
    validator: 'scripts/ai-native/visual-samples/validate_visual_samples.py',
    fixturesRef: 'fixtures.json',
    defaultFixtureId: 'fx-prototype-1440-light',
    viewport: { ...VIEWPORT },
    deviceScaleFactor: VIEWPORT_DPR,
    canonicalArchetypes: CANONICAL_ARCHETYPES,
    chartTypes: CHART_TYPES,
    counts: {
      total: finalSamples.length,
      byKind,
      byArchetype,
      bySourceType,
      captureStatus: captureStatusCounts,
      assetType: assetTypeCounts,
      totalAssetBytes
    },
    coverage: {
      prototypeArchetypeCoverage,
      allPrototypeArchetypesCovered: CANONICAL_ARCHETYPES.every(a => prototypeArchetypeCoverage[a]),
      prototypeSamples: byKind.prototype || 0,
      chartSamples: byKind.chart || 0,
      urlSamples: byKind.url || 0,
      capturedSamples: capturedCount,
      nonCapturedSamples: pendingCount
    },
    samples: finalSamples
  };
  fs.writeFileSync(path.join(SPEC_DIR, 'index.json'), JSON.stringify(index, null, 2) + '\n', 'utf8');

  // 5) 写 fixtures.json
  const fixtures = buildFixtures();
  fs.writeFileSync(path.join(SPEC_DIR, 'fixtures.json'), JSON.stringify(fixtures, null, 2) + '\n', 'utf8');

  // 6) 写构建报告
  buildReport.finishedAt = new Date().toISOString();
  buildReport.counts = index.counts;
  buildReport.coverage = index.coverage;
  fs.writeFileSync(path.join(EVIDENCE_DIR, 'capture-report.json'), JSON.stringify(buildReport, null, 2) + '\n', 'utf8');

  process.stdout.write(
    `\nDone: samples=${finalSamples.length} captured=${capturedCount} pending=${pendingCount} -> ${path.relative(REPO_ROOT, SPEC_DIR)}\n`
  );
}

main().catch(e => {
  process.stderr.write(`build_visual_samples failed: ${e?.stack || e}\n`);
  process.exitCode = 1;
});
