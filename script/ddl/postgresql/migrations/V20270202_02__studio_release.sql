-- Studio 发布/导出记录与审计（S5）
CREATE TABLE IF NOT EXISTS studio_release (
    id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    project_id bigint NOT NULL,
    kind varchar(16) NOT NULL,
    release_label varchar(255) NOT NULL,
    snapshot_json text NOT NULL,
    page_count integer NOT NULL DEFAULT 0,
    status varchar(16) NOT NULL,
    content_digest varchar(32) NOT NULL DEFAULT '',
    version integer NOT NULL DEFAULT 1,
    created_by varchar(64) NOT NULL,
    created_at timestamp NOT NULL DEFAULT now(),
    updated_at timestamp NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_studio_release_project
    ON studio_release(tenant_id, project_id, kind, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_studio_release_status
    ON studio_release(tenant_id, project_id, kind, status);