-- =====================================================================
-- 20261013-chenweihua: 物理表 inst_id 由 NOT NULL 改为可空（批次 B4 / F4.4）
--
-- 背景：inst_id NOT NULL 是「数据必须挂在流程实例上」的物理表达。
--       表单驱动的数据不必然有流程实例（独立填报、数据收集），
--       非空约束会让这类写入直接失败 —— 用户需求
--       「以后不管什么地方用这个表单新建的数据都保存到这个表中」无法实现。
--
-- 🔴 本脚本只 DROP NOT NULL，不动数据、不删列、不改类型。
--    inst_id / step_id 降级为「普通可空属性列」，业务唯一性改由 biz_key 承担
--    （见 V20261013_20__frm_biz_key.sql 的 partial unique index）。
--
-- ⚠️ 为什么不删 uk_frm_7386_inst_step 这条 UNIQUE 约束：
--    1) 删约束会让已有的 upsertByInstIdAndStepId 的 ON CONFLICT (inst_id, step_id)
--       直接报错（PG：there is no unique or exclusion constraint matching the ON CONFLICT
--       specification）。要删约束就必须同步改那段代码，属于跨批次的连带改造。
--    2) inst_id 可空后，这条约束在语义上已经"不再能兜住重复"（PG 的 UNIQUE 视多个 NULL 互不相同），
--       但它对**非空**的 inst_id 仍然有效，仍能拦住"同一实例同一步骤写了两行"。
--       留着是净收益。
--    3) 新增路径（upsertByBizKey）走的是 biz_key 索引，与本约束互不干扰。
--    ⇒ 结论：保留约束，只解除 NOT NULL。若将来确认 inst_id 路径已完全废弃，
--      再连同 upsertByInstIdAndStepId 一起下线，那时才删约束。
--
-- ⚠️ 与建表模板的关系：新建物理表的 DDL 模板在 FormTableManagerService
--    （Agent A 独占，本脚本不涉及）。本脚本只处理**存量表**。
--    若存量表将来新增（fe_frm_fd_7_v1 等），需另行追加对应语句。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. 解除 inst_id 非空约束
--    DROP NOT NULL 是幂等的：对本来就可空的列执行不报错。
-- ---------------------------------------------------------------------
ALTER TABLE fe_frm_fd_1_v1 ALTER COLUMN inst_id DROP NOT NULL;
ALTER TABLE fe_frm_fd_2_v1 ALTER COLUMN inst_id DROP NOT NULL;
ALTER TABLE fe_frm_fd_3_v1 ALTER COLUMN inst_id DROP NOT NULL;
ALTER TABLE fe_frm_fd_4_v1 ALTER COLUMN inst_id DROP NOT NULL;
ALTER TABLE fe_frm_fd_5_v1 ALTER COLUMN inst_id DROP NOT NULL;
ALTER TABLE fe_frm_fd_6_v1 ALTER COLUMN inst_id DROP NOT NULL;

-- ---------------------------------------------------------------------
-- 2. 存量脏数据体检：inst_id 为 NULL 的行（旧代码不可能产生，出现即为异常）
--    只 SELECT 不修改 —— 报告用，让运维判断是否需要人工处理。
--    实测基线：全部为 0 行。
-- ---------------------------------------------------------------------
-- SELECT 'fe_frm_fd_1_v1' AS tbl, count(*) FROM fe_frm_fd_1_v1 WHERE inst_id IS NULL
-- UNION ALL SELECT 'fe_frm_fd_2_v1', count(*) FROM fe_frm_fd_2_v1 WHERE inst_id IS NULL;
