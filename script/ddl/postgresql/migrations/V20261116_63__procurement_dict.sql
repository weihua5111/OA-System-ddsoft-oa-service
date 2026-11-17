-- =============================================================================
-- 伙伴关系管理系统 · 06 卷 · 采购门户域 F5 字典（20261117-chenweihua）
-- 契约：06-采购门户域.md §6.5 枚举；中文 label 以后端枚举类为唯一真源（程序化提取 code+label）。
-- 裁决：
--   1) 16 组 88 值，覆盖采购域全部后端枚举；dict_sort 按枚举声明序，首值 is_default=Y。
--   2) 专家状态 active/idle/disabled 为 demo-only 概念（后端无对应枚举），按「不扩契约」不建字典。
--   3) dict_id 续 05 卷 195 => 196-211；dict_code 续 1370 => 1371-1458。
--   4) 编号说明：原 60 号曾与 data_query_source 重号，经调整为 61=采购菜单、62=data_query_source，本批取 63。
-- 约定同 V20261116_57：幂等（dict_type 判重 / dict_type+dict_value 判重）、create_by=1（admin）、
--   tenant_id 000000、list_class default、css_class 空。
-- =============================================================================

BEGIN;

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 196, '000000', '采购项目状态', 'tender_project_status', 1, NOW(), '采购门户域字典（06 卷 §6.5 枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'tender_project_status');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1371, '000000', 1, '草稿', 'draft', 'tender_project_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_project_status' AND dict_value = 'draft');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1372, '000000', 2, '立项待审', 'planning', 'tender_project_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_project_status' AND dict_value = 'planning');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1373, '000000', 3, '已公告', 'published', 'tender_project_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_project_status' AND dict_value = 'published');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1374, '000000', 4, '报名中', 'registering', 'tender_project_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_project_status' AND dict_value = 'registering');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1375, '000000', 5, '投标中', 'bidding', 'tender_project_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_project_status' AND dict_value = 'bidding');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1376, '000000', 6, '开标中', 'opening', 'tender_project_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_project_status' AND dict_value = 'opening');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1377, '000000', 7, '评标中', 'evaluating', 'tender_project_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_project_status' AND dict_value = 'evaluating');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1378, '000000', 8, '待定标', 'awarding', 'tender_project_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_project_status' AND dict_value = 'awarding');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1379, '000000', 9, '公示中', 'publicity', 'tender_project_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_project_status' AND dict_value = 'publicity');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1380, '000000', 10, '已定标', 'awarded', 'tender_project_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_project_status' AND dict_value = 'awarded');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1381, '000000', 11, '已归档', 'closed', 'tender_project_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_project_status' AND dict_value = 'closed');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1382, '000000', 12, '已取消', 'cancelled', 'tender_project_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_project_status' AND dict_value = 'cancelled');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1383, '000000', 13, '已流标', 'failed', 'tender_project_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_project_status' AND dict_value = 'failed');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 197, '000000', '采购项目五分类', 'tender_category', 1, NOW(), '采购门户域字典（06 卷 §6.5 枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'tender_category');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1384, '000000', 1, '经营货物', 'goods_operating', 'tender_category', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_category' AND dict_value = 'goods_operating');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1385, '000000', 2, '经营服务', 'service_operating', 'tender_category', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_category' AND dict_value = 'service_operating');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1386, '000000', 3, '工程货物', 'goods_engineering', 'tender_category', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_category' AND dict_value = 'goods_engineering');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1387, '000000', 4, '工程服务', 'service_engineering', 'tender_category', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_category' AND dict_value = 'service_engineering');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1388, '000000', 5, '工程施工', 'construction_engineering', 'tender_category', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_category' AND dict_value = 'construction_engineering');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 198, '000000', '采购方式', 'tender_method', 1, NOW(), '采购门户域字典（06 卷 §6.5 枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'tender_method');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1389, '000000', 1, '公开招标', 'public_tender', 'tender_method', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_method' AND dict_value = 'public_tender');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1390, '000000', 2, '邀请招标', 'invited_tender', 'tender_method', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_method' AND dict_value = 'invited_tender');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1391, '000000', 3, '竞争性谈判', 'competitive_negotiation', 'tender_method', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_method' AND dict_value = 'competitive_negotiation');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1392, '000000', 4, '单一来源', 'single_source', 'tender_method', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_method' AND dict_value = 'single_source');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1393, '000000', 5, '询比价', 'inquiry', 'tender_method', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_method' AND dict_value = 'inquiry');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 199, '000000', '评标办法', 'tender_eval_method', 1, NOW(), '采购门户域字典（06 卷 §6.5 枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'tender_eval_method');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1394, '000000', 1, '经评审的最低投标价法', 'evaluated_lowest', 'tender_eval_method', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_eval_method' AND dict_value = 'evaluated_lowest');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1395, '000000', 2, '综合评分法', 'comprehensive', 'tender_eval_method', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_eval_method' AND dict_value = 'comprehensive');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1396, '000000', 3, '最低价法', 'lowest_price', 'tender_eval_method', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_eval_method' AND dict_value = 'lowest_price');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 200, '000000', '公告类型', 'tender_notice_type', 1, NOW(), '采购门户域字典（06 卷 §6.5 枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'tender_notice_type');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1397, '000000', 1, '招标公告', 'tender', 'tender_notice_type', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_notice_type' AND dict_value = 'tender');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1398, '000000', 2, '资格预审公告', 'prequalification', 'tender_notice_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_notice_type' AND dict_value = 'prequalification');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1399, '000000', 3, '变更公告', 'change', 'tender_notice_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_notice_type' AND dict_value = 'change');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1400, '000000', 4, '澄清公告', 'clarification', 'tender_notice_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_notice_type' AND dict_value = 'clarification');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1401, '000000', 5, '中标候选人公示', 'candidate', 'tender_notice_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_notice_type' AND dict_value = 'candidate');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1402, '000000', 6, '中标结果公告', 'result', 'tender_notice_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_notice_type' AND dict_value = 'result');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1403, '000000', 7, '废标公告', 'discard', 'tender_notice_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_notice_type' AND dict_value = 'discard');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1404, '000000', 8, '比价公告', 'comparison', 'tender_notice_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_notice_type' AND dict_value = 'comparison');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1405, '000000', 9, '竞价出售公告', 'sale', 'tender_notice_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_notice_type' AND dict_value = 'sale');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1406, '000000', 10, '询比价公告', 'inquiry', 'tender_notice_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_notice_type' AND dict_value = 'inquiry');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1407, '000000', 11, '出售中标公告', 'sale_result', 'tender_notice_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_notice_type' AND dict_value = 'sale_result');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 201, '000000', '报名状态', 'tender_registration_status', 1, NOW(), '采购门户域字典（06 卷 §6.5 枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'tender_registration_status');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1408, '000000', 1, '已报名', 'applied', 'tender_registration_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_registration_status' AND dict_value = 'applied');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1409, '000000', 2, '资格审核中', 'qualifying', 'tender_registration_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_registration_status' AND dict_value = 'qualifying');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1410, '000000', 3, '资格合格', 'qualified', 'tender_registration_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_registration_status' AND dict_value = 'qualified');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1411, '000000', 4, '资格不合格', 'rejected', 'tender_registration_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_registration_status' AND dict_value = 'rejected');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 202, '000000', '保证金状态', 'tender_deposit_status', 1, NOW(), '采购门户域字典（06 卷 §6.5 枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'tender_deposit_status');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1412, '000000', 1, '未缴纳', 'unpaid', 'tender_deposit_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_deposit_status' AND dict_value = 'unpaid');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1413, '000000', 2, '已缴纳', 'paid', 'tender_deposit_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_deposit_status' AND dict_value = 'paid');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1414, '000000', 3, '已核验', 'verified', 'tender_deposit_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_deposit_status' AND dict_value = 'verified');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1415, '000000', 4, '已退还', 'refunded', 'tender_deposit_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_deposit_status' AND dict_value = 'refunded');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1416, '000000', 5, '已没收', 'forfeited', 'tender_deposit_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_deposit_status' AND dict_value = 'forfeited');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 203, '000000', '保证金缴纳方式', 'tender_deposit_method', 1, NOW(), '采购门户域字典（06 卷 §6.5 枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'tender_deposit_method');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1417, '000000', 1, '现金', 'cash', 'tender_deposit_method', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_deposit_method' AND dict_value = 'cash');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1418, '000000', 2, '银行转账', 'transfer', 'tender_deposit_method', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_deposit_method' AND dict_value = 'transfer');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1419, '000000', 3, '银行保函', 'guarantee', 'tender_deposit_method', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_deposit_method' AND dict_value = 'guarantee');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1420, '000000', 4, '保险保单', 'insurance', 'tender_deposit_method', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_deposit_method' AND dict_value = 'insurance');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 204, '000000', '投标状态', 'tender_bid_status', 1, NOW(), '采购门户域字典（06 卷 §6.5 枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'tender_bid_status');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1421, '000000', 1, '编制中', 'draft', 'tender_bid_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_bid_status' AND dict_value = 'draft');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1422, '000000', 2, '已加密', 'encrypted', 'tender_bid_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_bid_status' AND dict_value = 'encrypted');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1423, '000000', 3, '已递交', 'submitted', 'tender_bid_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_bid_status' AND dict_value = 'submitted');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1424, '000000', 4, '已开标', 'opened', 'tender_bid_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_bid_status' AND dict_value = 'opened');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1425, '000000', 5, '已撤回', 'withdrawn', 'tender_bid_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_bid_status' AND dict_value = 'withdrawn');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1426, '000000', 6, '逾期拒收', 'rejected', 'tender_bid_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_bid_status' AND dict_value = 'rejected');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1427, '000000', 7, '已废标', 'disqualified', 'tender_bid_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_bid_status' AND dict_value = 'disqualified');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 205, '000000', '评标状态', 'tender_evaluation_status', 1, NOW(), '采购门户域字典（06 卷 §6.5 枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'tender_evaluation_status');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1428, '000000', 1, '委员会已组建', 'committee_formed', 'tender_evaluation_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_evaluation_status' AND dict_value = 'committee_formed');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1429, '000000', 2, '评审中', 'reviewing', 'tender_evaluation_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_evaluation_status' AND dict_value = 'reviewing');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1430, '000000', 3, '已打分', 'scored', 'tender_evaluation_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_evaluation_status' AND dict_value = 'scored');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1431, '000000', 4, '已出报告', 'reported', 'tender_evaluation_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_evaluation_status' AND dict_value = 'reported');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 206, '000000', '定标与公示状态', 'tender_award_status', 1, NOW(), '采购门户域字典（06 卷 §6.5 枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'tender_award_status');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1432, '000000', 1, '待审批', 'approving', 'tender_award_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_award_status' AND dict_value = 'approving');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1433, '000000', 2, '已批准', 'approved', 'tender_award_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_award_status' AND dict_value = 'approved');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1434, '000000', 3, '已通知', 'notified', 'tender_award_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_award_status' AND dict_value = 'notified');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1435, '000000', 4, '公示中', 'publicity', 'tender_award_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_award_status' AND dict_value = 'publicity');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1436, '000000', 5, '异议处理中', 'objected', 'tender_award_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_award_status' AND dict_value = 'objected');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1437, '000000', 6, '已归档', 'archived', 'tender_award_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_award_status' AND dict_value = 'archived');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 207, '000000', '门户资讯标签', 'tender_news_tag', 1, NOW(), '采购门户域字典（06 卷 §6.5 枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'tender_news_tag');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1438, '000000', 1, '政策动态', 'policy', 'tender_news_tag', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_news_tag' AND dict_value = 'policy');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1439, '000000', 2, '平台公告', 'platform', 'tender_news_tag', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_news_tag' AND dict_value = 'platform');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1440, '000000', 3, '行业观察', 'industry', 'tender_news_tag', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_news_tag' AND dict_value = 'industry');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 208, '000000', '投诉建议类型', 'tender_feedback_kind', 1, NOW(), '采购门户域字典（06 卷 §6.5 枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'tender_feedback_kind');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1441, '000000', 1, '投诉', 'complaint', 'tender_feedback_kind', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_feedback_kind' AND dict_value = 'complaint');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1442, '000000', 2, '建议', 'suggestion', 'tender_feedback_kind', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_feedback_kind' AND dict_value = 'suggestion');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1443, '000000', 3, '举报', 'report', 'tender_feedback_kind', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_feedback_kind' AND dict_value = 'report');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1444, '000000', 4, '咨询', 'consult', 'tender_feedback_kind', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_feedback_kind' AND dict_value = 'consult');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 209, '000000', '投诉建议状态', 'tender_feedback_status', 1, NOW(), '采购门户域字典（06 卷 §6.5 枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'tender_feedback_status');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1445, '000000', 1, '已受理', 'accepted', 'tender_feedback_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_feedback_status' AND dict_value = 'accepted');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1446, '000000', 2, '处理中', 'processing', 'tender_feedback_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_feedback_status' AND dict_value = 'processing');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1447, '000000', 3, '已回复', 'replied', 'tender_feedback_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_feedback_status' AND dict_value = 'replied');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 210, '000000', '门户角色', 'tender_portal_role', 1, NOW(), '采购门户域字典（06 卷 §6.5 枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'tender_portal_role');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1448, '000000', 1, '访客', 'guest', 'tender_portal_role', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_portal_role' AND dict_value = 'guest');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1449, '000000', 2, '供应商', 'supplier', 'tender_portal_role', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_portal_role' AND dict_value = 'supplier');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1450, '000000', 3, '渠道商', 'dealer', 'tender_portal_role', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_portal_role' AND dict_value = 'dealer');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1451, '000000', 4, '生态伙伴', 'partner', 'tender_portal_role', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_portal_role' AND dict_value = 'partner');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1452, '000000', 5, '评标专家', 'expert', 'tender_portal_role', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_portal_role' AND dict_value = 'expert');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1453, '000000', 6, '评委', 'judge', 'tender_portal_role', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_portal_role' AND dict_value = 'judge');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1454, '000000', 7, '招标代理', 'agent', 'tender_portal_role', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_portal_role' AND dict_value = 'agent');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1455, '000000', 8, '采购方', 'buyer', 'tender_portal_role', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_portal_role' AND dict_value = 'buyer');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1456, '000000', 9, '监督', 'supervisor', 'tender_portal_role', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_portal_role' AND dict_value = 'supervisor');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 211, '000000', '审计结果', 'tender_audit_result', 1, NOW(), '采购门户域字典（06 卷 §6.5 枚举）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'tender_audit_result');

INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1457, '000000', 1, '成功', 'success', 'tender_audit_result', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_audit_result' AND dict_value = 'success');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1458, '000000', 2, '已拦截', 'blocked', 'tender_audit_result', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'tender_audit_result' AND dict_value = 'blocked');

COMMIT;
