// 列出所有「@Validated/@Valid + @RequestBody」且入参类型带默认组必填约束的接口，
// 用于判断哪些接口一旦开启校验就会因「只传部分字段」而 400。
//
// 为什么需要它：DTO 上写 @NotNull/@NotBlank 只表达了「这个字段应该有值」，
// 但同一个 Bo 常同时服务两类语义完全不同的接口：
//   1) 全字段提交（create/update/save）—— 前端会传全部必填项，开启校验安全
//   2) 动作操作（changeStatus/publish/audit）—— 前端只传 id + 动作字段，
//      此时 Bo 上其它字段的必填约束会把请求判为非法，接口直接 400
// 批量给 @RequestBody 加校验前必须先跑这个脚本分档，
// 确认落在哪一档，再决定是否开启。
//
// 约束是否带 groups = {...} 是关键分界：
//   带 groups → 只在 @Validated(XxxGroup.class) 指定时生效，裸 @Validated 不拦
//   不带 groups → 默认组就拦，前端少传字段即 400
//
// 用法：node scripts/security/scan-validated-bo.cjs [仓库根目录]
const fs = require('fs');
const path = require('path');

const ROOT = process.argv[2] || path.resolve(__dirname, '../../..');
const SKIP_DIRS = new Set(['target', 'node_modules', '.git', 'kkfileview']);

const files = [];
(function walk(dir) {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    if (SKIP_DIRS.has(entry.name)) continue;
    const p = path.join(dir, entry.name);
    if (entry.isDirectory()) walk(p);
    else if (entry.name.endsWith('.java')) files.push(p);
  }
})(ROOT);

// ---- 收集 Bo/DTO 的必填字段，标注是否只在指定分组下生效 ----
const boInfo = new Map();
for (const f of files) {
  const base = path.basename(f);
  if (!/Bo\.java$|DTO\.java$|Dto\.java$/.test(base)) continue;
  const src = fs.readFileSync(f, 'utf8');
  const required = [];
  // @NotNull/@NotBlank 后（允许中间夹杂其他注解）紧跟的字段声明
  const re = /@Not(?:Blank|Null)([^\n]*)\n(?:\s*@[^\n]*\n)*\s*private\s+[\w<>,\s.]+\s+(\w+)\s*;/g;
  let m;
  while ((m = re.exec(src))) {
    required.push({ field: m[2], grouped: /groups\s*=/.test(m[1] || '') });
  }
  if (required.length) boInfo.set(base.slice(0, -5), required);
}

// 接口路径里的动作性动词：这类接口前端通常只传 id，必须逐个核对载荷
const ACTION_RE = /(changeStatus|status|enable|disable|remove|delete|sort|use|restore|back|urge|cc|complete|submit|dataScope|auth|reset|publish|undeploy|copy|move|freeze|unfreeze|bind|unbind|audit|approve|reject|withdraw|ack|markAsRead|signup|reorder|updateAll|saveAll)/;
// 全字段型：新增/编辑整对象，前端表单会带齐必填项
const FULL_RE = /(create|add|insert|save|update|edit)$/;

const rows = [];
for (const f of files) {
  if (!f.endsWith('Controller.java')) continue;
  const lines = fs.readFileSync(f, 'utf8').split(/\r?\n/);
  for (let i = 0; i < lines.length; i++) {
    const m = lines[i].match(/@(Validated|Valid)\s+@RequestBody\s+(?:List<@Valid\s+)?([A-Z]\w+)/);
    if (!m) continue;
    const info = boInfo.get(m[2]);
    if (!info) continue;

    // @RequestBody 可能与映射注解分行，向上取 3 行找 URL
    let sig = lines[i];
    for (let j = i - 1; j >= 0 && j >= i - 3; j--) sig = lines[j] + ' ' + sig;
    const urlM = sig.match(/@(?:Put|Post|Patch|Delete)Mapping\((?:"([^"]*)"|value\s*=\s*"([^"]*)")/);
    const url = (urlM && (urlM[1] || urlM[2])) || '(类级路径)';

    const blocking = info.filter((x) => !x.grouped).map((x) => x.field);
    let risk;
    if (!blocking.length) risk = '低-约束仅在指定组生效';
    else if (ACTION_RE.test(url)) risk = '高-动作型接口';
    else if (FULL_RE.test(url)) risk = '低-全字段型接口';
    else risk = '中-需核对';

    rows.push({
      file: path.relative(ROOT, f).replace(/\\/g, '/'),
      line: i + 1,
      cls: path.basename(f, '.java'),
      url,
      bo: m[2],
      blocking,
      risk
    });
  }
}

const order = { '高-动作型接口': 0, '中-需核对': 1, '低-全字段型接口': 2, '低-约束仅在指定组生效': 3 };
rows.sort((a, b) => order[a.risk] - order[b.risk] || b.blocking.length - a.blocking.length);

for (const r of rows) {
  console.log(`[${r.risk}]\t${r.cls}\t${r.url}\t${r.bo}\t必填=[${r.blocking.join(',')}]`);
}
const high = rows.filter((r) => r.risk === '高-动作型接口').length;
const mid = rows.filter((r) => r.risk === '中-需核对').length;
console.log(`\n合计 ${rows.length} 处：动作型 ${high} / 需核对 ${mid} / 其余 ${rows.length - high - mid}`);
if (high) {
  console.log('\n动作型接口前端通常只传 id，批量开启校验前必须逐个核对实际载荷，');
  console.log('或为该接口单独建只含必要字段的 Bo —— 不要直接复用大 Bo。');
}
