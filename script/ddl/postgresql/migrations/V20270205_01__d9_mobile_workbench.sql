-- D9-01-01 移动/企微工作台后端治理：双轨同源投影与弱网同步游标
CREATE TABLE IF NOT EXISTS sys_d9_mobile_workbench (
    id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    device_id varchar(128) NOT NULL,
    channel varchar(20) NOT NULL,
    entry_type varchar(32) NOT NULL,
    aggregate_id varchar(64),
    title varchar(300),
    payload text,
    sync_cursor varchar(64),
    status varchar(20) NOT NULL DEFAULT 'ACTIVE',
    request_key varchar(128),
    created_by bigint,
    created_at timestamp DEFAULT now(),
    updated_at timestamp DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_d9_mobile_req
    ON sys_d9_mobile_workbench(tenant_id, request_key) WHERE request_key IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_d9_mobile_channel
    ON sys_d9_mobile_workbench(tenant_id, channel, entry_type, sync_cursor);

-- 跨 D9 域共用的外部回调/免登防重放 nonce 表
CREATE TABLE IF NOT EXISTS sys_d9_replay_guard (
    id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    nonce varchar(128) NOT NULL,
    channel varchar(32) NOT NULL,
    created_at timestamp DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_d9_replay_nonce
    ON sys_d9_replay_guard(tenant_id, channel, nonce);
