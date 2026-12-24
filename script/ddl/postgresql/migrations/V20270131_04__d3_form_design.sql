-- D3-02-01 表单设计/应用/数据/字段生命周期
CREATE TABLE IF NOT EXISTS sys_d3_form_design (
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
CREATE UNIQUE INDEX IF NOT EXISTS uk_d3_form_design_req
    ON sys_d3_form_design(tenant_id, request_key) WHERE request_key IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_d3_form_design_tenant_status
    ON sys_d3_form_design(tenant_id, status, biz_key);
CREATE INDEX IF NOT EXISTS idx_d3_form_design_biz
    ON sys_d3_form_design(tenant_id, biz_key, status);
