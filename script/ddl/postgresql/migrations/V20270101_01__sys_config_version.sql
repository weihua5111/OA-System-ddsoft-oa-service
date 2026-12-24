-- D0-03-01 configuration version/audit/rollback (additive, non-destructive)
CREATE TABLE IF NOT EXISTS sys_config_version (
    version_id bigserial PRIMARY KEY,
    tenant_id varchar(20) DEFAULT '000000',
    config_id bigint,
    config_key varchar(100) NOT NULL,
    config_name varchar(100),
    config_value varchar(500),
    config_type varchar(1),
    version_no integer NOT NULL DEFAULT 1,
    change_type varchar(20) NOT NULL,
    rollback_from bigint,
    created_by bigint,
    created_at timestamp DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_sys_config_version_key ON sys_config_version(config_key, version_no DESC);