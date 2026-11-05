-- 信息系统配置表
CREATE TABLE IF NOT EXISTS info_system_config (
    id BIGINT PRIMARY KEY,
    config_key VARCHAR(100) NOT NULL,
    config_value TEXT,
    remark VARCHAR(500),
    del_flag CHAR(1) DEFAULT '0',
    create_by VARCHAR(64),
    create_time TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP,
    tenant_code VARCHAR(20),
    UNIQUE (config_key, del_flag)
);

COMMENT ON TABLE info_system_config IS '信息系统配置表';
COMMENT ON COLUMN info_system_config.config_key IS '配置键（home_config / publish_config）';
COMMENT ON COLUMN info_system_config.config_value IS '配置值（JSON 字符串）';
COMMENT ON COLUMN info_system_config.remark IS '配置说明';
