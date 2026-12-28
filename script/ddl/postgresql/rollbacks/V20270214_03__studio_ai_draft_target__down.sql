-- 20261227-chenweihua STUDIO-AI-09 回滚：移除草稿目标类型扩展（幂等）
-- 注意：回滚前必须先把 NEW_PAGE / NEW_PROJECT 未回填 project_id/page_id 的行处理掉，
--       否则 SET NOT NULL 会失败；这里按 0 占位回填（仅用于回滚到旧结构，避免数据丢失）。
UPDATE studio_ai_draft SET project_id = 0 WHERE project_id IS NULL;
UPDATE studio_ai_draft SET page_id = 0 WHERE page_id IS NULL;

DROP INDEX IF EXISTS idx_studio_ai_draft_target;

ALTER TABLE studio_ai_draft ALTER COLUMN project_id SET NOT NULL;
ALTER TABLE studio_ai_draft ALTER COLUMN page_id SET NOT NULL;

ALTER TABLE studio_ai_draft DROP COLUMN IF EXISTS target_type;
