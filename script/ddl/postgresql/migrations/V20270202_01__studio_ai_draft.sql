-- Studio AI 生成草稿与治理链持久化（S4）
CREATE TABLE IF NOT EXISTS studio_ai_draft (
    id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    project_id bigint NOT NULL,
    page_id bigint NOT NULL,
    task_type varchar(32) NOT NULL,
    ui_mode varchar(16),
    provider_id varchar(64),
    prompt text NOT NULL,
    base_revision integer NOT NULL,
    status varchar(16) NOT NULL DEFAULT 'DRAFT',
    result_json text NOT NULL DEFAULT '{}',
    preview_json text NOT NULL DEFAULT '{}',
    applied_revision integer,
    rollback_version_id bigint,
    applied_version_id bigint,
    version integer NOT NULL DEFAULT 1,
    created_by bigint NOT NULL,
    created_at timestamp NOT NULL DEFAULT now(),
    updated_at timestamp NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_studio_ai_draft_page
    ON studio_ai_draft(tenant_id, project_id, page_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_studio_ai_draft_status
    ON studio_ai_draft(tenant_id, status, created_at DESC);