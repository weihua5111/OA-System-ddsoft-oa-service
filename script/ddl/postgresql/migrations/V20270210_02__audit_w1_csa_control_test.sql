-- 20261225-chenweihua：内控审计子系统 W1 —— 内控自评价（CSA）与控制测试表
-- 范围：CSA 方案 / 问卷题目 / 自评任务 / 答卷响应 / 低分缺陷候选；控制测试计划 / 测试样本 / 测试步骤
-- 约定：逻辑删除 is_deleted(0/1)，不做物理删除；公共字段 id/tenant_id/org_id/created_* /updated_* /version；
--       联合索引一律以 tenant_id 开头；逻辑删除表唯一性用部分唯一索引（WHERE is_deleted = 0）避免与已删行冲突。
-- 边界：本迁移不创建 audit_deficiency（缺陷台账由 BE-C 模块负责）；
--       低分响应 / 无效关键控制仅落「缺陷候选」标记（audit_csa_item / audit_control_test.deficiency_candidate），
--       deficiency_id 由缺陷模块转化后回填。
-- 回滚：DROP TABLE IF EXISTS audit_test_step, audit_test_sample, audit_control_test, audit_csa_item,
--                          audit_csa_response, audit_csa_task, audit_csa_question, audit_csa_scheme;

-- ============================ CSA 方案 ============================
CREATE TABLE IF NOT EXISTS audit_csa_scheme (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    org_name varchar(128),
    code varchar(32) NOT NULL,
    name varchar(200) NOT NULL,
    assess_year integer NOT NULL,
    period_start date,
    period_end date,
    scope varchar(1000),
    method varchar(32) NOT NULL DEFAULT 'QUESTIONNAIRE',
    scope_orgs varchar(1000),
    scope_processes varchar(1000),
    work_group varchar(200),
    owner_id varchar(36),
    owner_name varchar(64),
    planned_start date,
    planned_end date,
    status varchar(16) NOT NULL DEFAULT 'DRAFT',
    question_count integer NOT NULL DEFAULT 0,
    task_count integer NOT NULL DEFAULT 0,
    submitted_count integer NOT NULL DEFAULT 0,
    reviewed_count integer NOT NULL DEFAULT 0,
    remark varchar(500),
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_audit_csa_scheme_code
    ON audit_csa_scheme (tenant_id, code) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_csa_scheme_status
    ON audit_csa_scheme (tenant_id, status) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_csa_scheme_year
    ON audit_csa_scheme (tenant_id, assess_year) WHERE is_deleted = 0;

-- ============================ CSA 问卷题目 ============================
CREATE TABLE IF NOT EXISTS audit_csa_question (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    scheme_id varchar(36) NOT NULL,
    code varchar(32) NOT NULL,
    dimension varchar(32) NOT NULL,
    title varchar(500) NOT NULL,
    description varchar(1000),
    weight numeric(6,2) NOT NULL DEFAULT 1.00,
    score_std varchar(1000),
    evidence_required smallint NOT NULL DEFAULT 0,
    evidence_desc varchar(500),
    risk_id varchar(36),
    control_id varchar(36),
    sort integer NOT NULL DEFAULT 0,
    status varchar(16) NOT NULL DEFAULT 'ENABLE',
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_audit_csa_question_code
    ON audit_csa_question (tenant_id, scheme_id, code) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_csa_question_scheme
    ON audit_csa_question (tenant_id, scheme_id, sort) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_csa_question_dim
    ON audit_csa_question (tenant_id, dimension) WHERE is_deleted = 0;

-- ============================ CSA 自评任务（单位 × 流程） ============================
CREATE TABLE IF NOT EXISTS audit_csa_task (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    scheme_id varchar(36) NOT NULL,
    scheme_code varchar(32),
    task_no varchar(32) NOT NULL,
    respondent_org_id varchar(36),
    respondent_org_name varchar(128),
    process_name varchar(200),
    control_id varchar(36),
    control_code varchar(32),
    control_name varchar(200),
    respondent_id varchar(36),
    respondent_name varchar(64),
    reviewer_id varchar(36),
    reviewer_name varchar(64),
    status varchar(24) NOT NULL DEFAULT 'DRAFT',
    total_score numeric(6,2),
    question_count integer NOT NULL DEFAULT 0,
    answered_count integer NOT NULL DEFAULT 0,
    review_comment varchar(1000),
    submitted_at timestamp,
    reviewed_at timestamp,
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_audit_csa_task_no
    ON audit_csa_task (tenant_id, scheme_id, task_no) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_csa_task_scheme
    ON audit_csa_task (tenant_id, scheme_id, status) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_csa_task_respondent
    ON audit_csa_task (tenant_id, respondent_id) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_csa_task_control
    ON audit_csa_task (tenant_id, control_id) WHERE is_deleted = 0;

-- ============================ CSA 答卷响应（题级） ============================
CREATE TABLE IF NOT EXISTS audit_csa_response (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    scheme_id varchar(36) NOT NULL,
    task_id varchar(36) NOT NULL,
    question_id varchar(36) NOT NULL,
    question_title varchar(500),
    dimension varchar(32),
    score numeric(6,2),
    evidence_ids varchar(1000),
    comment varchar(1000),
    responded_at timestamp,
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_audit_csa_response_task_q
    ON audit_csa_response (tenant_id, task_id, question_id) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_csa_response_task
    ON audit_csa_response (tenant_id, task_id) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_csa_response_scheme
    ON audit_csa_response (tenant_id, scheme_id) WHERE is_deleted = 0;

-- ============================ CSA 低分缺陷候选（待 BE-C 转化） ============================
CREATE TABLE IF NOT EXISTS audit_csa_item (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    scheme_id varchar(36) NOT NULL,
    task_id varchar(36),
    response_id varchar(36),
    question_id varchar(36),
    question_title varchar(500),
    item_type varchar(32) NOT NULL DEFAULT 'LOW_SCORE',
    score numeric(6,2),
    status varchar(24) NOT NULL DEFAULT 'PENDING_DEFICIENCY',
    deficiency_id varchar(36),
    owner_id varchar(36),
    owner_name varchar(64),
    description varchar(1000),
    created_at timestamp NOT NULL DEFAULT now(),
    created_by varchar(64),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_audit_csa_item_scheme
    ON audit_csa_item (tenant_id, scheme_id, status) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_csa_item_status
    ON audit_csa_item (tenant_id, status) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_csa_item_deficiency
    ON audit_csa_item (tenant_id, deficiency_id) WHERE is_deleted = 0;

-- ============================ 控制测试计划 / 结论 ============================
CREATE TABLE IF NOT EXISTS audit_control_test (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    org_name varchar(128),
    code varchar(32) NOT NULL,
    control_id varchar(36) NOT NULL,
    control_code varchar(32),
    control_name varchar(200),
    period_start date,
    period_end date,
    test_type varchar(16) NOT NULL DEFAULT 'OPERATING',
    method varchar(32) NOT NULL DEFAULT 'RANDOM',
    population_size integer NOT NULL DEFAULT 0,
    sample_size integer NOT NULL DEFAULT 0,
    confidence_level varchar(8) NOT NULL DEFAULT '95',
    seed varchar(32),
    conclusion varchar(16) NOT NULL DEFAULT 'NA',
    conclusion_note varchar(1000),
    is_key_control smallint NOT NULL DEFAULT 0,
    deficiency_candidate smallint NOT NULL DEFAULT 0,
    deficiency_id varchar(36),
    tester_id varchar(36),
    tester_name varchar(64),
    reviewer_id varchar(36),
    reviewer_name varchar(64),
    status varchar(16) NOT NULL DEFAULT 'DRAFT',
    deviation_count integer NOT NULL DEFAULT 0,
    next_test_at date,
    remark varchar(500),
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_audit_control_test_code
    ON audit_control_test (tenant_id, code) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_control_test_control
    ON audit_control_test (tenant_id, control_id) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_control_test_conclusion
    ON audit_control_test (tenant_id, conclusion) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_control_test_status
    ON audit_control_test (tenant_id, status) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_control_test_candidate
    ON audit_control_test (tenant_id, deficiency_candidate) WHERE is_deleted = 0;

-- ============================ 测试样本 ============================
CREATE TABLE IF NOT EXISTS audit_test_sample (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    test_id varchar(36) NOT NULL,
    sample_no varchar(32) NOT NULL,
    sample_desc varchar(500),
    evidence_id varchar(128),
    result varchar(16) NOT NULL DEFAULT 'NA',
    exception_note varchar(1000),
    sampled_at timestamp,
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_audit_test_sample_no
    ON audit_test_sample (tenant_id, test_id, sample_no) WHERE is_deleted = 0;
CREATE INDEX IF NOT EXISTS idx_audit_test_sample_test
    ON audit_test_sample (tenant_id, test_id, result) WHERE is_deleted = 0;

-- ============================ 测试步骤 ============================
CREATE TABLE IF NOT EXISTS audit_test_step (
    id varchar(36) NOT NULL PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    org_id varchar(36) NOT NULL DEFAULT '0',
    test_id varchar(36) NOT NULL,
    step_no integer NOT NULL DEFAULT 1,
    procedure varchar(1000) NOT NULL,
    expected_result varchar(500),
    actual_result varchar(1000),
    result varchar(16) NOT NULL DEFAULT 'NA',
    remark varchar(500),
    created_by varchar(64),
    created_at timestamp NOT NULL DEFAULT now(),
    updated_by varchar(64),
    updated_at timestamp NOT NULL DEFAULT now(),
    version integer NOT NULL DEFAULT 1,
    is_deleted smallint NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_audit_test_step_test
    ON audit_test_step (tenant_id, test_id, step_no) WHERE is_deleted = 0;
