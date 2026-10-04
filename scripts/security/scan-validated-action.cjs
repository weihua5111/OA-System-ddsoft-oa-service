// 找「动作型接口被误加 @Validated」的回归：
// 路径里带动作语义（status/enable/disable/remove/delete/sort/use/restore/back/cc/urge...）
// 却复用了带必填字段的大 Bo —— 这类接口前端通常只传 id/status，必然 400。
const fs = require('fs');
const path = require('path');

const ROOT = process.argv[2] || 'D:/dev/oa-service';
const files = [];
(function walk(d) {
  for (const e of fs.readdirSync(d, { withFileTypes: true })) {
    if (e.name === 'target' || e.name === '.git') continue;
    const p = path.join(d, e.name);
    if (e.isDirectory()) walk(p);
    else if (e.name.endsWith('.java')) files.push(p);
  }
})(ROOT);

const boRequired = new Map();
for (const f of files) {
  if (!/Bo\.java$|DTO\.java$|Dto\.java$/.test(f)) continue;
  const src = fs.readFileSync(f, 'utf8');
  const required = [];
  let m;
  const re = /@Not(?:Blank|Null)[^\n]*\n(?:\s*@[^\n]*\n)*\s*private\s+[\w<>,\s.]+\s+(\w+)\s*;/g;
  while ((m = re.exec(src))) required.push(m[1]);
  if (required.length) boRequired.set(path.basename(f, '.java'), required);
}

const ACTION = /\/(changeStatus|status|enable|disable|remove|delete|sort|use|restore|back|urge|cc|complete|submit|dataScope)$/;
const out = [];
for (const f of files) {
  if (!f.endsWith('Controller.java')) continue;
  const lines = fs.readFileSync(f, 'utf8').split(/\r?\n/);
  for (let i = 0; i < lines.length; i++) {
    const m = lines[i].match(/@(Validated|Valid)\s+@RequestBody\s+(\w+)/);
    if (!m || !boRequired.has(m[2])) continue;
    if (!/public\s/.test(lines[i])) continue;
    let sig = lines[i];
    for (let j = i - 1; j >= 0 && j >= i - 3; j--) sig = lines[j] + ' ' + sig;
    const pathM = sig.match(/@(?:Put|Post|Patch|Delete)Mapping\((?:"([^"]*)"|value\s*=\s*"([^"]*)")/);
    if (!pathM) continue;
    const url = pathM[1] || pathM[2];
    if (!ACTION.test(url)) continue;
    out.push({ file: f.replace(ROOT + path.sep, ''), line: i + 1, url, bo: m[2], required: boRequired.get(m[2]) });
  }
}

for (const s of out) console.log(`${s.file}:${s.line}\t${s.url}\t${s.bo} 必填=[${s.required.join(',')}]`);
console.log(`\n共 ${out.length} 处动作型接口带必填校验`);
