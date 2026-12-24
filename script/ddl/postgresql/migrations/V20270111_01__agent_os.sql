-- D1-06-01 Agent OS: task graph + step spans
CREATE TABLE IF NOT EXISTS sys_agent_os_task (
    task_id bigserial PRIMARY KEY,
    tenant_id varchar(20) DEFAULT '000000',
    task_type varchar(64) NOT NULL,
    intent varchar(128),
    goal text NOT NULL,
    status varchar(24) NOT NULL DEFAULT 'CREATED',
    plan_version int NOT NULL DEFAULT 1,
    max_steps int NOT NULL DEFAULT 12,
    graph_json text,
    result_json text,
    escalation varchar(64),
    created_by bigint,
    correlation_id varchar(128),
    created_at timestamp DEFAULT now(),
    updated_at timestamp DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_agent_task_tenant_status ON sys_agent_os_task(tenant_id, status, created_at DESC);
CREATE TABLE IF NOT EXISTS sys_agent_os_step (
    step_id bigserial PRIMARY KEY,
    task_id bigint NOT NULL,
    tenant_id varchar(20) DEFAULT '000000',
    step_key varchar(64) NOT NULL,
    title varchar(128) NOT NULL,
    action varchar(64) NOT NULL,
    depends_on text,
    status varchar(24) NOT NULL DEFAULT 'PENDING',
    attempt int NOT NULL DEFAULT 0,
    max_attempts int NOT NULL DEFAULT 3,
    input_json text,
    output_json text,
    critique_json text,
    error text,
    span_id varchar(64),
    started_at timestamp,
    finished_at timestamp,
    duration_ms bigint,
    UNIQUE (task_id, step_key)
);
CREATE INDEX IF NOT EXISTS idx_agent_step_task ON sys_agent_os_step(task_id, step_id);
