-- D3-01-01 Workflow 模型/设计器/步骤/变量/权限
CREATE TABLE IF NOT EXISTS sys_d3_workflow_model (
    id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    model_key varchar(128) NOT NULL,
    model_name varchar(256) NOT NULL DEFAULT '',
    version integer NOT NULL DEFAULT 1,
    status varchar(24) NOT NULL DEFAULT 'DRAFT',
    origin varchar(24) NOT NULL DEFAULT 'HUMAN',
    form_key varchar(128),
    model_json text NOT NULL DEFAULT '{}',
    steps_json text NOT NULL DEFAULT '[]',
    variables_json text NOT NULL DEFAULT '[]',
    model_editor_json text,
    model_svg_xml text,
    form_json text,
    request_key varchar(128),
    created_by bigint NOT NULL,
    created_at timestamp DEFAULT now(),
    updated_at timestamp DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_d3_wf_model_req
    ON sys_d3_workflow_model(tenant_id, request_key) WHERE request_key IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uk_d3_wf_model_active
    ON sys_d3_workflow_model(tenant_id, model_key) WHERE status = 'ACTIVE';
CREATE INDEX IF NOT EXISTS idx_d3_wf_model_tenant_status
    ON sys_d3_workflow_model(tenant_id, status, model_key);
