-- 任务中心新建任务表单并入项目管理侧的「故事点」字段。
-- 背景：项目任务页的新建入口统一改用任务中心表单（/collab-task/workbench），
-- 原项目表单可填的故事点在总表没有对应列，这里补一列，避免该字段能力丢失。
-- 20261206-chenweihua

ALTER TABLE collab_task ADD COLUMN IF NOT EXISTS story_points numeric(8, 2);

COMMENT ON COLUMN collab_task.story_points IS '故事点（项目任务表单并入任务中心后保留）';
