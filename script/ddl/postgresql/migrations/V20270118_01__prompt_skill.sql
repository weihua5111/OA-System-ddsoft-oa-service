-- D1-12-02 Prompt/Skill versioning, eval, gray and rollback
CREATE TABLE IF NOT EXISTS sys_prompt_skill (
    ps_id bigserial PRIMARY KEY, tenant_id varchar(20) DEFAULT '000000', code varchar(64) NOT NULL, name varchar(128) NOT NULL,
    kind varchar(16) NOT NULL, version varchar(32) NOT NULL, content text NOT NULL, eval_suite varchar(128) NOT NULL,
    eval_status varchar(24) NOT NULL DEFAULT 'PENDING', eval_score numeric(5,4), traffic_percent int NOT NULL DEFAULT 0,
    status varchar(24) NOT NULL DEFAULT 'DRAFT', checksum varchar(64), approved_by bigint, rolled_back_from varchar(32),
    created_by bigint, created_at timestamp DEFAULT now(), updated_at timestamp DEFAULT now(), UNIQUE (tenant_id, code, version)
);
CREATE INDEX IF NOT EXISTS idx_ps_lookup ON sys_prompt_skill(tenant_id, code, status);
