// 全量核对清单：所有 @Validated @RequestBody 且入参类型带必填约束的写接口。
// 关键区分：约束是否带 groups = {...}。
//   带 groups → 只在 @Validated(Group.class) 指定的那个组下生效，裸 @Validated 不会拦
//   不带 groups → 默认组就拦，若前端只传部分字段就会 400
// 输出按风险排序，动作型接口（前端通常只传 id）风险最高。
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

// 收集 Bo 的必填字段，区分「默认组生效」与「仅在指定 groups 生效」
const boInfo = new Map();
for (const f of files) {
  if (!/Bo\.java$|DTO\.java$|Dto\.java$/.test(f)) continue;
  const src = fs.readFileSync(f, 'utf8');
  const required = [];
  let m;
  const re = /@Not(?:Blank|Null)([^\n]*)\n(?:\s*@[^\n]*\n)*\s*private\s+[\w<>,\s.]+\s+(\w+)\s*;/g;
  while ((m = re.exec(src))) {
    required.push({ field: m[2], grouped: /groups\s*=/.test(m[1] || '') });
  }
  if (required.length) boInfo.set(path.basename(f, '.java'), required);
}

const ACTION_RE = /(changeStatus|status|enable|disable|remove|delete|sort|use|restore|back|urge|cc|complete|submit|dataScope|auth|reset|publish|undeploy|copy|move|freeze|unfreeze|bind|unbind)$/;
const FULL_RE = /(create|add|insert|save|update|edit|submit)$/;

const rows = [];
for (const f of files) {
  if (!f.endsWith('Controller.java')) continue;
  const lines = fs.readFileSync(f, 'utf8').split(/\r?\n/);
  for (let i = 0; i < lines.length; i++) {
    const m = lines[i].match(/@(Validated|Valid)\s+@RequestBody\s+(\w+)/);
    if (!m || !boInfo.has(m[2])) continue;
    if (!/public\s/.test(lines[i])) continue;
    let sig = lines[i];
    for (let j = i - 1; j >= 0 && j >= i - 3; j--) sig = lines[j] + ' ' + sig;
    const pathM = sig.match(/@(?:Put|Post|Patch|Delete)Mapping\((?:"([^"]*)"|value\s*=\s*"([^"]*)")/);
    if (!pathM) continue;
    const url = pathM[1] || pathM[2] || '';
    const info = boInfo.get(m[2]);
    // 默认组下就拦的（无 groups 的约束）—— 这才是真风险
    const blocking = info.filter((x) => !x.grouped).map((x) => x.field);

    let risk;
    if (!blocking.length) risk = '低-约束仅在指定组生效';
    else if (ACTION_RE.test(url)) risk = '高-动作型接口';
    else if (FULL_RE.test(url)) risk = '低-全字段型接口';
    else risk = '中-需核对';

    rows.push({
      file: f.replace(ROOT + path.sep, ''),
      line: i + 1,
      cls: path.basename(f, '.java'),
      url: url || '(类级路径)',
      bo: m[2],
      blocking,
      risk
    });
  }
}

const order = { '高-动作型接口': 0, '中-需核对': 1, '低-全字段型接口': 2, '低-约束仅在指定组生效': 3 };
rows.sort((a, b) => order[a.risk] - order[b.risk] || b.blocking.length - a.blocking.length);

for (const r of rows) console.log(`[${r.risk}]\t${r.cls}\t${r.url}\t${r.bo}\t必填=[${r.blocking.join(',')}]`);
const high = rows.filter((r) => r.risk === '高-动作型接口').length;
const mid = rows.filter((r) => r.risk === '中-需核对').length;
console.log(`\n合计 ${rows.length} 处：动作型 ${high} / 需核对 ${mid} / 其余 ${rows.length - high - mid}`);
