-- D3 服务端 HITL 一次性确认凭据与回调防重放
CREATE TABLE IF NOT EXISTS sys_d3_confirmation (
    id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL,
    token varchar(160) NOT NULL,
    action varchar(64) NOT NULL,
    aggregate_type varchar(64) NOT NULL,
    aggregate_id varchar(64) NOT NULL,
    payload_digest varchar(64) NOT NULL DEFAULT '',
    issued_by bigint,
    status varchar(16) NOT NULL DEFAULT 'ISSUED',
    ttl_seconds integer NOT NULL DEFAULT 300,
    expires_at timestamp,
    used_at timestamp,
    created_at timestamp DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_d3_confirm_token
    ON sys_d3_confirmation(tenant_id, token);
CREATE INDEX IF NOT EXISTS idx_d3_confirm_tenant_status
    ON sys_d3_confirmation(tenant_id, status, expires_at);
