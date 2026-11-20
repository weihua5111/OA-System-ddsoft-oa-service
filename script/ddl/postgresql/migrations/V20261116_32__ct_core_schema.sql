-- ============================================================================
-- 20261116-chenweihua：协同任务重构 ct_* 核心域建表（综合开发指南 T0-01，§5.1）
-- 依据：docs/20261116-协同任务系统重构-综合开发指南.md（oa-web）
-- 与旧 collab_task_* 完全隔离双跑；旧表原样保留至 M1 验收后归档。
-- 主键雪花 ID 由应用层 ASSIGN_ID 写入，故 bigint 无默认值（非 bigserial）。
-- 幂等：CREATE TABLE IF NOT EXISTS + CREATE INDEX IF NOT EXISTS。
-- ============================================================================

BEGIN;

-- ----------------------------------------------------------------------------
-- 1. ct_task 任务主表（零 CSV 多值列；成员/标签/关联全部关系表化）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_task (
    id bigint PRIMARY KEY,
    task_no varchar(64) NOT NULL,
    type_code varchar(32) DEFAULT 'TASK' NOT NULL,
    title varchar(255) NOT NULL,
    description text,
    status_code varchar(32) DEFAULT 'DRAFT' NOT NULL,
    priority smallint DEFAULT 2 NOT NULL,
    owner_id bigint,
    creator_id bigint NOT NULL,
    parent_id bigint,
    root_id bigint,
    level integer DEFAULT 1 NOT NULL,
    set_id bigint,
    project_id bigint,
    dept_id bigint,
    plan_start timestamp,
    plan_end timestamp,
    actual_start timestamp,
    actual_end timestamp,
    due_date timestamp,
    complete_time timestamp,
    est_hours numeric(6,2) DEFAULT 0,
    actual_hours numeric(6,2) DEFAULT 0,
    progress smallint DEFAULT 0 NOT NULL,
    progress_mode varchar(16) DEFAULT 'MANUAL' NOT NULL,
    weight integer DEFAULT 1 NOT NULL,
    risk_level smallint DEFAULT 0 NOT NULL,
    block_reason varchar(500),
    custom_fields jsonb,
    sort_order integer DEFAULT 0 NOT NULL,
    version integer DEFAULT 0 NOT NULL,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    update_by bigint,
    update_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    delete_by bigint,
    delete_time timestamp,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT ck_ct_task_priority CHECK (priority BETWEEN 1 AND 4),
    CONSTRAINT ck_ct_task_progress CHECK (progress BETWEEN 0 AND 100),
    CONSTRAINT ck_ct_task_progress_mode CHECK (progress_mode IN ('MANUAL','ROLLUP','WORKLOG'))
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_ct_task_no ON ct_task (task_no) WHERE del_flag = 0;
CREATE INDEX IF NOT EXISTS idx_ct_task_owner_status ON ct_task (owner_id, status_code);
CREATE INDEX IF NOT EXISTS idx_ct_task_set_status ON ct_task (set_id, status_code);
CREATE INDEX IF NOT EXISTS idx_ct_task_project ON ct_task (project_id);
CREATE INDEX IF NOT EXISTS idx_ct_task_due ON ct_task (due_date);
CREATE INDEX IF NOT EXISTS idx_ct_task_parent ON ct_task (parent_id, sort_order);
CREATE INDEX IF NOT EXISTS idx_ct_task_tenant_del ON ct_task (tenant_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_ct_task_creator ON ct_task (creator_id);
CREATE INDEX IF NOT EXISTS idx_ct_task_custom ON ct_task USING gin (custom_fields);

-- ----------------------------------------------------------------------------
-- 2. ct_member 成员唯一权威轨道（OWNER/PARTICIPANT/CC/WATCHER）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_member (
    id bigint PRIMARY KEY,
    task_id bigint NOT NULL,
    user_id bigint NOT NULL,
    role varchar(16) NOT NULL,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT uk_ct_member UNIQUE (task_id, user_id, role),
    CONSTRAINT ck_ct_member_role CHECK (role IN ('OWNER','PARTICIPANT','CC','WATCHER'))
);
CREATE INDEX IF NOT EXISTS idx_ct_member_user ON ct_member (user_id, role);

-- ----------------------------------------------------------------------------
-- 3. ct_type 工作项类型注册（P0 内置 TASK；P2 扩展 REQUIREMENT/BUG/MILESTONE）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_type (
    id bigint PRIMARY KEY,
    code varchar(32) NOT NULL,
    name varchar(64) NOT NULL,
    icon varchar(64),
    builtin smallint DEFAULT 0 NOT NULL,
    field_scheme_id bigint,
    status_scheme_id bigint,
    enabled smallint DEFAULT 1 NOT NULL,
    sort_order integer DEFAULT 0 NOT NULL,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    update_by bigint,
    update_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT uk_ct_type_code UNIQUE (code, tenant_id)
);

-- ----------------------------------------------------------------------------
-- 4. ct_status_scheme / ct_status / ct_transition 可配置状态机三表
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_status_scheme (
    id bigint PRIMARY KEY,
    name varchar(64) NOT NULL,
    scope varchar(16) DEFAULT 'GLOBAL' NOT NULL,
    ref_id bigint,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    update_by bigint,
    update_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT ck_ct_scheme_scope CHECK (scope IN ('GLOBAL','PROJECT','TYPE'))
);

CREATE TABLE IF NOT EXISTS ct_status (
    id bigint PRIMARY KEY,
    scheme_id bigint NOT NULL,
    code varchar(32) NOT NULL,
    name varchar(64) NOT NULL,
    category varchar(16) NOT NULL,
    color varchar(32),
    sort_order integer DEFAULT 0 NOT NULL,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT uk_ct_status UNIQUE (scheme_id, code),
    CONSTRAINT ck_ct_status_category CHECK (category IN ('TODO','DOING','DONE','CANCELLED'))
);

CREATE TABLE IF NOT EXISTS ct_transition (
    id bigint PRIMARY KEY,
    scheme_id bigint NOT NULL,
    from_code varchar(32) NOT NULL,
    to_code varchar(32) NOT NULL,
    guard_json jsonb,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT uk_ct_transition UNIQUE (scheme_id, from_code, to_code)
);
CREATE INDEX IF NOT EXISTS idx_ct_transition_scheme ON ct_transition (scheme_id);

-- ----------------------------------------------------------------------------
-- 5. ct_dependency 任务依赖（FS/SS/FF/SF + lag；CPM 服务端计算）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_dependency (
    id bigint PRIMARY KEY,
    task_id bigint NOT NULL,
    target_task_id bigint NOT NULL,
    dep_type varchar(4) DEFAULT 'FS' NOT NULL,
    lag_days integer DEFAULT 0 NOT NULL,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT uk_ct_dependency UNIQUE (task_id, target_task_id),
    CONSTRAINT ck_ct_dep_type CHECK (dep_type IN ('FS','SS','FF','SF')),
    CONSTRAINT ck_ct_dep_not_self CHECK (task_id <> target_task_id)
);
CREATE INDEX IF NOT EXISTS idx_ct_dep_target ON ct_dependency (target_task_id);

-- ----------------------------------------------------------------------------
-- 6. ct_relation 类型化关联唯一轨道（替代 goal_ids/project_ids/monitor_ids CSV）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_relation (
    id bigint PRIMARY KEY,
    source_task_id bigint NOT NULL,
    relation_type varchar(16) DEFAULT 'RELATES' NOT NULL,
    target_type varchar(16) DEFAULT 'task' NOT NULL,
    target_id bigint,
    external_no varchar(100),
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT ck_ct_relation_type CHECK (relation_type IN ('RELATES','DUPLICATE','EXTERNAL')),
    CONSTRAINT ck_ct_target_type CHECK (target_type IN ('task','goal','project','flow_instance'))
);
CREATE INDEX IF NOT EXISTS idx_ct_relation_source ON ct_relation (source_task_id);
CREATE INDEX IF NOT EXISTS idx_ct_relation_target ON ct_relation (target_type, target_id);

-- ----------------------------------------------------------------------------
-- 7. ct_progress 进展一等实体（飞书范式，取代旧 collab_task_report）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_progress (
    id bigint PRIMARY KEY,
    task_id bigint NOT NULL,
    author_id bigint NOT NULL,
    title varchar(255) NOT NULL,
    content text,
    health varchar(8) DEFAULT 'GREEN' NOT NULL,
    progress_value smallint,
    work_date date NOT NULL,
    report_kind varchar(16) DEFAULT 'custom' NOT NULL,
    review_status smallint DEFAULT 0 NOT NULL,
    reviewer_id bigint,
    review_comment varchar(1000),
    review_time timestamp,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    update_by bigint,
    update_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT ck_ct_progress_health CHECK (health IN ('GREEN','YELLOW','RED')),
    CONSTRAINT ck_ct_progress_kind CHECK (report_kind IN ('daily','weekly','milestone','closing','custom')),
    CONSTRAINT ck_ct_progress_value CHECK (progress_value IS NULL OR progress_value BETWEEN 0 AND 100)
);
CREATE INDEX IF NOT EXISTS idx_ct_progress_task ON ct_progress (task_id, work_date);
CREATE INDEX IF NOT EXISTS idx_ct_progress_author ON ct_progress (author_id, work_date);

-- ----------------------------------------------------------------------------
-- 8. ct_worklog 工时（小数工时 + 审批；TAPD 进度公式数据基础）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_worklog (
    id bigint PRIMARY KEY,
    task_id bigint NOT NULL,
    user_id bigint NOT NULL,
    work_date date NOT NULL,
    hours numeric(6,2) NOT NULL,
    remaining_hours numeric(6,2),
    content varchar(1000),
    status smallint DEFAULT 0 NOT NULL,
    audit_user_id bigint,
    audit_comment varchar(500),
    audit_time timestamp,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    update_by bigint,
    update_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT ck_ct_worklog_hours CHECK (hours >= 0 AND hours <= 24)
);
CREATE INDEX IF NOT EXISTS idx_ct_worklog_task ON ct_worklog (task_id);
CREATE INDEX IF NOT EXISTS idx_ct_worklog_user_date ON ct_worklog (user_id, work_date);

-- ----------------------------------------------------------------------------
-- 9. ct_checklist / ct_check_record 检查项（废除"必须挂子任务"不变式）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_checklist (
    id bigint PRIMARY KEY,
    task_id bigint NOT NULL,
    sub_task_id bigint,
    title varchar(255) NOT NULL,
    checked smallint DEFAULT 0 NOT NULL,
    assignee_id bigint,
    due_date date,
    check_cycle varchar(16),
    next_check_date date,
    sort_order integer DEFAULT 0 NOT NULL,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    update_by bigint,
    update_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_ct_checklist_task ON ct_checklist (task_id);

CREATE TABLE IF NOT EXISTS ct_check_record (
    id bigint PRIMARY KEY,
    check_item_id bigint NOT NULL,
    task_id bigint NOT NULL,
    check_date date NOT NULL,
    result varchar(1000),
    finished smallint DEFAULT 0 NOT NULL,
    check_by bigint NOT NULL,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_ct_check_record_item ON ct_check_record (check_item_id, check_date);

-- ----------------------------------------------------------------------------
-- 10. ct_comment 评论（楼中楼 + 内外部 scope；@对象走 ct_comment_at）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_comment (
    id bigint PRIMARY KEY,
    task_id bigint NOT NULL,
    parent_id bigint,
    scope varchar(8) DEFAULT 'inner' NOT NULL,
    content text NOT NULL,
    like_count integer DEFAULT 0 NOT NULL,
    user_id bigint NOT NULL,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    update_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT ck_ct_comment_scope CHECK (scope IN ('inner','outer'))
);
CREATE INDEX IF NOT EXISTS idx_ct_comment_task ON ct_comment (task_id, create_time);

-- ----------------------------------------------------------------------------
-- 11. ct_attachment 附件（biz_type 多态挂载；file_id 接 filemanager 版本/预览）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_attachment (
    id bigint PRIMARY KEY,
    biz_type varchar(16) DEFAULT 'task' NOT NULL,
    biz_id bigint NOT NULL,
    file_id bigint NOT NULL,
    file_name varchar(255),
    file_size bigint DEFAULT 0,
    file_type varchar(50),
    permission varchar(16) DEFAULT 'download' NOT NULL,
    upload_by bigint NOT NULL,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT ck_ct_attachment_biz CHECK (biz_type IN ('task','progress','comment'))
);
CREATE INDEX IF NOT EXISTS idx_ct_attachment_biz ON ct_attachment (biz_type, biz_id);

-- ----------------------------------------------------------------------------
-- 12. ct_activity 字段级变更动态（操作人一律服务端登录态）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_activity (
    id bigint PRIMARY KEY,
    task_id bigint NOT NULL,
    action_type varchar(32) NOT NULL,
    field_name varchar(64),
    before_value text,
    after_value text,
    operator_id bigint NOT NULL,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_ct_activity_task ON ct_activity (task_id, create_time);

COMMIT;

-- ----------------------------------------------------------------------------
-- 可回滚校验块：核心域 15 表必须齐全（缺表即报错，Flyway 标记失败）
-- ----------------------------------------------------------------------------
DO $$
DECLARE
    missing integer;
BEGIN
    SELECT count(*) INTO missing
    FROM unnest(ARRAY['ct_task','ct_member','ct_type','ct_status_scheme','ct_status',
                      'ct_transition','ct_dependency','ct_relation','ct_progress','ct_worklog',
                      'ct_checklist','ct_check_record','ct_comment','ct_attachment','ct_activity']) t
    WHERE NOT EXISTS (SELECT 1 FROM pg_tables WHERE schemaname = 'public' AND tablename = t);
    IF missing > 0 THEN
        RAISE EXCEPTION 'ct 核心域建表不完整，缺 % 张表', missing;
    END IF;
END $$;