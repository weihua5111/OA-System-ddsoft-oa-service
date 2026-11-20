// 20261115-chenweihua B3 冒烟证据真值抽查：契约形状 + DB 真值计数 + 分页/排序口径。
// 证据文件由 indicator-smoke.ps1 落盘（无 BOM UTF-8）。用法：node script/seed/check-b3-truth.mjs
import fs from 'node:fs';
import { fileURLToPath } from 'node:url';

// 证据目录与本脚本同级的 script/smoke-out，按脚本位置推导，不再写死本机盘符
const dir = fileURLToPath(new URL('../smoke-out/', import.meta.url));
const rd = n => JSON.parse(fs.readFileSync(dir + n, 'utf8').replace(/^\uFEFF/, ''));
let fail = 0;
const ok = (cond, msg) => {
  console.log((cond ? 'PASS ' : 'FAIL ') + msg);
  if (!cond) fail++;
};
const isNum = v => typeof v === 'number' && Number.isFinite(v);

// ---- 对标：嵌套契约 + number ----
{
  const d = rd('b3-assess-benchmark.json').data;
  ok(Array.isArray(d) && d.length === 8, `benchmark 8 行（实际 ${d.length}）`);
  const r = d[0];
  ok(r.vsTarget && isNum(r.vsTarget.value) && isNum(r.vsTarget.target) && isNum(r.vsTarget.dev),
    'benchmark.vsTarget 嵌套 {value,target,dev} 全 number');
  ok(r.vsHistory && isNum(r.vsHistory.value) && isNum(r.vsHistory.last) && isNum(r.vsHistory.yoy),
    'benchmark.vsHistory 嵌套 {value,last,yoy} 全 number');
  ok(r.vsRisk && isNum(r.vsRisk.value) && isNum(r.vsRisk.risk) && isNum(r.vsRisk.margin),
    'benchmark.vsRisk 嵌套 {value,risk,margin} 全 number');
  ok(!('vsTargetValue' in r), 'benchmark 无平铺残留键 vsTargetValue');
  ok(d.every(x => Math.abs(x.vsRisk.risk - Math.round(x.vsTarget.target * 0.9 * 100) / 100) < 1e-9),
    'benchmark risk = round(target*0.9, 2)');
}

// ---- 元监控：6 字段全 number ----
{
  const d = rd('b3-alert-meta.json').data;
  const keys = ['precision', 'recall', 'falseRate', 'coverage', 'missed', 'detected'];
  ok(keys.every(k => isNum(d[k])), `alertMeta 六字段全 number：${JSON.stringify(d)}`);
  ok(Math.abs(d.falseRate - (100 - d.precision)) < 0.011, 'alertMeta falseRate = 100 - precision');
  ok(d.precision >= 0 && d.precision <= 100 && d.recall >= 0 && d.recall <= 100, 'alertMeta 比率在 0~100');
}

// ---- 质量汇总：DB 真值 62/16，closeRate=25.8 ----
{
  const d = rd('b3-quality-summary.json').data;
  ok(d.totalIssues === 62, `qualitySummary.totalIssues=62（实际 ${d.totalIssues}）`);
  ok(d.closed === 16, `qualitySummary.closed=16（实际 ${d.closed}）`);
  ok(d.closeRate === 25.8, `qualitySummary.closeRate=25.8（实际 ${d.closeRate}）`);
  ok(isNum(d.newToday), 'qualitySummary.newToday number');
  ok(Array.isArray(d.matrix) && d.matrix.length === 130, `qualitySummary.matrix 130 行（实际 ${d.matrix?.length}）`);
  const natures = ['及时性', '完整性', '合理性', '一致性'];
  const lamps = ['red', 'yellow', 'green', 'gray'];
  ok(natures.every(n => lamps.every(l => isNum(d.counts?.[n]?.[l]))), 'qualitySummary.counts 四性×四灯全 number');
}

// ---- 规则/告警结果/工单：全量计数 ----
{
  const rules = rd('b3-alert-rules.json').data;
  ok(rules.total === 23 && rules.list.length === 23, `alertRules 全量 23（实际 total=${rules.total} list=${rules.list.length}）`);
  ok(isNum(rules.list[0].templateId) && isNum(rules.list[0].levels), 'alertRule.templateId/levels number');
  const th = rules.list[0].thresholds;
  ok(th && ['good', 'normal', 'watch', 'warn'].every(k => isNum(th[k])), 'alertRule.thresholds 四键全 number');

  const res = rd('b3-alert-results.json').data;
  ok(res.total === 345, `alertResults total=345（实际 ${res.total}）`);
  ok(res.list[0].level === 'warn', `alertResults 灯色排序首位 warn（实际 ${res.list[0].level}）`);
  ok(isNum(res.list[0].value) && isNum(res.list[0].dev) && isNum(res.list[0].streak), 'alertResult.value/dev/streak number');

  const warn = rd('b3-alert-results-filter-warn.json').data;
  ok(warn.list.every(r => r.level === 'warn'), `alertResults level=warn 过滤生效（${warn.list.length} 条）`);

  const tickets = rd('b3-tickets.json').data;
  ok(tickets.total === 12 && tickets.list.length === 12, `tickets 全量 12（实际 ${tickets.total}）`);
  ok(tickets.list.every(t => Array.isArray(t.flow) && t.flow.length === 4), 'tickets 每单 flow 四步');
  ok(tickets.list.every(t => typeof t.awaitConfirm === 'boolean'), 'tickets.awaitConfirm boolean');
}

// ---- 分页/排序 ----
{
  const rp = rd('b3-alert-rules-paged.json').data;
  ok(rp.total === 23 && rp.list.length === 5, `alertRules 分页 total=23 list=5（实际 ${rp.total}/${rp.list.length}）`);
  const ap = rd('b3-alert-results-paged.json').data;
  ok(ap.total === 345 && ap.list.length === 10, `alertResults 分页 total=345 list=10（实际 ${ap.total}/${ap.list.length}）`);
  const qp = rd('b3-quality-issues-paged.json').data;
  ok(qp.total === 62 && qp.list.length === 10, `qualityIssues 分页 total=62 list=10（实际 ${qp.total}/${qp.list.length}）`);
  const tp = rd('b3-tickets-paged.json').data;
  ok(tp.total === 12 && tp.list.length === 5, `tickets 分页 total=12 list=5（实际 ${tp.total}/${tp.list.length}）`);
  const so = rd('b3-alert-results-sort.json').data;
  const cycles = so.list.map(r => r.cycle);
  const desc = cycles.every((c, i) => i === 0 || cycles[i - 1] >= c);
  ok(desc, `alertResults sort=cycle desc 页内降序：${cycles.join(',')}`);
  const all = rd('b3-alert-results.json').data.list.map(r => r.cycle);
  ok(cycles[0] === all.sort().reverse()[0], 'alertResults 排序后首条 cycle = 全局最大 cycle');
}

// ---- 首页/实时/目标/考核/待办/场景/订阅 ----
{
  const home = rd('b3-home-summary.json').data;
  ok(isNum(home.rate) && home.demoCount === 0, `homeSummary rate number 且 demoCount=0（rate=${home.rate}）`);
  ok(Array.isArray(home.deptStats) && home.deptStats.every(s => isNum(s.warn) && isNum(s.qRed)), 'homeSummary.deptStats 数值 number');
  ok(Array.isArray(home.unitIngest) && home.unitIngest.every(u => isNum(u.rate)), 'homeSummary.unitIngest.rate number');

  const rt = rd('b3-realtime.json').data;
  ok(rt.length === 5, `realtime 5 项（实际 ${rt.length}）`);
  ok(rt.every(r => isNum(r.value) && isNum(r.yoy) && Array.isArray(r.curve) && r.curve.length === 24 && r.curve.every(isNum)),
    'realtime value/yoy number，curve 24 点全 number');

  const tg = rd('b3-targets.json').data;
  ok(tg.every(t => Array.isArray(t.plan) && t.plan.length === 12 && t.plan.every(isNum)), `targets ${tg.length} 行 plan 恰好 12 项全 number`);
  ok(tg.every(t => isNum(t.target) && isNum(t.precision) && isNum(t.dir)), 'targets target/precision/dir number');

  const as = rd('b3-assess-scores.json').data;
  ok(as.length === 5, `assess 5 行（实际 ${as.length}）`);
  ok(as.every((r, i) => r.rank === i + 1), 'assess rank 1..5 连续');
  ok(as.every(r => Math.abs(r.total - Math.round((r.eff * 0.6 + r.qual * 0.4) * 10) / 10) < 1e-9), 'assess total=round1(eff*0.6+qual*0.4)');
  ok(as.every((r, i) => i === 0 || as[i - 1].total >= r.total), 'assess 按 total 倒序');

  const todos = rd('b3-todos.json').data;
  ok(todos.length === 6 && todos.every(t => isNum(t.count)), `todos 6 项 count number（实际 ${todos.length}）`);

  const scenes = rd('b3-scenes.json').data;
  ok(scenes.length === 10, `scenes 10 项（实际 ${scenes.length}）`);
  ok(scenes.every(s => typeof s.followed === 'boolean' && isNum(s.visits)), 'scenes followed boolean / visits number');
  ok(scenes.filter(s => s.followed).length === 3, `admin 关注 3 场景（实际 ${scenes.filter(s => s.followed).length}）`);

  const subs = rd('b3-subscriptions.json').data;
  ok(subs.length === 6, `admin 订阅 6 条（实际 ${subs.length}）`);

  const tpl = rd('b3-rule-templates.json').data;
  ok(tpl.every(t => isNum(t.id)), 'ruleTemplates.id number');

  const oi = rd('b3-ops-ingest.json').data;
  ok(oi.every(r => isNum(r.indicators) && isNum(r.rate)), 'opsIngest indicators/rate number');

  const ot = rd('b3-ops-trace.json').data;
  ok(ot.every(r => r.chain && typeof r.chain.src === 'string'), 'opsTrace.chain 三段灯色');

  const qi = rd('b3-quality-issues.json').data;
  ok(qi.total === 62 && qi.list.every(i => isNum(i.days)), 'qualityIssues days number');
}

console.log(fail === 0 ? 'B3_TRUTH_ALL_PASS' : `B3_TRUTH_FAIL=${fail}`);
process.exit(fail === 0 ? 0 : 1);