-- 20261225-chenweihua：团队空间与模板分享协作（空间/成员/模板/分享令牌）
CREATE TABLE IF NOT EXISTS sys_ai_team_space (
    space_id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    code varchar(64) NOT NULL,
    name varchar(128) NOT NULL,
    description varchar(500),
    owner bigint NOT NULL,
    visibility varchar(24) NOT NULL DEFAULT 'TEAM',
    created_at timestamp DEFAULT now(),
    updated_at timestamp DEFAULT now(),
    UNIQUE (tenant_id, code)
);
CREATE INDEX IF NOT EXISTS idx_ai_space_tenant ON sys_ai_team_space(tenant_id, space_id DESC);

CREATE TABLE IF NOT EXISTS sys_ai_team_member (
    member_id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    space_id bigint NOT NULL,
    user_id bigint NOT NULL,
    role varchar(24) NOT NULL DEFAULT 'VIEWER',
    created_at timestamp DEFAULT now(),
    UNIQUE (tenant_id, space_id, user_id)
);
CREATE INDEX IF NOT EXISTS idx_ai_member_user ON sys_ai_team_member(tenant_id, user_id, space_id);

CREATE TABLE IF NOT EXISTS sys_ai_template (
    template_id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    space_id bigint NOT NULL,
    code varchar(64) NOT NULL,
    name varchar(128) NOT NULL,
    category varchar(32) NOT NULL DEFAULT 'AGENT',
    description varchar(500),
    content_json text NOT NULL,
    tags varchar(500),
    version int NOT NULL DEFAULT 1,
    status varchar(24) NOT NULL DEFAULT 'DRAFT',
    share_token varchar(64),
    share_enabled boolean NOT NULL DEFAULT false,
    share_acl_json text,
    share_expires_at timestamp,
    created_by bigint,
    created_at timestamp DEFAULT now(),
    updated_at timestamp DEFAULT now(),
    UNIQUE (tenant_id, space_id, code)
);
CREATE INDEX IF NOT EXISTS idx_ai_template_space ON sys_ai_template(tenant_id, space_id, status, template_id DESC);
CREATE INDEX IF NOT EXISTS idx_ai_template_share ON sys_ai_template(tenant_id, share_token);

CREATE TABLE IF NOT EXISTS sys_ai_template_share (
    share_id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    template_id bigint NOT NULL,
    token varchar(64) NOT NULL,
    permission varchar(24) NOT NULL DEFAULT 'VIEW',
    expires_at timestamp,
    revoked_at timestamp,
    created_by bigint,
    created_at timestamp DEFAULT now(),
    UNIQUE (tenant_id, token)
);
CREATE INDEX IF NOT EXISTS idx_ai_template_share_token ON sys_ai_template_share(tenant_id, token);
