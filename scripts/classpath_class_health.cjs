#!/usr/bin/env node
/**
 * classpath_class_health.cjs —— 后端启动失败「class 找不到/读不了」类问题的判据脚本
 *
 * 用法（在 D:\dev\oa-service 下）：
 *   "C:/Users/45113/.workbuddy/binaries/node/versions/22.22.2-6/node.exe" scripts/classpath_class_health.cjs
 *   "..." scripts/classpath_class_health.cjs InfrastructureRateLimiterConfig
 *
 * 用途：启动报 FileNotFoundException: class path resource [...] cannot be opened
 *      / IllegalStateException: Unable to read meta-data for class X
 *      / BeanDefinitionStoreException: I/O failure while processing configuration class
 *      时，先跑本脚本区分两种根因：
 *        A. 该 class 现在仍不存在 → 真缺类（源码/编译/模块依赖问题）
 *        B. 该 class 现在存在且完整 → 启动时它「还不存在」=编译未完成就 Run（撞车）
 *      顺便判断此刻 IDEA 是否仍在写 class。
 */
const fs = require('fs');
const path = require('path');

const MODULE_MAGIC = 0xcafebabe;

function walk(dir, out = []) {
  let entries = [];
  try {
    entries = fs.readdirSync(dir, { withFileTypes: true });
  } catch {
    return out;
  }
  for (const e of entries) {
    const p = path.join(dir, e.name);
    if (e.isDirectory()) walk(p, out);
    else if (e.name.endsWith('.class')) out.push(p);
  }
  return out;
}

function isHealthyClass(file) {
  try {
    const b = fs.readFileSync(file);
    if (b.length < 10) return { ok: false, why: `过小(${b.length}B)` };
    if (b.readUInt32BE(0) !== MODULE_MAGIC) return { ok: false, why: '头部非 cafebabe' };
    return { ok: true, major: b.readUInt16BE(6), size: b.length };
  } catch (e) {
    return { ok: false, why: '读取失败:' + e.message };
  }
}

function stamp(d) {
  const p = new Date(d);
  const z = n => String(n).padStart(2, '0');
  return `${p.getFullYear()}-${z(p.getMonth() + 1)}-${z(p.getDate())} ${z(p.getHours())}:${z(p.getMinutes())}:${z(p.getSeconds())}`;
}

const roots = fs
  .readdirSync('.')
  .filter(d => fs.existsSync(path.join(d, 'target', 'classes')));

console.log('=== 1. 全量 class 完整性 ===');
let total = 0;
const bad = [];
for (const r of roots) {
  for (const p of walk(path.join(r, 'target', 'classes'))) {
    total++;
    const h = isHealthyClass(p);
    if (!h.ok) bad.push([p, h.why]);
  }
}
console.log(`模块数 ${roots.length} / class 总数 ${total} / 异常 ${bad.length}`);
bad.slice(0, 10).forEach(([p, why]) => console.log('  ✗', why, p));

console.log('\n=== 2. 此刻是否仍在编译（近 20s 内写入的 class）===');
const cutoff = Date.now() - 20000;
const fresh = [];
for (const r of roots) {
  for (const p of walk(path.join(r, 'target', 'classes'))) {
    try {
      const st = fs.statSync(p);
      if (st.mtimeMs > cutoff) fresh.push([stamp(st.mtime), r]);
    } catch {
      /* 忽略 */
    }
  }
}
const byMod = {};
fresh.forEach(([, m]) => (byMod[m] = (byMod[m] || 0) + 1));
console.log(`近 20s 写入 ${fresh.length} 个 class`);
Object.entries(byMod)
  .sort((a, b) => b[1] - a[1])
  .slice(0, 8)
  .forEach(([m, n]) => console.log(`  ${n}\t${m}`));
if (fresh.length === 0) console.log('  ⇒ 编译已结束，可以 Run');

console.log('\n=== 3. 最后写入时间（全仓 Top5）===');
const all = [];
for (const r of roots) {
  for (const p of walk(path.join(r, 'target', 'classes'))) {
    try {
      const st = fs.statSync(p);
      all.push([st.mtimeMs, p]);
    } catch {
      /* 忽略 */
    }
  }
}
all.sort((a, b) => b[0] - a[0])
  .slice(0, 5)
  .forEach(([t, p]) => console.log('  ', stamp(t), p));
console.log('  当前时间', stamp(Date.now()));

const q = process.argv.slice(2);
if (q.length > 0) {
  console.log('\n=== 4. 指定类定位 ===');
  for (const name of q) {
    const simple = name.replace(/\.class$/, '') + '.class';
    let found = [];
    for (const r of roots) {
      const dir = path.join(r, 'target', 'classes');
      for (const p of walk(dir)) if (p.endsWith(path.normalize(simple).replace(/\\/g, '/'))) found.push(p);
    }
    if (found.length === 0) {
      const src = [];
      for (const r of fs.readdirSync('.')) {
        const sp = path.join(r, 'src', 'main', 'java', ...simple.split('/'));
        if (fs.existsSync(sp.replace(/\.class$/, '.java'))) src.push(sp.replace(/\.class$/, '.java'));
      }
      console.log(`✗ ${simple}: class 不存在${src.length ? `（源码在 ${src[0]}）` : '（全仓找不到源码！）'}`);
    } else {
      found.forEach(p => {
        const h = isHealthyClass(p);
        const st = fs.statSync(p);
        console.log(`${h.ok ? '✓' : '✗'} ${simple}  mtime=${stamp(st.mtime)}  ${h.ok ? `size=${h.size} major=${h.major}` : h.why}`);
      });
    }
  }
}

console.log('\n结论指引：指定类「现在存在且完整」+ 第2步显示编译已结束 ⇒ 上次失败是编译未完就 Run，直接重启即可。');