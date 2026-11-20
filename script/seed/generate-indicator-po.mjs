// 20261115-chenweihua 指标治理 PO 生成器（一次性工具）
// 依据 V20261115_15__indicator_core.sql 的建表字段批量生成 PO，避免手抄漏字段。
// 类型映射：varchar/text/char -> String；numeric -> BigDecimal；integer -> Integer；
//           bigint -> Long；timestamp -> LocalDateTime。
import { writeFileSync, mkdirSync } from 'node:fs';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';

// 输出目录按「本脚本位置 → 仓库根」推导，不再写死本机盘符
const ROOT = fileURLToPath(new URL('../../', import.meta.url));
const outDir = join(ROOT, 'flowengine-indicator-infrastructure/src/main/java/org/flowengine/indicator/infrastructure/persistence');
mkdirSync(outDir, { recursive: true });

/** 每张表：[表名, PO 类名, 中文说明, 字段数组]；字段=[列名, java类型, 可空注释] */
const tables = [
  ['ind_rule_template', 'IndRuleTemplatePO', '预警规则模板', [
    ['id', 'Integer', '模板号（数字主键，契约 RuleTemplate.id 是 number）'],
    ['type', 'String', null],
    ['name', 'String', null],
    ['tenant_id', 'String', null],
  ]],
  ['ind_alert_rule', 'IndAlertRulePO', '预警规则', [
    ['id', 'String', null],
    ['indicator_id', 'String', null],
    ['indicator_name', 'String', null],
    ['caliber', 'String', null],
    ['scene', 'String', null],
    ['level', 'String', null],
    ['cycle', 'String', null],
    ['effective', 'String', null],
    ['valid', 'String', null],
    ['template_id', 'Integer', null],
    ['template_name', 'String', null],
    ['enabled', 'String', "char(1) '0'/'1'"],
    ['monitor_item', 'String', null],
    ['thresholds_json', 'String', '四档阈值 JSON 文本'],
    ['levels', 'Integer', null],
    ['grouping', 'String', null],
    ['silence', 'String', null],
    ['inhibit', 'String', null],
    ['pending', 'Integer', null],
    ['escalation', 'String', null],
    ['del_flag', 'String', null],
    ['tenant_id', 'String', null],
    ['version', 'Integer', null],
    ['create_by', 'Long', null],
    ['create_time', 'LocalDateTime', null],
    ['update_by', 'Long', null],
    ['update_time', 'LocalDateTime', null],
  ]],
  ['ind_alert_result', 'IndAlertResultPO', '告警结果', [
    ['id', 'String', null],
    ['indicator_id', 'String', null],
    ['indicator_name', 'String', null],
    ['unit_id', 'String', null],
    ['unit_name', 'String', null],
    ['cycle', 'String', null],
    ['value', 'BigDecimal', null],
    ['target', 'BigDecimal', null],
    ['dev', 'BigDecimal', null],
    ['level', 'String', null],
    ['streak', 'Integer', null],
    ['rule_id', 'String', null],
    ['precision_val', 'BigDecimal', 'SQL 敏感词已换名（契约字段是 precision）'],
    ['dir', 'Integer', null],
    ['group_id', 'String', null],
    ['silenced', 'String', null],
    ['inhibited', 'String', null],
    ['first_seen', 'String', null],
    ['runbook', 'String', null],
    ['del_flag', 'String', null],
    ['tenant_id', 'String', null],
    ['create_by', 'Long', null],
    ['create_time', 'LocalDateTime', null],
    ['update_by', 'Long', null],
    ['update_time', 'LocalDateTime', null],
  ]],
  ['ind_alert_silence', 'IndAlertSilencePO', '静默窗口', [
    ['id', 'String', null],
    ['name', 'String', null],
    ['scope', 'String', null],
    ['reason', 'String', null],
    ['from_time', 'String', "from 是 SQL 敏感词，已换名为 from_time"],
    ['to_time', 'String', "to 是 SQL 敏感词，已换名为 to_time"],
    ['enabled', 'String', null],
    ['del_flag', 'String', null],
    ['tenant_id', 'String', null],
    ['create_by', 'Long', null],
    ['create_time', 'LocalDateTime', null],
    ['update_by', 'Long', null],
    ['update_time', 'LocalDateTime', null],
  ]],
  ['ind_alert_inhibition', 'IndAlertInhibitionPO', '抑制配置', [
    ['id', 'String', null],
    ['name', 'String', null],
    ['source', 'String', null],
    ['target', 'String', null],
    ['scope', 'String', null],
    ['reason', 'String', null],
    ['enabled', 'String', null],
    ['del_flag', 'String', null],
    ['tenant_id', 'String', null],
    ['create_by', 'Long', null],
    ['create_time', 'LocalDateTime', null],
    ['update_by', 'Long', null],
    ['update_time', 'LocalDateTime', null],
  ]],
  ['ind_alert_route', 'IndAlertRoutePO', '通知路由', [
    ['id', 'String', null],
    ['level', 'String', null],
    ['scope', 'String', null],
    ['receivers_json', 'String', '接收人数组 JSON'],
    ['channel', 'String', null],
    ['escalate_after', 'String', null],
    ['escalation', 'String', null],
    ['enabled', 'String', null],
    ['del_flag', 'String', null],
    ['tenant_id', 'String', null],
    ['create_by', 'Long', null],
    ['create_time', 'LocalDateTime', null],
    ['update_by', 'Long', null],
    ['update_time', 'LocalDateTime', null],
  ]],
  ['ind_ticket', 'IndTicketPO', '工单', [
    ['id', 'String', null],
    ['type', 'String', null],
    ['indicator_id', 'String', null],
    ['indicator_name', 'String', null],
    ['unit_id', 'String', null],
    ['unit_name', 'String', null],
    ['title', 'String', null],
    ['initiator', 'String', null],
    ['created_at', 'String', "契约时间串 'YYYY-MM-DD HH:mm'，按原样存 varchar"],
    ['status', 'String', null],
    ['level', 'String', null],
    ['feedback', 'String', null],
    ['await_confirm', 'String', null],
    ['del_flag', 'String', null],
    ['tenant_id', 'String', null],
    ['version', 'Integer', null],
    ['create_by', 'Long', null],
    ['create_time', 'LocalDateTime', null],
    ['update_by', 'Long', null],
    ['update_time', 'LocalDateTime', null],
  ]],
  ['ind_ticket_flow', 'IndTicketFlowPO', '工单流转步骤', [
    ['id', 'Long', null],
    ['ticket_id', 'String', null],
    ['step', 'String', null],
    ['actor', 'String', null],
    ['flow_time', 'String', null],
    ['done', 'String', null],
    ['sort_no', 'Integer', null],
    ['tenant_id', 'String', null],
  ]],
  ['ind_supervision', 'IndSupervisionPO', '督办任务', [
    ['id', 'String', null],
    ['content', 'String', null],
    ['dept', 'String', null],
    ['unit_id', 'String', null],
    ['plan_date', 'String', null],
    ['status', 'String', null],
    ['progress', 'Integer', null],
    ['type', 'String', null],
    ['urged', 'Integer', null],
    ['del_flag', 'String', null],
    ['tenant_id', 'String', null],
    ['version', 'Integer', null],
    ['create_by', 'Long', null],
    ['create_time', 'LocalDateTime', null],
    ['update_by', 'Long', null],
    ['update_time', 'LocalDateTime', null],
  ]],
  ['ind_assess_score', 'IndAssessScorePO', '考核评分', [
    ['id', 'Long', null],
    ['unit_id', 'String', null],
    ['unit_name', 'String', null],
    ['eff', 'BigDecimal', null],
    ['qual', 'BigDecimal', null],
    ['coef', 'BigDecimal', null],
    ['leader_score', 'BigDecimal', null],
    ['leader_remark', 'String', null],
    ['stat_year', 'Integer', null],
    ['tenant_id', 'String', null],
    ['update_by', 'Long', null],
    ['update_time', 'LocalDateTime', null],
  ]],
  ['ind_scene', 'IndScenePO', '监测场景', [
    ['id', 'String', null],
    ['name', 'String', null],
    ['domain', 'String', null],
    ['cat', 'String', null],
    ['level', 'String', null],
    ['visits', 'Integer', null],
    ['applies', 'Integer', null],
    ['favorites', 'Integer', null],
    ['perm', 'String', null],
    ['indicators_json', 'String', '关联指标 id 数组 JSON'],
    ['del_flag', 'String', null],
    ['tenant_id', 'String', null],
    ['create_by', 'Long', null],
    ['create_time', 'LocalDateTime', null],
    ['update_by', 'Long', null],
    ['update_time', 'LocalDateTime', null],
  ]],
  ['ind_scene_follow', 'IndSceneFollowPO', '场景关注', [
    ['id', 'Long', null],
    ['scene_id', 'String', null],
    ['user_id', 'Long', null],
    ['tenant_id', 'String', null],
    ['create_time', 'LocalDateTime', null],
  ]],
  ['ind_subscription', 'IndSubscriptionPO', '订阅', [
    ['id', 'String', null],
    ['user_id', 'Long', null],
    ['name', 'String', null],
    ['target_type', 'String', null],
    ['target_id', 'String', null],
    ['target_name', 'String', null],
    ['condition', 'String', null],
    ['frequency', 'String', null],
    ['channels_json', 'String', '渠道 key 数组 JSON'],
    ['receivers_json', 'String', '接收人数组 JSON'],
    ['enabled', 'String', null],
    ['last_sent_at', 'String', null],
    ['next_at', 'String', null],
    ['del_flag', 'String', null],
    ['tenant_id', 'String', null],
    ['version', 'Integer', null],
    ['create_by', 'Long', null],
    ['create_time', 'LocalDateTime', null],
    ['update_by', 'Long', null],
    ['update_time', 'LocalDateTime', null],
  ]],
  ['ind_quality_matrix', 'IndQualityMatrixPO', '质量矩阵', [
    ['id', 'Long', null],
    ['indicator_id', 'String', null],
    ['indicator_name', 'String', null],
    ['unit_id', 'String', null],
    ['unit_name', 'String', null],
    ['cells_json', 'String', '四性灯色 JSON'],
    ['tenant_id', 'String', null],
    ['update_time', 'LocalDateTime', null],
  ]],
  ['ind_quality_issue', 'IndQualityIssuePO', '质量问题', [
    ['id', 'String', null],
    ['indicator_id', 'String', null],
    ['indicator_name', 'String', null],
    ['unit_id', 'String', null],
    ['unit_name', 'String', null],
    ['nature', 'String', null],
    ['level', 'String', null],
    ['description', 'String', 'description 是 SQL 敏感词，已换名'],
    ['found_at', 'String', null],
    ['days', 'Integer', null],
    ['status', 'String', null],
    ['del_flag', 'String', null],
    ['tenant_id', 'String', null],
    ['create_by', 'Long', null],
    ['create_time', 'LocalDateTime', null],
    ['update_by', 'Long', null],
    ['update_time', 'LocalDateTime', null],
  ]],
  ['ind_quality_rule', 'IndQualityRulePO', '质量规则', [
    ['id', 'Long', null],
    ['nature', 'String', null],
    ['rule', 'String', null],
    ['item', 'String', null],
    ['sort_no', 'Integer', null],
    ['tenant_id', 'String', null],
  ]],
  ['ind_ops_ingest', 'IndOpsIngestPO', '采集接入情况', [
    ['id', 'Long', null],
    ['system', 'String', null],
    ['indicators', 'Integer', null],
    ['direct', 'Integer', null],
    ['rate', 'BigDecimal', null],
    ['freq', 'String', null],
    ['status', 'String', null],
    ['sort_no', 'Integer', null],
    ['tenant_id', 'String', null],
  ]],
  ['ind_ops_trace', 'IndOpsTracePO', '血缘溯源轨迹', [
    ['id', 'Long', null],
    ['indicator_id', 'String', null],
    ['indicator_name', 'String', null],
    ['src_system', 'String', null],
    ['real_src', 'String', null],
    ['table_name', 'String', 'table 是 SQL 敏感词，已换名'],
    ['field_name', 'String', 'field 是 SQL 敏感词，已换名'],
    ['way', 'String', null],
    ['freq', 'String', null],
    ['status', 'String', null],
    ['chain_json', 'String', '三段灯色 JSON'],
    ['sort_no', 'Integer', null],
    ['tenant_id', 'String', null],
  ]],
  ['ind_meta_user', 'IndMetaUserPO', '责任人清单', [
    ['id', 'Long', null],
    ['name', 'String', null],
    ['role', 'String', null],
    ['unit', 'String', null],
    ['last_login', 'String', null],
    ['sort_no', 'Integer', null],
    ['tenant_id', 'String', null],
  ]],
  ['ind_ops_log', 'IndOpsLogPO', '操作日志（写操作审计留痕）', [
    ['id', 'Long', null],
    ['user_id', 'Long', null],
    ['user_name', 'String', null],
    ['dept', 'String', null],
    ['action', 'String', null],
    ['object_type', 'String', null],
    ['object_id', 'String', null],
    ['before_json', 'String', '变更前快照'],
    ['after_json', 'String', '变更后快照'],
    ['ip', 'String', null],
    ['created_at', 'LocalDateTime', null],
    ['tenant_id', 'String', null],
  ]],
  ['ind_notice', 'IndNoticePO', '通知公告', [
    ['id', 'Long', null],
    ['type', 'String', null],
    ['text', 'String', null],
    ['notice_date', 'String', null],
    ['sort_no', 'Integer', null],
    ['tenant_id', 'String', null],
  ]],
  ['ind_realtime', 'IndRealtimePO', '实时值', [
    ['id', 'String', null],
    ['name', 'String', null],
    ['unit', 'String', null],
    ['value', 'BigDecimal', null],
    ['yoy', 'BigDecimal', null],
    ['curve_json', 'String', '24 点序列 JSON'],
    ['updated_at', 'LocalDateTime', null],
    ['tenant_id', 'String', null],
  ]],
  ['ind_home_stat', 'IndHomeStatPO', '首页统计（单行）', [
    ['id', 'Integer', null],
    ['total', 'Integer', null],
    ['ingested', 'Integer', null],
    ['direct', 'Integer', null],
    ['manual', 'Integer', null],
    ['monitored', 'Integer', null],
    ['dept_stats_json', 'String', '部门统计数组 JSON'],
    ['unit_ingest_json', 'String', '单位出数数组 JSON'],
    ['tenant_id', 'String', null],
    ['update_time', 'LocalDateTime', null],
  ]],
  ['ind_todo_config', 'IndTodoConfigPO', '待办配置', [
    ['id', 'Long', null],
    ['type', 'String', null],
    ['base_count', 'Integer', '基础计数（工单类待办按 ticket_type 现算，不取此值）'],
    ['route', 'String', null],
    ['ticket_type', 'String', '关联工单类型；非空时 count 按未完成工单现算'],
    ['sort_no', 'Integer', null],
    ['tenant_id', 'String', null],
  ]],
];

const camel = (s) => s.replace(/_([a-z])/g, (_, c) => c.toUpperCase());

let count = 0;
for (const [table, cls, desc, cols] of tables) {
  const idType = cols[0][1];
  const needsBigDecimal = cols.some((c) => c[1] === 'BigDecimal');
  const needsDateTime = cols.some((c) => c[1] === 'LocalDateTime');

  const imports = [
    'import com.baomidou.mybatisplus.annotation.IdType;',
    'import com.baomidou.mybatisplus.annotation.TableId;',
    'import com.baomidou.mybatisplus.annotation.TableName;',
    'import lombok.Data;',
    'import lombok.experimental.Accessors;',
  ];
  if (needsBigDecimal) imports.push('', 'import java.math.BigDecimal;');
  if (needsDateTime) imports.push('', 'import java.time.LocalDateTime;');
  imports.sort();
  const importBlock = imports.filter((l) => l).join('\n');

  const fields = cols
    .map(([col, type, note]) => {
      const name = camel(col);
      const doc = note ? `    /** ${note} */\n` : '';
      const idAnno =
        col === 'id'
          ? idType === 'Long'
            ? `    @TableId(type = IdType.ASSIGN_ID)\n`
            : `    @TableId(type = IdType.INPUT)\n`
          : '';
      return `${doc}${idAnno}    private ${type} ${name};`;
    })
    .join('\n\n');

  const src = `package org.flowengine.indicator.infrastructure.persistence;

${importBlock}

/**
 * 20261115-chenweihua
 * ${desc}持久化对象（${table}）。
 */
@Data
@Accessors(chain = true)
@TableName("${table}")
public class ${cls} {

${fields}
}
`;
  writeFileSync(join(outDir, `${cls}.java`), src, 'utf8');
  count++;
}
console.log(`WROTE ${count} PO files`);
