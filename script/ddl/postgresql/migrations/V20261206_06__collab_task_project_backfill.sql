-- 回填 collab_task.project_id（20261206-chenweihua）
--
-- 背景：项目页任务列表改为展示项目下全部任务（不再按来源拆分），取数条件是 project_id = 当前项目。
-- 历史上从项目页新建的任务只写了关联业务（biz_type='project'、biz_id=项目ID），project_id 为空，
-- 这类任务会在合并后的列表里「消失」。本脚本按关联业务把 project_id 补齐；
-- 代码侧已在 OaTaskServiceImpl#createTask 补同样的兜底，保证后续新建任务不再出现该情况。

BEGIN;

UPDATE collab_task
SET project_id = biz_id
WHERE project_id IS NULL
  AND biz_type = 'project'
  AND biz_id IS NOT NULL;

COMMIT;
