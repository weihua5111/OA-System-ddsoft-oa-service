-- ============================================================================
-- 20261107-chenweihua：OKR 目标附件
--
-- 背景：
--   新建/编辑目标时需要挂附件（如立项材料、指标口径文档），而 fe_okr_objective
--   只有描述文本，没有附件载体。
--
-- 设计取舍：
--   沿用 V20261107_01 中回复附件的做法，用 attach_json 文本列存 JSON 数组，不建附件表：
--   目标附件不可变、没有「按附件反查目标」的需求，单列最简且不新增实体；
--   JSON 结构统一为 [{"ossId":"..","name":"文件名","url":"访问路径"}]，
--   ossId 便于复用 OSS 管理端的删除/预览能力。
-- ============================================================================

BEGIN;

ALTER TABLE fe_okr_objective ADD COLUMN IF NOT EXISTS attach_json text;

COMMENT ON COLUMN fe_okr_objective.attach_json IS '目标附件 JSON 数组：[{"ossId":"..","name":"文件名","url":"访问路径"}]';

COMMIT;
