-- D1-03-01 / D1-03-02 Action Manifest registry, invocation audit/idempotency, HITL state (additive)
CREATE TABLE IF NOT EXISTS sys_action_definition (
    definition_id bigserial PRIMARY KEY,
    tenant_id varchar(20) DEFAULT '000000',
    action_code varchar(128) NOT NULL,
    version varchar(32) NOT NULL,
    object_type varchar(128),
    display_name varchar(255),
    risk varchar(8) NOT NULL,
    manifest_json text NOT NULL,
    checksum varchar(64) NOT NULL,
    status varchar(20) NOT NULL DEFAULT 'ACTIVE',
    created_by bigint,
    created_at timestamp DEFAULT now(),
    activated_at timestamp,
    UNIQUE (tenant_id, action_code, version)
);
CREATE INDEX IF NOT EXISTS idx_action_def_code ON sys_action_definition(tenant_id, action_code, status);

-- Append-only invocation audit + request_key idempotency (parameter/result digests only, no PII)
CREATE TABLE IF NOT EXISTS sys_action_invocation (
    invocation_id bigserial PRIMARY KEY,
    tenant_id varchar(20) DEFAULT '000000',
    request_key varchar(128) NOT NULL,
    action_code varchar(128) NOT NULL,
    version varchar(32),
    risk varchar(8),
    caller varchar(32),
    agent_allowed boolean NOT NULL DEFAULT false,
    status varchar(24) NOT NULL,
    params_digest varchar(64) NOT NULL DEFAULT '',
    result_digest varchar(64) NOT NULL DEFAULT '',
    duration_ms int NOT NULL DEFAULT 0,
    error_message varchar(500),
    trace_id varchar(128),
    created_at timestamp DEFAULT now(),
    UNIQUE (tenant_id, request_key)
);
CREATE INDEX IF NOT EXISTS idx_action_inv_tenant_time ON sys_action_invocation(tenant_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_action_inv_action ON sys_action_invocation(tenant_id, action_code, status);

-- HITL confirmation / approval / dual review / timeout escalation state
CREATE TABLE IF NOT EXISTS sys_action_hitl (
    hitl_id bigserial PRIMARY KEY,
    tenant_id varchar(20) DEFAULT '000000',
    invocation_id bigint NOT NULL,
    action_code varchar(128) NOT NULL,
    risk varchar(8) NOT NULL,
    confirm_code varchar(128),
    state varchar(24) NOT NULL DEFAULT 'WAIT_CONFIRM',
    first_approver_id bigint,
    second_approver_id bigint,
    approve1_at timestamp,
    approve2_at timestamp,
    expire_time timestamp,
    reject_reason varchar(500),
    created_at timestamp DEFAULT now(),
    updated_at timestamp DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_action_hitl_inv ON sys_action_hitl(tenant_id, invocation_id);
CREATE INDEX IF NOT EXISTS idx_action_hitl_state ON sys_action_hitl(tenant_id, state, expire_time);
