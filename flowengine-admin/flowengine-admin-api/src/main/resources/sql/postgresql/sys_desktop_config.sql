-- ============================================
-- 桌面配置表 SQL脚本 (PostgreSQL)
-- 生成日期: 2026-04-01
-- 说明: 参照旧OA desktopConfiguration模块
-- ============================================

-- ----------------------------
-- 桌面配置表
-- ----------------------------
DROP TABLE IF EXISTS sys_desktop_config CASCADE;
CREATE TABLE sys_desktop_config (
    config_id           BIGINT PRIMARY KEY,
    name                VARCHAR(100) NOT NULL DEFAULT ''::VARCHAR,
    layout_type         VARCHAR(10) DEFAULT '1'::VARCHAR,
    layout_config       TEXT DEFAULT ''::TEXT,
    toolbar_config      TEXT DEFAULT ''::TEXT,
    aside_theme         VARCHAR(50) DEFAULT ''::VARCHAR,
    background_color    VARCHAR(20) DEFAULT ''::VARCHAR,
    background_image    VARCHAR(500) DEFAULT ''::VARCHAR,
    icon_style          VARCHAR(50) DEFAULT ''::VARCHAR,
    icon_size           INTEGER DEFAULT 48,
    icons_per_row       INTEGER DEFAULT 8,
    show_clock          VARCHAR(2) DEFAULT '1'::VARCHAR,
    show_weather        VARCHAR(2) DEFAULT '1'::VARCHAR,
    show_quick_entry    VARCHAR(2) DEFAULT '1'::VARCHAR,
    show_notification   VARCHAR(2) DEFAULT '1'::VARCHAR,
    order_num           INTEGER DEFAULT 0,
    status              VARCHAR(2) DEFAULT '0'::VARCHAR,
    del_flag            VARCHAR(2) DEFAULT '0'::VARCHAR,
    create_by           VARCHAR(64) DEFAULT ''::VARCHAR,
    create_time         TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by           VARCHAR(64) DEFAULT ''::VARCHAR,
    update_time         TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    remark              VARCHAR(500) DEFAULT ''::VARCHAR
);

COMMENT ON TABLE sys_desktop_config IS '桌面配置表';
COMMENT ON COLUMN sys_desktop_config.config_id IS '配置ID';
COMMENT ON COLUMN sys_desktop_config.layout_type IS '布局类型（1=传统布局，2=现代化布局，3=简约布局）';

-- 创建序列并设置默认值
CREATE SEQUENCE IF NOT EXISTS seq_sys_desktop_config START WITH 1 INCREMENT BY 1;
ALTER TABLE sys_desktop_config ALTER COLUMN config_id SET DEFAULT nextval('seq_sys_desktop_config'::regclass);

-- 索引
CREATE INDEX IF NOT EXISTS idx_sys_desktop_config_del_flag ON sys_desktop_config(del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_desktop_config_status ON sys_desktop_config(status);

-- 初始化默认桌面配置
INSERT INTO sys_desktop_config (config_id, name, layout_type, background_color, icon_size, icons_per_row, show_clock, show_weather, show_quick_entry, show_notification, order_num, status, create_by, create_time) VALUES
(nextval('seq_sys_desktop_config'), '默认桌面', '1', '#f0f2f5', 48, 8, '1', '1', '1', '1', 1, '0', 'admin', CURRENT_TIMESTAMP),
(nextval('seq_sys_desktop_config'), '简洁桌面', '3', '#ffffff', 64, 6, '1', '0', '0', '0', 2, '0', 'admin', CURRENT_TIMESTAMP);

-- ----------------------------
-- 桌面菜单表
-- ----------------------------
DROP TABLE IF EXISTS sys_desktop_menu CASCADE;
CREATE TABLE sys_desktop_menu (
    menu_id         BIGINT PRIMARY KEY,
    config_id       BIGINT NOT NULL DEFAULT 0,
    sys_menu_id     BIGINT,
    name            VARCHAR(100) NOT NULL DEFAULT ''::VARCHAR,
    url             VARCHAR(500) DEFAULT ''::VARCHAR,
    icon            VARCHAR(100) DEFAULT ''::VARCHAR,
    menu_type       VARCHAR(20) DEFAULT ''::VARCHAR,
    position        VARCHAR(20) DEFAULT ''::VARCHAR,
    pos_x           INTEGER,
    pos_y           INTEGER,
    width           INTEGER,
    height          INTEGER,
    order_num       INTEGER DEFAULT 0,
    status          VARCHAR(2) DEFAULT '0'::VARCHAR,
    del_flag        VARCHAR(2) DEFAULT '0'::VARCHAR,
    create_by       VARCHAR(64) DEFAULT ''::VARCHAR,
    create_time     TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by       VARCHAR(64) DEFAULT ''::VARCHAR,
    update_time     TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE sys_desktop_menu IS '桌面菜单表';

-- 创建序列并设置默认值
CREATE SEQUENCE IF NOT EXISTS seq_sys_desktop_menu START WITH 1 INCREMENT BY 1;
ALTER TABLE sys_desktop_menu ALTER COLUMN menu_id SET DEFAULT nextval('seq_sys_desktop_menu'::regclass);

-- 索引
CREATE INDEX IF NOT EXISTS idx_sys_desktop_menu_config_id ON sys_desktop_menu(config_id);
CREATE INDEX IF NOT EXISTS idx_sys_desktop_menu_del_flag ON sys_desktop_menu(del_flag);

-- ----------------------------
-- 桌面工具栏表
-- ----------------------------
DROP TABLE IF EXISTS sys_desktop_toolbar CASCADE;
CREATE TABLE sys_desktop_toolbar (
    toolbar_id      BIGINT PRIMARY KEY,
    config_id       BIGINT NOT NULL DEFAULT 0,
    name            VARCHAR(100) NOT NULL DEFAULT ''::VARCHAR,
    icon            VARCHAR(100) DEFAULT ''::VARCHAR,
    url             VARCHAR(500) DEFAULT ''::VARCHAR,
    tool_type       VARCHAR(20) DEFAULT ''::VARCHAR,
    new_window      VARCHAR(2) DEFAULT '0'::VARCHAR,
    order_num       INTEGER DEFAULT 0,
    status          VARCHAR(2) DEFAULT '0'::VARCHAR,
    del_flag        VARCHAR(2) DEFAULT '0'::VARCHAR,
    create_by       VARCHAR(64) DEFAULT ''::VARCHAR,
    create_time     TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by       VARCHAR(64) DEFAULT ''::VARCHAR,
    update_time     TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE sys_desktop_toolbar IS '桌面工具栏表';

-- 创建序列并设置默认值
CREATE SEQUENCE IF NOT EXISTS seq_sys_desktop_toolbar START WITH 1 INCREMENT BY 1;
ALTER TABLE sys_desktop_toolbar ALTER COLUMN toolbar_id SET DEFAULT nextval('seq_sys_desktop_toolbar'::regclass);

-- 索引
CREATE INDEX IF NOT EXISTS idx_sys_desktop_toolbar_config_id ON sys_desktop_toolbar(config_id);
CREATE INDEX IF NOT EXISTS idx_sys_desktop_toolbar_del_flag ON sys_desktop_toolbar(del_flag);
