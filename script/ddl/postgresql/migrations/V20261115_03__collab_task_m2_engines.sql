-- ============================================================================
-- 20261115-chenweihua：协同任务 M2 闭环引擎配套结构（优化清单 P1-01/04/05/06/10）
--
-- 内容：
--   1. collab_task_dependency 补 lag_days（依赖滞后量，P1-05）+ target_task_id 索引
--      （后继查询 OaTaskServiceImpl.getSuccessorList 走该列，原无索引）；
--   2. collab_task_recurrence 补 last_gen_date（重复任务生成引擎水位，P1-04）；
--   3. collab_task_read 按人阅读回执表（P1-06，替代任务级全局 read_flag）；
--   4. collab_task 组合索引 (owner_id,status)、(parent_id,sort_order)（P1-10 筛选/排序）。
--
-- 幂等：ADD COLUMN IF NOT EXISTS / CREATE INDEX IF NOT EXISTS / CREATE TABLE IF NOT EXISTS。
-- 约定：与既有 collab_task_* 表一致（tenant_id 默认 '000000'，del_flag 默认 0，
--       create_time 默认 CURRENT_TIMESTAMP，id 走序列）。
-- ============================================================================

BEGIN;

-- 1. 依赖滞后量 + 后继查询索引 ------------------------------------------------
ALTER TABLE collab_task_dependency ADD COLUMN IF NOT EXISTS lag_days integer DEFAULT 0;
COMMENT ON COLUMN collab_task_dependency.lag_days IS '依赖滞后天数（FS/SS/FF/SF 通用，P1-05）';
CREATE INDEX IF NOT EXISTS idx_collab_task_dep_target ON collab_task_dependency (target_task_id);

-- 2. 重复任务生成水位 --------------------------------------------------------
ALTER TABLE collab_task_recurrence ADD COLUMN IF NOT EXISTS last_gen_date date;
COMMENT ON COLUMN collab_task_recurrence.last_gen_date IS '最近一次生成实例的日期（生成引擎水位，P1-04）';

-- 3. 按人阅读回执 -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS collab_task_read (
    id          bigserial PRIMARY KEY,
    task_id     bigint NOT NULL,
    user_id     bigint NOT NULL,
    read_flag   integer DEFAULT 0,
    read_time   timestamp,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag    integer DEFAULT 0,
    tenant_id   varchar(20) DEFAULT '000000',
    CONSTRAINT uk_collab_task_read UNIQUE (task_id, user_id)
);
COMMENT ON TABLE collab_task_read IS '任务按人阅读回执（P1-06：分配/抄送生成应读名单，替代任务级全局 read_flag）';
CREATE INDEX IF NOT EXISTS idx_collab_task_read_user ON collab_task_read (user_id, read_flag);
CREATE INDEX IF NOT EXISTS idx_collab_task_read_task ON collab_task_read (task_id);

-- 4. 主表组合索引（筛选/排序） ------------------------------------------------
CREATE INDEX IF NOT EXISTS idx_collab_task_owner_status ON collab_task (owner_id, status);
CREATE INDEX IF NOT EXISTS idx_collab_task_parent_sort ON collab_task (parent_id, sort_order);

COMMIT;