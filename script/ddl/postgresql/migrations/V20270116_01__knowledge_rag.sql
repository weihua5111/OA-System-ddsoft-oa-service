-- D1-11 knowledge governance and hybrid RAG
CREATE TABLE IF NOT EXISTS sys_knowledge_doc (
    doc_id bigserial PRIMARY KEY, tenant_id varchar(20) DEFAULT '000000', title varchar(255) NOT NULL,
    source varchar(128), content text NOT NULL, version int NOT NULL DEFAULT 1, status varchar(24) NOT NULL DEFAULT 'DRAFT',
    acl_json text NOT NULL, owner varchar(64), published_at timestamp, expires_at timestamp, rolled_back_from int,
    created_at timestamp DEFAULT now(), updated_at timestamp DEFAULT now()
);
CREATE TABLE IF NOT EXISTS sys_knowledge_chunk (
    chunk_id bigserial PRIMARY KEY, tenant_id varchar(20), doc_id bigint NOT NULL, chunk_no int NOT NULL,
    text text NOT NULL, tokens int NOT NULL DEFAULT 0, keyword_terms varchar(512), vector_hash varchar(64),
    created_at timestamp DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_kb_chunk_doc ON sys_knowledge_chunk(tenant_id, doc_id, chunk_no);
CREATE INDEX IF NOT EXISTS idx_kb_doc_status ON sys_knowledge_doc(tenant_id, status, doc_id DESC);

CREATE TABLE IF NOT EXISTS sys_knowledge_version (
    version_id bigserial PRIMARY KEY, tenant_id varchar(20), doc_id bigint NOT NULL, version int NOT NULL,
    title varchar(255), content text, acl_json text, status varchar(24), created_at timestamp DEFAULT now(),
    UNIQUE (doc_id, version)
);
