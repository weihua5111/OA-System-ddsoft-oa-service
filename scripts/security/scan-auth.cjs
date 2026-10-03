/**
 * 扫描后端所有 Controller：统计「写操作（POST/PUT/DELETE）方法上没有权限注解」的接口。
 * 只做静态统计，不改任何文件。输出按模块聚合，便于判断影响面。
 */
const fs = require('node:fs');
const path = require('node:path');

const ROOT = process.cwd();
const SKIP_DIRS = new Set(['node_modules', 'target', '.git', 'dist', 'build']);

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

/** 判断某行是否是方法级 HTTP 映射注解 */
const WRITE_MAPPING = /@(Post|Put|Delete)Mapping/;
const AUTH = /@SaCheckPermission|@SaCheckRole/;
const IGNORE = /@SaIgnore|@Anonymous/;

const rows = [];
for (const f of files) {
  const src = fs.readFileSync(f, 'utf8');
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
    // 向上回溯该方法的注解块（到上一个空行/方法签名为止）
    let auth = classAuth;
    let ignore = classIgnore;
    for (let j = i - 1; j >= 0; j--) {
      const l = lines[j];
      if (/^\s*(public|private|protected)\s+/.test(l) && l.includes('(')) break;
      if (AUTH.test(l)) { auth = true; break; }
      if (IGNORE.test(l)) { ignore = true; break; }
    }
    // 找到映射后面的方法名与路径
    const m = lines[i].match(/@(Post|Put|Delete)Mapping(?:\(\s*"([^"]*)")?/);
    const mapping = m ? m[1].toUpperCase() : '?';
    const subPath = m && m[2] ? m[2] : '';
    let methodName = '';
    for (let k = i + 1; k < Math.min(i + 6, lines.length); k++) {
      const mm = lines[k].match(/public\s+[\w<>[\],. ?]+?\s+(\w+)\s*\(/);
      if (mm) { methodName = mm[1]; break; }
    }
    if (ignore) rows.push({ f, mapping, subPath, methodName, kind: 'IGNORE' });
    else if (!auth) rows.push({ f, mapping, subPath, methodName, kind: 'NOAUTH' });
  }
}

const rel = p => path.relative(ROOT, p).replace(/\\/g, '/');
const noauth = rows.filter(r => r.kind === 'NOAUTH');
const ign = rows.filter(r => r.kind === 'IGNORE');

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

fs.writeFileSync('tmp/noauth-write.json', JSON.stringify({ noauth: noauth.map(r => ({ ...r, f: rel(r.f) })), ign: ign.map(r => ({ ...r, f: rel(r.f) })) }, null, 2), 'utf8');
