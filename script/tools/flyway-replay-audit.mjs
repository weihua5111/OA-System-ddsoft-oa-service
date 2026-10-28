#!/usr/bin/env node
/**
 * flyway-replay-audit.mjs —— 迁移脚本与线上库状态比对器
 *
 * 用途：Flyway 自动迁移开启前，判断每个待执行脚本的内容
 *   在目标库里「已应用 / 部分应用 / 未应用」，避免盲目重放造成
 *   主键冲突、约束重复创建、数据被覆盖。
 *
 * 判据来源（实时从库里导出，不靠人工判断）：
 *   - 表 / 列 / 索引 / 约束  → information_schema + pg_indexes + pg_constraint
 *   - sys_menu 权限点        → sys_menu.perms
 *
 * 用法：
 *   node scripts/flyway-replay-audit.mjs --meta=<live-meta.txt> --perms=<live-perms.txt> [--dir=<migrations目录>]
 *   node scripts/flyway-replay-audit.mjs --scan-only     # 只列出脚本声明的对象，不查库
 */
import fs from 'node:fs';
import path from 'node:path';

const args = process.argv.slice(2);
const arg = name => {
  const hit = args.find(a => a.startsWith(`--${name}=`));
  return hit ? hit.slice(name.length + 3) : null;
};
const has = name => args.includes(`--${name}`);

// 本脚本位于 <仓库根>/script/tools/，仓库根 = 上两级
const ROOT = path.resolve(import.meta.dirname, '..', '..');
const MIGRATIONS_DIR = arg('dir') || path.join(ROOT, 'script/ddl/postgresql/migrations');
const META_FILE = arg('meta');
const PERMS_FILE = arg('perms');

/** 已确认在历史表里执行过的脚本（Flyway flyway_schema_history） */
const EXECUTED = new Set([
  'V1.0.3__fe_wf_signal_log.sql',
  'V1.0.3.1__fe_wf_signal_log_id_seq.sql',
  'V20260727__fe_wf_model_add_model_step_json.sql',
  'V20260728__form_design_lifecycle_columns.sql',
  'V20260924__studio_ai_provider.sql'
]);

function stripComments(lines) {
  return lines.filter(l => !/^\s*--/.test(l));
}

function parseFile(file) {
  const raw = fs.readFileSync(file, 'utf8').split(/\r?\n/);
  const lines = stripComments(raw);
  const text = lines.join('\n');
  const decl = { tables: [], columns: [], indexes: [], constraints: [], perms: [], inserts: 0, deletes: 0, updates: 0, drops: [] };

  for (const m of text.matchAll(/CREATE\s+TABLE\s+(?:IF\s+NOT\s+EXISTS\s+)?([\w."]+)/gi)) {
    decl.tables.push(m[1].replace(/"/g, '').replace(/^public\./, ''));
  }
  for (const m of text.matchAll(/ALTER\s+TABLE\s+(?:ONLY\s+)?([\w."]+)\s+ADD\s+COLUMN\s+(?:IF\s+NOT\s+EXISTS\s+)?([\w"]+)/gi)) {
    decl.columns.push(`${m[1].replace(/"/g, '').replace(/^public\./, '')}.${m[2].replace(/"/g, '')}`);
  }
  for (const m of text.matchAll(/CREATE\s+(?:UNIQUE\s+)?INDEX\s+(?:CONCURRENTLY\s+)?(?:IF\s+NOT\s+EXISTS\s+)?([\w"]+)/gi)) {
    decl.indexes.push(m[1].replace(/"/g, ''));
  }
  for (const m of text.matchAll(/ADD\s+CONSTRAINT\s+([\w"]+)/gi)) {
    decl.constraints.push(m[1].replace(/"/g, ''));
  }
  for (const m of text.matchAll(/DROP\s+TABLE\s+(?:IF\s+EXISTS\s+)?([\w."]+)/gi)) {
    decl.drops.push(m[1].replace(/"/g, '').replace(/^public\./, ''));
  }
  // 权限点：INSERT INTO sys_menu ... '模块:页面:动作'
  for (const m of text.matchAll(/INSERT\s+INTO\s+sys_menu[\s\S]{0,600}?'([\w-]+:[\w.-]+:[\w.-]+)'/gi)) {
    decl.perms.push(m[1]);
  }
  decl.inserts = (text.match(/INSERT\s+INTO/gi) || []).length;
  decl.deletes = (text.match(/DELETE\s+FROM/gi) || []).length;
  decl.updates = (text.match(/^\s*UPDATE\s+/gim) || []).length;
  return decl;
}

function loadMeta() {
  const tables = new Set();
  const columns = new Set();
  const indexes = new Set();
  const constraints = new Set();
  if (!META_FILE || !fs.existsSync(META_FILE)) return { tables, columns, indexes, constraints, perms: new Set(), loaded: false };
  for (const line of fs.readFileSync(META_FILE, 'utf8').split(/\r?\n/)) {
    const [kind, name] = line.split('|');
    if (!kind || !name) continue;
    if (kind === 'T') tables.add(name);
    else if (kind === 'C') columns.add(name);
    else if (kind === 'I') indexes.add(name);
    else if (kind === 'K') constraints.add(name);
  }
  const perms = new Set();
  if (PERMS_FILE && fs.existsSync(PERMS_FILE)) {
    for (const line of fs.readFileSync(PERMS_FILE, 'utf8').split(/\r?\n/)) {
      const [id, perm] = line.split('|');
      if (perm) perms.add(perm);
    }
  }
  return { tables, columns, indexes, constraints, perms, loaded: true };
}

const meta = loadMeta();
const files = fs.existsSync(MIGRATIONS_DIR)
  ? fs.readdirSync(MIGRATIONS_DIR).filter(f => /^V.*\.sql$/i.test(f)).sort()
  : [];

const rows = [];
for (const f of files) {
  const decl = parseFile(path.join(MIGRATIONS_DIR, f));
  const hitTables = decl.tables.filter(t => meta.tables.has(t));
  const hitCols = decl.columns.filter(c => meta.columns.has(c));
  const hitIdx = decl.indexes.filter(i => meta.indexes.has(i));
  const hitCon = decl.constraints.filter(c => meta.constraints.has(c));
  const hitPerms = decl.perms.filter(p => meta.perms.has(p));
  const total = decl.tables.length + decl.columns.length + decl.indexes.length + decl.constraints.length + decl.perms.length;
  const hit = hitTables.length + hitCols.length + hitIdx.length + hitCon.length + hitPerms.length;

  let state;
  if (EXECUTED.has(f)) state = 'ALREADY';
  else if (total === 0) state = 'NO-OBJECT';
  else if (hit === total) state = 'APPLIED';
  else if (hit === 0) state = 'PENDING';
  else state = 'PARTIAL';

  rows.push({ f, state, total, hit, decl, hitTables, hitCols, hitIdx, hitCon, hitPerms });
}

const C = { ALREADY: '\x1b[36m', APPLIED: '\x1b[32m', PENDING: '\x1b[33m', PARTIAL: '\x1b[31m', 'NO-OBJECT': '\x1b[90m', RESET: '\x1b[0m' };
const LABEL = { ALREADY: '已执行', APPLIED: '已应用', PENDING: '未应用', PARTIAL: '部分应用', 'NO-OBJECT': '无对象声明' };

if (has('scan-only')) {
  for (const r of rows) {
    console.log(`${r.f}`);
    if (r.decl.tables.length) console.log(`   表: ${r.decl.tables.join(', ')}`);
    if (r.decl.columns.length) console.log(`   列: ${r.decl.columns.join(', ')}`);
    if (r.decl.indexes.length) console.log(`   索引: ${r.decl.indexes.join(', ')}`);
    if (r.decl.constraints.length) console.log(`   约束: ${r.decl.constraints.join(', ')}`);
    if (r.decl.perms.length) console.log(`   权限点: ${r.decl.perms.join(', ')}`);
    if (r.decl.drops.length) console.log(`   DROP: ${r.decl.drops.join(', ')}`);
    const dml = [];
    if (r.decl.inserts) dml.push(`INSERT×${r.decl.inserts}`);
    if (r.decl.updates) dml.push(`UPDATE×${r.decl.updates}`);
    if (r.decl.deletes) dml.push(`DELETE×${r.decl.deletes}`);
    if (dml.length) console.log(`   数据操作: ${dml.join(' ')}`);
  }
  process.exit(0);
}

const count = {};
for (const r of rows) count[r.state] = (count[r.state] || 0) + 1;

console.log('='.repeat(96));
console.log(`迁移脚本 vs 线上库状态比对   目录: ${MIGRATIONS_DIR}`);
console.log(`库元数据: ${meta.loaded ? '已加载' : '未加载（仅静态扫描）'}`);
console.log('='.repeat(96));
console.log(`总脚本 ${rows.length}  |  ` + Object.entries(count).map(([k, v]) => `${LABEL[k]}=${v}`).join('  '));

for (const state of ['ALREADY', 'APPLIED', 'PARTIAL', 'PENDING', 'NO-OBJECT']) {
  const list = rows.filter(r => r.state === state);
  if (!list.length) continue;
  console.log(`\n---- ${LABEL[state]} (${list.length}) ----`);
  for (const r of list) {
    const extra = [];
    if (r.decl.inserts) extra.push(`INSERT×${r.decl.inserts}`);
    if (r.decl.updates) extra.push(`UPDATE×${r.decl.updates}`);
    if (r.decl.deletes) extra.push(`DELETE×${r.decl.deletes}`);
    if (r.decl.drops.length) extra.push(`DROP:${r.decl.drops.join(',')}`);
    const missing = [];
    if (r.decl.tables.filter(t => !meta.tables.has(t)).length) missing.push(`缺表 ${r.decl.tables.filter(t => !meta.tables.has(t)).length}`);
    if (r.decl.columns.filter(c => !meta.columns.has(c)).length) missing.push(`缺列 ${r.decl.columns.filter(c => !meta.columns.has(c)).length}`);
    if (r.decl.indexes.filter(i => !meta.indexes.has(i)).length) missing.push(`缺索引 ${r.decl.indexes.filter(i => !meta.indexes.has(i)).length}`);
    if (r.decl.constraints.filter(c => !meta.constraints.has(c)).length) missing.push(`缺约束 ${r.decl.constraints.filter(c => !meta.constraints.has(c)).length}`);
    if (r.decl.perms.filter(p => !meta.perms.has(p)).length) missing.push(`缺权限点 ${r.decl.perms.filter(p => !meta.perms.has(p)).length}`);
    console.log(
      `${C[r.state]}${r.state.padEnd(11)}${C.RESET} ${r.f}  [命中 ${r.hit}/${r.total}]  ${extra.join(' ')}  ${missing.join(' ')}`
    );
  }
}
