-- D1-13-01/02 generative UI schema views, pin and sharing
CREATE TABLE IF NOT EXISTS sys_ui_schema_view (
    view_id bigserial PRIMARY KEY, tenant_id varchar(20) DEFAULT '000000', name varchar(128) NOT NULL,
    schema_json text NOT NULL, version int NOT NULL DEFAULT 1, status varchar(24) NOT NULL DEFAULT 'DRAFT',
    owner bigint, pinned boolean NOT NULL DEFAULT false, share_token varchar(64), share_acl_json text,
    share_expires_at timestamp, invalidated boolean NOT NULL DEFAULT false, fallback_route varchar(128),
    created_at timestamp DEFAULT now(), updated_at timestamp DEFAULT now(), UNIQUE (tenant_id, share_token)
);
CREATE INDEX IF NOT EXISTS idx_ui_view_tenant ON sys_ui_schema_view(tenant_id, status, view_id DESC);
