#!/usr/bin/env node
/**
 * PO ↔ 实表列一致性体检（MyBatis-Plus 幽灵列 / XML 旧列名）
 *
 * 背景
 * ----
 * MyBatis-Plus 会把 PO 的每个字段按「驼峰 → 下划线」拼进 SELECT/INSERT。
 * 如果 PO 里残留了**旧表结构**的字段（改名过的列、别名列、复制粘贴带来的字段），
 * 运行期就会报 `错误: 字段 "xxx" 不存在`，而代码看起来完全正常。
 * 20261022 oa-service 的 im_top_left_corner 就是这个坑（left_corner_id 等 7 个旧字段）。
 *
 * 但「PO 有实表没有的字段」≠「一定会炸」：本仓有些实体是多版本混合体
 * （如 SysUserEntity 同时承载历史扩展字段），代码用**显式 SQL 投影**绕开了 MP 自动 SELECT，
 * 于是这些字段根本不会进 SQL。所以本脚本做三档分级：
 *
 *   A 级 高危   PO 的 Mapper 被 Controller 链路用到，且调用了 BaseMapper 自动方法
 *               （selectList/selectById/insert/...）→ MP 会把不存在的列拼进 SQL，一调就炸
 *   B 级 潜在   Mapper 被 Controller 链路用到，但只走手写投影 → 现在不炸，
 *               一旦有人改成 selectList 就会炸
 *   C 级 死代码 Mapper 无人调用 → 不影响运行，可清理
 *
 * 另外扫 mapper 目录下的 XML 手写 SQL：引用了实表没有的列也算问题（按是否被调用分级）。
 *
 * 用法（一般由 script/verify-po-table-columns.sh 包装调用）：
 *   node script/tools/po-table-columns-check.mjs [repoRoot] [--all] [--no-xml]
 *
 *   --all     额外输出 B/C 级与缺表清单
 *   --no-xml  跳过 XML 手写 SQL 检查
 *
 * 退出码：0 = 无 A 级问题；1 = 有 A 级问题（可直接挂 CI）
 */
import { execFileSync, spawnSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';

const argv = process.argv.slice(2);
const repoRoot = path.resolve(argv.find((a) => !a.startsWith('--')) || process.cwd());
const SHOW_ALL = argv.includes('--all');
const CHECK_XML = !argv.includes('--no-xml');

// 跨平台：优先 PSQL_BIN，其次 PATH 里的 psql，最后回落 Windows 默认安装位（Git Bash 下用 /d/ 前缀）
const PSQL = process.env.PSQL_BIN
  || (process.platform === 'win32' ? 'D:/Program Files/PostgreSQL/18/bin/psql.exe' : 'psql');
const PGHOST = process.env.PGHOST || 'localhost';
const PGPORT = process.env.PGPORT || '5432';
const PGDATABASE = process.env.PGDATABASE || 'postgres';
const PGUSER = process.env.PGUSER || 'postgres';

const snake = (s) => s.replace(/([a-z0-9])([A-Z])/g, '$1_$2').toLowerCase();

/**
 * 取注解里第一个字符串字面量的值。
 * Java 字符串里可以写转义引号：`@TableField("\"type\"")` 表示列名就叫 `type`。
 * 早期实现用 `"([^"]+)"` 取值，遇到转义引号会截成 `\`（把 `type` 列误判成缺列），
 * 所以这里按 Java 字面量规则完整扫描再反转义。
 */
function annValue(ann, kind) {
  const re = new RegExp(`@(?:[\\w.]+\\.)?${kind}\\(\\s*(?:value\\s*=\\s*)?("(?:[^"\\\\]|\\\\.)*")`);
  const m = ann.match(re);
  if (!m) return null;
  const v = m[1].slice(1, -1).replace(/\\"/g, '"').replace(/\\\\/g, '\\');
  // PostgreSQL 里 `"type"` 就是列 type（带引号的标识符），比对时剥掉包裹引号
  return v.replace(/^"(.*)"$/, '$1');
}
const skipDirs = new Set(['target', '.git', 'node_modules', 'build', 'out']);
const REL = (f) => path.relative(repoRoot, f).replace(/\\/g, '/');

function walk(dir, out = []) {
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    if (skipDirs.has(e.name)) continue;
    const p = path.join(dir, e.name);
    if (e.isDirectory()) walk(p, out);
    else out.push(p);
  }
  return out;
}

// ---------------------------------------------------------------- 1. 实表列
function loadDbColumns() {
  const sql = "select table_name, column_name from information_schema.columns where table_schema='public'";
  const out = execFileSync(PSQL, ['-h', PGHOST, '-p', PGPORT, '-U', PGUSER, '-d', PGDATABASE, '-t', '-A', '-F', '\t', '-c', sql], {
    encoding: 'utf8',
    maxBuffer: 64 * 1024 * 1024,
  });
  const map = new Map();
  for (const line of out.split(/\r?\n/)) {
    if (!line.trim()) continue;
    const [t, c] = line.split('\t');
    if (!t) continue;
    if (!map.has(t)) map.set(t, new Set());
    map.get(t).add(c);
  }
  return map;
}

// ---------------------------------------------------------------- 2. 扫 Java
const classes = new Map(); // fqn -> info
const srcByFqn = new Map();

for (const file of walk(repoRoot).filter((f) => f.endsWith('.java'))) {
  const src = fs.readFileSync(file, 'utf8');
  const pkg = (src.match(/^package\s+([\w.]+);/m) || [, ''])[1];
  const clsMatch = src.match(/(?:public\s+)?(?:abstract\s+)?(class|interface|enum|record)\s+(\w+)/);
  if (!clsMatch) continue;
  const kind = clsMatch[1];
  const simple = clsMatch[2];
  const fqn = pkg ? `${pkg}.${simple}` : simple;

  // 字段：必须有显式访问修饰符，避免把 "return true;" 之类误判成字段。
  // 注解与字段之间可能夹注释行（// 或 /* */），要一并容忍，否则注解会归属到上一个字段。
  const fields = [];
  const re = /((?:(?:@[\w.]+(?:\([^)]*\))?|\/\/[^\n]*|\/\*[\s\S]*?\*\/)\s*)*)(public|private|protected)\s+(?:static\s+|final\s+|transient\s+|volatile\s+)*([\w.<>,\[\]\s?]+?)\s+(\w+)\s*(?:=[^;]*)?;/g;
  let m;
  while ((m = re.exec(src)) !== null) {
    const ann = m[1] || '';
    const type = (m[3] || '').trim();
    const name = m[4];
    if (name === 'serialVersionUID' || /\bstatic\b/.test(m[0]) || !type) continue;
    let col = null;
    let isColumn = true;
    // 注解可能写成全限定名：@com.baomidou.mybatisplus.annotation.TableField(exist = false)
    // 注意前缀是**多段**（com.baomidou.mybatisplus.annotation.），单段 (\w+\.)? 匹配不到
    if (/@(?:[\w.]+\.)?TableField\(/.test(ann)) {
      if (/exist\s*=\s*false/.test(ann)) isColumn = false;
      col = annValue(ann, 'TableField');
    }
    if (/@(?:[\w.]+\.)?TableId\(/.test(ann)) {
      col = annValue(ann, 'TableId');
    }
    fields.push({ name, type, col: col || snake(name), isColumn });
  }

  const ext = (src.match(/class\s+\w+(?:\s*<[^>]*>)?\s+extends\s+([\w.]+)/) || [, null])[1];
  const tm = src.match(/@TableName\(\s*(?:value\s*=\s*)?"([^"]+)"/);
  const base = src.match(/extends\s+BaseMapper<\s*(\w+)\s*>/);

  const info = {
    fqn,
    simple,
    pkg,
    kind,
    file: REL(file),
    table: tm ? tm[1] : null,
    fields,
    extends: ext ? ext.split('.').pop() : null,
    baseMapperPo: base ? base[1] : null,
    deps: [],
    isController: /@RestController|@Controller\b/.test(src),
    isMapper: kind === 'interface' && /extends\s+BaseMapper</.test(src),
    imports: (src.match(/^import\s+([\w.]+);/gm) || []).map((s) => s.replace(/^import\s+/, '').replace(/;$/, '')),
  };
  classes.set(fqn, info);
  srcByFqn.set(fqn, src);
}

const bySimple = new Map();
for (const [fqn, c] of classes) {
  if (!bySimple.has(c.simple)) bySimple.set(c.simple, []);
  bySimple.get(c.simple).push(fqn);
}
/**
 * 类型简单名 → 候选 FQN，按「import 优先 → 同包优先 → 全部候选」消歧。
 * 同名类跨包共存很常见（两个 SysUserMapper、两个 ImTopLeftCornerPO），
 * 不消歧就会把 A 包的 Mapper 当成 B 包的在用者，误判成活代码。
 */
function resolveIn(owner, typeName) {
  if (!owner) return bySimple.get(typeName) || [];
  const imported = (owner.imports || [])
    .filter((f) => f.endsWith('.' + typeName) && classes.has(f));
  if (imported.length) return imported;
  const samePkg = (bySimple.get(typeName) || []).filter((f) => classes.get(f).pkg === owner.pkg);
  if (samePkg.length) return samePkg;
  return bySimple.get(typeName) || [];
}
function resolve(typeName, fromPkg) {
  const cands = bySimple.get(typeName);
  if (!cands || !cands.length) return [];
  if (cands.length === 1) return cands;
  const same = cands.filter((f) => classes.get(f).pkg === fromPkg);
  return same.length ? same : cands;
}
for (const c of classes.values()) {
  for (const f of c.fields) {
    const base = f.type.replace(/<.*>/, '').trim();
    for (const dep of resolveIn(c, base)) c.deps.push(dep);
  }
}
// Mapper 的 BaseMapper<PO> 泛型参数也按 import 消歧
for (const c of classes.values()) {
  if (c.baseMapperPo) c.baseMapperPoFqn = (resolveIn(c, c.baseMapperPo)[0] || null);
}

// ---------------------------------------------------------------- 3. live 可达（从 Controller 出发）
const liveSet = new Set();
const queue = [];
for (const c of classes.values()) {
  if (c.isController) {
    liveSet.add(c.fqn);
    queue.push(c.fqn);
  }
}
while (queue.length) {
  const cur = classes.get(queue.shift());
  for (const d of cur.deps) {
    if (!liveSet.has(d)) {
      liveSet.add(d);
      queue.push(d);
    }
  }
}

// ---------------------------------------------------------------- 4. BaseMapper 自动方法调用点
const AUTO_METHODS = [
  'selectList', 'selectById', 'selectOne', 'selectPage', 'selectMaps', 'selectObjs', 'selectCount',
  'selectByMap', 'insert', 'updateById', 'deleteById', 'deleteBatchIds', 'deleteByMap', 'updateByMap',
];
/** mapper 全名 -> 是否在活代码里被调用了 BaseMapper 自动方法 */
const autoCallOfMapper = new Map();
for (const c of classes.values()) {
  if (!c.isMapper) continue;
  let usedInLive = false;
  let autoCalled = false;
  const hit = [];
  for (const other of classes.values()) {
    if (other.fqn === c.fqn) continue;
    if (!liveSet.has(other.fqn)) continue;
    const osrc = srcByFqn.get(other.fqn) || '';

    // 该文件里持有本 mapper 类型的变量名（字段 + 局部变量）
    // 同名类型要按「import 优先 → 同包优先」消歧，否则会把别的包的同名 Mapper 串进来
    const varNames = [];
    for (const f of other.fields) {
      const t = f.type.replace(/<.*>/, '').trim();
      if (resolveIn(other, t).includes(c.fqn)) varNames.push(f.name);
    }
    const localRe = new RegExp(`\\b${c.simple}\\s+(\\w+)\\s*[=;,)]`, 'g');
    let lm;
    while ((lm = localRe.exec(osrc)) !== null) varNames.push(lm[1]);
    if (!varNames.length) continue;
    usedInLive = true;
    for (const v of varNames) {
      for (const m of AUTO_METHODS) {
        if (new RegExp(`\\b${v}\\.${m}\\s*\\(`).test(osrc)) {
          autoCalled = true;
          hit.push(`${other.simple}.${v}.${m}()`);
          break;
        }
      }
      if (autoCalled) break;
    }
    if (autoCalled) break;
  }
  autoCallOfMapper.set(c.fqn, { usedInLive, autoCalled, hit });
}

// ---------------------------------------------------------------- 5. PO 列 vs 实表
function poColumns(po, includeExistFalse = false) {
  const cols = [];
  for (const f of po.fields) if (includeExistFalse || f.isColumn) cols.push({ ...f });
  let parent = po.extends ? bySimple.get(po.extends) : null;
  const seen = new Set();
  while (parent && parent.length) {
    const p = classes.get(parent[0]);
    if (!p || seen.has(p.fqn)) break;
    seen.add(p.fqn);
    if (p.table) {
      for (const f of p.fields) if (includeExistFalse || f.isColumn) cols.push({ ...f, from: p.fqn });
      break;
    }
    parent = p.extends ? bySimple.get(p.extends) : null;
  }
  return cols;
}

const dbCols = loadDbColumns();
const tierA = [];
const tierB = [];
const tierC = [];
const missingTables = [];

/** 谁在用这个 PO：Mapper + 直接持有 PO 的类，并区分活/死 */
function poUsers(po) {
  const mappers = [];
  for (const c of classes.values()) {
    if (c.isMapper && c.baseMapperPoFqn === po.fqn) mappers.push(c);
  }
  const directUsers = [];
  for (const c of classes.values()) {
    if (c.fqn === po.fqn) continue;
    if (c.fields.some((f) => resolveIn(c, f.type.replace(/<.*>/, '').trim()).includes(po.fqn))) directUsers.push(c);
  }
  const users = [...mappers, ...directUsers];
  return { mappers, users, liveUsers: users.filter((u) => liveSet.has(u.fqn)) };
}

for (const po of classes.values()) {
  if (!po.table) continue;
  if (!dbCols.has(po.table)) {
    missingTables.push({ table: po.table, file: po.file });
    continue;
  }
  const set = dbCols.get(po.table);
  const miss = poColumns(po).filter((c) => !set.has(c.col));
  if (!miss.length) continue;

  // 谁在用这个 PO
  const { mappers, users, liveUsers } = poUsers(po);
  const autoCalled = mappers.some((mp) => (autoCallOfMapper.get(mp.fqn) || {}).autoCalled);

  const item = {
    table: po.table,
    file: po.file,
    po: po.fqn,
    miss: miss.map((c) => `${c.name} -> ${c.col}`),
    usedBy: [...new Set(users.map((u) => u.fqn))],
    hit: mappers.flatMap((mp) => (autoCallOfMapper.get(mp.fqn) || {}).hit || []).slice(0, 3),
  };
  if (!liveUsers.length) tierC.push(item);
  else if (autoCalled) tierA.push(item);
  else tierB.push(item);
}

// ---------------------------------------------------------------- 5b. 补列候选
/**
 * 口径（20261022 用户确认）：**代码里有的字段，数据库一定要有**。
 * 上面 A/B/C 分级回答的是「现在会不会炸」；这里回答的是「该补哪些列」——
 * 把被 `@TableField(exist = false)` 摘掉、但活代码仍在读写的字段也算进来。
 * 死代码 PO 的同类字段单列，避免把几百列历史遗留一次性灌进库。
 */
const backfill = [];
const backfillDead = [];
for (const po of classes.values()) {
  if (!po.table || !dbCols.has(po.table)) continue;
  const set = dbCols.get(po.table);
  const miss = poColumns(po, true).filter((c) => !set.has(c.col));
  if (!miss.length) continue;
  const { liveUsers } = poUsers(po);
  const item = {
    table: po.table,
    file: po.file,
    po: po.fqn,
    miss: miss.map((c) => `${c.name}(${c.type}) -> ${c.col}`),
  };
  if (!liveUsers.length) {
    backfillDead.push(item);
    continue;
  }
  // 哪些字段在活代码里真的被写（setter 调用）
  const writes = [];
  for (const c of miss) {
    const setter = 'set' + c.name.charAt(0).toUpperCase() + c.name.slice(1);
    const hits = [];
    for (const u of liveUsers) {
      const osrc = srcByFqn.get(u.fqn) || '';
      if (new RegExp(`\\.${setter}\\s*\\(`).test(osrc)) hits.push(`${u.simple}.${setter}()`);
    }
    if (hits.length) writes.push(`${c.name}(${c.type}) -> ${c.col}   ← ${[...new Set(hits)].slice(0, 2).join(' , ')}`);
  }
  item.writes = writes;
  item.usedBy = [...new Set(liveUsers.map((u) => u.simple))].slice(0, 4);
  backfill.push(item);
}

// ---------------------------------------------------------------- 6. XML 手写 SQL（用数据库真相判定）
/**
 * 为什么不用静态解析 SQL：
 *   静态解析要同时应付 JOIN / 表别名 / &gt; 实体 / 函数名 / 输出别名，误报率极高
 *   （实测 51 条告警里大半是假的：JOIN、gt、lt、userId 都是解析器的错）；
 *   而 MyBatis 动态标签（if/where/set/trim/foreach）本来只有运行期才知道最终 SQL 长什么样。
 * 所以这里把每条 statement **渲染成一条可准备的 SQL**，交给 PostgreSQL PREPARE ——
 * 它报的「字段 xxx 不存在」(SQLSTATE 42703) 就是真问题，其余错误（类型推断、缺表等）一律忽略。
 *
 * 渲染约定：
 *   <if> 取「条件为真」的分支（保留内容）；<choose> 取第一个 <when>；
 *   <where>/<set> 还原成 WHERE/SET（去掉前导 AND/OR 与逗号）；<trim> 按 prefix/suffix 还原；
 *   <foreach> 按内含占位符个数展开成对应个数的 NULL（保持列数匹配）；
 *   #{param}/${param} 一律换成 NULL —— PREPARE 只解析不执行，不碰数据。
 */
const escapeRe = (s) => s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');

function decodeEntities(s) {
  return s
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&quot;/g, '"')
    .replace(/&apos;/g, "'")
    .replace(/&amp;/g, '&');
}

function renderMyBatis(body, fragments) {
  let s = body;
  s = s.replace(/<selectKey\b[\s\S]*?<\/selectKey>/gi, ' ');
  s = s.replace(/<include\s+refid="([^"]+)"\s*\/>/g, (_, rid) => fragments.get(rid) || ' ');
  s = s.replace(/<choose\b[^>]*>([\s\S]*?)<\/choose>/gi, (m, inner) => {
    const w = inner.match(/<when\b[^>]*>([\s\S]*?)<\/when>/i);
    return w ? w[1] : '';
  });
  s = s.replace(/<trim\b([^>]*)>([\s\S]*?)<\/trim>/gi, (m, attrs, inner) => {
    const prefix = (attrs.match(/prefix="([^"]*)"/) || [, ''])[1];
    const suffix = (attrs.match(/suffix="([^"]*)"/) || [, ''])[1];
    const pre = (attrs.match(/prefixOverrides="([^"]*)"/) || [, ''])[1];
    const suf = (attrs.match(/suffixOverrides="([^"]*)"/) || [, ''])[1];
    let out = inner;
    for (const alt of pre.split('|').map((x) => x.trim()).filter(Boolean)) {
      const re = new RegExp('^\\s*' + escapeRe(alt) + '\\s+', 'i');
      if (re.test(out)) { out = out.replace(re, prefix ? prefix + ' ' : ''); break; }
    }
    for (const alt of suf.split('|').map((x) => x.trim()).filter(Boolean)) {
      const re = new RegExp('\\s*' + escapeRe(alt) + '\\s*$', 'i');
      if (re.test(out)) { out = out.replace(re, suffix ? ' ' + suffix : ''); break; }
    }
    return out;
  });
  s = s.replace(/<where\b[^>]*>([\s\S]*?)<\/where>/gi, (m, inner) => ' WHERE ' + inner);
  s = s.replace(/<set\b[^>]*>([\s\S]*?)<\/set>/gi, (m, inner) => ' SET ' + inner);
  s = s.replace(/<if\b[^>]*>([\s\S]*?)<\/if>/gi, '$1');
  s = s.replace(/<foreach\b[^>]*>([\s\S]*?)<\/foreach>/gi, (m, inner) => {
    const n = (inner.match(/#[{][\s\S]*?[}]|\$\{[\s\S]*?\}/g) || []).length;
    return new Array(Math.max(n, 1)).fill('NULL').join(',');
  });
  s = s.replace(/<\/?[a-zA-Z][^>]*>/g, ' '); // 剩下的真标签
  s = decodeEntities(s);
  s = s.replace(/<!--[\s\S]*?-->/g, ' ');
  s = s.replace(/--[^\n]*/g, ' ');
  s = s.replace(/#[{][\s\S]*?[}]/g, 'NULL');
  s = s.replace(/\$\{[\s\S]*?\}/g, 'NULL');
  s = s.replace(/\bWHERE\s+(AND|OR)\b/gi, ' WHERE ');
  s = s.replace(/\bSET\s+,/gi, ' SET ');
  return s.replace(/\s+/g, ' ').trim();
}

function collectXmlStatements() {
  const stmts = [];
  const xmlFiles = walk(repoRoot).filter((f) => f.endsWith('.xml') && f.includes(`${path.sep}mapper${path.sep}`));
  for (const file of xmlFiles) {
    const src = fs.readFileSync(file, 'utf8');
    const ns = (src.match(/<mapper[^>]*namespace="([^"]+)"/) || [, null])[1];
    // <sql> 片段预取，供 <include> 内联（片段里的列同样要查）
    const fragments = new Map();
    for (const frag of src.match(/<sql\b[\s\S]*?<\/sql>/g) || []) {
      const fid = (frag.match(/id="([^"]+)"/) || [, null])[1];
      if (fid) fragments.set(fid, frag.replace(/<sql\b[^>]*>/, '').replace(/<\/sql>/, ''));
    }
    const list = src.match(/<(select|update|insert|delete)\b[\s\S]*?<\/\1>/g) || [];
    for (const st of list) {
      const type = (st.match(/^<(select|update|insert|delete)\b/) || [, 'select'])[1];
      const id = (st.match(/\bid="([^"]+)"/) || [, '?'])[1];
      const body = st.replace(new RegExp(`^<${type}\\b[^>]*>`), '').replace(new RegExp(`</${type}>$`), '');
      const sql = renderMyBatis(body, fragments);
      if (!sql) continue;
      const tm = sql.match(/\b(?:from|into|update)\s+([A-Za-z_][\w$]*)/i);
      stmts.push({ file: REL(file), id, type, ns, sql, table: tm ? tm[1] : '?' });
    }
  }
  return stmts;
}

/** 把所有 statement 丢给 PG PREPARE，取回每条报出的 SQLSTATE / 错误信息 */
function runPrepareChecks(stmts) {
  const blocks = stmts.map((s, i) => {
    const lit = s.sql.replace(/'/g, "''");
    return `DO $chk$\nBEGIN\n  EXECUTE 'PREPARE po_chk_${i} AS ${lit}';\nEXCEPTION WHEN OTHERS THEN\n  RAISE NOTICE 'CHK|${i}|%|%', SQLSTATE, SQLERRM;\nEND $chk$;\n`;
  });
  const res = spawnSync(PSQL, ['-h', PGHOST, '-p', PGPORT, '-U', PGUSER, '-d', PGDATABASE, '-f', '-'], {
    input: blocks.join('\n'),
    encoding: 'utf8',
    maxBuffer: 256 * 1024 * 1024,
  });
  const text = (res.stderr || '') + '\n' + (res.stdout || '');
  const errs = new Map();
  for (const line of text.split(/\r?\n/)) {
    const m = line.match(/CHK\|(\d+)\|([0-9A-Z]{5})\|(.*)$/);
    if (m) errs.set(Number(m[1]), { state: m[2], msg: m[3].trim() });
  }
  return errs;
}

const xmlIssues = [];
if (CHECK_XML) {
  const stmts = collectXmlStatements();
  const errs = runPrepareChecks(stmts);
  stmts.forEach((s, i) => {
    const e = errs.get(i);
    if (!e || e.state !== '42703') return; // 只有「列不存在」是真问题
    const cm = e.msg.match(/(?:column|字段)\s+"?([^"\s]+)"?\s+(?:does not exist|不存在)/i);
    const miss = cm ? [cm[1]] : [e.msg];

    // 该 statement 是否在活代码里被调用
    let calledInLive = false;
    if (s.ns && classes.has(s.ns)) {
      for (const c of classes.values()) {
        if (!liveSet.has(c.fqn)) continue;
        const osrc = srcByFqn.get(c.fqn) || '';
        if (!c.imports.includes(s.ns) && !c.fields.some((f) => resolveIn(c, f.type.replace(/<.*>/, '').trim()).includes(s.ns))) continue;
        if (new RegExp(`\\.${s.id}\\s*\\(`).test(osrc)) {
          calledInLive = true;
          break;
        }
      }
    }
    xmlIssues.push({ file: s.file, id: s.id, type: s.type, table: s.table, ns: s.ns, miss, calledInLive });
  });
}

// ---------------------------------------------------------------- 输出
const out = (s = '') => console.log(s);
out('==============================================================');
out(' PO ↔ 实表列一致性体检');
out(` 仓库: ${repoRoot}`);
out(` 数据库: ${PGUSER}@${PGHOST}:${PGPORT}/${PGDATABASE}（${dbCols.size} 张表）`);
out('==============================================================');

out();
out(`【A 级 · 高危】${tierA.length} 处 —— 活代码调用了 MP 自动方法，一调就报「列不存在」`);
for (const it of tierA) {
  out(`  ✗ 表 ${it.table}`);
  out(`      PO   ${it.file}`);
  out(`      缺失 ${it.miss.join(', ')}`);
  if (it.hit.length) out(`      触发点 ${it.hit.join('  ')}`);
  if (it.usedBy.length) out(`      被用 ${it.usedBy.slice(0, 4).join(', ')}${it.usedBy.length > 4 ? ' …' : ''}`);
}

const xmlLive = xmlIssues.filter((x) => x.calledInLive);
out();
out(`【A 级 · 高危】XML 手写 SQL 引用不存在的列 ${xmlLive.length} 处`);
for (const it of xmlLive) {
  out(`  ✗ ${it.file}  <${it.type} id="${it.id}">  表 ${it.table}`);
  out(`      缺失 ${it.miss.join(', ')}`);
}

if (SHOW_ALL) {
  out();
  out(`【补列候选 · 活代码】${backfill.length} 张表 —— 代码里有、实表没有的字段（补列后可恢复映射）`);
  for (const it of backfill) {
    out(`  ○ 表 ${it.table}   ${it.file}`);
    for (const m of it.miss) out(`      ${m}`);
    if (it.writes && it.writes.length) {
      out(`      活代码在写：`);
      for (const w of it.writes) out(`        ${w}`);
    }
    if (it.usedBy && it.usedBy.length) out(`      被用 ${it.usedBy.join(', ')}`);
  }
  out();
  out(`【补列候选 · 死代码】${backfillDead.length} 张表 —— 无人调用，历史遗留，可放一靠`);
  for (const it of backfillDead) {
    out(`  ○ 表 ${it.table}   ${it.file}`);
    out(`      缺失 ${it.miss.join(', ')}`);
  }
  out();
  out(`【B 级 · 潜在】${tierB.length} 处 —— 活代码在用，但目前只走手写投影，改成 selectList 就会炸`);
  for (const it of tierB) {
    out(`  ○ 表 ${it.table}  ${it.file}`);
    out(`      缺失 ${it.miss.join(', ')}`);
  }
  out();
  out(`【C 级 · 死代码】${tierC.length} 处 —— 无人调用，不影响运行，可清理`);
  for (const it of tierC) {
    out(`  ○ 表 ${it.table}  ${it.file}`);
    out(`      缺失 ${it.miss.join(', ')}`);
  }
  out();
  out(`【XML 死代码】${xmlIssues.length - xmlLive.length} 处 —— statement 无人调用`);
  for (const it of xmlIssues.filter((x) => !x.calledInLive)) {
    out(`  ○ ${it.file}  <${it.type} id="${it.id}">  表 ${it.table}`);
    out(`      缺失 ${it.miss.join(', ')}`);
  }
  out();
  out(`【表不存在】${missingTables.length} 张 PO 指向的表在本库没有（通常是该模块未部署，不算问题）`);
  const byTable = new Map();
  for (const m of missingTables) {
    if (!byTable.has(m.table)) byTable.set(m.table, []);
    byTable.get(m.table).push(m.file);
  }
  for (const [t, list] of byTable) out(`      ${t}  ← ${list.length} 个 PO`);
}

out();
out(tierA.length || xmlLive.length ? '❌ 存在 A 级问题，需要修' : '✅ 活代码无 A 级问题');
process.exit(tierA.length || xmlLive.length ? 1 : 0);
