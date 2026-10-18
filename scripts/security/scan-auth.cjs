#!/usr/bin/env node
/**
 * Controller 鉴权基线门禁（ratchet / 棘轮模式）。
 *
 * 背景
 *   2026-10 的安全审计反复出现同一类问题：某个 Controller「忘了加权限注解」，
 *   而这类缺陷在编译期、单测、Code Review 里都不会报错——只有人肉读代码才能发现。
 *   靠「每次审计全量扫一遍」治理，等于把安全性建立在审计频率上。
 *
 * 做法
 *   把「当前已知的无鉴权写接口」固化成基线文件，之后每次运行只关心**增量**：
 *   新增的无鉴权写接口会让门禁失败，已存在的不会（否则一上来就红，没人会看）。
 *   存量靠整改批次逐步减少，基线只减不增。
 *
 * 用法
 *   node scripts/security/scan-auth.cjs                  # 报告模式（默认，不改变任何文件）
 *   node scripts/security/scan-auth.cjs --update-baseline # 重新生成基线（仅在确认新增条目可接受时）
 *   node scripts/security/scan-auth.cjs --check           # 门禁模式：出现基线外的新条目则 exit 1
 *
 * 判定口径（与 docs/20261017-后端安全审计报告.md 第二节一致）
 *   - 只看写操作：@PostMapping / @PutMapping / @DeleteMapping / @PatchMapping。
 *     读接口（GET）是否要权限码取决于业务（公开列表 vs 敏感数据），无法一刀切，
 *     故不纳入门禁，由 IDOR 专项另行核查。
 *   - 方法级 @SaCheckPermission / @SaCheckRole / @SaCheckOr 视为已鉴权；
 *     类级注解对全部方法生效。
 *   - @SaIgnore / @Anonymous 视为「显式匿名」，单独统计，不进基线（它们是有意为之，
 *     但如果哪天想让它们也纳入管控，把 IGNORE 也计入 baseline 即可）。
 *
 * 已知局限
 *   - 纯正则 + 缩进回溯，不做 AST 解析。刻意保持零依赖、零构建，能在 pre-commit 里秒级跑完。
 *   - 无法识别「注解在接口默认方法上」「通过 AOP 动态加鉴权」等间接写法，
 *     这类情况会被误报为无鉴权——宁可误报，不可漏报。
 */
const fs = require('node:fs');
const path = require('node:path');

const ROOT = process.cwd();
const SKIP_DIRS = new Set(['node_modules', 'target', '.git', 'dist', 'build', 'logs', 'tmp']);
const BASELINE_FILE = path.join(ROOT, 'scripts/security/auth-baseline.json');

const args = process.argv.slice(2);
const MODE = args.includes('--check')
  ? 'check'
  : args.includes('--update-baseline')
    ? 'update'
    : 'report';

/** 递归收集 Java 文件 */
function walk(dir, out) {
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    if (e.isDirectory()) {
      if (SKIP_DIRS.has(e.name)) continue;
      walk(path.join(dir, e.name), out);
    } else if (e.name.endsWith('Controller.java')) {
      out.push(path.join(dir, e.name));
    }
  }
}

const files = [];
walk(ROOT, files);

/**
 * 去掉 Java 注释，保留字符串字面量与行号。
 *
 * 这一步是必须的：本项目大量 Javadoc 里会写「本接口用 @SaIgnore 显式放行」
 * 这类说明文字。若不先剥离注释，扫描器会把**注释里的注解名**当成真注解——
 * 既可能把已鉴权的类误判为匿名（假红），也可能把无鉴权的类误判为已鉴权（假绿，
 * 后者更危险：门禁显示通过，实际洞还在）。
 * 用等长空格替换、保留换行，使后续按行号回溯的位置关系不变。
 */
function stripComments(src) {
  const out = src.split('');
  let inBlock = false;
  let inLine = false;
  let inString = false;
  let inChar = false;
  for (let i = 0; i < src.length; i++) {
    const c = src[i];
    const next = src[i + 1];
    if (inLine) {
      if (c === '\n') inLine = false;
      else out[i] = ' ';
      continue;
    }
    if (inBlock) {
      if (c === '*' && next === '/') { out[i] = ' '; out[i + 1] = ' '; i++; inBlock = false; }
      else if (c !== '\n') out[i] = ' ';
      continue;
    }
    if (inString) {
      if (c === '\\') { i++; continue; }
      if (c === '"') inString = false;
      continue;
    }
    if (inChar) {
      if (c === '\\') { i++; continue; }
      if (c === "'") inChar = false;
      continue;
    }
    if (c === '/' && next === '/') { inLine = true; out[i] = ' '; continue; }
    if (c === '/' && next === '*') { inBlock = true; out[i] = ' '; out[i + 1] = ' '; i++; continue; }
    if (c === '"') inString = true;
    else if (c === "'") inChar = true;
  }
  return out.join('');
}

/** 判断某行是否是方法级 HTTP 映射注解 */
const WRITE_MAPPING = /@(Post|Put|Delete|Patch)Mapping/;
const AUTH = /@SaCheckPermission|@SaCheckRole|@SaCheckOr/;
const IGNORE = /@SaIgnore|@Anonymous/;

const rel = p => path.relative(ROOT, p).replace(/\\/g, '/');

const rows = [];
for (const f of files) {
  const src = stripComments(fs.readFileSync(f, 'utf8'));
  const lines = src.split(/\r?\n/);
  let classAuth = false;
  let classIgnore = false;
  for (const l of lines) {
    if (/public\s+class\s+/.test(l)) break;
    if (AUTH.test(l)) classAuth = true;
    if (IGNORE.test(l)) classIgnore = true;
  }

  for (let i = 0; i < lines.length; i++) {
    if (!WRITE_MAPPING.test(lines[i])) continue;
    // 向上回溯该方法的注解块（到上一个方法签名为止）
    let auth = classAuth;
    let ignore = classIgnore;
    for (let j = i - 1; j >= 0; j--) {
      const l = lines[j];
      if (/^\s*(public|private|protected)\s+/.test(l) && l.includes('(')) break;
      if (AUTH.test(l)) { auth = true; break; }
      if (IGNORE.test(l)) { ignore = true; break; }
    }
    // 找到映射后面的方法名与路径
    const m = lines[i].match(/@(Post|Put|Delete|Patch)Mapping(?:\(\s*"([^"]*)")?/);
    const mapping = m ? m[1].toUpperCase() : '?';
    const subPath = m && m[2] ? m[2] : '';
    let methodName = '';
    for (let k = i + 1; k < Math.min(i + 6, lines.length); k++) {
      const mm = lines[k].match(/public\s+[\w<>[\],. ?]+?\s+(\w+)\s*\(/);
      if (mm) { methodName = mm[1]; break; }
    }
    if (ignore) rows.push({ f, mapping, subPath, methodName, line: i + 1, kind: 'IGNORE' });
    else if (!auth) rows.push({ f, mapping, subPath, methodName, line: i + 1, kind: 'NOAUTH' });
  }
}

const noauth = rows.filter(r => r.kind === 'NOAUTH');
const ign = rows.filter(r => r.kind === 'IGNORE');

/**
 * 基线 key：文件 + 方法名。
 * 不用行号——行号会随任何一次无关编辑漂移，导致门禁噪音；
 * 方法名重名时（重载）退化为「方法名 + 映射路径」。
 */
function keyOf(r) {
  const file = rel(r.f);
  return r.methodName ? `${file}#${r.methodName}` : `${file}#${r.mapping} ${r.subPath}@${r.line}`;
}

function loadBaseline() {
  if (!fs.existsSync(BASELINE_FILE)) return null;
  try {
    const parsed = JSON.parse(fs.readFileSync(BASELINE_FILE, 'utf8'));
    return Array.isArray(parsed.entries) ? parsed : null;
  } catch (e) {
    console.error(`基线文件解析失败：${rel(BASELINE_FILE)}`);
    console.error(String(e.message || e));
    process.exit(2);
  }
}

if (MODE === 'update') {
  const payload = {
    _comment:
      'Controller 鉴权基线。由 scripts/security/scan-auth.cjs --update-baseline 生成，' +
      '记录「当前已知的无鉴权写接口」。此清单只允许变短：整改一个就删一条。' +
      '新增条目必须先确认是有意为之（例如公开投稿接口），否则应补 @SaCheckPermission。',
    generatedAt: new Date().toISOString(),
    total: noauth.length,
    entries: noauth.map(keyOf).sort(),
  };
  fs.mkdirSync(path.dirname(BASELINE_FILE), { recursive: true });
  fs.writeFileSync(BASELINE_FILE, JSON.stringify(payload, null, 2) + '\n', 'utf8');
  console.log(`基线已写入：${rel(BASELINE_FILE)}（${noauth.length} 条）`);
  process.exit(0);
}

if (MODE === 'check') {
  const baseline = loadBaseline();
  if (!baseline) {
    console.error(`缺少基线文件：${rel(BASELINE_FILE)}`);
    console.error('先执行：node scripts/security/scan-auth.cjs --update-baseline');
    process.exit(2);
  }
  const known = new Set(baseline.entries);
  const current = noauth.map(keyOf);
  const added = current.filter(k => !known.has(k));
  const removed = baseline.entries.filter(k => !current.includes(k));

  if (added.length > 0) {
    console.error(`✗ 发现 ${added.length} 个「基线外」的无鉴权写接口：`);
    for (const k of added) console.error(`    ${k}`);
    console.error('');
    console.error('处理方式二选一：');
    console.error('  1) 补 @SaCheckPermission("模块:资源:动作") —— 推荐');
    console.error('  2) 若确为公开接口，加 @SaIgnore 并说明理由，或更新基线');
    process.exit(1);
  }
  if (removed.length > 0) {
    console.log(`✓ 门禁通过；另有 ${removed.length} 条基线条目已整改，可执行 --update-baseline 收紧基线：`);
    for (const k of removed.slice(0, 20)) console.log(`    - ${k}`);
    if (removed.length > 20) console.log(`    ... 共 ${removed.length} 条`);
  } else {
    console.log(`✓ 门禁通过：${current.length} 个无鉴权写接口，与基线一致。`);
  }
  process.exit(0);
}

// 报告模式
console.log(`Controller 文件数：${files.length}`);
console.log(`无鉴权写接口：${noauth.length}`);
console.log(`显式匿名写接口(@SaIgnore)：${ign.length}`);
console.log('');
console.log('=== 显式匿名可写（最危险，无需登录）===');
for (const r of ign.slice(0, 40)) console.log(`  ${r.mapping} ${r.subPath}  ${r.methodName}  ${rel(r.f)}`);

console.log('');
console.log('=== 无鉴权写接口（登录即可调用）按模块聚合 ===');
const byDir = new Map();
for (const r of noauth) {
  const d = rel(r.f).split('/')[0];
  byDir.set(d, (byDir.get(d) || 0) + 1);
}
[...byDir.entries()].sort((a, b) => b[1] - a[1]).slice(0, 25).forEach(([d, n]) => console.log(`  ${n}\t${d}`));

console.log('');
console.log('=== 明细（前 60 条）===');
for (const r of noauth.slice(0, 60)) console.log(`  ${r.mapping} ${r.subPath}\t${r.methodName}\t${rel(r.f)}`);

const tmpDir = path.join(ROOT, 'tmp');
fs.mkdirSync(tmpDir, { recursive: true });
fs.writeFileSync(
  path.join(tmpDir, 'noauth-write.json'),
  JSON.stringify({ noauth: noauth.map(r => ({ ...r, f: rel(r.f) })), ign: ign.map(r => ({ ...r, f: rel(r.f) })) }, null, 2),
  'utf8',
);
console.log('');
console.log(`明细已写入：tmp/noauth-write.json`);
