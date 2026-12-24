-- D0-06-01 ops action audit (additive)
CREATE TABLE IF NOT EXISTS sys_ops_action_event (
    event_id bigserial PRIMARY KEY,
    tenant_id varchar(20) DEFAULT '000000',
    action varchar(80) NOT NULL,
    target varchar(255),
    actor_id bigint,
    result varchar(40),
    detail jsonb,
    occurred_at timestamp DEFAULT now()
);