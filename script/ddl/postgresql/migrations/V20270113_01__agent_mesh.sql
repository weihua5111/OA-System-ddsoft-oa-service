-- D1-06-03 Agent Mesh: registry, collaboration, blackboard, handoff
CREATE TABLE IF NOT EXISTS sys_mesh_agent (
    agent_id bigserial PRIMARY KEY,
    tenant_id varchar(20) DEFAULT '000000',
    code varchar(64) NOT NULL,
    name varchar(128) NOT NULL,
    capabilities text NOT NULL,
    permissions text NOT NULL,
    owner varchar(64),
    status varchar(24) NOT NULL DEFAULT 'ACTIVE',
    version varchar(32) NOT NULL DEFAULT '1.0.0',
    created_at timestamp DEFAULT now(),
    UNIQUE (tenant_id, code)
);
CREATE TABLE IF NOT EXISTS sys_mesh_collab (
    collab_id bigserial PRIMARY KEY,
    tenant_id varchar(20) DEFAULT '000000',
    scenario varchar(32) NOT NULL,
    goal text NOT NULL,
    status varchar(24) NOT NULL DEFAULT 'RUNNING',
    initiator_agent varchar(64),
    current_agent varchar(64),
    blackboard_json text,
    version int NOT NULL DEFAULT 0,
    hops int NOT NULL DEFAULT 0,
    max_hops int NOT NULL DEFAULT 8,
    path_json text,
    result_json text,
    escalation varchar(64),
    correlation_id varchar(128),
    created_at timestamp DEFAULT now(),
    updated_at timestamp DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_mesh_collab_tenant ON sys_mesh_collab(tenant_id, status, collab_id DESC);
