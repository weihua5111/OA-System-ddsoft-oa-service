-- ============================================================
-- 20260805-add_fe_wf_model_published_columns.sql
-- 目标：让 fe_wf_model 与流程模型 v3.0 (WorkflowModelPO) 完全对齐
-- 背景：v3.0 重构引入 `published_by` / `published_time` 用于发布快照记录，
--       WorkflowModelPO 已含这 2 个字段，但 DB 缺列导致 SELECT 报
--       "column published_by does not exist"（已在线上复现 2 次）。
-- 影响范围：仅 fe_wf_model 单表，2 个可空列，不影响任何已有业务数据。
-- 回滚：    ALTER TABLE fe_wf_model DROP COLUMN IF EXISTS published_by/published_time;
-- ============================================================

ALTER TABLE fe_wf_model
    ADD COLUMN IF NOT EXISTS published_by    VARCHAR(64),
    ADD COLUMN IF NOT EXISTS published_time  TIMESTAMP;

COMMENT ON COLUMN fe_wf_model.published_by   IS 'v3.0 发布操作者（流程发布快照时记录）';
COMMENT ON COLUMN fe_wf_model.published_time IS 'v3.0 发布时间（流程发布快照时记录）';

-- 验证
SELECT column_name, data_type, is_nullable
FROM information_schema.columns
WHERE table_name = 'fe_wf_model'
  AND column_name IN ('published_by', 'published_time')
ORDER BY column_name;
