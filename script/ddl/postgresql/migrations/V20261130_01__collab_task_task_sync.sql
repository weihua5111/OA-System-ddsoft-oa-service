-- 任务统一管理——collab_task 增加来源标识与业务关联字段。
-- 背景：CRM 任务（fe_crm_task）与项目任务（pm_task）在新增/修改时通过 TaskSyncEvent
-- 同步到本表，使 /collab-task/workbench 成为所有任务的统一管理入口。
-- 原系统表结构不动，本表仅存同步副本；source + source_id 唯一定位来源任务，避免重复同步。

ALTER TABLE collab_task
    ADD COLUMN IF NOT EXISTS source varchar(16),
    ADD COLUMN IF NOT EXISTS source_id bigint,
    ADD COLUMN IF NOT EXISTS biz_type varchar(32),
    ADD COLUMN IF NOT EXISTS biz_id bigint,
    ADD COLUMN IF NOT EXISTS biz_name varchar(255),
    ADD COLUMN IF NOT EXISTS source_status varchar(32),
    ADD COLUMN IF NOT EXISTS source_url varchar(500);

COMMENT ON COLUMN collab_task.source IS '任务来源：COLLAB(原生)/CRM(客户管理)/PM(项目管理)';
COMMENT ON COLUMN collab_task.source_id IS '来源系统任务原始 ID（fe_crm_task.id / pm_task.id）';
COMMENT ON COLUMN collab_task.biz_type IS '关联业务类型：customer/lead/opportunity/order/contract/project';
COMMENT ON COLUMN collab_task.biz_id IS '关联业务 ID（客户 ID / 项目 ID 等）';
COMMENT ON COLUMN collab_task.biz_name IS '关联业务名称（冗余展示，如客户名/项目名）';
COMMENT ON COLUMN collab_task.source_status IS '来源系统原始状态（如 not_started / doing / finished）';
COMMENT ON COLUMN collab_task.source_url IS '回跳来源任务的地址（如 /crms/office/task/detail?id=xxx）';

-- 同步任务去重：同一来源 + 来源 ID 只保留一条（COLLAB 原生任务 source 为空，不进此索引）
CREATE UNIQUE INDEX IF NOT EXISTS uk_collab_task_source
    ON collab_task (source, source_id)
    WHERE source IS NOT NULL AND source_id IS NOT NULL;

-- 工作台按来源/业务筛选
CREATE INDEX IF NOT EXISTS idx_collab_task_biz
    ON collab_task (source, biz_type, biz_id)
    WHERE source IS NOT NULL;

-- 任务中心原生任务 source 为空，也要按 biz_type + biz_id 给模块任务面板取数，
-- 因此再建一个不带 source 前缀、无 WHERE 条件的索引。
CREATE INDEX IF NOT EXISTS idx_collab_task_biz_all
    ON collab_task (biz_type, biz_id)
    WHERE biz_id IS NOT NULL;
