-- D9-02-01 统一身份适配：外部身份映射审计与一次性验证码挑战
CREATE TABLE IF NOT EXISTS sys_d9_identity_link (
    id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    provider varchar(32) NOT NULL,
    external_id varchar(128) NOT NULL,
    user_id bigint NOT NULL,
    status varchar(20) NOT NULL DEFAULT 'ACTIVE',
    bound_by bigint,
    bound_at timestamp DEFAULT now(),
    unbound_at timestamp,
    request_key varchar(128)
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_d9_identity_external
    ON sys_d9_identity_link(tenant_id, provider, external_id) WHERE status = 'ACTIVE';
CREATE UNIQUE INDEX IF NOT EXISTS uk_d9_identity_req
    ON sys_d9_identity_link(tenant_id, request_key) WHERE request_key IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_d9_identity_user
    ON sys_d9_identity_link(tenant_id, user_id, status);

CREATE TABLE IF NOT EXISTS sys_d9_login_challenge (
    id bigserial PRIMARY KEY,
    tenant_id varchar(20) NOT NULL DEFAULT '000000',
    provider varchar(32) NOT NULL,
    target varchar(128) NOT NULL,
    challenge_id varchar(128) NOT NULL,
    code_hash varchar(64) NOT NULL,
    expires_at timestamp NOT NULL,
    consumed_at timestamp,
    attempts int NOT NULL DEFAULT 0,
    created_at timestamp DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_d9_challenge_id
    ON sys_d9_login_challenge(tenant_id, challenge_id);
