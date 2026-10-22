-- =============================================================================
-- 20261022-chenweihua：collab_task 增加「相关目标 / 相关项目 / 监控人」三列
--
-- 背景：新建任务表单与详情新增多选字段，后端按本仓 CSV 字符串约定存储
--       （与 participant_ids / cc_ids / tags / watchers 同口径，逗号分隔 ID）：
--         1) goal_ids     —— 关联的 OKR 目标（多选，存 objective id）；
--         2) project_ids  —— 关联的项目（多选，存 project id），
--                            与已有的单值 project_id 并存：project_id 表示「主归属项目」，
--                            project_ids 表示「额外关联的多个项目」，互不冲突；
--         3) monitor_ids  —— 监控人（本次仅占位，权限/选人 UI 以后定义）。
--       附件不进本表，沿用独立表 collab_task_attachment + /oa/task/attachment。
--
-- 用 ADD COLUMN IF NOT EXISTS 保证幂等；不改动任何已有数据。
-- =============================================================================

ALTER TABLE collab_task
    ADD COLUMN IF NOT EXISTS goal_ids text,
    ADD COLUMN IF NOT EXISTS project_ids text,
    ADD COLUMN IF NOT EXISTS monitor_ids text;

COMMENT ON COLUMN collab_task.goal_ids IS '相关OKR目标ID，逗号分隔（多选）';
COMMENT ON COLUMN collab_task.project_ids IS '相关项目ID，逗号分隔（多选，区别于 project_id 主归属项目）';
COMMENT ON COLUMN collab_task.monitor_ids IS '监控人ID，逗号分隔（多选，权限与选人逻辑以后定义）';
