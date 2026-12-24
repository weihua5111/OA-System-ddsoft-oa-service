-- D1-06-02 Agent OS budgets, backoff, checkpoints and dead letters
ALTER TABLE sys_agent_os_task ADD COLUMN IF NOT EXISTS token_budget int NOT NULL DEFAULT 8000;
ALTER TABLE sys_agent_os_task ADD COLUMN IF NOT EXISTS tokens_used int NOT NULL DEFAULT 0;
ALTER TABLE sys_agent_os_task ADD COLUMN IF NOT EXISTS cost_budget numeric(12,4) NOT NULL DEFAULT 1.0;
ALTER TABLE sys_agent_os_task ADD COLUMN IF NOT EXISTS cost_used numeric(12,4) NOT NULL DEFAULT 0;
ALTER TABLE sys_agent_os_task ADD COLUMN IF NOT EXISTS time_budget_ms bigint NOT NULL DEFAULT 60000;
ALTER TABLE sys_agent_os_task ADD COLUMN IF NOT EXISTS started_at timestamp;
ALTER TABLE sys_agent_os_task ADD COLUMN IF NOT EXISTS deadline_at timestamp;
ALTER TABLE sys_agent_os_task ADD COLUMN IF NOT EXISTS budget_status varchar(24) DEFAULT 'OK';
ALTER TABLE sys_agent_os_task ADD COLUMN IF NOT EXISTS degraded boolean NOT NULL DEFAULT false;
ALTER TABLE sys_agent_os_step ADD COLUMN IF NOT EXISTS backoff_ms bigint NOT NULL DEFAULT 0;
ALTER TABLE sys_agent_os_step ADD COLUMN IF NOT EXISTS timeout_ms bigint NOT NULL DEFAULT 15000;
ALTER TABLE sys_agent_os_step ADD COLUMN IF NOT EXISTS tokens_used int NOT NULL DEFAULT 0;
ALTER TABLE sys_agent_os_step ADD COLUMN IF NOT EXISTS cost_used numeric(12,4) NOT NULL DEFAULT 0;
CREATE TABLE IF NOT EXISTS sys_agent_os_dead_letter (
    dead_id bigserial PRIMARY KEY,
    tenant_id varchar(20) DEFAULT '000000',
    task_id bigint NOT NULL,
    step_id bigint,
    reason varchar(64) NOT NULL,
    attempts int NOT NULL DEFAULT 0,
    payload_json text,
    status varchar(24) NOT NULL DEFAULT 'OPEN',
    created_at timestamp DEFAULT now(),
    replayed_at timestamp
);
CREATE INDEX IF NOT EXISTS idx_agent_dead_tenant_status ON sys_agent_os_dead_letter(tenant_id, status, dead_id DESC);
