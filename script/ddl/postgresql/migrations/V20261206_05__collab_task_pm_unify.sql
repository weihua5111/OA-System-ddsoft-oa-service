-- 项目任务统一到 collab_task 总表（20261206-chenweihua）
--
-- 背景：项目任务原先存在 pm_task，任务中心详情改读 collab_task 后，同一个任务在两张表里各有一份，
-- 项目页读 pm_task、任务中心读同步副本，列表与详情口径不一致。本脚本把 pm_task 合并进 collab_task：
--   · 语义相同、类型兼容的字段直接复用总表列（title/description/parent_id/level/progress/tags/
--     actual_start/actual_end/creator_id/version/story_points 等）；
--   · PM 专有或与总表类型冲突的字段落到 pm_ 扩展列（status/priority/计划日期/工时/迭代/依赖等），
--     由仓储层写入时投影到总表列，保证任务中心与项目页看到的是同一行数据；
--   · 保留原 pm_task.id 作为 collab_task.id，任务中心详情、评论、附件、工时的引用不需要改号。
-- 迁移完成后删除 pm_task 物理表，以及历史上按 (source='PM', source_id) 生成的独立副本行。

BEGIN;

-- 1) PM 扩展列：只放总表没有、或类型不一致无法直接复用的字段
ALTER TABLE collab_task
    ADD COLUMN IF NOT EXISTS pm_task_no integer,
    ADD COLUMN IF NOT EXISTS pm_task_code varchar(32),
    ADD COLUMN IF NOT EXISTS pm_item_type varchar(32),
    ADD COLUMN IF NOT EXISTS pm_path varchar(500),
    ADD COLUMN IF NOT EXISTS pm_sort_no integer,
    ADD COLUMN IF NOT EXISTS pm_rank varchar(64),
    ADD COLUMN IF NOT EXISTS pm_status varchar(32),
    ADD COLUMN IF NOT EXISTS pm_status_category varchar(20),
    ADD COLUMN IF NOT EXISTS pm_priority varchar(4),
    ADD COLUMN IF NOT EXISTS pm_assignee_name varchar(64),
    ADD COLUMN IF NOT EXISTS pm_creator_name varchar(64),
    ADD COLUMN IF NOT EXISTS pm_planned_start date,
    ADD COLUMN IF NOT EXISTS pm_planned_end date,
    ADD COLUMN IF NOT EXISTS pm_baseline_start date,
    ADD COLUMN IF NOT EXISTS pm_baseline_end date,
    ADD COLUMN IF NOT EXISTS pm_estimated_hours numeric(8,2),
    ADD COLUMN IF NOT EXISTS pm_remaining_hours numeric(8,2),
    ADD COLUMN IF NOT EXISTS pm_consumed_hours numeric(8,2),
    ADD COLUMN IF NOT EXISTS pm_duration_days integer,
    ADD COLUMN IF NOT EXISTS pm_is_milestone char(1),
    ADD COLUMN IF NOT EXISTS pm_iteration_id bigint,
    ADD COLUMN IF NOT EXISTS pm_constraint_type varchar(20),
    ADD COLUMN IF NOT EXISTS pm_constraint_date date,
    ADD COLUMN IF NOT EXISTS pm_total_float integer,
    ADD COLUMN IF NOT EXISTS pm_security_role varchar(32),
    ADD COLUMN IF NOT EXISTS pm_extra_json text,
    ADD COLUMN IF NOT EXISTS pm_change_freeze char(1),
    ADD COLUMN IF NOT EXISTS pm_external_id varchar(64),
    ADD COLUMN IF NOT EXISTS pm_create_by varchar(64),
    ADD COLUMN IF NOT EXISTS pm_update_by varchar(64),
    ADD COLUMN IF NOT EXISTS pm_del_flag char(1) DEFAULT '0';

COMMENT ON COLUMN collab_task.pm_task_no IS '项目任务编号（项目内自增，PM 专有）';
COMMENT ON COLUMN collab_task.pm_task_code IS '项目任务编号文本（项目 key-序号）';
COMMENT ON COLUMN collab_task.pm_status IS '项目任务状态 key（项目工作流配置驱动）';
COMMENT ON COLUMN collab_task.pm_status_category IS '项目任务状态类别 todo/doing/done/closed';
COMMENT ON COLUMN collab_task.pm_priority IS '项目任务优先级 P0-P3';
COMMENT ON COLUMN collab_task.pm_planned_start IS '计划开始（date，与总表 plan_start 时间戳互补）';
COMMENT ON COLUMN collab_task.pm_planned_end IS '计划结束（date）';
COMMENT ON COLUMN collab_task.pm_estimated_hours IS '预估工时（numeric，总表 est_hours 为整型投影）';
COMMENT ON COLUMN collab_task.pm_remaining_hours IS '剩余工时';
COMMENT ON COLUMN collab_task.pm_consumed_hours IS '已用工时（总表 actual_hours 为整型投影）';
COMMENT ON COLUMN collab_task.pm_iteration_id IS '所属迭代（pm_iteration.id）';
COMMENT ON COLUMN collab_task.pm_rank IS '树形排序值（LexoRank）';
COMMENT ON COLUMN collab_task.pm_del_flag IS '项目任务逻辑删除标记 0存在/1删除（总表 del_flag 同步投影）';

-- 项目任务标题上限 300，总表原为 255
ALTER TABLE collab_task ALTER COLUMN title TYPE varchar(300);

COMMENT ON COLUMN collab_task.source IS '任务来源：空(任务中心原生)/CRM(客户管理)/PM(项目管理)；PM 行即项目任务本体';

-- 2) 数据迁移：清理历史同步副本 → 搬 pm_task → 删表
DO $$
DECLARE
    t text;
BEGIN
    -- 新环境没有 PM 模块时直接跳过
    IF to_regclass('pm_task') IS NULL THEN
        RETURN;
    END IF;

    -- 2.1 历史同步副本：PM 任务曾在总表里生成过一条 id 不同的副本（source='PM' 且 id<>source_id）。
    -- 迁移后 PM 任务本体就是总表里的那一行，副本必须删掉，否则同一任务出现两条。
    -- 副本上的任务中心评论/附件/成员/依赖/日志随之清理（原系统的评论/附件在 pm_* 表里，不受影响）。
    DROP TABLE IF EXISTS pm_copy_ids;
    CREATE TEMP TABLE pm_copy_ids AS
        SELECT id FROM collab_task
         WHERE source = 'PM' AND source_id IS NOT NULL AND id <> source_id;

    FOREACH t IN ARRAY ARRAY['collab_task_comment', 'collab_task_attachment', 'collab_task_member', 'collab_task_log'] LOOP
        IF to_regclass(t) IS NOT NULL THEN
            EXECUTE format('DELETE FROM %I WHERE task_id IN (SELECT id FROM pm_copy_ids)', t);
        END IF;
    END LOOP;

    IF to_regclass('collab_task_dependency') IS NOT NULL THEN
        DELETE FROM collab_task_dependency
         WHERE task_id IN (SELECT id FROM pm_copy_ids)
            OR target_task_id IN (SELECT id FROM pm_copy_ids);
    END IF;

    DELETE FROM collab_task WHERE id IN (SELECT id FROM pm_copy_ids);

    -- 2.2 清掉与 pm_task 同 id 的残留行，保证下面能按主键直插（正常不存在）
    DELETE FROM collab_task WHERE id IN (SELECT id FROM pm_task);

    -- 2.3 搬数据：状态/优先级按项目工作流类别映射到总表九态/四级，PM 原值留在 pm_ 列
    INSERT INTO collab_task (
        id, task_no, title, description, type, category, status, priority, parent_id, level,
        owner_id, creator_id, project_id, plan_start, plan_end, actual_start, actual_end,
        due_date, complete_time, est_hours, actual_hours, story_points, progress, tags,
        sort_order, version, create_time, update_time, del_flag, tenant_id,
        source, source_id, biz_type, biz_id, source_status, source_url,
        pm_task_no, pm_task_code, pm_item_type, pm_path, pm_sort_no, pm_rank, pm_status,
        pm_status_category, pm_priority, pm_assignee_name, pm_creator_name, pm_planned_start,
        pm_planned_end, pm_baseline_start, pm_baseline_end, pm_estimated_hours,
        pm_remaining_hours, pm_consumed_hours, pm_duration_days, pm_is_milestone,
        pm_iteration_id, pm_constraint_type, pm_constraint_date, pm_total_float,
        pm_security_role, pm_extra_json, pm_change_freeze, pm_external_id,
        pm_create_by, pm_update_by, pm_del_flag
    )
    SELECT
        t.id,
        t.task_code,
        t.title,
        t.description,
        t.item_type,
        'PM',
        CASE COALESCE(t.status_category, 'todo')
            WHEN 'doing' THEN 3
            WHEN 'done' THEN 6
            WHEN 'closed' THEN 8
            ELSE 2
        END,
        CASE upper(COALESCE(t.priority, 'P2'))
            WHEN 'P0' THEN 4
            WHEN 'P1' THEN 3
            WHEN 'P3' THEN 1
            ELSE 2
        END,
        t.parent_id,
        COALESCE(t.level, 1),
        t.assignee_id,
        t.creator_id,
        t.project_id,
        t.planned_start::timestamp,
        t.planned_end::timestamp,
        t.actual_start,
        t.actual_end,
        t.planned_end::timestamp,
        t.actual_end,
        round(COALESCE(t.estimated_hours, 0))::integer,
        round(COALESCE(t.consumed_hours, 0))::integer,
        t.story_points,
        COALESCE(t.progress, 0),
        t.tags,
        COALESCE(t.sort_no, 0),
        COALESCE(t.version, 0),
        COALESCE(t.create_time, CURRENT_TIMESTAMP),
        COALESCE(t.update_time, t.create_time, CURRENT_TIMESTAMP),
        CASE WHEN COALESCE(t.del_flag, '0') = '1' THEN 1 ELSE 0 END,
        COALESCE(t.tenant_id, '000000'),
        'PM', t.id, 'project', t.project_id, t.status, NULL,
        t.task_no, t.task_code, t.item_type, t.path, t.sort_no, t.rank, t.status,
        t.status_category, t.priority, t.assignee_name, t.creator_name, t.planned_start,
        t.planned_end, t.baseline_start, t.baseline_end, t.estimated_hours,
        t.remaining_hours, t.consumed_hours, t.duration_days, t.is_milestone,
        t.iteration_id, t.constraint_type, t.constraint_date, t.total_float,
        t.security_role, t.extra_json, t.change_freeze, t.external_id,
        t.create_by, t.update_by, COALESCE(t.del_flag, '0')
    FROM pm_task t;

    -- 2.4 物理删除 pm_task：此后项目任务只存在 collab_task
    DROP TABLE pm_task;
    DROP TABLE IF EXISTS pm_copy_ids;
END $$;

-- 3) 项目任务查询索引（只覆盖 source='PM' 的行，不影响任务中心自己的索引）
CREATE INDEX IF NOT EXISTS idx_collab_task_pm_project_rank
    ON collab_task (project_id, pm_rank) WHERE source = 'PM';
CREATE INDEX IF NOT EXISTS idx_collab_task_pm_project_parent
    ON collab_task (project_id, parent_id) WHERE source = 'PM';
CREATE INDEX IF NOT EXISTS idx_collab_task_pm_iteration
    ON collab_task (pm_iteration_id) WHERE pm_iteration_id IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uk_collab_task_pm_task_no
    ON collab_task (project_id, pm_task_no)
    WHERE source = 'PM' AND pm_del_flag = '0';

COMMIT;
