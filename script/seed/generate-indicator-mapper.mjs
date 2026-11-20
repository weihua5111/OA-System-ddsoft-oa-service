// 20261115-chenweihua 指标治理 Mapper 生成器（一次性工具）
import { writeFileSync, mkdirSync } from 'node:fs';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';

// 输出目录按「本脚本位置 → 仓库根」推导，不再写死本机盘符
const ROOT = fileURLToPath(new URL('../../', import.meta.url));
const outDir = join(ROOT, 'flowengine-indicator-infrastructure/src/main/java/org/flowengine/indicator/infrastructure/mapper');
mkdirSync(outDir, { recursive: true });

const mappers = [
  ['IndRuleTemplateMapper', 'IndRuleTemplatePO', '预警规则模板', 'ind_rule_template'],
  ['IndAlertRuleMapper', 'IndAlertRulePO', '预警规则', 'ind_alert_rule'],
  ['IndAlertResultMapper', 'IndAlertResultPO', '告警结果', 'ind_alert_result'],
  ['IndAlertSilenceMapper', 'IndAlertSilencePO', '静默窗口', 'ind_alert_silence'],
  ['IndAlertInhibitionMapper', 'IndAlertInhibitionPO', '抑制配置', 'ind_alert_inhibition'],
  ['IndAlertRouteMapper', 'IndAlertRoutePO', '通知路由', 'ind_alert_route'],
  ['IndTicketMapper', 'IndTicketPO', '工单', 'ind_ticket'],
  ['IndTicketFlowMapper', 'IndTicketFlowPO', '工单流转步骤', 'ind_ticket_flow'],
  ['IndSupervisionMapper', 'IndSupervisionPO', '督办任务', 'ind_supervision'],
  ['IndAssessScoreMapper', 'IndAssessScorePO', '考核评分', 'ind_assess_score'],
  ['IndSceneMapper', 'IndScenePO', '监测场景', 'ind_scene'],
  ['IndSceneFollowMapper', 'IndSceneFollowPO', '场景关注', 'ind_scene_follow'],
  ['IndSubscriptionMapper', 'IndSubscriptionPO', '订阅', 'ind_subscription'],
  ['IndQualityMatrixMapper', 'IndQualityMatrixPO', '质量矩阵', 'ind_quality_matrix'],
  ['IndQualityIssueMapper', 'IndQualityIssuePO', '质量问题', 'ind_quality_issue'],
  ['IndQualityRuleMapper', 'IndQualityRulePO', '质量规则', 'ind_quality_rule'],
  ['IndOpsIngestMapper', 'IndOpsIngestPO', '采集接入情况', 'ind_ops_ingest'],
  ['IndOpsTraceMapper', 'IndOpsTracePO', '血缘溯源轨迹', 'ind_ops_trace'],
  ['IndMetaUserMapper', 'IndMetaUserPO', '责任人清单', 'ind_meta_user'],
  ['IndOpsLogMapper', 'IndOpsLogPO', '操作日志', 'ind_ops_log'],
  ['IndNoticeMapper', 'IndNoticePO', '通知公告', 'ind_notice'],
  ['IndRealtimeMapper', 'IndRealtimePO', '实时值', 'ind_realtime'],
  ['IndHomeStatMapper', 'IndHomeStatPO', '首页统计', 'ind_home_stat'],
  ['IndTodoConfigMapper', 'IndTodoConfigPO', '待办配置', 'ind_todo_config'],
];

for (const [mapper, po, desc, table] of mappers) {
  const src = `package org.flowengine.indicator.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.indicator.infrastructure.persistence.${po};

/**
 * 20261115-chenweihua
 * ${desc} Mapper（${table}）。纯 CRUD，零 XML、零裸 SQL（规范 §5.7）。
 */
@Mapper
public interface ${mapper} extends BaseMapper<${po}> {
}
`;
  writeFileSync(join(outDir, `${mapper}.java`), src, 'utf8');
}
console.log(`WROTE ${mappers.length} Mapper files`);
