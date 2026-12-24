-- D1-04-01 event backbone: transactional outbox, schema registry, idempotent consumer
CREATE TABLE IF NOT EXISTS sys_event_outbox (
    outbox_id bigserial PRIMARY KEY,
    tenant_id varchar(20) DEFAULT '000000',
    event_id varchar(64) NOT NULL UNIQUE,
    event_type varchar(128) NOT NULL,
    event_version varchar(32) DEFAULT '1.0.0',
    aggregate_type varchar(64),
    aggregate_id varchar(128),
    payload text NOT NULL,
    correlation_id varchar(128),
    status varchar(20) NOT NULL DEFAULT 'NEW',
    retry_count int NOT NULL DEFAULT 0,
    last_error varchar(512),
    created_at timestamp DEFAULT now(),
    published_at timestamp
);
CREATE INDEX IF NOT EXISTS idx_event_outbox_status ON sys_event_outbox(status, outbox_id);
CREATE INDEX IF NOT EXISTS idx_event_outbox_corr ON sys_event_outbox(tenant_id, correlation_id);
CREATE TABLE IF NOT EXISTS sys_event_schema (
    schema_id bigserial PRIMARY KEY,
    tenant_id varchar(20) DEFAULT '000000',
    event_type varchar(128) NOT NULL,
    version varchar(32) NOT NULL,
    schema_json text NOT NULL,
    checksum varchar(64) NOT NULL,
    status varchar(20) DEFAULT 'ACTIVE',
    created_at timestamp DEFAULT now(),
    UNIQUE (tenant_id, event_type, version)
);
CREATE TABLE IF NOT EXISTS sys_event_consume_log (
    consume_id bigserial PRIMARY KEY,
    tenant_id varchar(20) DEFAULT '000000',
    consumer varchar(128) NOT NULL,
    event_id varchar(64) NOT NULL,
    consumed_at timestamp DEFAULT now(),
    UNIQUE (tenant_id, consumer, event_id)
);