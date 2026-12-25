-- D9-04-01 开放平台：插件签名/版本回滚、外部 Agent 配额与 Webhook 订阅
CREATE TABLE IF NOT EXISTS sys_d9_open_plugin (
    id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    plugin_code varchar(64) NOT NULL,
    version varchar(32) NOT NULL,
    previous_version varchar(32),
    status varchar(20) NOT NULL DEFAULT 'INSTALLED',
    manifest_sha256 varchar(64) NOT NULL,
    signature varchar(128) NOT NULL,
    granted_scopes text NOT NULL,
    request_key varchar(128),
    installed_by bigint,
    created_at timestamp DEFAULT now(),
    updated_at timestamp DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_d9_plugin_active
    ON sys_d9_open_plugin(tenant_id, plugin_code) WHERE status IN ('INSTALLED', 'UPGRADED');
CREATE UNIQUE INDEX IF NOT EXISTS uk_d9_plugin_req
    ON sys_d9_open_plugin(tenant_id, request_key) WHERE request_key IS NOT NULL;

CREATE TABLE IF NOT EXISTS sys_d9_open_agent_link (
    id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    protocol varchar(16) NOT NULL,
    agent_id varchar(128) NOT NULL,
    allowed_actions text NOT NULL,
    quota_per_min int NOT NULL DEFAULT 60,
    status varchar(20) NOT NULL DEFAULT 'ACTIVE',
    created_at timestamp DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_d9_agent_link
    ON sys_d9_open_agent_link(tenant_id, protocol, agent_id);

CREATE TABLE IF NOT EXISTS sys_d9_open_webhook_sub (
    id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    webhook_id varchar(128) NOT NULL,
    event_types text NOT NULL,
    target_url varchar(500) NOT NULL,
    secret_hash varchar(64) NOT NULL,
    status varchar(20) NOT NULL DEFAULT 'ACTIVE',
    created_at timestamp DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_d9_webhook_sub
    ON sys_d9_open_webhook_sub(tenant_id, webhook_id);
