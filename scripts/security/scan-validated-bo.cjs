// 筛查「@Validated + 复用大 Bo」型回归：
// 若某个方法所在 Controller 用的 Bo 存在 @NotBlank/@NotNull 字段，
// 就到前端找该接口的调用点，看实际载荷是否覆盖了这些必填字段。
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

// 1. 收集每个 Bo 的必填字段
const boRequired = new Map();
for (const f of files) {
  const src = fs.readFileSync(f, 'utf8');
  const cls = path.basename(f, '.java');
  if (!/Bo\.java$|DTO\.java$|Dto\.java$/.test(f)) continue;
  const required = [];
  const re = /@NotBlank[^\n]*\n(?:\s*@[^\n]*\n)*\s*private\s+[\w<>,\s.]+\s+(\w+)\s*;/g;
  let m;
  while ((m = re.exec(src))) required.push(m[1]);
  const re2 = /@NotNull[^\n]*\n(?:\s*@[^\n]*\n)*\s*private\s+[\w<>,\s.]+\s+(\w+)\s*;/g;
  while ((m = re2.exec(src))) if (!required.includes(m[1])) required.push(m[1]);
  if (required.length) boRequired.set(cls, required);
}

// 2. 找出所有带 @Validated 且入参非集合的 write 方法
// 注意：@PostMapping 常写在 @RequestBody 所在方法的上方一两行，
// 不能顺着往下找第一处 mapping，否则会把「上一方法」的路径配到本方法上。
const suspects = [];
for (const f of files) {
  if (!f.endsWith('Controller.java')) continue;
  const lines = fs.readFileSync(f, 'utf8').split(/\r?\n/);
  for (let i = 0; i < lines.length; i++) {
    const m = lines[i].match(/@(Validated|Valid)\s+@RequestBody\s+(\w+)/);
    if (!m) continue;
    const bo = m[2];
    if (!boRequired.has(bo)) continue;
    if (/List<|Collection<|\[\]/.test(lines[i])) continue;
    // 方法声明必须与 @RequestBody 同一行（Java 允许换行，但项目里未出现过）
    if (!/public\s/.test(lines[i])) continue;
    // 往上找最近的方法签名，确认这是 write 方法
    let sig = lines[i];
    for (let j = i - 1; j >= 0 && j >= i - 3; j--) sig = lines[j] + ' ' + sig;
    if (!/@(Put|Post|Patch|Delete)Mapping/i.test(sig)) continue;
    const pathM = sig.match(/@(?:Put|Post|Patch|Delete)Mapping\((?:"([^"]*)"|value\s*=\s*"([^"]*)")/);
    suspects.push({ file: f, line: i + 1, bo, required: boRequired.get(bo), path: pathM ? pathM[1] || pathM[2] : '(未写路径)' });
  }
}

for (const s of suspects) {
  console.log(`${s.file.replace(ROOT + path.sep, '')}:${s.line}\t${s.path}\t${s.bo} 必填=[${s.required.join(',')}]`);
}
console.log(`\n共 ${suspects.length} 处需人工核对前端载荷`);
