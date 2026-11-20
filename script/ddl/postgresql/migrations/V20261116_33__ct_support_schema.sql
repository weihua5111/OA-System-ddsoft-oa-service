-- ============================================================================
-- 20261116-chenweihua：协同任务重构 ct_* 支撑域建表（综合开发指南 T0-01，§5.1）
-- 23 张支撑表 + pg_trgm 全文检索（容错安装，失败退化 ILIKE 由应用层兜底）。
-- 幂等：CREATE TABLE IF NOT EXISTS + CREATE INDEX IF NOT EXISTS。
-- ============================================================================

BEGIN;

-- ----------------------------------------------------------------------------
-- 1. ct_set 任务集/项目空间（capacity_hours 废 40h 硬编码）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_set (
    id bigint PRIMARY KEY,
    name varchar(128) NOT NULL,
    parent_id bigint,
    stage varchar(32),
    capacity_hours numeric(6,2) DEFAULT 40,
    description varchar(500),
    sort_order integer DEFAULT 0 NOT NULL,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    update_by bigint,
    update_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_ct_set_parent ON ct_set (parent_id);

-- ----------------------------------------------------------------------------
-- 2. ct_notify / ct_notify_rule 通知（合并/免打扰/分级；多渠道）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_notify (
    id bigint PRIMARY KEY,
    user_id bigint NOT NULL,
    channel varchar(16) DEFAULT 'system' NOT NULL,
    level smallint DEFAULT 1 NOT NULL,
    biz_type varchar(32) NOT NULL,
    biz_id bigint,
    title varchar(255),
    content varchar(1000),
    merge_key varchar(128),
    read_flag smallint DEFAULT 0 NOT NULL,
    read_time timestamp,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT ck_ct_notify_channel CHECK (channel IN ('system','im','email'))
);
CREATE INDEX IF NOT EXISTS idx_ct_notify_user ON ct_notify (user_id, read_flag, create_time);
CREATE INDEX IF NOT EXISTS idx_ct_notify_merge ON ct_notify (merge_key);

CREATE TABLE IF NOT EXISTS ct_notify_rule (
    id bigint PRIMARY KEY,
    user_id bigint NOT NULL,
    advance_days integer DEFAULT 1 NOT NULL,
    dnd_start time,
    dnd_end time,
    merge_flag smallint DEFAULT 1 NOT NULL,
    channels varchar(64) DEFAULT 'system',
    enabled smallint DEFAULT 1 NOT NULL,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    update_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT uk_ct_notify_rule_user UNIQUE (user_id, tenant_id)
);

-- ----------------------------------------------------------------------------
-- 3. ct_view 保存视图（个人/共享命名视图）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_view (
    id bigint PRIMARY KEY,
    owner_id bigint NOT NULL,
    name varchar(128) NOT NULL,
    scope varchar(8) DEFAULT 'private' NOT NULL,
    view_type varchar(16) DEFAULT 'list' NOT NULL,
    query_json jsonb NOT NULL,
    set_id bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    update_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT ck_ct_view_scope CHECK (scope IN ('private','shared'))
);
CREATE INDEX IF NOT EXISTS idx_ct_view_owner ON ct_view (owner_id);

-- ----------------------------------------------------------------------------
-- 4. ct_field_def 自定义字段（按方案绑定；六类型）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_field_def (
    id bigint PRIMARY KEY,
    scheme_id bigint NOT NULL,
    field_key varchar(64) NOT NULL,
    field_name varchar(64) NOT NULL,
    field_type varchar(16) NOT NULL,
    required smallint DEFAULT 0 NOT NULL,
    options jsonb,
    visible_roles varchar(128),
    sort_order integer DEFAULT 0 NOT NULL,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    update_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT uk_ct_field_def UNIQUE (scheme_id, field_key),
    CONSTRAINT ck_ct_field_type CHECK (field_type IN ('text','number','select','multi_select','member','date'))
);

-- ----------------------------------------------------------------------------
-- 5. ct_tag / ct_tag_rel 标签单轨（主表不再存 tags 列）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_tag (
    id bigint PRIMARY KEY,
    name varchar(64) NOT NULL,
    color varchar(32),
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT uk_ct_tag_name UNIQUE (name, tenant_id)
);

CREATE TABLE IF NOT EXISTS ct_tag_rel (
    id bigint PRIMARY KEY,
    task_id bigint NOT NULL,
    tag_id bigint NOT NULL,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT uk_ct_tag_rel UNIQUE (task_id, tag_id)
);
CREATE INDEX IF NOT EXISTS idx_ct_tag_rel_tag ON ct_tag_rel (tag_id);

-- ----------------------------------------------------------------------------
-- 6. ct_template 任务模板（snapshot + 日期偏移实例化）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_template (
    id bigint PRIMARY KEY,
    name varchar(128) NOT NULL,
    type_code varchar(32) DEFAULT 'TASK' NOT NULL,
    snapshot jsonb NOT NULL,
    set_id bigint,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    update_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL
);

-- ----------------------------------------------------------------------------
-- 7. ct_automation / ct_automation_log 自动化规则引擎
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_automation (
    id bigint PRIMARY KEY,
    name varchar(128) NOT NULL,
    set_id bigint,
    trigger_type varchar(32) NOT NULL,
    trigger_json jsonb,
    condition_json jsonb,
    action_json jsonb NOT NULL,
    enabled smallint DEFAULT 1 NOT NULL,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    update_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT ck_ct_automation_trigger CHECK (trigger_type IN ('status_change','due','field_change','schedule'))
);

CREATE TABLE IF NOT EXISTS ct_automation_log (
    id bigint PRIMARY KEY,
    rule_id bigint NOT NULL,
    task_id bigint,
    trigger_type varchar(32),
    result varchar(16) NOT NULL,
    detail varchar(1000),
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_ct_automation_log_rule ON ct_automation_log (rule_id, create_time);

-- ----------------------------------------------------------------------------
-- 8. ct_baseline / ct_baseline_item 基线（行存 item，variance 可计算）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_baseline (
    id bigint PRIMARY KEY,
    set_id bigint NOT NULL,
    name varchar(128) NOT NULL,
    active_flag smallint DEFAULT 0 NOT NULL,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_ct_baseline_set ON ct_baseline (set_id);

CREATE TABLE IF NOT EXISTS ct_baseline_item (
    id bigint PRIMARY KEY,
    baseline_id bigint NOT NULL,
    task_id bigint NOT NULL,
    plan_start timestamp,
    plan_end timestamp,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT uk_ct_baseline_item UNIQUE (baseline_id, task_id)
);

-- ----------------------------------------------------------------------------
-- 9. ct_metric_daily 度量快照（stat_date+set_id 唯一 upsert）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_metric_daily (
    id bigint PRIMARY KEY,
    stat_date date NOT NULL,
    set_id bigint NOT NULL,
    total integer DEFAULT 0 NOT NULL,
    done integer DEFAULT 0 NOT NULL,
    in_progress integer DEFAULT 0 NOT NULL,
    overdue integer DEFAULT 0 NOT NULL,
    created integer DEFAULT 0 NOT NULL,
    remaining_hours numeric(10,2) DEFAULT 0,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT uk_ct_metric_daily UNIQUE (stat_date, set_id, tenant_id)
);

-- ----------------------------------------------------------------------------
-- 10. ct_share / ct_share_log 对外分享（密码哈希；访客匿名链路）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_share (
    id bigint PRIMARY KEY,
    task_id bigint NOT NULL,
    token varchar(64) NOT NULL,
    permission varchar(16) DEFAULT 'view' NOT NULL,
    password_hash varchar(128),
    expire_time timestamp,
    watermark varchar(128),
    view_count integer DEFAULT 0 NOT NULL,
    revoked smallint DEFAULT 0 NOT NULL,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT uk_ct_share_token UNIQUE (token)
);
CREATE INDEX IF NOT EXISTS idx_ct_share_task ON ct_share (task_id);

CREATE TABLE IF NOT EXISTS ct_share_log (
    id bigint PRIMARY KEY,
    share_id bigint NOT NULL,
    visitor_ip varchar(64),
    visitor_ua varchar(500),
    action varchar(32),
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_ct_share_log_share ON ct_share_log (share_id, create_time);

-- ----------------------------------------------------------------------------
-- 11. ct_recurrence 循环任务（last_gen_date 水位幂等）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_recurrence (
    id bigint PRIMARY KEY,
    task_id bigint NOT NULL,
    freq varchar(16) NOT NULL,
    interval_num integer DEFAULT 1 NOT NULL,
    day_of_week smallint,
    day_of_month smallint,
    start_date date,
    end_date date,
    rule_json jsonb,
    last_gen_date date,
    enabled smallint DEFAULT 1 NOT NULL,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    update_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT ck_ct_recurrence_freq CHECK (freq IN ('daily','weekly','monthly','yearly'))
);
CREATE INDEX IF NOT EXISTS idx_ct_recurrence_task ON ct_recurrence (task_id);

-- ----------------------------------------------------------------------------
-- 12. ct_acceptance 验收（单人/会签/逐级；ApprovalProvider SPI 可挂流程引擎）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_acceptance (
    id bigint PRIMARY KEY,
    task_id bigint NOT NULL,
    mode varchar(16) DEFAULT 'single' NOT NULL,
    provider varchar(16) DEFAULT 'internal' NOT NULL,
    external_instance_id varchar(100),
    acceptance_items jsonb,
    result smallint DEFAULT 0 NOT NULL,
    score smallint,
    comment varchar(1000),
    approver_id bigint,
    pass_count integer DEFAULT 0 NOT NULL,
    required_count integer DEFAULT 1 NOT NULL,
    approve_time timestamp,
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    update_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT ck_ct_acceptance_mode CHECK (mode IN ('single','counter','level')),
    CONSTRAINT ck_ct_acceptance_provider CHECK (provider IN ('internal','external'))
);
CREATE INDEX IF NOT EXISTS idx_ct_acceptance_task ON ct_acceptance (task_id);

-- ----------------------------------------------------------------------------
-- 13. ct_cost 成本台账
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_cost (
    id bigint PRIMARY KEY,
    task_id bigint NOT NULL,
    cost_type varchar(32) NOT NULL,
    amount numeric(18,2) DEFAULT 0 NOT NULL,
    est_amount numeric(18,2),
    currency varchar(8) DEFAULT 'CNY' NOT NULL,
    remark varchar(500),
    create_by bigint,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag integer DEFAULT 0 NOT NULL,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_ct_cost_task ON ct_cost (task_id);

-- ----------------------------------------------------------------------------
-- 14. ct_read_receipt / ct_favorite / ct_risk
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_read_receipt (
    id bigint PRIMARY KEY,
    task_id bigint NOT NULL,
    user_id bigint NOT NULL,
    read_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT uk_ct_read_receipt UNIQUE (task_id, user_id)
);

CREATE TABLE IF NOT EXISTS ct_favorite (
    id bigint PRIMARY KEY,
    task_id bigint NOT NULL,
    user_id bigint NOT NULL,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT uk_ct_favorite UNIQUE (task_id, user_id)
);
CREATE INDEX IF NOT EXISTS idx_ct_favorite_user ON ct_favorite (user_id);

CREATE TABLE IF NOT EXISTS ct_risk (
    id bigint PRIMARY KEY,
    task_id bigint NOT NULL,
    risk_type varchar(32) NOT NULL,
    risk_level smallint DEFAULT 1 NOT NULL,
    status smallint DEFAULT 0 NOT NULL,
    overdue_days integer DEFAULT 0,
    scan_time timestamp,
    urge_by bigint,
    urge_comment varchar(500),
    urge_time timestamp,
    solve_by bigint,
    solve_time timestamp,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    update_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_ct_risk_task ON ct_risk (task_id);
CREATE INDEX IF NOT EXISTS idx_ct_risk_status ON ct_risk (status, risk_level);

-- ----------------------------------------------------------------------------
-- 15. ct_progress_notify / ct_comment_at 多值关系表（替代 CSV）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ct_progress_notify (
    id bigint PRIMARY KEY,
    progress_id bigint NOT NULL,
    user_id bigint NOT NULL,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT uk_ct_progress_notify UNIQUE (progress_id, user_id)
);

CREATE TABLE IF NOT EXISTS ct_comment_at (
    id bigint PRIMARY KEY,
    comment_id bigint NOT NULL,
    user_id bigint NOT NULL,
    create_time timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id varchar(20) DEFAULT '000000' NOT NULL,
    CONSTRAINT uk_ct_comment_at UNIQUE (comment_id, user_id)
);
CREATE INDEX IF NOT EXISTS idx_ct_comment_at_user ON ct_comment_at (user_id);

COMMIT;

-- ----------------------------------------------------------------------------
-- pg_trgm 全文检索（容错：扩展不可用时跳过，应用层退化 ILIKE）
-- ----------------------------------------------------------------------------
DO $$
BEGIN
    CREATE EXTENSION IF NOT EXISTS pg_trgm;
    CREATE INDEX IF NOT EXISTS idx_ct_task_title_trgm ON ct_task USING gin (title gin_trgm_ops);
    CREATE INDEX IF NOT EXISTS idx_ct_task_desc_trgm ON ct_task USING gin (description gin_trgm_ops);
EXCEPTION WHEN OTHERS THEN
    RAISE NOTICE 'pg_trgm 不可用，全文检索退化 ILIKE：% ', SQLERRM;
END $$;

-- ----------------------------------------------------------------------------
-- 可回滚校验块：支撑域 23 表必须齐全
-- ----------------------------------------------------------------------------
DO $$
DECLARE
    missing integer;
BEGIN
    SELECT count(*) INTO missing
    FROM unnest(ARRAY['ct_set','ct_notify','ct_notify_rule','ct_view','ct_field_def',
                      'ct_tag','ct_tag_rel','ct_template','ct_automation','ct_automation_log',
                      'ct_baseline','ct_baseline_item','ct_metric_daily','ct_share','ct_share_log',
                      'ct_recurrence','ct_acceptance','ct_cost','ct_read_receipt','ct_favorite',
                      'ct_risk','ct_progress_notify','ct_comment_at']) t
    WHERE NOT EXISTS (SELECT 1 FROM pg_tables WHERE schemaname = 'public' AND tablename = t);
    IF missing > 0 THEN
        RAISE EXCEPTION 'ct 支撑域建表不完整，缺 % 张表', missing;
    END IF;
END $$;