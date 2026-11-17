-- ============================================================================
-- V20261116_57 伙伴关系管理 · 字典补齐（05 卷收尾批，20261116-chenweihua）
--
-- 依据文档：D:\dev\oa-web\docs\partner-backend-contract\ v1.1 §5.11 枚举。
-- 中文 label 以后端枚举类为唯一真源（程序化提取 code+label），sla_result/performance_grade
--   分别取自 PartnerWorkflowSla 与 demo/performance.ts gradeLabel。
-- 跳过项（§5.13 记录）：ticket_satisfaction 为数值评分非枚举；subscription_scope/sync_status
--   为 demo-only 概念（后端无对应端点/表，按「不扩契约」不建字典）。
-- 约定同 V20261115_11：dict_id/dict_code 手工续排、幂等（dict_type 判重 / dict_type+dict_value 判重）、
--   create_by=1（admin）、tenant_id 000000、list_class default、首值 is_default=Y。
-- ============================================================================

BEGIN;

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 154, '000000', '商机阶段', 'partner_opp_stage', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_opp_stage');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1195, '000000', 1, '线索', 'lead', 'partner_opp_stage', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_opp_stage' AND dict_value = 'lead');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1196, '000000', 2, '已验证', 'qualified', 'partner_opp_stage', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_opp_stage' AND dict_value = 'qualified');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1197, '000000', 3, '方案中', 'proposal', 'partner_opp_stage', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_opp_stage' AND dict_value = 'proposal');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1198, '000000', 4, '商务中', 'negotiation', 'partner_opp_stage', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_opp_stage' AND dict_value = 'negotiation');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1199, '000000', 5, '赢单', 'won', 'partner_opp_stage', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_opp_stage' AND dict_value = 'won');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1200, '000000', 6, '丢单', 'lost', 'partner_opp_stage', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_opp_stage' AND dict_value = 'lost');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 155, '000000', '线索状态', 'partner_lead_status', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_lead_status');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1201, '000000', 1, '新建', 'new', 'partner_lead_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_lead_status' AND dict_value = 'new');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1202, '000000', 2, '跟进中', 'following', 'partner_lead_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_lead_status' AND dict_value = 'following');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1203, '000000', 3, '已转化', 'converted', 'partner_lead_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_lead_status' AND dict_value = 'converted');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1204, '000000', 4, '无效', 'invalid', 'partner_lead_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_lead_status' AND dict_value = 'invalid');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 156, '000000', '联合方案状态', 'partner_solution_status', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_solution_status');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1205, '000000', 1, '草稿', 'draft', 'partner_solution_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_solution_status' AND dict_value = 'draft');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1206, '000000', 2, '待审批', 'reviewing', 'partner_solution_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_solution_status' AND dict_value = 'reviewing');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1207, '000000', 3, '已生效', 'approved', 'partner_solution_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_solution_status' AND dict_value = 'approved');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1208, '000000', 4, '已驳回', 'rejected', 'partner_solution_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_solution_status' AND dict_value = 'rejected');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 157, '000000', '认证等级', 'partner_cert_level', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_cert_level');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1209, '000000', 1, '注册伙伴', 'registered', 'partner_cert_level', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_cert_level' AND dict_value = 'registered');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1210, '000000', 2, '认证伙伴', 'certified', 'partner_cert_level', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_cert_level' AND dict_value = 'certified');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1211, '000000', 3, '金牌伙伴', 'gold', 'partner_cert_level', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_cert_level' AND dict_value = 'gold');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1212, '000000', 4, '战略伙伴', 'strategic', 'partner_cert_level', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_cert_level' AND dict_value = 'strategic');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 158, '000000', '认证状态', 'partner_cert_status', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_cert_status');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1213, '000000', 1, '有效', 'active', 'partner_cert_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_cert_status' AND dict_value = 'active');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1214, '000000', 2, '临期', 'expiring', 'partner_cert_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_cert_status' AND dict_value = 'expiring');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1215, '000000', 3, '已过期', 'expired', 'partner_cert_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_cert_status' AND dict_value = 'expired');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 159, '000000', '记分卡状态', 'partner_scorecard_status', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_scorecard_status');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1216, '000000', 1, '评分中', 'scoring', 'partner_scorecard_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_scorecard_status' AND dict_value = 'scoring');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1217, '000000', 2, '待复核', 'reviewing', 'partner_scorecard_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_scorecard_status' AND dict_value = 'reviewing');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1218, '000000', 3, '已发布', 'published', 'partner_scorecard_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_scorecard_status' AND dict_value = 'published');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 160, '000000', '记分卡维度', 'partner_scorecard_dimension', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_scorecard_dimension');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1219, '000000', 1, '质量', 'quality', 'partner_scorecard_dimension', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_scorecard_dimension' AND dict_value = 'quality');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1220, '000000', 2, '交付', 'delivery', 'partner_scorecard_dimension', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_scorecard_dimension' AND dict_value = 'delivery');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1221, '000000', 3, '成本', 'cost', 'partner_scorecard_dimension', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_scorecard_dimension' AND dict_value = 'cost');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1222, '000000', 4, '服务', 'service', 'partner_scorecard_dimension', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_scorecard_dimension' AND dict_value = 'service');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1223, '000000', 5, '合规', 'compliance', 'partner_scorecard_dimension', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_scorecard_dimension' AND dict_value = 'compliance');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 161, '000000', '工单分类', 'partner_ticket_category', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_ticket_category');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1224, '000000', 1, '质量问题', 'quality', 'partner_ticket_category', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_ticket_category' AND dict_value = 'quality');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1225, '000000', 2, '交付物流', 'delivery', 'partner_ticket_category', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_ticket_category' AND dict_value = 'delivery');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1226, '000000', 3, '技术支持', 'tech', 'partner_ticket_category', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_ticket_category' AND dict_value = 'tech');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1227, '000000', 4, '财务对账', 'finance', 'partner_ticket_category', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_ticket_category' AND dict_value = 'finance');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1228, '000000', 5, '政策咨询', 'policy', 'partner_ticket_category', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_ticket_category' AND dict_value = 'policy');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1229, '000000', 6, '投诉建议', 'complaint', 'partner_ticket_category', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_ticket_category' AND dict_value = 'complaint');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 162, '000000', '工单优先级', 'partner_ticket_priority', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_ticket_priority');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1230, '000000', 1, '紧急', 'urgent', 'partner_ticket_priority', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_ticket_priority' AND dict_value = 'urgent');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1231, '000000', 2, '高', 'high', 'partner_ticket_priority', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_ticket_priority' AND dict_value = 'high');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1232, '000000', 3, '中', 'medium', 'partner_ticket_priority', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_ticket_priority' AND dict_value = 'medium');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1233, '000000', 4, '低', 'low', 'partner_ticket_priority', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_ticket_priority' AND dict_value = 'low');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 163, '000000', '工单状态', 'partner_ticket_status', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_ticket_status');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1234, '000000', 1, '待受理', 'open', 'partner_ticket_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_ticket_status' AND dict_value = 'open');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1235, '000000', 2, '处理中', 'processing', 'partner_ticket_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_ticket_status' AND dict_value = 'processing');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1236, '000000', 3, '待伙伴反馈', 'pending', 'partner_ticket_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_ticket_status' AND dict_value = 'pending');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1237, '000000', 4, '已解决', 'resolved', 'partner_ticket_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_ticket_status' AND dict_value = 'resolved');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1238, '000000', 5, '已关闭', 'closed', 'partner_ticket_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_ticket_status' AND dict_value = 'closed');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 164, '000000', '培训计划状态', 'partner_training_plan_status', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_training_plan_status');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1239, '000000', 1, '待付款', 'unpaid', 'partner_training_plan_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_training_plan_status' AND dict_value = 'unpaid');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1240, '000000', 2, '审批中', 'approving', 'partner_training_plan_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_training_plan_status' AND dict_value = 'approving');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1241, '000000', 3, '已批准', 'approved', 'partner_training_plan_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_training_plan_status' AND dict_value = 'approved');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1242, '000000', 4, '已付款', 'paid', 'partner_training_plan_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_training_plan_status' AND dict_value = 'paid');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1243, '000000', 5, '付款挂起', 'suspended', 'partner_training_plan_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_training_plan_status' AND dict_value = 'suspended');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1244, '000000', 6, '无付款计划', 'none', 'partner_training_plan_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_training_plan_status' AND dict_value = 'none');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 165, '000000', '门户询价状态', 'partner_inquiry_status', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_inquiry_status');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1245, '000000', 1, '待报价', 'submitted', 'partner_inquiry_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_inquiry_status' AND dict_value = 'submitted');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1246, '000000', 2, '已报价', 'quoted', 'partner_inquiry_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_inquiry_status' AND dict_value = 'quoted');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1247, '000000', 3, '已成交', 'closed', 'partner_inquiry_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_inquiry_status' AND dict_value = 'closed');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1248, '000000', 4, '已过期', 'expired', 'partner_inquiry_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_inquiry_status' AND dict_value = 'expired');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 166, '000000', '门户订单状态', 'partner_portal_order_status', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_portal_order_status');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1249, '000000', 1, '草稿', 'draft', 'partner_portal_order_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_portal_order_status' AND dict_value = 'draft');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1250, '000000', 2, '待确认', 'submitted', 'partner_portal_order_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_portal_order_status' AND dict_value = 'submitted');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1251, '000000', 3, '已确认', 'confirmed', 'partner_portal_order_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_portal_order_status' AND dict_value = 'confirmed');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1252, '000000', 4, '已发货', 'shipped', 'partner_portal_order_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_portal_order_status' AND dict_value = 'shipped');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1253, '000000', 5, '已收货', 'received', 'partner_portal_order_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_portal_order_status' AND dict_value = 'received');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1254, '000000', 6, '已取消', 'cancelled', 'partner_portal_order_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_portal_order_status' AND dict_value = 'cancelled');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 167, '000000', '门户资质状态', 'partner_qual_status', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_qual_status');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1255, '000000', 1, '审核中', 'pending', 'partner_qual_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_qual_status' AND dict_value = 'pending');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1256, '000000', 2, '已通过', 'approved', 'partner_qual_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_qual_status' AND dict_value = 'approved');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1257, '000000', 3, '已驳回', 'rejected', 'partner_qual_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_qual_status' AND dict_value = 'rejected');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1258, '000000', 4, '已过期', 'expired', 'partner_qual_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_qual_status' AND dict_value = 'expired');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 168, '000000', '报名状态', 'partner_enrollment_status', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_enrollment_status');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1259, '000000', 1, '学习中', 'enrolled', 'partner_enrollment_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_enrollment_status' AND dict_value = 'enrolled');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1260, '000000', 2, '已完成', 'completed', 'partner_enrollment_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_enrollment_status' AND dict_value = 'completed');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1261, '000000', 3, '已过期', 'expired', 'partner_enrollment_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_enrollment_status' AND dict_value = 'expired');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 169, '000000', '审计类型', 'partner_audit_type', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_audit_type');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1262, '000000', 1, '现场审核', 'onsite', 'partner_audit_type', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_audit_type' AND dict_value = 'onsite');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1263, '000000', 2, '文档审核', 'document', 'partner_audit_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_audit_type' AND dict_value = 'document');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1264, '000000', 3, '专项审核', 'special', 'partner_audit_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_audit_type' AND dict_value = 'special');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 170, '000000', '审计状态', 'partner_audit_status', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_audit_status');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1265, '000000', 1, '待审核', 'planned', 'partner_audit_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_audit_status' AND dict_value = 'planned');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1266, '000000', 2, '审核中', 'in_progress', 'partner_audit_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_audit_status' AND dict_value = 'in_progress');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1267, '000000', 3, '已完成', 'completed', 'partner_audit_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_audit_status' AND dict_value = 'completed');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1268, '000000', 4, '已取消', 'cancelled', 'partner_audit_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_audit_status' AND dict_value = 'cancelled');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 171, '000000', '发现项严重度', 'partner_finding_severity', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_finding_severity');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1269, '000000', 1, '重大', 'major', 'partner_finding_severity', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_finding_severity' AND dict_value = 'major');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1270, '000000', 2, '一般', 'minor', 'partner_finding_severity', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_finding_severity' AND dict_value = 'minor');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1271, '000000', 3, '观察', 'observation', 'partner_finding_severity', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_finding_severity' AND dict_value = 'observation');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 172, '000000', '发现项状态', 'partner_finding_status', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_finding_status');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1272, '000000', 1, '待整改', 'open', 'partner_finding_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_finding_status' AND dict_value = 'open');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1273, '000000', 2, '整改中', 'rectifying', 'partner_finding_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_finding_status' AND dict_value = 'rectifying');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1274, '000000', 3, '已验证', 'verified', 'partner_finding_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_finding_status' AND dict_value = 'verified');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1275, '000000', 4, '已关闭', 'closed', 'partner_finding_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_finding_status' AND dict_value = 'closed');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 173, '000000', '发现项分类', 'partner_finding_category', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_finding_category');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1276, '000000', 1, '质量', 'quality', 'partner_finding_category', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_finding_category' AND dict_value = 'quality');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1277, '000000', 2, '工艺', 'process', 'partner_finding_category', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_finding_category' AND dict_value = 'process');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1278, '000000', 3, '合规', 'compliance', 'partner_finding_category', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_finding_category' AND dict_value = 'compliance');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1279, '000000', 4, '安全', 'safety', 'partner_finding_category', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_finding_category' AND dict_value = 'safety');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1280, '000000', 5, '环境', 'environment', 'partner_finding_category', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_finding_category' AND dict_value = 'environment');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 174, '000000', '告警来源', 'partner_alert_source', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_alert_source');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1281, '000000', 1, 'KYB 核验', 'kyb', 'partner_alert_source', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_alert_source' AND dict_value = 'kyb');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1282, '000000', 2, '财务', 'financial', 'partner_alert_source', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_alert_source' AND dict_value = 'financial');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1283, '000000', 3, '质量', 'quality', 'partner_alert_source', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_alert_source' AND dict_value = 'quality');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1284, '000000', 4, '交付', 'delivery', 'partner_alert_source', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_alert_source' AND dict_value = 'delivery');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1285, '000000', 5, '合规', 'compliance', 'partner_alert_source', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_alert_source' AND dict_value = 'compliance');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 175, '000000', '告警级别', 'partner_alert_level', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_alert_level');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1286, '000000', 1, '高', 'high', 'partner_alert_level', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_alert_level' AND dict_value = 'high');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1287, '000000', 2, '中', 'medium', 'partner_alert_level', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_alert_level' AND dict_value = 'medium');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1288, '000000', 3, '低', 'low', 'partner_alert_level', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_alert_level' AND dict_value = 'low');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 176, '000000', '告警状态', 'partner_alert_status', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_alert_status');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1289, '000000', 1, '待处理', 'open', 'partner_alert_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_alert_status' AND dict_value = 'open');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1290, '000000', 2, '已认领', 'acknowledged', 'partner_alert_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_alert_status' AND dict_value = 'acknowledged');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1291, '000000', 3, '已解除', 'resolved', 'partner_alert_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_alert_status' AND dict_value = 'resolved');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 177, '000000', '退出类型', 'partner_exit_type', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_exit_type');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1292, '000000', 1, '主动退出', 'voluntary', 'partner_exit_type', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_exit_type' AND dict_value = 'voluntary');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1293, '000000', 2, '被动退出', 'involuntary', 'partner_exit_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_exit_type' AND dict_value = 'involuntary');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 178, '000000', '退出状态', 'partner_exit_status', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_exit_status');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1294, '000000', 1, '草稿', 'draft', 'partner_exit_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_exit_status' AND dict_value = 'draft');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1295, '000000', 2, '清单核查', 'checklist', 'partner_exit_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_exit_status' AND dict_value = 'checklist');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1296, '000000', 3, '已批准·待执行', 'approved', 'partner_exit_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_exit_status' AND dict_value = 'approved');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1297, '000000', 4, '执行中', 'executing', 'partner_exit_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_exit_status' AND dict_value = 'executing');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1298, '000000', 5, '已完成', 'completed', 'partner_exit_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_exit_status' AND dict_value = 'completed');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1299, '000000', 6, '已取消', 'cancelled', 'partner_exit_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_exit_status' AND dict_value = 'cancelled');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 179, '000000', '挽留策略', 'partner_retain_strategy', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_retain_strategy');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1300, '000000', 1, '归档退出', 'archive', 'partner_retain_strategy', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_retain_strategy' AND dict_value = 'archive');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1301, '000000', 2, '列入黑名单', 'blacklist', 'partner_retain_strategy', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_retain_strategy' AND dict_value = 'blacklist');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1302, '000000', 3, '保留可再激活', 'reactivate', 'partner_retain_strategy', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_retain_strategy' AND dict_value = 'reactivate');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 180, '000000', '承接方分类', 'partner_successor_category', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_successor_category');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1303, '000000', 1, '区域承接', 'region', 'partner_successor_category', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_successor_category' AND dict_value = 'region');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1304, '000000', 2, '产品线承接', 'product', 'partner_successor_category', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_successor_category' AND dict_value = 'product');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1305, '000000', 3, '客户群承接', 'customer', 'partner_successor_category', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_successor_category' AND dict_value = 'customer');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1306, '000000', 4, '服务承接', 'service', 'partner_successor_category', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_successor_category' AND dict_value = 'service');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 181, '000000', '承接方状态', 'partner_successor_status', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_successor_status');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1307, '000000', 1, '待确认', 'proposed', 'partner_successor_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_successor_status' AND dict_value = 'proposed');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1308, '000000', 2, '已确认', 'confirmed', 'partner_successor_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_successor_status' AND dict_value = 'confirmed');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1309, '000000', 3, '承接生效', 'active', 'partner_successor_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_successor_status' AND dict_value = 'active');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 182, '000000', '恢复类型', 'partner_recovery_type', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_recovery_type');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1310, '000000', 1, '库存', 'inventory', 'partner_recovery_type', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_recovery_type' AND dict_value = 'inventory');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1311, '000000', 2, '资产', 'asset', 'partner_recovery_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_recovery_type' AND dict_value = 'asset');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1312, '000000', 3, '工装模具', 'tooling', 'partner_recovery_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_recovery_type' AND dict_value = 'tooling');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1313, '000000', 4, '资料文档', 'document', 'partner_recovery_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_recovery_type' AND dict_value = 'document');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 183, '000000', '恢复状态', 'partner_recovery_status', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_recovery_status');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1314, '000000', 1, '待回收', 'pending', 'partner_recovery_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_recovery_status' AND dict_value = 'pending');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1315, '000000', 2, '回收中', 'processing', 'partner_recovery_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_recovery_status' AND dict_value = 'processing');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1316, '000000', 3, '已回收', 'recovered', 'partner_recovery_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_recovery_status' AND dict_value = 'recovered');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1317, '000000', 4, '已核销', 'written_off', 'partner_recovery_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_recovery_status' AND dict_value = 'written_off');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 184, '000000', '消息分类', 'partner_message_category', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_message_category');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1318, '000000', 1, '系统公告', 'system', 'partner_message_category', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_message_category' AND dict_value = 'system');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1319, '000000', 2, '审批提醒', 'approval', 'partner_message_category', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_message_category' AND dict_value = 'approval');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1320, '000000', 3, '到期提醒', 'expiry', 'partner_message_category', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_message_category' AND dict_value = 'expiry');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1321, '000000', 4, '风险预警', 'risk', 'partner_message_category', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_message_category' AND dict_value = 'risk');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1322, '000000', 5, '绩效提醒', 'performance', 'partner_message_category', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_message_category' AND dict_value = 'performance');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1323, '000000', 6, '业务动态', 'biz', 'partner_message_category', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_message_category' AND dict_value = 'biz');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 185, '000000', '消息级别', 'partner_message_level', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_message_level');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1324, '000000', 1, '普通', 'normal', 'partner_message_level', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_message_level' AND dict_value = 'normal');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1325, '000000', 2, '重要', 'important', 'partner_message_level', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_message_level' AND dict_value = 'important');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1326, '000000', 3, '紧急', 'urgent', 'partner_message_level', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_message_level' AND dict_value = 'urgent');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 186, '000000', '集成类型', 'partner_integration_kind', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_integration_kind');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1327, '000000', 1, 'ERP 财务核算', 'erp', 'partner_integration_kind', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_integration_kind' AND dict_value = 'erp');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1328, '000000', 2, 'SRM 供应商平台', 'srm', 'partner_integration_kind', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_integration_kind' AND dict_value = 'srm');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1329, '000000', 3, '税务发票', 'tax', 'partner_integration_kind', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_integration_kind' AND dict_value = 'tax');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1330, '000000', 4, '银行支付', 'bank', 'partner_integration_kind', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_integration_kind' AND dict_value = 'bank');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1331, '000000', 5, 'CRM 客户', 'crm', 'partner_integration_kind', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_integration_kind' AND dict_value = 'crm');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1332, '000000', 6, 'WMS 仓储', 'wms', 'partner_integration_kind', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_integration_kind' AND dict_value = 'wms');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 187, '000000', '集成状态', 'partner_integration_status', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_integration_status');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1333, '000000', 1, '正常', 'connected', 'partner_integration_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_integration_status' AND dict_value = 'connected');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1334, '000000', 2, '降级', 'degraded', 'partner_integration_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_integration_status' AND dict_value = 'degraded');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1335, '000000', 3, '断开', 'disconnected', 'partner_integration_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_integration_status' AND dict_value = 'disconnected');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1336, '000000', 4, '已暂停', 'paused', 'partner_integration_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_integration_status' AND dict_value = 'paused');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 188, '000000', '同步方向', 'partner_sync_direction', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_sync_direction');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1337, '000000', 1, '拉取（外部→伙伴）', 'pull', 'partner_sync_direction', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_sync_direction' AND dict_value = 'pull');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1338, '000000', 2, '推送（伙伴→外部）', 'push', 'partner_sync_direction', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_sync_direction' AND dict_value = 'push');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1339, '000000', 3, '双向', 'both', 'partner_sync_direction', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_sync_direction' AND dict_value = 'both');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 189, '000000', '变更类型', 'partner_change_type', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_change_type');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1340, '000000', 1, '信息变更', 'info', 'partner_change_type', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_change_type' AND dict_value = 'info');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1341, '000000', 2, '工程变更 ECN', 'ecn', 'partner_change_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_change_type' AND dict_value = 'ecn');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 190, '000000', '变更影响', 'partner_change_impact', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_change_impact');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1342, '000000', 1, '低', 'low', 'partner_change_impact', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_change_impact' AND dict_value = 'low');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1343, '000000', 2, '中', 'medium', 'partner_change_impact', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_change_impact' AND dict_value = 'medium');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1344, '000000', 3, '高', 'high', 'partner_change_impact', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_change_impact' AND dict_value = 'high');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 191, '000000', '变更状态', 'partner_change_status', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_change_status');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1345, '000000', 1, '待审批', 'pending', 'partner_change_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_change_status' AND dict_value = 'pending');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1346, '000000', 2, '已批准·待实施', 'approved', 'partner_change_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_change_status' AND dict_value = 'approved');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1347, '000000', 3, '已驳回', 'rejected', 'partner_change_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_change_status' AND dict_value = 'rejected');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1348, '000000', 4, '已实施', 'implemented', 'partner_change_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_change_status' AND dict_value = 'implemented');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 192, '000000', '审批来源', 'partner_approval_source', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_approval_source');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1349, '000000', 1, '准入评审', 'admission', 'partner_approval_source', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_approval_source' AND dict_value = 'admission');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1350, '000000', 2, '询比价', 'sourcing', 'partner_approval_source', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_approval_source' AND dict_value = 'sourcing');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1351, '000000', 3, 'PO 确认', 'purchase_order', 'partner_approval_source', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_approval_source' AND dict_value = 'purchase_order');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1352, '000000', 4, '价格保护', 'price_protection', 'partner_approval_source', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_approval_source' AND dict_value = 'price_protection');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1353, '000000', 5, '激励计提', 'incentive', 'partner_approval_source', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_approval_source' AND dict_value = 'incentive');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1354, '000000', 6, '分层调整', 'tier', 'partner_approval_source', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_approval_source' AND dict_value = 'tier');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1355, '000000', 7, '退出审批', 'exit', 'partner_approval_source', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_approval_source' AND dict_value = 'exit');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1356, '000000', 8, '合同审批', 'contract', 'partner_approval_source', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_approval_source' AND dict_value = 'contract');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 193, '000000', '审批状态', 'partner_approval_status', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_approval_status');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1357, '000000', 1, '待提交', 'pending', 'partner_approval_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_approval_status' AND dict_value = 'pending');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1358, '000000', 2, '审批中', 'in_progress', 'partner_approval_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_approval_status' AND dict_value = 'in_progress');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1359, '000000', 3, '已通过', 'approved', 'partner_approval_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_approval_status' AND dict_value = 'approved');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1360, '000000', 4, '已驳回', 'rejected', 'partner_approval_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_approval_status' AND dict_value = 'rejected');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1361, '000000', 5, '已转办', 'delegated', 'partner_approval_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_approval_status' AND dict_value = 'delegated');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1362, '000000', 6, '已撤回', 'withdrawn', 'partner_approval_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_approval_status' AND dict_value = 'withdrawn');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 194, '000000', 'SLA判定', 'partner_sla_result', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_sla_result');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1363, '000000', 1, '超时', 'overdue', 'partner_sla_result', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_sla_result' AND dict_value = 'overdue');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1364, '000000', 2, '临期', 'due', 'partner_sla_result', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_sla_result' AND dict_value = 'due');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1365, '000000', 3, '常规', 'normal', 'partner_sla_result', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_sla_result' AND dict_value = 'normal');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 195, '000000', '绩效等级', 'partner_performance_grade', 1, NOW(), '伙伴字典（05 卷 §5.11 收尾补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_performance_grade');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1366, '000000', 1, 'A 优秀', 'A', 'partner_performance_grade', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_performance_grade' AND dict_value = 'A');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1367, '000000', 2, 'B 良好', 'B', 'partner_performance_grade', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_performance_grade' AND dict_value = 'B');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1368, '000000', 3, 'C 合格', 'C', 'partner_performance_grade', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_performance_grade' AND dict_value = 'C');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1369, '000000', 4, 'D 待改进', 'D', 'partner_performance_grade', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_performance_grade' AND dict_value = 'D');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1370, '000000', 5, 'E 不合格', 'E', 'partner_performance_grade', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_performance_grade' AND dict_value = 'E');

COMMIT;
