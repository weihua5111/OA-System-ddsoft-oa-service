-- D1-02-01 context snapshot (additive)
CREATE TABLE IF NOT EXISTS sys_context_snapshot (
    snapshot_id bigserial PRIMARY KEY,
    tenant_id varchar(20) DEFAULT '000000',
    object_type varchar(64) NOT NULL,
    object_id varchar(128) NOT NULL,
    purpose varchar(64),
    caller varchar(32),
    token_budget int,
    token_used int,
    content_json text NOT NULL,
    checksum varchar(64) NOT NULL,
    created_by bigint,
    created_at timestamp DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_context_snapshot_obj ON sys_context_snapshot(tenant_id, object_type, object_id);