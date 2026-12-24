-- D3-03-01 SuperForm 配置/实例/协作/记录/表格
CREATE TABLE IF NOT EXISTS sys_d3_superform_inst (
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
CREATE UNIQUE INDEX IF NOT EXISTS uk_d3_superform_inst_req
    ON sys_d3_superform_inst(tenant_id, request_key) WHERE request_key IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_d3_superform_inst_tenant_status
    ON sys_d3_superform_inst(tenant_id, status, biz_key);
CREATE INDEX IF NOT EXISTS idx_d3_superform_inst_biz
    ON sys_d3_superform_inst(tenant_id, biz_key, status);
