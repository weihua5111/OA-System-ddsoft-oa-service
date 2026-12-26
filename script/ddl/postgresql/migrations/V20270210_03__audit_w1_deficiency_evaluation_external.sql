-- 20261225-chenweihua：内控审计子系统 W1 —— 缺陷认定与内控评价报告 / 外部审计协同表（BE-W01-10 / BE-W01-11）
-- 范围：缺陷主档 audit_deficiency / 整改措施 audit_deficiency_action / 认证 audit_certification / 认证-控制映射 audit_cert_control /
--       评价报告 audit_evaluation_report / 评价章节 audit_evaluation_section / 外审授权 audit_external_access /
--       PBC 需求 audit_external_request / 外审发现 audit_external_finding
-- 约定：逻辑删除 is_deleted(0/1)，不做物理删除；公共字段 id/tenant_id/org_id/created_* /updated_* /version；
--       联合索引一律以 tenant_id 开头；逻辑删除表唯一性用部分唯一索引（WHERE is_deleted = 0）避免与已删行冲突。
-- 跨模块只读：audit_control_test / audit_csa_item 由 BE-B 迁移创建，本脚本不建、不改其结构。
-- 回滚：DROP TABLE IF EXISTS audit_external_finding, audit_external_request, audit_external_access,
--                          audit_evaluation_section, audit_evaluation_report, audit_cert_control,
--                          audit_certification, audit_deficiency_action, audit_deficiency;

CREATE TABLE IF NOT EXISTS audit_deficiency (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    org_name varchar(128),
    code varchar(32) NOT NULL,
    title varchar(200) NOT NULL,
    level varchar(16) NOT NULL DEFAULT 'GENERAL',
    source varchar(16) NOT NULL DEFAULT 'MANUAL',
    source_ref_id varchar(64),
    source_ref_type varchar(16),
    control_id varchar(36),
    control_name varchar(200),
    risk_id varchar(36),
    risk_name varchar(200),
    period varchar(16),
    cause varchar(1000),
    consequence varchar(1000),
    basis varchar(1000),
    impact_amount decimal(20,2) NOT NULL DEFAULT 0,
    nature_score integer NOT NULL DEFAULT 3,
    likelihood_score integer NOT NULL DEFAULT 3,
    grade_score integer NOT NULL DEFAULT 0,
    grade_evidence_json text,
    status varchar(16) NOT NULL DEFAULT 'DRAFT',
    review_status varchar(16) NOT NULL DEFAULT 'PENDING',
    owner_id varchar(36),
    owner_name varchar(64),
    owner_dept varchar(128),
    deadline date,
    is_overdue smallint NOT NULL DEFAULT 0,
    is_escalated smallint NOT NULL DEFAULT 0,
    report_id varchar(36),
    certified_at timestamp,
    certified_by varchar(64),
    closed_at timestamp,
    remark varchar(500),
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_audit_deficiency_code
    ON audit_deficiency (tenant_id, code) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_deficiency_level
    ON audit_deficiency (tenant_id, level) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_deficiency_source
    ON audit_deficiency (tenant_id, source) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_deficiency_status
    ON audit_deficiency (tenant_id, status) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_deficiency_org
    ON audit_deficiency (tenant_id, org_id) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_deficiency_deadline
    ON audit_deficiency (tenant_id, deadline) WHERE is_deleted = 0;

CREATE TABLE IF NOT EXISTS audit_deficiency_action (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    deficiency_id varchar(36) NOT NULL,
    measure varchar(1000) NOT NULL,
    owner_id varchar(36),
    owner_name varchar(64),
    owner_dept varchar(128),
    deadline date,
    status varchar(16) NOT NULL DEFAULT 'PENDING',
    progress integer NOT NULL DEFAULT 0,
    evidence varchar(1000),
    verified_by varchar(64),
    verified_at timestamp,
    verify_conclusion varchar(32),
    verify_note varchar(500),
    sort integer NOT NULL DEFAULT 0,
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_audit_deficiency_action_def
    ON audit_deficiency_action (tenant_id, deficiency_id, sort) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_deficiency_action_status
    ON audit_deficiency_action (tenant_id, status) WHERE is_deleted = 0;

CREATE TABLE IF NOT EXISTS audit_certification (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    org_name varchar(128),
    cert_code varchar(32) NOT NULL,
    cert_name varchar(200) NOT NULL,
    standard varchar(32) NOT NULL DEFAULT 'OTHER',
    cert_no varchar(64),
    cert_body varchar(200),
    scope_text varchar(1000),
    valid_from date,
    valid_to date,
    issue_date date,
    status varchar(16) NOT NULL DEFAULT 'PLANNED',
    remark varchar(500),
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_audit_certification_code
    ON audit_certification (tenant_id, cert_code) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_certification_status
    ON audit_certification (tenant_id, status) WHERE is_deleted = 0;

CREATE TABLE IF NOT EXISTS audit_cert_control (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    cert_id varchar(36) NOT NULL,
    control_id varchar(36),
    control_name varchar(200),
    assessment varchar(16) NOT NULL DEFAULT 'NA',
    remark varchar(500),
    sort integer NOT NULL DEFAULT 0,
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_audit_cert_control_cert
    ON audit_cert_control (tenant_id, cert_id, sort) WHERE is_deleted = 0;

CREATE TABLE IF NOT EXISTS audit_evaluation_report (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    org_name varchar(128),
    report_code varchar(32) NOT NULL,
    report_name varchar(200) NOT NULL,
    eval_year integer NOT NULL,
    period varchar(16),
    scope_text varchar(1000),
    conclusion varchar(16) NOT NULL DEFAULT 'NA',
    conclusion_reason varchar(1000),
    major_deficiency_count integer NOT NULL DEFAULT 0,
    total_deficiency_count integer NOT NULL DEFAULT 0,
    control_test_count integer NOT NULL DEFAULT 0,
    csa_item_count integer NOT NULL DEFAULT 0,
    status varchar(16) NOT NULL DEFAULT 'DRAFT',
    review_stage integer NOT NULL DEFAULT 0,
    reviewer varchar(64),
    version_no integer NOT NULL DEFAULT 1,
    issued_at timestamp,
    issued_by varchar(64),
    summary_json text,
    remark varchar(500),
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_audit_evaluation_report_code
    ON audit_evaluation_report (tenant_id, report_code) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_evaluation_report_year
    ON audit_evaluation_report (tenant_id, eval_year) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_evaluation_report_status
    ON audit_evaluation_report (tenant_id, status) WHERE is_deleted = 0;

CREATE TABLE IF NOT EXISTS audit_evaluation_section (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    report_id varchar(36) NOT NULL,
    section_no integer NOT NULL DEFAULT 1,
    title varchar(200) NOT NULL,
    content text,
    data_block_json text,
    sort integer NOT NULL DEFAULT 1,
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_audit_evaluation_section_report
    ON audit_evaluation_section (tenant_id, report_id, sort) WHERE is_deleted = 0;

CREATE TABLE IF NOT EXISTS audit_external_access (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    applicant_name varchar(64) NOT NULL,
    agency_name varchar(200),
    account_name varchar(64),
    purpose varchar(500),
    resource_scope varchar(1000),
    scope_text varchar(500),
    readonly smallint NOT NULL DEFAULT 1,
    download_limit integer NOT NULL DEFAULT 0,
    watermark_text varchar(200),
    expires_at timestamp,
    revoked_at timestamp,
    last_access_at timestamp,
    status varchar(16) NOT NULL DEFAULT 'ACTIVE',
    remark varchar(500),
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_audit_external_access_account
    ON audit_external_access (tenant_id, account_name) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_external_access_status
    ON audit_external_access (tenant_id, status) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_external_access_expires
    ON audit_external_access (tenant_id, expires_at) WHERE is_deleted = 0;

CREATE TABLE IF NOT EXISTS audit_external_request (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    request_code varchar(32) NOT NULL,
    title varchar(200) NOT NULL,
    category varchar(32),
    period varchar(16),
    deadline date,
    status varchar(16) NOT NULL DEFAULT 'UPLOADING',
    requester varchar(64),
    provider varchar(64),
    uploaded_at timestamp,
    received_at timestamp,
    confirmed_at timestamp,
    is_overdue smallint NOT NULL DEFAULT 0,
    remark varchar(500),
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_audit_external_request_code
    ON audit_external_request (tenant_id, request_code) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_external_request_status
    ON audit_external_request (tenant_id, status) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_external_request_deadline
    ON audit_external_request (tenant_id, deadline) WHERE is_deleted = 0;

CREATE TABLE IF NOT EXISTS audit_external_finding (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    finding_code varchar(32) NOT NULL,
    title varchar(200) NOT NULL,
    source_type varchar(16) NOT NULL DEFAULT 'EXTERNAL_AUDIT',
    period_start date,
    period_end date,
    amount decimal(20,2) NOT NULL DEFAULT 0,
    amount_type varchar(16),
    description varchar(1000),
    owner_dept varchar(128),
    owner_name varchar(64),
    status varchar(16) NOT NULL DEFAULT 'OPEN',
    to_issue_status varchar(16) NOT NULL DEFAULT 'NONE',
    issue_id varchar(36),
    closed_at timestamp,
    remark varchar(500),
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_audit_external_finding_code
    ON audit_external_finding (tenant_id, finding_code) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_external_finding_status
    ON audit_external_finding (tenant_id, status) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_external_finding_issue
    ON audit_external_finding (tenant_id, to_issue_status) WHERE is_deleted = 0;
