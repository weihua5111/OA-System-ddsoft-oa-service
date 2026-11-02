-- ============================================================
-- 步骤配置事实表 fe_wf_step_setting_legacy：proc_id 归一为 model_id
--
-- 日期   ：2026-11-02
-- 作者   ：chenweihua
-- 背景   ：《步骤配置字段往返实测结论》R3 的处置。
--          proc_id 是「按 Tab 拆列」重构后保留的冗余列，本表所有读取路径
--          （listByModelVersion / selectByModelIdAndVersion / findLatest / splicing 等）
--          的 WHERE 全部按 (model_id, proc_version, step_id) 定位，没有任何一条 SQL
--          以 proc_id 作为过滤条件；它的语义只剩 StepSettingPO 注释所写的「等价于 model_id」。
--          但历史写路径把「客户端顶层 procId」直接写进该列
--          （StepSettingCommandApplicationService：po.setProcId(request.getProcId() != null ? getProcId() : getModelId())），
--          导致：
--            1) 值由客户端决定，与 model_id 的一致性无保障；
--            2) 存量行里存在 proc_id IS NULL（本地 dev 库实测 28 行中 7 行为 NULL），
--               既不是「未配置」也不是「等于 model_id」，语义悬空。
--
-- 处置   ：
--   代码侧：写路径统一 proc_id := modelId（updateOne / insertOne 两处，insertDraft 与
--           copyFromVersion 本就如此），请求 DTO 删除顶层 procId 字段，客户端传值不再被采信。
--   数据侧：本脚本把存量 proc_id 归一为 model_id，使「proc_id ≡ model_id」这一不变式在
--           全表成立，之后任何按该列做兼容读取的旧代码（mapper L54 注释提到的
--           「兼容 proc_id 缺失的旧数据」场景）也不会再遇到 NULL。
--
-- 安全性 ：UPDATE 带 IS DISTINCT FROM 谓词，只改真正不一致的行；重复执行为 0 行更新，幂等。
--          proc_id 上没有索引、不在唯一约束 uk_step_setting_model_ver_step 内，
--          改值不影响任何执行计划；行数与步骤数同量级，瞬时完成。
-- ============================================================

BEGIN;

UPDATE fe_wf_step_setting_legacy
SET proc_id = model_id
WHERE proc_id IS DISTINCT FROM model_id;

-- 校验：期望 mismatch_rows 与 null_rows 均为 0
SELECT count(*)                                                                  AS total_rows,
       count(*) FILTER (WHERE proc_id IS DISTINCT FROM model_id)                 AS mismatch_rows,
       count(*) FILTER (WHERE proc_id IS NULL)                                   AS null_rows
FROM fe_wf_step_setting_legacy;

COMMIT;
