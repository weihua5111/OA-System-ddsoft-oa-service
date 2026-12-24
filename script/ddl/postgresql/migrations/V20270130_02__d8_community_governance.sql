-- D8-02-01 社区治理：内容审核、申诉复核与积分审计流水
CREATE TABLE IF NOT EXISTS sys_d8_community_governance (
    id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    subject_type varchar(32) NOT NULL,
    subject_id bigint,
    actor_id bigint,
    action varchar(32) NOT NULL,
    status varchar(20) NOT NULL DEFAULT 'PENDING',
    risk_score int NOT NULL DEFAULT 0,
    reason varchar(500),
    points_delta int NOT NULL DEFAULT 0,
    request_key varchar(128),
    created_at timestamp DEFAULT now(),
    updated_at timestamp DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_d8_community_req
    ON sys_d8_community_governance(tenant_id, request_key) WHERE request_key IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_d8_community_subject
    ON sys_d8_community_governance(tenant_id, subject_type, status, created_at DESC);
