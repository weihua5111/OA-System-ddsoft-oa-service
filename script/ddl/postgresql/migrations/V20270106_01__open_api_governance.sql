-- D0-09-01 open api key & webhook dead letter (additive)
CREATE TABLE IF NOT EXISTS sys_open_api_key (
    key_id bigserial PRIMARY KEY,
    tenant_id varchar(20) DEFAULT '000000',
    key_prefix varchar(24) NOT NULL,
    key_hash varchar(128) NOT NULL UNIQUE,
    name varchar(128),
    status varchar(20) DEFAULT 'ACTIVE',
    expires_at timestamp,
    rotated_from bigint,
    created_by bigint,
    created_at timestamp DEFAULT now(),
    revoked_at timestamp
);
CREATE TABLE IF NOT EXISTS sys_webhook_dead_letter (
    dead_id bigserial PRIMARY KEY,
    tenant_id varchar(20) DEFAULT '000000',
    webhook_id varchar(128),
    event_type varchar(128),
    payload jsonb,
    signature varchar(128),
    retry_count int DEFAULT 0,
    last_error varchar(512),
    created_at timestamp DEFAULT now()
);