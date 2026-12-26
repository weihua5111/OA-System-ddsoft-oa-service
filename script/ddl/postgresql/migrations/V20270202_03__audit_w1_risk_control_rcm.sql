-- 20261225-chenweihua：内控审计子系统（GRC+IA）Wave 0/1 —— 风险与内控体系核心表
-- 范围：风险分类框架 / 风险库 / 风险评估记录 / 控制库 / RCM 风险控制矩阵（含明细与发布版本）/ 操作留痕 / 编码序列
-- 约定：逻辑删除 is_deleted(0/1)，不做物理删除；公共字段 id/tenant_id/org_id/created_* /updated_* /version；
--       联合索引一律以 tenant_id 开头；逻辑删除表唯一性用部分唯一索引（WHERE is_deleted = 0）避免与已删行冲突。
-- 回滚：DROP TABLE IF EXISTS audit_rcm_version, audit_rcm_item, audit_rcm, audit_control, audit_risk_assess,
--                          audit_risk, audit_risk_category, audit_operation_log, audit_code_seq;

CREATE TABLE IF NOT EXISTS audit_risk_category (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    code varchar(32) NOT NULL,
    name varchar(128) NOT NULL,
    dimension varchar(32) NOT NULL,
    parent_id varchar(36) NOT NULL DEFAULT '0',
    path varchar(512) NOT NULL DEFAULT '',
    level integer NOT NULL DEFAULT 1,
    sort integer NOT NULL DEFAULT 0,
    status varchar(16) NOT NULL DEFAULT 'ENABLE',
    remark varchar(500),
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_audit_risk_category_code
    ON audit_risk_category (tenant_id, code) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_risk_category_parent
    ON audit_risk_category (tenant_id, parent_id, sort);
CREATE INDEX IF NOT EXISTS idx_audit_risk_category_path
    ON audit_risk_category (tenant_id, path);

CREATE TABLE IF NOT EXISTS audit_risk (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    org_name varchar(128),
    code varchar(32) NOT NULL,
    name varchar(200) NOT NULL,
    category_id varchar(36) NOT NULL,
    category_name varchar(128),
    dimension varchar(32) NOT NULL,
    description varchar(1000),
    cause varchar(1000),
    consequence varchar(1000),
    impact_object varchar(200),
    inherent_likelihood integer NOT NULL DEFAULT 3,
    inherent_impact integer NOT NULL DEFAULT 3,
    inherent_score integer NOT NULL DEFAULT 9,
    residual_likelihood integer NOT NULL DEFAULT 3,
    residual_impact integer NOT NULL DEFAULT 3,
    residual_score integer NOT NULL DEFAULT 9,
    risk_level varchar(16) NOT NULL DEFAULT 'MEDIUM',
    strategy varchar(16) NOT NULL DEFAULT 'REDUCE',
    status varchar(16) NOT NULL DEFAULT 'DRAFT',
    is_key smallint NOT NULL DEFAULT 0,
    owner_id varchar(36),
    owner_name varchar(64),
    source_type varchar(32) NOT NULL DEFAULT 'MANUAL',
    review_cycle varchar(16) NOT NULL DEFAULT 'YEARLY',
    next_review_at date,
    last_assess_at timestamp,
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_audit_risk_code
    ON audit_risk (tenant_id, code) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_risk_category
    ON audit_risk (tenant_id, category_id) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_risk_level
    ON audit_risk (tenant_id, risk_level) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_risk_status
    ON audit_risk (tenant_id, status) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_risk_owner
    ON audit_risk (tenant_id, owner_id) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_risk_residual
    ON audit_risk (tenant_id, residual_likelihood, residual_impact) WHERE is_deleted = 0;

CREATE TABLE IF NOT EXISTS audit_risk_assess (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    risk_id varchar(36) NOT NULL,
    risk_code varchar(32),
    risk_name varchar(200),
    assess_period varchar(16) NOT NULL,
    assessor varchar(64),
    assessor_name varchar(64),
    likelihood integer NOT NULL,
    impact integer NOT NULL,
    inherent_score integer NOT NULL,
    residual_likelihood integer NOT NULL,
    residual_impact integer NOT NULL,
    residual_score integer NOT NULL,
    risk_level varchar(16) NOT NULL,
    conclusion varchar(1000),
    suggestion varchar(1000),
    snapshot_json text,
    assessed_at timestamp NOT NULL DEFAULT now(),
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_audit_risk_assess_risk
    ON audit_risk_assess (tenant_id, risk_id, assessed_at DESC);
CREATE INDEX IF NOT EXISTS idx_audit_risk_assess_period
    ON audit_risk_assess (tenant_id, assess_period);

CREATE TABLE IF NOT EXISTS audit_control (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    org_name varchar(128),
    code varchar(32) NOT NULL,
    name varchar(200) NOT NULL,
    objective varchar(500),
    description varchar(1000),
    control_type varchar(16) NOT NULL DEFAULT 'PREVENT',
    control_mode varchar(16) NOT NULL DEFAULT 'MANUAL',
    frequency varchar(16) NOT NULL DEFAULT 'MONTHLY',
    owner_id varchar(36),
    owner_name varchar(64),
    system_name varchar(128),
    is_key smallint NOT NULL DEFAULT 0,
    design_effectiveness varchar(16) NOT NULL DEFAULT 'NONE',
    operating_effectiveness varchar(16) NOT NULL DEFAULT 'NONE',
    status varchar(16) NOT NULL DEFAULT 'ACTIVE',
    last_test_at timestamp,
    next_test_at date,
    remark varchar(500),
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_audit_control_code
    ON audit_control (tenant_id, code) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_control_status
    ON audit_control (tenant_id, status) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_control_key
    ON audit_control (tenant_id, is_key) WHERE is_deleted = 0;

CREATE TABLE IF NOT EXISTS audit_rcm (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    org_name varchar(128),
    rcm_year integer NOT NULL,
    name varchar(200) NOT NULL,
    status varchar(16) NOT NULL DEFAULT 'DRAFT',
    version_no integer NOT NULL DEFAULT 0,
    item_count integer NOT NULL DEFAULT 0,
    risk_count integer NOT NULL DEFAULT 0,
    published_at timestamp,
    published_by varchar(64),
    remark varchar(500),
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_audit_rcm_year_org
    ON audit_rcm (tenant_id, rcm_year, org_id, name) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_rcm_status
    ON audit_rcm (tenant_id, status);

CREATE TABLE IF NOT EXISTS audit_rcm_item (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    rcm_id varchar(36) NOT NULL,
    risk_id varchar(36) NOT NULL,
    risk_code varchar(32),
    risk_name varchar(200),
    control_id varchar(36),
    control_code varchar(32),
    control_name varchar(200),
    control_objective varchar(500),
    control_activity varchar(500),
    frequency varchar(16),
    key_control smallint NOT NULL DEFAULT 0,
    test_procedure varchar(1000),
    test_method varchar(64),
    owner_dept varchar(128),
    owner_post varchar(128),
    system_name varchar(128),
    walkthrough_required smallint NOT NULL DEFAULT 0,
    sort integer NOT NULL DEFAULT 0,
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_audit_rcm_item_rcm
    ON audit_rcm_item (tenant_id, rcm_id, sort) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_rcm_item_risk
    ON audit_rcm_item (tenant_id, risk_id) WHERE is_deleted = 0;

CREATE TABLE IF NOT EXISTS audit_rcm_version (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    rcm_id varchar(36) NOT NULL,
    version_no integer NOT NULL,
    item_count integer NOT NULL DEFAULT 0,
    snapshot_json text NOT NULL,
    published_by varchar(64),
    published_at timestamp NOT NULL DEFAULT now(),
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_audit_rcm_version
    ON audit_rcm_version (tenant_id, rcm_id, version_no) WHERE is_deleted = 0;

CREATE TABLE IF NOT EXISTS audit_operation_log (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    module varchar(32) NOT NULL,
    action varchar(32) NOT NULL,
    biz_id varchar(64),
    biz_code varchar(64),
    summary varchar(500),
    detail_json text,
    operator varchar(64),
    operator_name varchar(64),
    created_at timestamp NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_audit_operation_log_time
    ON audit_operation_log (tenant_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_audit_operation_log_biz
    ON audit_operation_log (tenant_id, biz_id, created_at DESC);

-- 编码序列：{PREFIX}-{YYYY}-{SEQ}，单语句 UPSERT 自增，保证并发下编号唯一
CREATE TABLE IF NOT EXISTS audit_code_seq (
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    code_prefix varchar(16) NOT NULL,
    period varchar(8) NOT NULL,
    current_val integer NOT NULL DEFAULT 0,
    PRIMARY KEY (tenant_id, code_prefix, period)
);