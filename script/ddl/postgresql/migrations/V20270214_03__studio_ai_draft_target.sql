-- 20261227-chenweihua STUDIO-AI-09 Studio AI 草稿扩展新建目标（新建页面 / 新建项目 / 批量模块）
-- 说明：
--   1) 新增 target_type 列区分应用目标类型（PAGE_PATCH 默认，兼容既有草稿；NEW_PAGE / NEW_PROJECT）；
--   2) NEW_PROJECT 草稿应用前尚未创建项目/页面，NEW_PAGE / NEW_PROJECT 草稿应用前尚未创建页面，
--      因此 project_id / page_id 允许为空，应用成功后由 markAppliedTarget 回填；
--   3) 草稿应用时创建项目/页面/事件仍统一走既有领域服务（StudioProjectApplicationService /
--      StudioPageApplicationService / StudioVersionApplicationService / StudioEventApplicationService），
--      本迁移不改变任何既有数据。
-- 幂等：ADD COLUMN IF NOT EXISTS / CREATE INDEX IF NOT EXISTS / DROP NOT NULL 均可重复执行。

ALTER TABLE studio_ai_draft
    ADD COLUMN IF NOT EXISTS target_type varchar(16) NOT NULL DEFAULT 'PAGE_PATCH';

ALTER TABLE studio_ai_draft ALTER COLUMN project_id DROP NOT NULL;
ALTER TABLE studio_ai_draft ALTER COLUMN page_id DROP NOT NULL;

-- 查询路径：按租户 + 目标类型筛选待应用草稿
CREATE INDEX IF NOT EXISTS idx_studio_ai_draft_target
    ON studio_ai_draft (tenant_id, target_type);

COMMENT ON COLUMN studio_ai_draft.target_type IS '应用目标类型：PAGE_PATCH（既有页面补丁，默认）/ NEW_PAGE（新建页面）/ NEW_PROJECT（新建项目）';
COMMENT ON COLUMN studio_ai_draft.project_id IS '所属设计项目ID；NEW_PROJECT 草稿创建时为空，应用成功后回填';
COMMENT ON COLUMN studio_ai_draft.page_id IS '目标页面ID；NEW_PAGE/NEW_PROJECT 草稿创建时为空，应用成功后回填首个页面';
