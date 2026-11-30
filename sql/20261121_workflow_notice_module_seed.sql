-- 【已并入 Flyway，勿再手工执行】正式迁移见
-- script/ddl/postgresql/migrations/V20261130_08__notice_module_workflow_codes.sql
-- （内容一致，多了 fe_oa_notice_module 不存在时的守卫）。
--
-- 流程待办/抄送通知接入内部消息中心（fe_oa_notice）的功能编码种子。
-- 背景：通知页(/notification/notification)与铃铛列表按 fe_oa_notice.function_code
-- join fe_oa_notice_module 取功能名作为条目标签；流程待办/抄送落库时 function_code
-- 分别为 201/204（见 ImWorkflowNoticeBridgeService），原表只有 01/02/9999 模块行，
-- 缺 201/204 会导致标签为空。此处按现有 pc_/app_ 双端行模式补齐（幂等，可重复执行）。
-- 标签名与需求截图一致：201=待办、204=抄送；module_code 沿用 01（流程消息）。

INSERT INTO fe_oa_notice_module (id, code, name, type, sort_no, status, packup_mode, display_mode, ring, option_type, create_by, create_time, del_flag)
SELECT 'pc_201', '201', '待办', '1', 3, '1', '1', '1', '1', '1', '1', now(), '0'
WHERE NOT EXISTS (SELECT 1 FROM fe_oa_notice_module WHERE code = '201' AND option_type = '1');

INSERT INTO fe_oa_notice_module (id, code, name, type, sort_no, status, packup_mode, display_mode, ring, option_type, create_by, create_time, del_flag)
SELECT 'pc_204', '204', '抄送', '1', 4, '1', '1', '1', '1', '1', '1', now(), '0'
WHERE NOT EXISTS (SELECT 1 FROM fe_oa_notice_module WHERE code = '204' AND option_type = '1');

INSERT INTO fe_oa_notice_module (id, code, name, type, sort_no, status, packup_mode, display_mode, ring, option_type, create_by, create_time, del_flag)
SELECT 'app_201', '201', '待办', '1', 3, '1', '1', '1', '1', '2', '1', now(), '0'
WHERE NOT EXISTS (SELECT 1 FROM fe_oa_notice_module WHERE code = '201' AND option_type = '2');

INSERT INTO fe_oa_notice_module (id, code, name, type, sort_no, status, packup_mode, display_mode, ring, option_type, create_by, create_time, del_flag)
SELECT 'app_204', '204', '抄送', '1', 4, '1', '1', '1', '1', '2', '1', now(), '0'
WHERE NOT EXISTS (SELECT 1 FROM fe_oa_notice_module WHERE code = '204' AND option_type = '2');