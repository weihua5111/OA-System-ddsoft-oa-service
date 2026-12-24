-- D8-05-01 知识治理：笔记/知识/制度/文档统一对象、来源版本与权限隔离
CREATE TABLE IF NOT EXISTS sys_d8_knowledge_governance (
    id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    knowledge_type varchar(32) NOT NULL,
    source_id varchar(128) NOT NULL,
    source_version varchar(64) NOT NULL,
    source_trace text,
    visibility varchar(20) NOT NULL DEFAULT 'PRIVATE',
    owner_id bigint NOT NULL,
    title varchar(300),
    ai_summary text,
    status varchar(20) NOT NULL DEFAULT 'DRAFT',
    expiry_at timestamp,
    request_key varchar(128),
    created_at timestamp DEFAULT now(),
    updated_at timestamp DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_d8_knowledge_req
    ON sys_d8_knowledge_governance(tenant_id, request_key) WHERE request_key IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_d8_knowledge_owner
    ON sys_d8_knowledge_governance(tenant_id, visibility, owner_id, status, created_at DESC);
