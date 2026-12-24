-- D3-01-02 Workflow 实例/审批/待办/撤回/转办/打印
CREATE TABLE IF NOT EXISTS sys_d3_workflow_instance (
    id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    instance_key varchar(128) NOT NULL,
    model_key varchar(128) NOT NULL,
    title varchar(256) NOT NULL DEFAULT '',
    status varchar(24) NOT NULL DEFAULT 'RUNNING',
    starter_id bigint NOT NULL,
    current_assignee bigint,
    last_comment varchar(500),
    nodes_json text NOT NULL DEFAULT '[]',
    flow_svg_xml text,
    print_json text,
    request_key varchar(128),
    created_at timestamp DEFAULT now(),
    updated_at timestamp DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_d3_wf_inst_req
    ON sys_d3_workflow_instance(tenant_id, request_key) WHERE request_key IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uk_d3_wf_inst_key
    ON sys_d3_workflow_instance(tenant_id, instance_key);
CREATE INDEX IF NOT EXISTS idx_d3_wf_inst_todo
    ON sys_d3_workflow_instance(tenant_id, status, current_assignee);
CREATE INDEX IF NOT EXISTS idx_d3_wf_inst_model
    ON sys_d3_workflow_instance(tenant_id, model_key, status);
