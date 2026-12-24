-- D2-08-01 文件库与共享权限
CREATE TABLE IF NOT EXISTS sys_file_asset (
    id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    owner_id bigint NOT NULL,
    biz_key varchar(128) NOT NULL DEFAULT '',
    status varchar(24) NOT NULL DEFAULT 'ACTIVE',
    payload_json text NOT NULL DEFAULT '{}',
    cards_json text NOT NULL DEFAULT '{}',
    request_key varchar(128),
    created_at timestamp DEFAULT now(),
    updated_at timestamp DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_file_asset_req
    ON sys_file_asset(tenant_id, request_key) WHERE request_key IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_file_asset_owner
    ON sys_file_asset(tenant_id, owner_id, status);
CREATE INDEX IF NOT EXISTS idx_file_asset_biz
    ON sys_file_asset(tenant_id, biz_key, status);
