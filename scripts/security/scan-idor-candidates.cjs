#!/usr/bin/env node
/**
 * IDOR（对象级越权）候选端点清单生成器。
 *
 * 背景
 *   2026-10-17 审计第 2 批用「四要素」筛出 527 个疑似 IDOR 端点，但那份清单是
 *   一次性的人工筛查结果，无法随代码演进更新，也没法按「先修哪一批」排序。
 *   本脚本把它变成可重复执行的清单：每个端点输出「有没有权限码 / 有没有归属校验 /
 *   是否接收 id 或 userId」，并按风险分排序。
 *
 * 用法
 *   node scripts/security/scan-idor-candidates.cjs            # 控制台摘要 + 明细 JSON
 *   node scripts/security/scan-idor-candidates.cjs --module flowengine-admin-api
 *
 * 判定说明（刻意保守，宁可多报）
 *   - 高：写方法 + 接收 id/userId + 无权限码 + 无归属校验
 *   - 中：写方法 + 无权限码（对象不明）／读方法 + 接收 userId + 无权限码
 *   - 低：读方法 + 接收路径 id + 无权限码
 *   - 「归属校验」用关键词近似：LoginHelper / getUserId / currentUser / assertOwner /
 *     checkOwner / 校验归属。命中即视为有校验，可能误判为安全——所以低分区仍需人看。
 *
 * 局限
 *   - 正则近似，不解析 AST；无法识别「校验在 Service 层但方法名不含上述关键词」的情况。
 *   - 它产出的是「复核工单」，不是「漏洞清单」。请勿直接当结论使用。
 */
const fs = require('node:fs');
const path = require('node:path');

const ROOT = process.cwd();
const SKIP_DIRS = new Set(['node_modules', 'target', '.git', 'dist', 'build', 'logs', 'tmp']);
const moduleFilter = (() => {
  const i = process.argv.indexOf('--module');
  return i >= 0 ? process.argv[i + 1] : null;
})();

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

/** 去注释，保留字符串与行号（同 scan-auth.cjs，避免注释里的注解名被当成真注解） */
function stripComments(src) {
  const out = src.split('');
  let inBlock = false, inLine = false, inString = false, inChar = false;
  for (let i = 0; i < src.length; i++) {
    const c = src[i], next = src[i + 1];
    if (inLine) { if (c === '\n') inLine = false; else out[i] = ' '; continue; }
    if (inBlock) {
      if (c === '*' && next === '/') { out[i] = ' '; out[i + 1] = ' '; i++; inBlock = false; }
      else if (c !== '\n') out[i] = ' ';
      continue;
    }
    if (inString) { if (c === '\\') { i++; continue; } if (c === '"') inString = false; continue; }
    if (inChar) { if (c === '\\') { i++; continue; } if (c === "'") inChar = false; continue; }
    if (c === '/' && next === '/') { inLine = true; out[i] = ' '; continue; }
    if (c === '/' && next === '*') { inBlock = true; out[i] = ' '; out[i + 1] = ' '; i++; continue; }
    if (c === '"') inString = true; else if (c === "'") inChar = true;
  }
  return out.join('');
}

const MAPPING = /@(Get|Post|Put|Delete|Patch)Mapping(?:\(\s*(?:value\s*=\s*)?"([^"]*)"|\(\s*\{?\s*"([^"]*)")?/;
const AUTH = /@SaCheckPermission|@SaCheckRole|@SaCheckOr/;
const IGNORE = /@SaIgnore|@Anonymous/;
const OWNERSHIP = /LoginHelper|getUserId|getLoginId|currentUser|assertOwner|checkOwner|校验归属|归属校验/;
const ID_PARAM = /\b(userId|createBy|ownerId|targetUserId|assigneeId|executorId|memberId)\b/;

const files = [];
walk(ROOT, files);

const rel = p => path.relative(ROOT, p).replace(/\\/g, '/');
const rows = [];

for (const f of files) {
  const moduleName = rel(f).split('/')[0];
  if (moduleFilter && !moduleName.includes(moduleFilter)) continue;

  const lines = stripComments(fs.readFileSync(f, 'utf8')).split(/\r?\n/);
  let classAuth = false, classIgnore = false;
  for (const l of lines) {
    if (/public\s+class\s+/.test(l)) break;
    if (AUTH.test(l)) classAuth = true;
    if (IGNORE.test(l)) classIgnore = true;
  }

  for (let i = 0; i < lines.length; i++) {
    const mm = lines[i].match(MAPPING);
    if (!mm) continue;
    const verb = mm[1].toUpperCase();
    const subPath = mm[2] || mm[3] || '';

    // 方法声明：从映射行往下找第一条真正的声明（跳过中间可能夹着的其它注解）。
    // 不能直接取「第一个括号」，否则会把 @SaCheckPermission(...) 当成方法名。
    let declLine = -1;
    for (let k = i + 1; k < Math.min(i + 12, lines.length); k++) {
      if (/^\s*(public|private|protected)\s/.test(lines[k]) && lines[k].includes('(')) {
        declLine = k;
        break;
      }
    }
    if (declLine < 0) continue;

    // 注解可能写在映射之前，也可能写在映射与方法之间，两个方向都要看
    let auth = classAuth, ignore = classIgnore;
    for (let j = i - 1; j >= 0; j--) {
      const l = lines[j];
      if (/^\s*(public|private|protected)\s/.test(l) && l.includes('(')) break;
      if (AUTH.test(l)) { auth = true; break; }
      if (IGNORE.test(l)) { ignore = true; break; }
    }
    for (let j = i + 1; j < declLine; j++) {
      if (AUTH.test(lines[j])) auth = true;
      if (IGNORE.test(lines[j])) ignore = true;
    }

    // 方法签名（可能跨多行，直到 '{' 或 ';'）
    let sig = '';
    for (let k = declLine; k < Math.min(declLine + 12, lines.length); k++) {
      sig += lines[k] + ' ';
      if (/\)\s*(?:throws[^{]*)?\{/.test(lines[k])) break;
    }
    const nameMatch = sig.match(/^\s*(?:public|private|protected)\s+[\w<>\[\],.\s\?]+?\s+(\w+)\s*\(/);
    if (!nameMatch) continue;
    const methodName = nameMatch[1];

    // 方法体：从声明行起按花括号配平截取
    let depth = 0, started = false, body = '';
    for (let k = declLine; k < Math.min(declLine + 200, lines.length); k++) {
      for (const ch of lines[k]) {
        if (ch === '{') { depth++; started = true; }
        else if (ch === '}') depth--;
      }
      body += lines[k] + '\n';
      if (started && depth <= 0) break;
    }

    const hasIdPath = /\{[^}]+\}/.test(subPath);
    const hasUserIdParam = ID_PARAM.test(sig);
    const hasOwnership = OWNERSHIP.test(body) || OWNERSHIP.test(sig);
    const isWrite = verb !== 'GET';

    let score = 0;
    if (isWrite && (hasIdPath || hasUserIdParam) && !auth && !hasOwnership) score = 3;
    else if (isWrite && !auth && !hasOwnership) score = 2;
    else if (!isWrite && hasUserIdParam && !auth && !hasOwnership) score = 2;
    else if (!isWrite && hasIdPath && !auth) score = 1;

    if (score === 0) continue;

    rows.push({
      score,
      module: moduleName,
      file: rel(f),
      line: i + 1,
      verb,
      path: subPath,
      method: methodName,
      auth,
      ownership: hasOwnership,
      ignore,
    });
  }
}

const level = s => (s === 3 ? '高' : s === 2 ? '中' : '低');
rows.sort((a, b) => b.score - a.score || a.file.localeCompare(b.file) || a.line - b.line);

const byModule = new Map();
for (const r of rows) byModule.set(r.module, (byModule.get(r.module) || 0) + 1);

console.log(`Controller 文件数：${files.length}`);
console.log(`IDOR 候选端点：${rows.length}（高 ${rows.filter(r => r.score === 3).length} / 中 ${rows.filter(r => r.score === 2).length} / 低 ${rows.filter(r => r.score === 1).length}）`);
console.log('');
console.log('=== 按模块分布（前 25） ===');
[...byModule.entries()].sort((a, b) => b[1] - a[1]).slice(0, 25)
  .forEach(([m, n]) => console.log(`  ${String(n).padStart(5)}\t${m}`));
console.log('');
console.log('=== 高风险明细（前 60） ===');
for (const r of rows.filter(x => x.score === 3).slice(0, 60)) {
  console.log(`  ${r.verb} ${r.path || '/'}\t${r.method}\t${r.file}:${r.line}`);
}

const outDir = path.join(ROOT, 'tmp');
fs.mkdirSync(outDir, { recursive: true });
const outFile = path.join(outDir, 'idor-candidates.json');
fs.writeFileSync(outFile, JSON.stringify({
  generatedAt: new Date().toISOString(),
  total: rows.length,
  rows: rows.map(r => ({ ...r, level: level(r.score) })),
}, null, 2), 'utf8');
console.log('');
console.log(`明细已写入：${rel(outFile)}`);
