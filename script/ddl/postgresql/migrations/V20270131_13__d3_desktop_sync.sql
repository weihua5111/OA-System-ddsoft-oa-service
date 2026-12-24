-- D3-09-01 桌面端与 Web 核心一致
CREATE TABLE IF NOT EXISTS sys_d3_desktop_sync (
    id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    biz_key varchar(128) NOT NULL,
    status varchar(24) NOT NULL DEFAULT 'DRAFT',
    origin varchar(24) NOT NULL DEFAULT 'HUMAN',
    payload_json text NOT NULL DEFAULT '{}',
    snapshot_json text NOT NULL DEFAULT '{}',
    version integer NOT NULL DEFAULT 1,
    request_key varchar(128),
    created_by bigint NOT NULL,
    created_at timestamp DEFAULT now(),
    updated_at timestamp DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_d3_desktop_sync_req
    ON sys_d3_desktop_sync(tenant_id, request_key) WHERE request_key IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_d3_desktop_sync_tenant_status
    ON sys_d3_desktop_sync(tenant_id, status, biz_key);
CREATE INDEX IF NOT EXISTS idx_d3_desktop_sync_biz
    ON sys_d3_desktop_sync(tenant_id, biz_key, status);
