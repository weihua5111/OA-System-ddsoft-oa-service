-- =============================================================================
-- 20260723-表单物理业务表模块元数据
-- 设计目标：把表单数据从 Flowable act_ru_variable 抽离到物理业务表
--   - fe_frm_<formKey>_<version>  =  物理业务表（一表一表单一版本）
--   - fe_frm_physical_table        =  物理表元数据字典
--   - fe_frm_field_meta           =  字段元数据（每张物理表的列定义）
--   - fe_frm_ddl_log              =  DDL 执行审计
--   - fe_frm_migration_log        =  数据迁移日志（Flowable → 业务表）
--
-- 表名约定：所有物理业务表统一前缀 fe_frm_，DBA 一看就知道是表单业务表
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. 物理表单表注册（一张物理表 = 一行）
-- -----------------------------------------------------------------------------
DROP TABLE IF EXISTS fe_frm_physical_table CASCADE;
CREATE TABLE fe_frm_physical_table (
    id              BIGSERIAL    PRIMARY KEY,
    form_key        VARCHAR(64)  NOT NULL,
    form_version    INT          NOT NULL,
    table_name      VARCHAR(128) NOT NULL,
    table_comment   VARCHAR(500),
    -- 字段 schema 快照（[{name, dbColumn, dbType, dbLength, ...}]）
    schema_json     JSONB        NOT NULL DEFAULT '[]'::jsonb,
    -- 关联的 proc_key 列表（一个物理表可能被多个流程共用）
    proc_keys       JSONB        NOT NULL DEFAULT '[]'::jsonb,
    -- 状态：1=active, 0=disabled（保留位，暂不启用）
    status          SMALLINT     NOT NULL DEFAULT 1,
    -- 是否当前激活版本（一个 formKey 只允许一个 version=1）
    activated       SMALLINT     NOT NULL DEFAULT 0,
    record_count    BIGINT       NOT NULL DEFAULT 0,
    created_by      VARCHAR(64),
    created_time    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_time    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_fe_frm_pt_key_ver UNIQUE (form_key, form_version),
    CONSTRAINT uk_fe_frm_pt_table UNIQUE (table_name)
);
COMMENT ON TABLE  fe_frm_physical_table              IS '表单物理业务表注册（一张物理表 = 一行）';
COMMENT ON COLUMN fe_frm_physical_table.form_key     IS '表单 key（拼音短码）';
COMMENT ON COLUMN fe_frm_physical_table.form_version IS '表单版本';
COMMENT ON COLUMN fe_frm_physical_table.table_name   IS '物理表名（fe_frm_xxx_v1）';
COMMENT ON COLUMN fe_frm_physical_table.table_comment IS '物理表中文注释';
COMMENT ON COLUMN fe_frm_physical_table.schema_json  IS '字段 schema 快照';
COMMENT ON COLUMN fe_frm_physical_table.proc_keys    IS '关联的 proc_key 列表';
COMMENT ON COLUMN fe_frm_physical_table.activated    IS '是否当前激活版本（1=是）';
COMMENT ON COLUMN fe_frm_physical_table.record_count IS '该物理表已写入的数据行数（缓存）';

CREATE INDEX idx_fe_frm_pt_key ON fe_frm_physical_table(form_key);
CREATE INDEX idx_fe_frm_pt_activated ON fe_frm_physical_table(activated);

-- -----------------------------------------------------------------------------
-- 2. 字段元数据（一张物理表的所有列）
-- -----------------------------------------------------------------------------
DROP TABLE IF EXISTS fe_frm_field_meta CASCADE;
CREATE TABLE fe_frm_field_meta (
    id              BIGSERIAL    PRIMARY KEY,
    table_id        BIGINT       NOT NULL,
    -- 前端字段名（与 form schema rule[].field 对应）
    field_name      VARCHAR(64)  NOT NULL,
    -- 物理列名（f_xxx，统一加 f_ 前缀避免和系统列冲突）
    db_column       VARCHAR(64)  NOT NULL,
    -- PostgreSQL 类型：VARCHAR / TEXT / BIGINT / NUMERIC / DATE / TIMESTAMP / JSONB / SMALLINT
    db_type         VARCHAR(32)  NOT NULL,
    db_length       INT,
    db_decimal      INT,
    nullable        SMALLINT     NOT NULL DEFAULT 1,
    db_comment      VARCHAR(255) NOT NULL,
    default_value   TEXT,
    ordinal         INT          NOT NULL DEFAULT 0,
    -- 前端组件类型（input/select/radio/...）冗余存一份方便前端展示
    widget_type     VARCHAR(32),
    created_time    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_fe_frm_fm_col UNIQUE (table_id, db_column),
    CONSTRAINT fk_fe_frm_fm_table FOREIGN KEY (table_id) REFERENCES fe_frm_physical_table(id) ON DELETE CASCADE
);
COMMENT ON TABLE  fe_frm_field_meta                  IS '表单物理表字段元数据';
COMMENT ON COLUMN fe_frm_field_meta.field_name       IS '前端字段名（rule[].field）';
COMMENT ON COLUMN fe_frm_field_meta.db_column        IS '物理列名（f_xxx）';
COMMENT ON COLUMN fe_frm_field_meta.db_type          IS 'PG 数据类型';
COMMENT ON COLUMN fe_frm_field_meta.widget_type      IS '前端组件类型';

CREATE INDEX idx_fe_frm_fm_table ON fe_frm_field_meta(table_id);

-- -----------------------------------------------------------------------------
-- 3. DDL 操作审计（每次建表/加列都记一条）
-- -----------------------------------------------------------------------------
DROP TABLE IF EXISTS fe_frm_ddl_log CASCADE;
CREATE TABLE fe_frm_ddl_log (
    id              BIGSERIAL    PRIMARY KEY,
    form_key        VARCHAR(64)  NOT NULL,
    form_version    INT,
    -- CREATE_TABLE / ADD_COLUMN / DROP_TABLE / TRUNCATE
    ddl_type        VARCHAR(16)  NOT NULL,
    ddl_sql         TEXT         NOT NULL,
    target_table    VARCHAR(128),
    executed_by     VARCHAR(64),
    executed_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    success         SMALLINT     NOT NULL,
    error_message   TEXT,
    duration_ms     INT
);
COMMENT ON TABLE fe_frm_ddl_log IS 'DDL 操作审计';
CREATE INDEX idx_fe_frm_ddl_form ON fe_frm_ddl_log(form_key, form_version);
CREATE INDEX idx_fe_frm_ddl_at   ON fe_frm_ddl_log(executed_at DESC);

-- -----------------------------------------------------------------------------
-- 4. 数据迁移日志（Flowable act_ru_variable / act_hi_varinst → 业务表）
-- -----------------------------------------------------------------------------
DROP TABLE IF EXISTS fe_frm_migration_log CASCADE;
CREATE TABLE fe_frm_migration_log (
    id              BIGSERIAL    PRIMARY KEY,
    form_key        VARCHAR(64)  NOT NULL,
    form_version    INT,
    target_table    VARCHAR(128) NOT NULL,
    inst_id         VARCHAR(64)  NOT NULL,
    -- 数据来源：FLOWABLE_RU / FLOWABLE_HI / DRAFT / MANUAL
    source          VARCHAR(16)  NOT NULL,
    success         SMALLINT     NOT NULL,
    migrated_vars   INT          NOT NULL DEFAULT 0,
    skipped_vars    INT          NOT NULL DEFAULT 0,
    error_message   TEXT,
    executed_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
COMMENT ON TABLE fe_frm_migration_log IS 'Flowable 变量迁移到物理业务表 日志';
CREATE INDEX idx_fe_frm_ml_form ON fe_frm_migration_log(form_key);
CREATE INDEX idx_fe_frm_ml_inst ON fe_frm_migration_log(inst_id);

-- -----------------------------------------------------------------------------
-- 5. 确认所有表都建好
-- -----------------------------------------------------------------------------
SELECT 'fe_frm_physical_table'  AS tbl, COUNT(*) AS exists FROM fe_frm_physical_table
UNION ALL SELECT 'fe_frm_field_meta',     COUNT(*) FROM fe_frm_field_meta
UNION ALL SELECT 'fe_frm_ddl_log',        COUNT(*) FROM fe_frm_ddl_log
UNION ALL SELECT 'fe_frm_migration_log',  COUNT(*) FROM fe_frm_migration_log;
