-- ============================================================================
-- 20261115-chenweihua：协同任务 M3 企业级深度配套结构（优化清单 P2-01~P2-15 / P3-08）
--
-- 幂等：CREATE TABLE IF NOT EXISTS / ADD COLUMN IF NOT EXISTS / CREATE INDEX IF NOT EXISTS。
-- 约定：与既有 collab_task_* 表一致（tenant_id 默认 '000000'，del_flag 默认 0，
--       create_time 默认 CURRENT_TIMESTAMP，id 走 bigserial）。
-- pg_trgm：扩展可能未安装（dev 库实测仅 plpgsql），DO 块容错——安装失败不中断迁移，
--          全文检索端点退化为 ILIKE（功能可用，性能随数据量下降，见 P2-13 说明）。
-- ============================================================================

BEGIN;

-- P2-01 自定义字段定义 --------------------------------------------------------
CREATE TABLE IF NOT EXISTS collab_task_field_def (
    id           bigserial PRIMARY KEY,
    project_id   bigint,
    field_key    varchar(64) NOT NULL,
    field_name   varchar(128) NOT NULL,
    field_type   varchar(20) NOT NULL DEFAULT 'text',
    required     integer DEFAULT 0,
    options      jsonb,
    sort_order   integer DEFAULT 0,
    enabled      integer DEFAULT 1,
    create_by    bigint,
    create_time  timestamp DEFAULT CURRENT_TIMESTAMP,
    update_by    bigint,
    update_time  timestamp,
    del_flag     integer DEFAULT 0,
    tenant_id    varchar(20) DEFAULT '000000'
);
COMMENT ON TABLE collab_task_field_def IS '任务自定义字段定义（P2-01；project_id 为空=全局字段）';
CREATE UNIQUE INDEX IF NOT EXISTS uk_collab_field_def ON collab_task_field_def (COALESCE(project_id, 0), field_key) WHERE del_flag = 0;

ALTER TABLE collab_task ADD COLUMN IF NOT EXISTS custom_fields jsonb;
COMMENT ON COLUMN collab_task.custom_fields IS '自定义字段值（P2-01，key=field_key）';
CREATE INDEX IF NOT EXISTS idx_collab_task_custom_fields ON collab_task USING gin (custom_fields);

-- P2-02 可配置状态工作流 ------------------------------------------------------
CREATE TABLE IF NOT EXISTS collab_task_status_config (
    id           bigserial PRIMARY KEY,
    project_id   bigint NOT NULL DEFAULT 0,
    status_code  integer NOT NULL,
    status_name  varchar(64) NOT NULL,
    sort_order   integer DEFAULT 0,
    transitions  varchar(255),
    enabled      integer DEFAULT 1,
    create_by    bigint,
    create_time  timestamp DEFAULT CURRENT_TIMESTAMP,
    update_by    bigint,
    update_time  timestamp,
    del_flag     integer DEFAULT 0,
    tenant_id    varchar(20) DEFAULT '000000'
);
COMMENT ON TABLE collab_task_status_config IS '任务状态工作流配置（P2-02；project_id=0 为默认模板，transitions=允许目标态 CSV）';
CREATE UNIQUE INDEX IF NOT EXISTS uk_collab_status_config ON collab_task_status_config (project_id, status_code) WHERE del_flag = 0;

-- P2-03 任务模板 --------------------------------------------------------------
CREATE TABLE IF NOT EXISTS collab_task_template (
    id           bigserial PRIMARY KEY,
    name         varchar(128) NOT NULL,
    description  varchar(500),
    project_id   bigint,
    snapshot     jsonb NOT NULL,
    create_by    bigint,
    create_time  timestamp DEFAULT CURRENT_TIMESTAMP,
    update_by    bigint,
    update_time  timestamp,
    del_flag     integer DEFAULT 0,
    tenant_id    varchar(20) DEFAULT '000000'
);
COMMENT ON TABLE collab_task_template IS '任务模板（P2-03；snapshot 含子树/检查项/参与人角色/字段默认值/日期偏移）';

-- P2-05 标签字典 --------------------------------------------------------------
CREATE TABLE IF NOT EXISTS collab_tag (
    id           bigserial PRIMARY KEY,
    name         varchar(64) NOT NULL,
    color        varchar(20) DEFAULT '#2080f0',
    use_count    integer DEFAULT 0,
    create_by    bigint,
    create_time  timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag     integer DEFAULT 0,
    tenant_id    varchar(20) DEFAULT '000000'
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_collab_tag_name ON collab_tag (name) WHERE del_flag = 0;

CREATE TABLE IF NOT EXISTS collab_task_tag (
    id           bigserial PRIMARY KEY,
    task_id      bigint NOT NULL,
    tag_id       bigint NOT NULL,
    create_time  timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id    varchar(20) DEFAULT '000000'
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_collab_task_tag ON collab_task_tag (task_id, tag_id);
CREATE INDEX IF NOT EXISTS idx_collab_task_tag_tag ON collab_task_tag (tag_id);

-- P2-06 任务集 ----------------------------------------------------------------
CREATE TABLE IF NOT EXISTS collab_task_set (
    id           bigserial PRIMARY KEY,
    project_id   bigint NOT NULL,
    name         varchar(128) NOT NULL,
    sort_order   integer DEFAULT 0,
    create_by    bigint,
    create_time  timestamp DEFAULT CURRENT_TIMESTAMP,
    update_by    bigint,
    update_time  timestamp,
    del_flag     integer DEFAULT 0,
    tenant_id    varchar(20) DEFAULT '000000'
);
COMMENT ON TABLE collab_task_set IS '项目内任务集/清单分组（P2-06）';
ALTER TABLE collab_task ADD COLUMN IF NOT EXISTS set_id bigint;
CREATE INDEX IF NOT EXISTS idx_collab_task_set ON collab_task (set_id);

-- P2-10 度量每日快照 ----------------------------------------------------------
CREATE TABLE IF NOT EXISTS collab_task_metric_daily (
    id              bigserial PRIMARY KEY,
    stat_date       date NOT NULL,
    project_id      bigint NOT NULL DEFAULT 0,
    total           integer DEFAULT 0,
    done            integer DEFAULT 0,
    in_progress     integer DEFAULT 0,
    overdue         integer DEFAULT 0,
    created         integer DEFAULT 0,
    remaining_hours numeric(12, 1) DEFAULT 0,
    create_time     timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id       varchar(20) DEFAULT '000000'
);
COMMENT ON TABLE collab_task_metric_daily IS '任务度量每日快照（P2-10：燃尽/累积流/逾期分布的数据源）';
CREATE UNIQUE INDEX IF NOT EXISTS uk_collab_metric_daily ON collab_task_metric_daily (stat_date, project_id);

-- P2-12 自动化规则 ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS collab_task_automation (
    id             bigserial PRIMARY KEY,
    name           varchar(128) NOT NULL,
    project_id     bigint,
    trigger_type   varchar(32) NOT NULL,
    trigger_config jsonb,
    action_type    varchar(32) NOT NULL,
    action_config  jsonb,
    enabled        integer DEFAULT 1,
    create_by      bigint,
    create_time    timestamp DEFAULT CURRENT_TIMESTAMP,
    update_by      bigint,
    update_time    timestamp,
    del_flag       integer DEFAULT 0,
    tenant_id      varchar(20) DEFAULT '000000'
);
COMMENT ON TABLE collab_task_automation IS '自动化规则（P2-12：trigger_type=status_change/field_change/due/created）';

CREATE TABLE IF NOT EXISTS collab_task_automation_log (
    id           bigserial PRIMARY KEY,
    rule_id      bigint NOT NULL,
    task_id      bigint,
    result       varchar(16) NOT NULL,
    message      varchar(500),
    create_time  timestamp DEFAULT CURRENT_TIMESTAMP,
    tenant_id    varchar(20) DEFAULT '000000'
);
CREATE INDEX IF NOT EXISTS idx_collab_automation_log_rule ON collab_task_automation_log (rule_id);

-- P3-08 保存的筛选视图 --------------------------------------------------------
CREATE TABLE IF NOT EXISTS collab_task_view (
    id           bigserial PRIMARY KEY,
    user_id      bigint NOT NULL,
    name         varchar(128) NOT NULL,
    query        jsonb NOT NULL,
    create_time  timestamp DEFAULT CURRENT_TIMESTAMP,
    update_time  timestamp,
    del_flag     integer DEFAULT 0,
    tenant_id    varchar(20) DEFAULT '000000'
);
CREATE INDEX IF NOT EXISTS idx_collab_task_view_user ON collab_task_view (user_id);

-- P2-15 任务表单收集 ----------------------------------------------------------
CREATE TABLE IF NOT EXISTS collab_task_form (
    id            bigserial PRIMARY KEY,
    name          varchar(128) NOT NULL,
    token         varchar(64) NOT NULL,
    project_id    bigint,
    field_mapping jsonb,
    enabled       integer DEFAULT 1,
    create_by     bigint,
    create_time   timestamp DEFAULT CURRENT_TIMESTAMP,
    del_flag      integer DEFAULT 0,
    tenant_id     varchar(20) DEFAULT '000000'
);
COMMENT ON TABLE collab_task_form IS '公开任务收集表单（P2-15：token 访问，提交自动建任务）';
CREATE UNIQUE INDEX IF NOT EXISTS uk_collab_task_form_token ON collab_task_form (token);

-- P2-13 全文检索（pg_trgm 容错） ----------------------------------------------
DO $$
BEGIN
    CREATE EXTENSION IF NOT EXISTS pg_trgm;
EXCEPTION WHEN OTHERS THEN
    RAISE NOTICE 'pg_trgm 不可用（%），全文检索退化为 ILIKE', SQLERRM;
END
$$;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_extension WHERE extname = 'pg_trgm') THEN
        CREATE INDEX IF NOT EXISTS idx_collab_task_title_trgm ON collab_task USING gin (title gin_trgm_ops);
        CREATE INDEX IF NOT EXISTS idx_collab_task_desc_trgm ON collab_task USING gin (description gin_trgm_ops);
    END IF;
END
$$;

COMMIT;