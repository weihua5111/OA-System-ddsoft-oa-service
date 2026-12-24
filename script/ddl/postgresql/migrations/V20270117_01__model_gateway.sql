-- D1-12-01 Model Gateway
CREATE TABLE IF NOT EXISTS sys_model_endpoint (
    endpoint_id bigserial PRIMARY KEY, tenant_id varchar(20) DEFAULT '000000', code varchar(64) NOT NULL, provider varchar(64) NOT NULL,
    model varchar(128) NOT NULL, capabilities text NOT NULL, priority int NOT NULL DEFAULT 100, status varchar(24) NOT NULL DEFAULT 'ACTIVE',
    api_key_ref varchar(128), data_region varchar(32) DEFAULT 'CN', quota_tokens int NOT NULL DEFAULT 1000000, cost_per_1k numeric(12,6) NOT NULL DEFAULT 0.01,
    created_at timestamp DEFAULT now(), UNIQUE (tenant_id, code)
);
CREATE TABLE IF NOT EXISTS sys_model_usage (
    usage_id bigserial PRIMARY KEY, tenant_id varchar(20), endpoint_code varchar(64), agent_code varchar(64), task_id bigint,
    prompt_tokens int NOT NULL DEFAULT 0, completion_tokens int NOT NULL DEFAULT 0, cost numeric(12,6) NOT NULL DEFAULT 0,
    status varchar(24) NOT NULL DEFAULT 'OK', latency_ms bigint, correlation_id varchar(128), created_at timestamp DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_model_usage_agg ON sys_model_usage(tenant_id, agent_code, task_id, created_at DESC);
