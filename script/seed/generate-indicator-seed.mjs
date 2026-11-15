/**
 * 20261115-chenweihua 指标监测种子 SQL 生成器（一次性工具，生成物进 Flyway）
 *
 * 输入：indicator-demo-dump.json（由 oa-web 演示层 vitest dump 导出，固定种子可复现）
 * 输出：V20261115_20/21/22 三个幂等迁移（ON CONFLICT DO NOTHING，重放安全）
 * 版本号说明：_16 已被并行会话的 partner_sourcing 占用，种子顺延到 _20 起留缓冲。
 *
 * 口径说明：
 * - 内部行 bigint 主键用固定基数递增（2026111500000000001 起），保证重放冲突命中主键；
 *   与运行期雪花 ID 段（约 1.9e18）相距 >3e16，不会相撞。
 * - 契约实体主键沿用业务码（I01/R01/CAL-I01-1…），varchar 序列化后仍是字符串。
 * - 口径当前态（ind_caliber）按 demoReaders.caliberList 的缺省合并规则落库：
 *   version/effectiveFrom/effectiveTo 取口径版本首条兜底 v1.0/2026-01-01/''，
 *   owner 取语义层 ownerBiz 兜底「运监中心」，additive 率指标 non-additive 否则 additive。
 * - 审计四字段种子统一 create_by/update_by=1（admin），时间 2026-11-15 00:00:00。
 * - 待办里两类工单计数读时现算（ticket_type 非空），其余取 base_count。
 * - benchmark/alertMeta/qualitySummary/targets/notifyChannels 不落库：
 *   前四者读时现算，通知渠道是固定目录（应用层常量）。
 *
 * 运行：node script/seed/generate-indicator-seed.mjs
 */
import { readFileSync, writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';

const here = dirname(fileURLToPath(import.meta.url));
const dump = JSON.parse(readFileSync(join(here, 'indicator-demo-dump.json'), 'utf8'));
const migrationsDir = join(here, '../../script/ddl/postgresql/migrations');

const SEED_TIME = '2026-11-15 00:00:00';
let idSeq = 2026111500000000001n;
const nextId = () => (idSeq += 1n).toString();

/** SQL 字面量：null→NULL，布尔→char(1)，字符串双写单引号 */
function q(v) {
  if (v === null || v === undefined) return 'NULL';
  if (typeof v === 'boolean') return v ? "'1'" : "'0'";
  if (typeof v === 'number') return String(v);
  return `'${String(v).replace(/'/g, "''")}'`;
}
// 20261115-chenweihua JSON 列只序列化、不预包 SQL 引号——insert() 里 q() 会统一包一次；
// 早期版本在此处先 q() 一遍导致 '''…''' 双重包裹，库内 JSON 全部解析失败（冒烟自测抓出）。
const json = v => (v === null || v === undefined ? null : JSON.stringify(v));
const audit = { create_by: 1, create_time: SEED_TIME, update_by: 1, update_time: SEED_TIME };

const stats = [];
/** 生成 INSERT 块：每 200 行一条语句，ON CONFLICT DO NOTHING 幂等 */
function insert(table, rows, file) {
  if (!rows.length) return;
  const cols = Object.keys(rows[0]);
  for (let i = 0; i < rows.length; i += 200) {
    const chunk = rows.slice(i, i + 200);
    const values = chunk.map(r => `(${cols.map(c => q(r[c])).join(', ')})`).join(',\n');
    file.push(`INSERT INTO ${table} (${cols.join(', ')}) VALUES\n${values}\nON CONFLICT DO NOTHING;`);
  }
  stats.push(`${table}: ${rows.length}`);
}

/* ==================== V16 核心种子 ==================== */
const v16 = [
  '-- ============================================================================',
  '-- V20261115_20 指标监测核心种子（20261115-chenweihua）',
  '-- 来源：oa-web 演示层固定种子 dump（script/seed/indicator-demo-dump.json）',
  '-- 幂等：ON CONFLICT DO NOTHING，重放安全；不含 BEGIN/COMMIT/DROP。',
  '-- ============================================================================',
  ''
];

// 组织树：HQ→5 省→16 供电局
const orgRows = [];
(function walk(list, parentId) {
  list.forEach((o, i) => {
    orgRows.push({ id: o.id, name: o.name, level: o.level, parent_id: parentId, sort_no: i, tenant_id: '000000', create_time: SEED_TIME });
    if (o.children?.length) walk(o.children, o.id);
  });
})(dump.orgs, null);
insert('ind_org', orgRows, v16);

// 指标主表（semantics/tech/boards 嵌套 JSON 一指标一份）
const indRows = dump.indicators.map((ind, i) => {
  const sem = dump.semantics[ind.id];
  return {
    id: ind.id, code: ind.code, name: ind.name, domain: ind.domain, unit: ind.unit,
    kind: ind.kind, dir: ind.dir, dept: ind.dept, base: ind.base, target: ind.target,
    source: ind.source, cycle: ind.cycle, definition: ind.definition, formula: ind.formula,
    precision_val: ind.precision, boards_json: json(ind.boards), levels: ind.levels,
    first_out: ind.firstOut, status: ind.status, monitor_status: ind.monitorStatus,
    ingest_status: ind.ingestStatus, owner_biz: sem?.ownerBiz ?? null, owner_data: sem?.ownerData ?? null,
    ind_level: ind.level ?? null, data_updated_at: ind.dataUpdatedAt ?? null,
    tech_json: json(ind.tech), semantics_json: json(sem), sort_no: i, del_flag: '0',
    tenant_id: '000000', version: 0, ...audit
  };
});
insert('ind_indicator', indRows, v16);

// 口径当前态：按 caliberList 缺省合并规则落库
const caliberRows = [];
dump.indicators.forEach(ind => {
  const versions = dump.caliberVersions[ind.id] ?? [];
  const sem = dump.semantics[ind.id];
  (ind.calibers ?? []).forEach((c, i) => {
    const v = versions.find(x => x.name === c.name)?.versions[0];
    caliberRows.push({
      id: `CAL-${ind.id}-${i + 1}`, indicator_id: ind.id, name: c.name,
      is_default: c.isDefault ?? false, enabled: c.enabled ?? true, ingested: c.ingested ?? false,
      note: c.note ?? null,
      version: c.version ?? v?.version ?? 'v1.0',
      effective_from: c.effectiveFrom ?? v?.effectiveFrom ?? '2026-01-01',
      effective_to: c.effectiveTo ?? v?.effectiveTo ?? '',
      owner: c.owner ?? sem?.ownerBiz ?? '运监中心',
      additive: c.additive ?? (ind.kind === 'rate' ? 'non-additive' : 'additive'),
      sort_no: i, del_flag: '0', tenant_id: '000000', ...audit
    });
  });
});
insert('ind_caliber', caliberRows, v16);

// 月度序列：stat_year=2026，ty 本年（未出数 NULL）/ly 去年/plan 计划
const seriesRows = [];
dump.indicators.forEach(ind => {
  const s = dump.series[ind.id];
  for (let m = 0; m < 12; m += 1) {
    seriesRows.push({
      id: nextId(), indicator_id: ind.id, org_id: 'HQ', stat_year: 2026, month_no: m + 1,
      ty_value: s.thisYear[m] ?? null, ly_value: s.lastYear[m] ?? null, plan_value: s.plan[m] ?? null,
      tenant_id: '000000', create_time: SEED_TIME, update_time: SEED_TIME
    });
  }
});
insert('ind_series_value', seriesRows, v16);

// 单位聚合：5 省（权重表）+16 地市（兄弟均分），cur/cum/cumLast/planCum
const unitRows = [];
dump.indicators.forEach(ind => {
  const byOrg = dump.unitAggs[ind.id] ?? {};
  Object.entries(byOrg).forEach(([orgId, v]) => {
    unitRows.push({
      id: nextId(), indicator_id: ind.id, org_id: orgId,
      cur_value: v.cur, cum_value: v.cum, cum_last: v.cumLast, plan_cum: v.planCum,
      tenant_id: '000000', update_time: SEED_TIME
    });
  });
});
insert('ind_unit_value', unitRows, v16);

// 构成：ratio 存百分比，value 读时按累计×ratio/100 现算
const composeRows = [];
dump.indicators.forEach(ind => {
  const comp = dump.expected[ind.id]?.compose;
  if (!comp) return;
  comp.items.forEach((item, i) => {
    composeRows.push({
      id: nextId(), indicator_id: ind.id, compose_type: comp.type, note: comp.note,
      item_name: item.name, ratio: item.ratio, sort_no: i, tenant_id: '000000'
    });
  });
});
insert('ind_compose', composeRows, v16);

/* ==================== V17 治理种子 ==================== */
const v17 = [
  '-- ============================================================================',
  '-- V20261115_21 指标监测治理种子（20261115-chenweihua）',
  '-- 关系 / 口径版本历史 / 单位换算 / 血缘图。幂等同 V20。',
  '-- ============================================================================',
  ''
];

const relationRows = [];
Object.entries(dump.relations).forEach(([indId, rels]) => {
  rels.forEach(r => {
    relationRows.push({
      id: r.id, indicator_id: indId, rel_type: r.type, target_id: r.targetId,
      target_name: r.targetName, weight: r.weight ?? null, note: r.note ?? null,
      del_flag: '0', tenant_id: '000000', ...audit
    });
  });
});
insert('ind_relation', relationRows, v17);

const calverRows = [];
Object.entries(dump.caliberVersions).forEach(([indId, groups]) => {
  groups.forEach(g => {
    g.versions.forEach(v => {
      calverRows.push({
        id: nextId(), indicator_id: indId, caliber_name: g.name, version: v.version,
        effective_from: v.effectiveFrom ?? null, effective_to: v.effectiveTo ?? null,
        note: v.note ?? null, operator: v.operator ?? null, changed_at: null, tenant_id: '000000'
      });
    });
  });
});
insert('ind_caliber_version', calverRows, v17);

insert('ind_unit_conversion', dump.unitConversions.map(u => ({
  id: nextId(), from_unit: u.from, to_unit: u.to, factor: u.factor, levels: u.levels ?? null, tenant_id: '000000'
})), v17);

// 血缘：节点 id 跨指标共享，按 (indicator_id, id) 各存一行
const nodeRows = [];
const edgeRows = [];
Object.entries(dump.lineage).forEach(([indId, { graph }]) => {
  graph.nodes.forEach(n => {
    nodeRows.push({ id: n.id, indicator_id: indId, name: n.name, kind: n.kind, level: n.level, tenant_id: '000000' });
  });
  graph.edges.forEach(e => {
    edgeRows.push({ id: nextId(), indicator_id: indId, from_id: e.from, to_id: e.to, rel: e.rel, label: e.label ?? null, tenant_id: '000000' });
  });
});
insert('ind_lineage_node', nodeRows, v17);
insert('ind_lineage_edge', edgeRows, v17);

/* ==================== V18 运营种子 ==================== */
const v18 = [
  '-- ============================================================================',
  '-- V20261115_22 指标监测运营种子（20261115-chenweihua）',
  '-- 预警 / 质量 / 工单 / 督办 / 考核 / 场景 / 运营台账 / 订阅。幂等同 V20。',
  '-- ============================================================================',
  ''
];

insert('ind_rule_template', dump.ruleTemplates.map(t => ({ id: t.id, type: t.type, name: t.name, tenant_id: '000000' })), v18);

insert('ind_alert_rule', dump.rules.map(r => ({
  id: r.id, indicator_id: r.indicatorId, indicator_name: r.indicatorName, caliber: r.caliber,
  scene: r.scene, level: r.level, cycle: r.cycle, effective: r.effective, valid: r.valid,
  template_id: r.templateId, template_name: r.templateName, enabled: r.enabled,
  monitor_item: r.monitorItem, thresholds_json: json(r.thresholds), levels: r.levels,
  del_flag: '0', tenant_id: '000000', version: 0, ...audit
})), v18);

insert('ind_alert_result', dump.alertResults.map(r => ({
  id: r.id, indicator_id: r.indicatorId, indicator_name: r.indicatorName, unit_id: r.unitId,
  unit_name: r.unitName, cycle: r.cycle, value: r.value, target: r.target, dev: r.dev,
  level: r.level, streak: r.streak, rule_id: r.ruleId, precision_val: r.precision, dir: r.dir,
  del_flag: '0', tenant_id: '000000', ...audit
})), v18);

insert('ind_alert_silence', dump.alertSilences.map(s => ({
  id: s.id, name: s.name, scope: s.scope, reason: s.reason, from_time: s.from, to_time: s.to,
  enabled: s.enabled, del_flag: '0', tenant_id: '000000', ...audit
})), v18);

insert('ind_alert_inhibition', dump.alertInhibitions.map(s => ({
  id: s.id, name: s.name, source: s.source, target: s.target, scope: s.scope, reason: s.reason,
  enabled: s.enabled, del_flag: '0', tenant_id: '000000', ...audit
})), v18);

insert('ind_alert_route', dump.alertRoutes.map(r => ({
  id: r.id, level: r.level, scope: r.scope, receivers_json: json(r.receivers), channel: r.channel,
  escalate_after: r.escalateAfter, escalation: r.escalation, enabled: r.enabled,
  del_flag: '0', tenant_id: '000000', ...audit
})), v18);

insert('ind_quality_matrix', dump.quality.map(row => ({
  id: nextId(), indicator_id: row.indicatorId, indicator_name: row.indicatorName,
  unit_id: row.unitId, unit_name: row.unitName, cells_json: json(row.cells),
  tenant_id: '000000', update_time: SEED_TIME
})), v18);

insert('ind_quality_issue', dump.qualityIssues.map(i => ({
  id: i.id, indicator_id: i.indicatorId, indicator_name: i.indicatorName, unit_id: i.unitId,
  unit_name: i.unitName, nature: i.nature, level: i.level, description: i.desc,
  found_at: i.foundAt, days: i.days, status: i.status, del_flag: '0', tenant_id: '000000', ...audit
})), v18);

insert('ind_quality_rule', dump.qualityRules.map((r, i) => ({
  id: nextId(), nature: r.nature, rule: r.rule, item: r.item, sort_no: i, tenant_id: '000000'
})), v18);

insert('ind_ticket', dump.tickets.map(t => ({
  id: t.id, type: t.type, indicator_id: t.indicatorId, indicator_name: t.indicatorName,
  unit_id: t.unitId, unit_name: t.unitName, title: t.title, initiator: t.initiator,
  created_at: t.createdAt, status: t.status, level: t.level, feedback: t.feedback ?? null,
  await_confirm: '0', del_flag: '0', tenant_id: '000000', version: 0, ...audit
})), v18);

const flowRows = [];
dump.tickets.forEach(t => {
  (t.flow ?? []).forEach((f, i) => {
    flowRows.push({
      id: nextId(), ticket_id: t.id, step: f.step, actor: f.actor, flow_time: f.time,
      done: f.done, sort_no: i, tenant_id: '000000'
    });
  });
});
insert('ind_ticket_flow', flowRows, v18);

insert('ind_supervision', dump.supervision.map(s => ({
  id: s.id, content: s.content, dept: s.dept, unit_id: s.unitId, plan_date: s.planDate,
  status: s.status, progress: s.progress, type: s.type, urged: 0,
  del_flag: '0', tenant_id: '000000', version: 0, ...audit
})), v18);

insert('ind_assess_score', dump.assess.map(a => ({
  id: nextId(), unit_id: a.unitId, unit_name: a.unitName, eff: a.eff, qual: a.qual, coef: a.coef,
  leader_score: a.leaderScore ?? null, leader_remark: null, stat_year: 2026,
  tenant_id: '000000', update_by: 1, update_time: SEED_TIME
})), v18);

insert('ind_scene', dump.scenes.map(s => ({
  id: s.id, name: s.name, domain: s.domain, cat: s.cat, level: s.level,
  visits: s.visits, applies: s.applies, favorites: s.favorites, perm: s.perm,
  indicators_json: s.indicators ? json(s.indicators) : null,
  del_flag: '0', tenant_id: '000000', ...audit
})), v18);

// 演示态 followed=true 的场景 → admin（user_id=1）的关注行
insert('ind_scene_follow', dump.scenes.filter(s => s.followed).map(s => ({
  id: nextId(), scene_id: s.id, user_id: 1, tenant_id: '000000', create_time: SEED_TIME
})), v18);

insert('ind_realtime', dump.realtime.map(r => ({
  id: r.id, name: r.name, unit: r.unit, value: r.value, yoy: r.yoy,
  curve_json: json(r.curve), updated_at: SEED_TIME, tenant_id: '000000'
})), v18);

// 待办：两类工单计数读时现算（ticket_type 非空），其余取 base_count
const TICKET_TODO_MAP = { 指标预警工单待办: '指标预警通知单', 数据质量工单待办: '数据质量工单' };
insert('ind_todo_config', dump.todos.map((t, i) => ({
  id: nextId(), type: t.type, base_count: t.count, route: t.route,
  ticket_type: TICKET_TODO_MAP[t.type] ?? null, sort_no: i, tenant_id: '000000'
})), v18);

insert('ind_notice', dump.notices.map((n, i) => ({
  id: nextId(), type: n.type, text: n.text, notice_date: n.date, sort_no: i, tenant_id: '000000'
})), v18);

const hs = dump.homeSummary;
insert('ind_home_stat', [{
  id: 1, total: hs.total, ingested: hs.ingested, direct: hs.direct, manual: hs.manual,
  monitored: hs.monitored, dept_stats_json: json(hs.deptStats), unit_ingest_json: json(hs.unitIngest),
  tenant_id: '000000', update_time: SEED_TIME
}], v18);

insert('ind_ops_ingest', dump.opsIngest.map((o, i) => ({
  id: nextId(), system: o.system, indicators: o.indicators, direct: o.direct, rate: o.rate,
  freq: o.freq, status: o.status, sort_no: i, tenant_id: '000000'
})), v18);

insert('ind_ops_trace', dump.opsTrace.map((t, i) => ({
  id: nextId(), indicator_id: t.indicatorId, indicator_name: t.indicatorName,
  src_system: t.srcSystem, real_src: t.realSrc, table_name: t.table, field_name: t.field,
  way: t.way, freq: t.freq, status: t.status, chain_json: json(t.chain), sort_no: i, tenant_id: '000000'
})), v18);

insert('ind_meta_user', dump.metaUsers.map((u, i) => ({
  id: nextId(), name: u.name, role: u.role, unit: u.unit, last_login: u.lastLogin, sort_no: i, tenant_id: '000000'
})), v18);

// 演示操作日志 → 审计表（读时映射回 time/user/action/ip）
insert('ind_ops_log', dump.metaLogs.map(l => ({
  id: nextId(), user_id: null, user_name: l.user, dept: null, action: l.action,
  object_type: null, object_id: null, before_json: null, after_json: null, ip: l.ip,
  created_at: `${l.time}:00`, tenant_id: '000000'
})), v18);

// 订阅归属 admin（演示态无用户概念，user_id=1）
insert('ind_subscription', dump.subscriptions.map(s => ({
  id: s.id, user_id: 1, name: s.name, target_type: s.targetType, target_id: s.targetId,
  target_name: s.targetName, condition: s.condition, frequency: s.frequency,
  channels_json: json(s.channels), receivers_json: json(s.receivers), enabled: s.enabled,
  last_sent_at: s.lastSentAt, next_at: s.nextAt, del_flag: '0', tenant_id: '000000', version: 0, ...audit
})), v18);

/* ==================== 落盘 ==================== */
const files = [
  ['V20261115_20__indicator_seed_core.sql', v16],
  ['V20261115_21__indicator_seed_governance.sql', v17],
  ['V20261115_22__indicator_seed_ops.sql', v18]
];
for (const [name, lines] of files) {
  writeFileSync(join(migrationsDir, name), lines.join('\n') + '\n', 'utf8');
  console.log(`WROTE ${name}`);
}
console.log(stats.join('\n'));
console.log(`TOTAL_ROWS=${stats.reduce((a, s) => a + Number(s.split(': ')[1]), 0)}`);