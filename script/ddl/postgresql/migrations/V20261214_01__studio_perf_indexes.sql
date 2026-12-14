-- ================================================================
-- Studio 编辑器性能优化：补三条缺失索引（清单 D4）
-- ================================================================
-- 【背景】（2026-12-14 Studio 性能审计）
--   三处高频查询没有对应索引，执行计划退化为 Seq Scan + Sort：
--   1) preview-bundle 的页面最大 revision：
--        SELECT revision FROM studio_page WHERE project_id=? AND del_flag='0'
--          AND deleted_at IS NULL ORDER BY revision DESC LIMIT 1
--      （StudioPageRepositoryImpl#selectMaxRevisionByProject）
--      现有索引 idx_studio_page_project 是 (project_id, sort_order)，排不了 revision。
--   2) preview-bundle 的画布最大 revision：
--        同上条件，表 studio_canvas
--      （StudioCanvasRepositoryImpl#selectMaxRevisionByProject）
--      现有索引 idx_studio_canvas_project 是 (project_id, del_flag, sort_order)。
--   3) 非管理员的项目列表：
--        SELECT ... FROM studio_project WHERE del_flag='0' AND create_by=?
--          ORDER BY update_time DESC
--      （StudioProjectRepositoryImpl#selectPage）
--      现有索引只有 (update_time DESC)，create_by 无索引。
--
-- 【口径】
--   - 索引一律用部分索引（WHERE del_flag = '0'），与 V20260916__studio_schema.sql 的既有风格一致：
--     逻辑删除行不进索引，体积更小、命中率更高；
--   - 与查询里的 order by 列顺序保持一致（project_id, revision），使 ORDER BY ... LIMIT 1
--     可以走索引直接取第一条，不再排序；
--   - 全部 IF NOT EXISTS，可重复执行。
--
-- 【只写脚本、不在本机执行】：由发布流程按 Flyway 版本号顺序应用。
-- ================================================================

BEGIN;

-- 1. 页面：按项目取最大 revision（预览包 ETag / 指纹）
--    ORDER BY revision DESC LIMIT 1 → 走 (project_id, revision DESC) 索引尾端
CREATE INDEX IF NOT EXISTS idx_studio_page_project_revision
    ON studio_page (project_id, revision DESC) WHERE del_flag = '0';

-- 2. 画布：按项目取最大 revision（预览包 ETag / 指纹）
CREATE INDEX IF NOT EXISTS idx_studio_canvas_project_revision
    ON studio_canvas (project_id, revision DESC) WHERE del_flag = '0';

-- 3. 项目：非管理员列表（create_by 过滤 + update_time 倒序）
CREATE INDEX IF NOT EXISTS idx_studio_project_owner_updated
    ON studio_project (create_by, update_time DESC) WHERE del_flag = '0';

COMMIT;
