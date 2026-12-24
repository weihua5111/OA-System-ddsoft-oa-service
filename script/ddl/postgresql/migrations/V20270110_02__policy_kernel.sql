-- D1-05-01/02 policy kernel, dual approval, decision log, capability token
CREATE TABLE IF NOT EXISTS sys_policy_definition (
    policy_id bigserial PRIMARY KEY,
    tenant_id varchar(20) DEFAULT '000000',
    code varchar(128) NOT NULL,
    version varchar(32) NOT NULL,
    priority int NOT NULL DEFAULT 100,
    effect varchar(10) NOT NULL,
    dsl_json text NOT NULL,
    status varchar(24) NOT NULL DEFAULT 'DRAFT',
    checksum varchar(64) NOT NULL,
    created_by bigint,
    approved_by_1 bigint,
    approved_by_2 bigint,
    created_at timestamp DEFAULT now(),
    activated_at timestamp,
    UNIQUE (tenant_id, code, version)
);
CREATE INDEX IF NOT EXISTS idx_policy_def_active ON sys_policy_definition(tenant_id, status, priority DESC);
CREATE TABLE IF NOT EXISTS sys_policy_decision_log (
    decision_id bigserial PRIMARY KEY,
    tenant_id varchar(20) DEFAULT '000000',
    action varchar(128) NOT NULL,
    resource_type varchar(64),
    resource_id varchar(128),
    subject_id bigint,
    decision varchar(10) NOT NULL,
    reason varchar(255),
    obligations text,
    policy_code varchar(128),
    policy_version varchar(32),
    capability_token varchar(80),
    token_expires_at timestamp,
    correlation_id varchar(128),
    latency_us bigint,
    decided_at timestamp DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_policy_decision_subject ON sys_policy_decision_log(tenant_id, subject_id, decided_at DESC);
CREATE INDEX IF NOT EXISTS idx_policy_decision_token ON sys_policy_decision_log(capability_token);