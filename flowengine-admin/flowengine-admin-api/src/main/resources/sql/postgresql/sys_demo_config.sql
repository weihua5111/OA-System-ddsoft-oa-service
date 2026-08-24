-- ============================================
-- 演示模式配置表 SQL脚本 (PostgreSQL)
-- 生成日期: 2026-04-01
-- 说明: 参照旧OA configuration模块 演示模式配置
-- ============================================

-- ----------------------------
-- 演示模式配置表
-- ----------------------------
DROP TABLE IF EXISTS sys_demo_config CASCADE;
CREATE TABLE sys_demo_config (
    id                  BIGINT PRIMARY KEY,
    config_name         VARCHAR(100) DEFAULT ''::VARCHAR,
    demo_mode           VARCHAR(20) DEFAULT 'off'::VARCHAR,
    demo_timeout        INTEGER DEFAULT 300,
    demo_data_scope     VARCHAR(20) DEFAULT 'all'::VARCHAR,
    allow_data_modify   VARCHAR(2) DEFAULT '0'::VARCHAR,
    allow_data_delete   VARCHAR(2) DEFAULT '0'::VARCHAR,
    allow_file_upload   VARCHAR(2) DEFAULT '1'::VARCHAR,
    allow_api_call      VARCHAR(2) DEFAULT '1'::VARCHAR,
    demo_user_list      TEXT DEFAULT ''::TEXT,
    demo_role_list      VARCHAR(500) DEFAULT ''::VARCHAR,
    demo_dept_list      VARCHAR(500) DEFAULT ''::VARCHAR,
    demo_notice         TEXT DEFAULT ''::TEXT,
    demo_banner_enabled VARCHAR(2) DEFAULT '1'::VARCHAR,
    demo_banner_text    VARCHAR(200) DEFAULT '演示环境'::VARCHAR,
    demo_banner_color   VARCHAR(20) DEFAULT '#ff6b6b'::VARCHAR,
    watermark_enabled   VARCHAR(2) DEFAULT '1'::VARCHAR,
    watermark_text      VARCHAR(100) DEFAULT '演示数据'::VARCHAR,
    reset_interval      INTEGER DEFAULT 0,
    auto_reset_enabled  VARCHAR(2) DEFAULT '0'::VARCHAR,
    auto_reset_cron     VARCHAR(100) DEFAULT ''::VARCHAR,
    status              VARCHAR(2) DEFAULT '1'::VARCHAR,
    del_flag            VARCHAR(2) DEFAULT '0'::VARCHAR,
    create_by           VARCHAR(64) DEFAULT ''::VARCHAR,
    create_time         TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by           VARCHAR(64) DEFAULT ''::VARCHAR,
    update_time         TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    remark              VARCHAR(500) DEFAULT ''::VARCHAR
);

COMMENT ON TABLE sys_demo_config IS '演示模式配置表';
COMMENT ON COLUMN sys_demo_config.demo_mode IS '演示模式（off=关闭，read=只读，full=完全）';
COMMENT ON COLUMN sys_demo_config.demo_timeout IS '演示超时时间（秒）';
COMMENT ON COLUMN sys_demo_config.demo_data_scope IS '数据范围（all=全部，partial=部分，mock=模拟）';

CREATE SEQUENCE IF NOT EXISTS seq_sys_demo_config START WITH 1 INCREMENT BY 1;
ALTER TABLE sys_demo_config ALTER COLUMN id SET DEFAULT nextval('seq_sys_demo_config'::regclass);

CREATE INDEX IF NOT EXISTS idx_sys_demo_config_del_flag ON sys_demo_config(del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_demo_config_status ON sys_demo_config(status);
CREATE INDEX IF NOT EXISTS idx_sys_demo_config_demo_mode ON sys_demo_config(demo_mode);

-- 初始化默认演示配置
INSERT INTO sys_demo_config (id, config_name, demo_mode, demo_timeout, demo_data_scope, allow_data_modify, allow_data_delete, allow_file_upload, allow_api_call, demo_banner_enabled, demo_banner_text, watermark_enabled, watermark_text, status, create_by, create_time) VALUES
(nextval('seq_sys_demo_config'), '默认演示配置', 'off', 300, 'all', '0', '0', '1', '1', '1', '演示环境', '1', '演示数据', '1', 'admin', CURRENT_TIMESTAMP);

-- ----------------------------
-- 演示数据配置表
-- ----------------------------
DROP TABLE IF EXISTS sys_demo_data CASCADE;
CREATE TABLE sys_demo_data (
    id                  BIGINT PRIMARY KEY,
    config_id           BIGINT NOT NULL DEFAULT 0,
    data_type           VARCHAR(50) DEFAULT ''::VARCHAR,
    data_table          VARCHAR(100) DEFAULT ''::VARCHAR,
    data_count          INTEGER DEFAULT 10,
    data_template       TEXT DEFAULT ''::TEXT,
    clear_before_reset  VARCHAR(2) DEFAULT '0'::VARCHAR,
    order_num           INTEGER DEFAULT 0,
    status              VARCHAR(2) DEFAULT '1'::VARCHAR,
    del_flag            VARCHAR(2) DEFAULT '0'::VARCHAR,
    create_by           VARCHAR(64) DEFAULT ''::VARCHAR,
    create_time         TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by           VARCHAR(64) DEFAULT ''::VARCHAR,
    update_time         TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    remark              VARCHAR(500) DEFAULT ''::VARCHAR
);

COMMENT ON TABLE sys_demo_data IS '演示数据配置表';
COMMENT ON COLUMN sys_demo_data.data_type IS '数据类型（user=用户，dept=部门，order=订单，product=产品）';

CREATE SEQUENCE IF NOT EXISTS seq_sys_demo_data START WITH 1 INCREMENT BY 1;
ALTER TABLE sys_demo_data ALTER COLUMN id SET DEFAULT nextval('seq_sys_demo_data'::regclass);

CREATE INDEX IF NOT EXISTS idx_sys_demo_data_config_id ON sys_demo_data(config_id);
CREATE INDEX IF NOT EXISTS idx_sys_demo_data_del_flag ON sys_demo_data(del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_demo_data_data_type ON sys_demo_data(data_type);
