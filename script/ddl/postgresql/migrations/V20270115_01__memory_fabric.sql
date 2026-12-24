-- D1-10-01 Memory Fabric + Context Graph
CREATE TABLE IF NOT EXISTS sys_memory_entry (
    memory_id bigserial PRIMARY KEY,
    tenant_id varchar(20) DEFAULT '000000',
    memory_type varchar(24) NOT NULL,
    subject_id varchar(64),
    memory_key varchar(128),
    content text NOT NULL,
    summary varchar(512),
    confidence numeric(5,4) DEFAULT 0.8,
    source varchar(64),
    version int NOT NULL DEFAULT 1,
    status varchar(16) NOT NULL DEFAULT 'ACTIVE',
    expires_at timestamp,
    created_at timestamp DEFAULT now(),
    updated_at timestamp DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_memory_lookup ON sys_memory_entry(tenant_id, memory_type, subject_id, memory_key);
CREATE TABLE IF NOT EXISTS sys_memory_audit (
    audit_id bigserial PRIMARY KEY, tenant_id varchar(20), memory_id bigint, action varchar(24), actor bigint, detail varchar(255), created_at timestamp DEFAULT now()
);
