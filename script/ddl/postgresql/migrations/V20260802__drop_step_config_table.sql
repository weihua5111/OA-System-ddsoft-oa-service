-- =============================================================================
-- 20260802-陈伟华-DROP：废弃并删除 fe_wf_step_config 表。
--
-- 背景：
--   该表设计上是为了存"步骤配置 + 步骤人员"，但实际从未被新接口正确写入：
--     - StepConfigService / StepConfigController / StepConfigMapper / StepConfigPO 全部已删除；
--     - 前端"用户设置"Tab 实际写入的是 fe_wf_step_setting.user_config（JSON），不是这张表；
--     - /flow/step/config/* 一组 HTTP 接口仅前端未调用的空实现；
--     - selectTimeoutSteps / selectNoticeEnabledSteps / selectAllowBackSteps 等"特殊查询"
--       也是定义后从未被调用。
--
--   因此 fe_wf_step_config 自始至终是一张**无写入、无有效读取**的冗余表。
--
-- 替代方案：
--   - 步骤人员（主办人/经办人/抄送人）唯一数据源 = fe_wf_step_setting.user_config JSON
--     （由前端 UserConfigPanel.vue / fetchSaveStepSetting 写入）。
--   - 步骤 boolean 配置（showSponsor/allowSelectUser/noDialog/autoNextStep/noParticipantStrategy）
--     也读 fe_wf_step_setting.user_config JSON 字段，缺省值由 TaskApplicationService
--     兜底，详见 docs/20260802-步骤选择器用户配置脱钩问题修复.md。
--
-- 兼容性：
--   - 使用 DROP TABLE IF EXISTS 幂等可重入；
--   - 如果生产环境真有遗留数据需保留，请先 SELECT * INTO 备份再执行。
-- =============================================================================

-- =============================================================================
-- 20261025-chenweihua-调整：本次**不删表**，改为保留 fe_wf_step_config。
--
-- 【为什么改】原脚本要 DROP 这张表，重放 91 个历史迁移时若表里还留着数据会被清空。
--   核查结论（2026-10-25，连 PostgreSQL 18.6 实测）：
--     1. fe_wf_step_config 行数 = 0；
--     2. 无任何外键指向该表；
--     3. 全仓 XML 零引用；
--     4. Java 中仅 3 处出现表名，且全部是「已废弃」的注释
--        （ModelApplicationService / TaskNextStepService ×2）。
--   即：这张表已是无人读写的冗余表，但保留它零风险，
--   而 DROP 一旦在有环境残留数据时执行就是不可逆的数据损失。
--   决定：保留表、不执行 DROP。后续若确需清理，由 DBA 手工确认后单独处理，
--   不放在自动迁移里。
-- =============================================================================

-- 原语句：DROP TABLE IF EXISTS fe_wf_step_config;
-- 已按上述决策移除，保留表结构。
DO $$
BEGIN
    RAISE NOTICE '[step-config] 按 20261025 决策保留 fe_wf_step_config 表，不执行 DROP';
END $$;

-- =============================================================================
-- 20261018-chenweihua-归档说明（本次把本文件从 db/migration 移入 Flyway 生效目录）
--
-- 为什么此前一直没执行：spring.flyway.locations 只覆盖
-- filesystem:script/ddl/postgresql/migrations，而本文件此前位于
-- flowengine-workflow-infrastructure/src/main/resources/db/migration/ 下，
-- 从未被 Flyway 执行过。归档后才会随下次启动真正执行。
--
-- 执行前的核查（连 PostgreSQL 18.6 实测，20261018）：
--   1. fe_wf_step_config 行数 = 0；
--   2. 无任何外键指向该表；
--   3. 全仓 XML 零引用；
--   4. Java 中仅 3 处出现表名，且全部是「已废弃」的注释
--      （ModelApplicationService、TaskNextStepService ×2），
--      StepConfigService / StepConfigMapper / StepConfigPO 三个类均已不存在。
--
-- ⚠️ 上述核查针对的是当前开发库。其它环境若该表仍有数据，
--    请先执行 SELECT * INTO fe_wf_step_config_bak FROM fe_wf_step_config;
--    再跑本迁移。
-- =============================================================================
