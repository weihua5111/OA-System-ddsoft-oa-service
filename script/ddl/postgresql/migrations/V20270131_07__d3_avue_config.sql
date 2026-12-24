-- D3-04-01 AVUE 配置/绑定/数据/字段迁移/自由流/元数据
CREATE TABLE IF NOT EXISTS sys_d3_avue_config (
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
CREATE UNIQUE INDEX IF NOT EXISTS uk_d3_avue_config_req
    ON sys_d3_avue_config(tenant_id, request_key) WHERE request_key IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_d3_avue_config_tenant_status
    ON sys_d3_avue_config(tenant_id, status, biz_key);
CREATE INDEX IF NOT EXISTS idx_d3_avue_config_biz
    ON sys_d3_avue_config(tenant_id, biz_key, status);
