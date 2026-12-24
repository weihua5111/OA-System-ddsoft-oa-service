-- D2-01-01 工作台/首页/门户双轨：用户布局对象化，传统卡片布局与 AI 生成视图并存
CREATE TABLE IF NOT EXISTS sys_workbench_layout (
    id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    user_id bigint NOT NULL,
    view_mode varchar(16) NOT NULL DEFAULT 'CLASSIC',
    cards_json text NOT NULL DEFAULT '[]',
    request_key varchar(128),
    created_at timestamp DEFAULT now(),
    updated_at timestamp DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_workbench_layout_owner
    ON sys_workbench_layout(tenant_id, user_id, view_mode);
CREATE UNIQUE INDEX IF NOT EXISTS uk_workbench_layout_req
    ON sys_workbench_layout(tenant_id, request_key) WHERE request_key IS NOT NULL;
