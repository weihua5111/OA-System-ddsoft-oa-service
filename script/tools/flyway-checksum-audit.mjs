#!/usr/bin/env node
/**
 * flyway-checksum-audit.mjs —— 迁移脚本「应用后被改过」审计
 *
 * 背景：dev 环境的 application-dev.yml 把 validate-on-migrate 关掉了（省冷启动时间），
 *   于是「某个已经 apply 过的迁移文件后来被人改过」在开发机永远不会报警；
 *   一旦上生产（validate-on-migrate=true），Flyway 会因为 checksum 不一致直接拒绝启动。
 *
 * 判据：把本地文件按 Flyway 的算法算 CRC32（逐行、UTF-8、去掉首行 BOM、行间不加分隔符），
 *   与 flyway_schema_history.checksum 比对。算法通过「大多数行能对上」自证，对不上的即为真改动。
 *
 * 用法：
 *   node script/tools/flyway-checksum-audit.mjs                 # 直接从 oa-postgres 容器取历史表
 *   node script/tools/flyway-checksum-audit.mjs --history=<file> # 用导出的「version|script|checksum」文本
 *   node script/tools/flyway-checksum-audit.mjs --dir=<迁移目录>
 */
import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';
import { execFileSync } from 'node:child_process';

const args = process.argv.slice(2);
const arg = name => {
  const hit = args.find(a => a.startsWith(`--${name}=`));
  return hit ? hit.slice(name.length + 3) : null;
};

const ROOT = path.resolve(import.meta.dirname, '..', '..');
const MIGRATIONS_DIR = arg('dir') || path.join(ROOT, 'script/ddl/postgresql/migrations');
const CONTAINER = process.env.OA_PG_CONTAINER || 'oa-postgres';

/** java.util.zip.CRC32 → 32 位有符号整数，和 flyway_schema_history.checksum 同域 */
function flywayChecksum(text) {
  // Flyway 用 BufferedReader.readLine 分行：\r\n / \n / \r 都算换行；首行去掉 BOM
  const lines = text.replace(/^\uFEFF/, '').split(/\r\n|\n|\r/);
  // split 会在结尾换行后多出一个空串，等价于 BufferedReader 读到 null 结束 —— 去掉它
  if (lines.length > 1 && lines[lines.length - 1] === '') lines.pop();
  let crc = 0;
  for (const line of lines) {
    crc = zlib.crc32(Buffer.from(line, 'utf8'), crc >>> 0);
  }
  return crc | 0;
}

function loadHistory() {
  const file = arg('history');
  if (file) return fs.readFileSync(file, 'utf8');
  return execFileSync(
    'docker',
    ['exec', CONTAINER, 'psql', '-U', 'postgres', '-d', 'postgres', '-tAF', '|', '-c',
      'select version, script, checksum, success from flyway_schema_history order by installed_rank'],
    { encoding: 'utf8' }
  );
}

const rows = loadHistory()
  .split(/\r?\n/)
  .filter(Boolean)
  .map(l => {
    const [version, script, checksum, success] = l.split('|');
    return { version, script, checksum: checksum ? Number(checksum) : null, success };
  });

const files = new Map(fs.readdirSync(MIGRATIONS_DIR).filter(f => f.endsWith('.sql')).map(f => [f, f]));

const matched = [];
const drift = [];
const missingFile = [];
const notApplied = [];

for (const row of rows) {
  const file = files.get(row.script);
  if (!file) { missingFile.push(row); continue; }
  if (row.checksum === null) continue; // baseline 之类无 checksum 的行
  const actual = flywayChecksum(fs.readFileSync(path.join(MIGRATIONS_DIR, file), 'utf8'));
  (actual === row.checksum ? matched : drift).push({ ...row, actual });
}

const applied = new Set(rows.map(r => r.script));
for (const f of files.keys()) if (!applied.has(f)) notApplied.push(f);

console.log(`历史记录 ${rows.length} 条；文件 ${files.size} 个`);
console.log(`checksum 一致 ${matched.length} 条`);
console.log(`checksum 不一致 ${drift.length} 条${drift.length ? '  ← 这些文件在 apply 之后被改过，生产 validate 会拒绝启动' : ''}`);
for (const d of drift) console.log(`   ${d.script}  库内=${d.checksum}  实际=${d.actual}`);
console.log(`库里有记录、仓库里没有文件 ${missingFile.length} 条${missingFile.length ? '  ← 靠 ignore-migration-patterns ["*:missing"] 兜着' : ''}`);
for (const m of missingFile.slice(0, 20)) console.log(`   ${m.script}`);
console.log(`仓库里有、库里没有 ${notApplied.length} 个${notApplied.length ? '  ← 下次启动会执行' : ''}`);
for (const n of notApplied.sort()) console.log(`   ${n}`);

if (drift.length || missingFile.length) process.exitCode = 1;
