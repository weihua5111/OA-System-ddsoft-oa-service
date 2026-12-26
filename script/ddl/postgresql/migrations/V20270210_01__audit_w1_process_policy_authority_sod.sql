-- 20261225-chenweihua：内控审计子系统（GRC+IA）Wave 1 —— 流程与制度管理、授权矩阵、职责分离（SoD）
-- 范围：组织流程库 / 流程叙述（风险点·控制点）/ 制度库 / 制度-流程关联 / 授权矩阵主档与事项 /
--       SoD 规则 / 互斥岗位·权限对 / 冲突记录 / 扫描日志 / 演示授权名册（仅演示态使用，不依赖现有 sys 角色表）
-- 约定：逻辑删除 is_deleted(0/1)，不做物理删除；公共字段 id/tenant_id/org_id/created_* /updated_* /version；
--       联合索引一律以 tenant_id 开头；逻辑删除表唯一性用部分唯一索引（WHERE is_deleted = 0）避免与已删行冲突。
-- 回滚：DROP TABLE IF EXISTS audit_sod_demo_grant, audit_sod_scan_log, audit_sod_conflict, audit_sod_role_pair,
--                          audit_sod_rule, audit_authority_item, audit_authority_matrix, audit_policy_process,
--                          audit_policy_doc, audit_process_narrative, audit_org_process;

-- 流程主档：企业流程库（流程编号、名称、条线、流程图、关键节点、输入输出、涉及系统、owner、版本）
CREATE TABLE IF NOT EXISTS audit_org_process (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    org_name varchar(128),
    code varchar(32) NOT NULL,
    name varchar(200) NOT NULL,
    business_line varchar(32) NOT NULL DEFAULT 'OTHER',
    flow_chart_file varchar(500),
    flow_chart_url varchar(500),
    key_nodes varchar(1000),
    input_desc varchar(1000),
    output_desc varchar(1000),
    involved_systems varchar(500),
    owner_id varchar(36),
    owner_name varchar(64),
    version_no integer NOT NULL DEFAULT 1,
    status varchar(16) NOT NULL DEFAULT 'DRAFT',
    remark varchar(500),
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_audit_org_process_code
    ON audit_org_process (tenant_id, code) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_org_process_line
    ON audit_org_process (tenant_id, business_line, status) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_org_process_owner
    ON audit_org_process (tenant_id, owner_name) WHERE is_deleted = 0;

-- 流程叙述：叙述 / 风险点 / 控制点，并映射到 audit_risk 与 audit_control（链条联动视图取数依据）
CREATE TABLE IF NOT EXISTS audit_process_narrative (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    process_id varchar(36) NOT NULL,
    seq integer NOT NULL DEFAULT 1,
    narrative varchar(2000),
    risk_points varchar(2000),
    control_points varchar(2000),
    risk_ids varchar(500),
    control_ids varchar(500),
    risk_names varchar(1000),
    control_names varchar(1000),
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_audit_process_narrative_process
    ON audit_process_narrative (tenant_id, process_id, seq) WHERE is_deleted = 0;

-- 制度文档：版本化制度（条款、版本、生效日、废止日、到期日、状态、owner、关联流程）
CREATE TABLE IF NOT EXISTS audit_policy_doc (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    org_name varchar(128),
    code varchar(32) NOT NULL,
    name varchar(200) NOT NULL,
    category varchar(32) NOT NULL DEFAULT 'OTHER',
    version_no integer NOT NULL DEFAULT 1,
    version_label varchar(32),
    status varchar(16) NOT NULL DEFAULT 'DRAFT',
    effective_date date,
    abolish_date date,
    expire_date date,
    clauses varchar(4000),
    owner_id varchar(36),
    owner_name varchar(64),
    remark varchar(500),
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_audit_policy_doc_code
    ON audit_policy_doc (tenant_id, code) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_policy_doc_status
    ON audit_policy_doc (tenant_id, status) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_policy_doc_expire
    ON audit_policy_doc (tenant_id, expire_date) WHERE is_deleted = 0;

-- 制度—流程关联（多对多）
CREATE TABLE IF NOT EXISTS audit_policy_process (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    policy_id varchar(36) NOT NULL,
    process_id varchar(36) NOT NULL,
    process_code varchar(32),
    process_name varchar(200),
    sort integer NOT NULL DEFAULT 1,
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_audit_policy_process_pair
    ON audit_policy_process (tenant_id, policy_id, process_id) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_policy_process_process
    ON audit_policy_process (tenant_id, process_id) WHERE is_deleted = 0;

-- 授权矩阵主档：版本 / 生效日 / 审批层级
CREATE TABLE IF NOT EXISTS audit_authority_matrix (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    org_name varchar(128),
    code varchar(32) NOT NULL,
    name varchar(200) NOT NULL,
    version_no integer NOT NULL DEFAULT 1,
    effective_date date,
    approval_level varchar(500),
    status varchar(16) NOT NULL DEFAULT 'DRAFT',
    owner_id varchar(36),
    owner_name varchar(64),
    remark varchar(500),
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_audit_authority_matrix_code
    ON audit_authority_matrix (tenant_id, code) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_authority_matrix_status
    ON audit_authority_matrix (tenant_id, status) WHERE is_deleted = 0;

-- 授权矩阵事项：事项 / 金额下限·上限 / 组织层级 / 审批岗位 / 会签 / 审批天数
CREATE TABLE IF NOT EXISTS audit_authority_item (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    matrix_id varchar(36) NOT NULL,
    item_name varchar(200) NOT NULL,
    amount_min numeric(18,2) NOT NULL DEFAULT 0,
    amount_max numeric(18,2),
    org_level varchar(32),
    approval_post varchar(128),
    countersign smallint NOT NULL DEFAULT 0,
    countersign_post varchar(128),
    approval_days integer NOT NULL DEFAULT 1,
    sort integer NOT NULL DEFAULT 1,
    remark varchar(500),
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_audit_authority_item_matrix
    ON audit_authority_item (tenant_id, matrix_id, sort) WHERE is_deleted = 0;

-- SoD 规则：互斥岗位组 / 权限对 / 风险等级 / 是否允许豁免
CREATE TABLE IF NOT EXISTS audit_sod_rule (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    code varchar(32) NOT NULL,
    name varchar(200) NOT NULL,
    rule_type varchar(16) NOT NULL DEFAULT 'ROLE_GROUP',
    description varchar(1000),
    risk_level varchar(16) NOT NULL DEFAULT 'MEDIUM',
    allow_waive smallint NOT NULL DEFAULT 0,
    status varchar(16) NOT NULL DEFAULT 'ENABLE',
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_audit_sod_rule_code
    ON audit_sod_rule (tenant_id, code) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_sod_rule_status
    ON audit_sod_rule (tenant_id, status) WHERE is_deleted = 0;

-- 互斥岗位组 / 权限对：规则下的两两互斥组合
CREATE TABLE IF NOT EXISTS audit_sod_role_pair (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    rule_id varchar(36) NOT NULL,
    pair_type varchar(16) NOT NULL DEFAULT 'ROLE',
    role_a varchar(128),
    role_b varchar(128),
    priv_a varchar(128),
    priv_b varchar(128),
    description varchar(500),
    sort integer NOT NULL DEFAULT 1,
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_audit_sod_role_pair_rule
    ON audit_sod_role_pair (tenant_id, rule_id) WHERE is_deleted = 0;

-- SoD 冲突记录：用户、冲突对、来源角色、等级、状态、处理措施、豁免期限与审批人
CREATE TABLE IF NOT EXISTS audit_sod_conflict (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    rule_id varchar(36) NOT NULL,
    rule_code varchar(32),
    rule_name varchar(200),
    scan_log_id varchar(36),
    user_id varchar(36) NOT NULL,
    user_name varchar(64),
    role_a varchar(128),
    role_b varchar(128),
    conflict_desc varchar(1000),
    risk_level varchar(16) NOT NULL DEFAULT 'MEDIUM',
    status varchar(16) NOT NULL DEFAULT 'OPEN',
    source varchar(16) NOT NULL DEFAULT 'SCAN',
    handle_measure varchar(1000),
    handler varchar(64),
    handled_at timestamp,
    waive_reason varchar(1000),
    waive_approver varchar(64),
    waive_deadline date,
    waived_at timestamp,
    remark varchar(500),
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_audit_sod_conflict_status
    ON audit_sod_conflict (tenant_id, status) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_sod_conflict_rule
    ON audit_sod_conflict (tenant_id, rule_id) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_sod_conflict_user
    ON audit_sod_conflict (tenant_id, user_id) WHERE is_deleted = 0;

-- SoD 扫描日志：每次自动/手动扫描的范围、冲突数与状态
CREATE TABLE IF NOT EXISTS audit_sod_scan_log (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    scan_type varchar(16) NOT NULL DEFAULT 'MANUAL',
    total_grants integer NOT NULL DEFAULT 0,
    scanned_roles integer NOT NULL DEFAULT 0,
    conflict_count integer NOT NULL DEFAULT 0,
    new_conflict_count integer NOT NULL DEFAULT 0,
    status varchar(16) NOT NULL DEFAULT 'SUCCESS',
    operator varchar(64),
    remark varchar(500),
    snapshot_json text,
    started_at timestamp NOT NULL DEFAULT now(),
    finished_at timestamp,
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_audit_sod_scan_log_time
    ON audit_sod_scan_log (tenant_id, started_at DESC) WHERE is_deleted = 0;

-- 演示授权名册：仅演示态使用，记录「演示用户持有哪些岗位/权限」，扫描据此复现冲突；
-- 生产环境接入真实身份与授权系统后，可由授权同步视图替换本表数据源。
CREATE TABLE IF NOT EXISTS audit_sod_demo_grant (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    user_id varchar(36) NOT NULL,
    user_name varchar(64),
    role_code varchar(128),
    role_name varchar(128),
    privilege_code varchar(128),
    privilege_name varchar(128),
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_audit_sod_demo_grant_user
    ON audit_sod_demo_grant (tenant_id, user_id) WHERE is_deleted = 0;
