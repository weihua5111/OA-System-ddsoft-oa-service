-- D0-04-01 unified notice/message/todo event log (additive)
CREATE TABLE IF NOT EXISTS sys_notice_event (
    event_id bigserial PRIMARY KEY,
    tenant_id varchar(20) DEFAULT '000000',
    aggregate_id bigint,
    event_type varchar(40) NOT NULL,
    actor_id bigint,
    payload jsonb,
    occurred_at timestamp DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_sys_notice_event_agg ON sys_notice_event(aggregate_id, occurred_at DESC);