-- 通知中心：补齐流程待办 / 抄送的功能编码种子（2026-11-30）
--
-- 背景：通知页与铃铛列表按 fe_oa_notice.function_code 关联 fe_oa_notice_module 取功能名做标签。
--       流程待办 / 抄送落库时 function_code 分别是 201 / 204
--       （见 ImWorkflowNoticeBridgeService），而模块表原本只有 01 / 02 / 9999
--       ⇒ 这两类通知标签为空。
--
-- 历史：此种子原为手工脚本 sql/20261121_workflow_notice_module_seed.sql，只在开发库跑过，
--       未进 Flyway 链 ⇒ 新环境通知标签仍会空。
--
-- 幂等：按 (code, option_type) NOT EXISTS 判重，重放安全。
-- 事务：不写 BEGIN/COMMIT —— Flyway 自动为每个 migration 包事务。
-- 说明：packup_mode / display_mode / ring 等取值与现有 pc_/app_ 双端行保持一致。

DO $$
BEGIN
    IF to_regclass('public.fe_oa_notice_module') IS NULL THEN
        RAISE NOTICE 'fe_oa_notice_module 不存在，跳过通知模块种子';
        RETURN;
    END IF;

    -- PC 端
    INSERT INTO fe_oa_notice_module (id, code, name, type, sort_no, status, packup_mode, display_mode, ring, option_type, create_by, create_time, del_flag)
    SELECT 'pc_201', '201', '待办', '1', 3, '1', '1', '1', '1', '1', '1', now(), '0'
    WHERE NOT EXISTS (SELECT 1 FROM fe_oa_notice_module WHERE code = '201' AND option_type = '1');

    INSERT INTO fe_oa_notice_module (id, code, name, type, sort_no, status, packup_mode, display_mode, ring, option_type, create_by, create_time, del_flag)
    SELECT 'pc_204', '204', '抄送', '1', 4, '1', '1', '1', '1', '1', '1', now(), '0'
    WHERE NOT EXISTS (SELECT 1 FROM fe_oa_notice_module WHERE code = '204' AND option_type = '1');

    -- APP 端
    INSERT INTO fe_oa_notice_module (id, code, name, type, sort_no, status, packup_mode, display_mode, ring, option_type, create_by, create_time, del_flag)
    SELECT 'app_201', '201', '待办', '1', 3, '1', '1', '1', '1', '2', '1', now(), '0'
    WHERE NOT EXISTS (SELECT 1 FROM fe_oa_notice_module WHERE code = '201' AND option_type = '2');

    INSERT INTO fe_oa_notice_module (id, code, name, type, sort_no, status, packup_mode, display_mode, ring, option_type, create_by, create_time, del_flag)
    SELECT 'app_204', '204', '抄送', '1', 4, '1', '1', '1', '1', '2', '1', now(), '0'
    WHERE NOT EXISTS (SELECT 1 FROM fe_oa_notice_module WHERE code = '204' AND option_type = '2');
END $$;
