-- D8-01-01 内容中心治理：文章/栏目/轮播/公告统一草稿与审核留痕
CREATE TABLE IF NOT EXISTS sys_d8_content_governance (
    id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    content_type varchar(32) NOT NULL,
    aggregate_id bigint,
    title varchar(300) NOT NULL,
    summary text,
    tags varchar(500),
    column_code varchar(64),
    status varchar(20) NOT NULL DEFAULT 'DRAFT',
    origin varchar(16) NOT NULL DEFAULT 'HUMAN',
    request_key varchar(128),
    audit_note varchar(500),
    created_by bigint,
    created_at timestamp DEFAULT now(),
    updated_at timestamp DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_d8_content_req
    ON sys_d8_content_governance(tenant_id, request_key) WHERE request_key IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_d8_content_status
    ON sys_d8_content_governance(tenant_id, content_type, status, created_at DESC);
