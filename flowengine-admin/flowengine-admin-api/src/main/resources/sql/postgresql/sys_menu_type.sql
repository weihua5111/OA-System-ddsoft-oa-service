-- ============================================
-- 菜单类型表 SQL脚本 (PostgreSQL)
-- 生成日期: 2026-04-01
-- 说明: 支持多套菜单配置
-- ============================================

-- ----------------------------
-- 菜单类型表
-- ----------------------------
DROP TABLE IF EXISTS sys_menu_type CASCADE;
CREATE TABLE sys_menu_type (
    type_id               BIGINT PRIMARY KEY,
    name                  VARCHAR(100) NOT NULL DEFAULT ''::VARCHAR,
    sub_name_one          VARCHAR(100) DEFAULT ''::VARCHAR,
    sub_name_two          VARCHAR(100) DEFAULT ''::VARCHAR,
    sub_name_tre          VARCHAR(100) DEFAULT ''::VARCHAR,
    sub_name_one_color    VARCHAR(20) DEFAULT ''::VARCHAR,
    show_structure        VARCHAR(2) DEFAULT '0'::VARCHAR,
    type                  VARCHAR(50) DEFAULT ''::VARCHAR,
    layout                VARCHAR(20) DEFAULT ''::VARCHAR,
    structure             VARCHAR(20) DEFAULT ''::VARCHAR,
    level                 INTEGER DEFAULT 1,
    effect                VARCHAR(10) DEFAULT ''::VARCHAR,
    background_url        VARCHAR(500) DEFAULT ''::VARCHAR,
    background_colour     VARCHAR(20) DEFAULT ''::VARCHAR,
    multi_select          VARCHAR(2) DEFAULT '0'::VARCHAR,
    drag_sort             VARCHAR(2) DEFAULT '0'::VARCHAR,
    more                  VARCHAR(10) DEFAULT ''::VARCHAR,
    more_counts           INTEGER DEFAULT 0,
    more_css              VARCHAR(200) DEFAULT ''::VARCHAR,
    rotation              VARCHAR(2) DEFAULT '0'::VARCHAR,
    rotation_time         INTEGER DEFAULT 3000,
    rotation_css          VARCHAR(200) DEFAULT ''::VARCHAR,
    parting_line          VARCHAR(2) DEFAULT '0'::VARCHAR,
    parting_line_css      VARCHAR(200) DEFAULT ''::VARCHAR,
    parting_line_colour   VARCHAR(20) DEFAULT ''::VARCHAR,
    pound                 INTEGER DEFAULT 5,
    parting_line_length   VARCHAR(20) DEFAULT ''::VARCHAR,
    left_spacing          VARCHAR(20) DEFAULT ''::VARCHAR,
    right_spacing         VARCHAR(20) DEFAULT ''::VARCHAR,
    top_spacing           VARCHAR(20) DEFAULT ''::VARCHAR,
    lower_spacing         VARCHAR(20) DEFAULT ''::VARCHAR,
    menu_local            VARCHAR(2) DEFAULT '0'::VARCHAR,
    icon_path             VARCHAR(500) DEFAULT ''::VARCHAR,
    icon_local            VARCHAR(2) DEFAULT '0'::VARCHAR,
    push_type             VARCHAR(2) DEFAULT '0'::VARCHAR,
    point_url             VARCHAR(500) DEFAULT ''::VARCHAR,
    window_width          VARCHAR(20) DEFAULT ''::VARCHAR,
    window_height         VARCHAR(20) DEFAULT ''::VARCHAR,
    color                 VARCHAR(20) DEFAULT ''::VARCHAR,
    font_size             VARCHAR(10) DEFAULT ''::VARCHAR,
    img_list              TEXT DEFAULT ''::TEXT,
    display_type          VARCHAR(20) DEFAULT 'hover'::VARCHAR,
    effect_page           VARCHAR(200) DEFAULT ''::VARCHAR,
    float_position        VARCHAR(20) DEFAULT 'left-center'::VARCHAR,
    is_movable            VARCHAR(10) DEFAULT 'no'::VARCHAR,
    is_collapsed          VARCHAR(10) DEFAULT 'no'::VARCHAR,
    context_menu_id       VARCHAR(100) DEFAULT ''::VARCHAR,
    is_default            VARCHAR(2) DEFAULT '0'::VARCHAR,
    order_num             INTEGER DEFAULT 0,
    status                VARCHAR(2) DEFAULT '0'::VARCHAR,
    del_flag              VARCHAR(2) DEFAULT '0'::VARCHAR,
    create_by             VARCHAR(64) DEFAULT ''::VARCHAR,
    create_time           TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by             VARCHAR(64) DEFAULT ''::VARCHAR,
    update_time           TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    remark                VARCHAR(500) DEFAULT ''::VARCHAR
);

COMMENT ON TABLE sys_menu_type IS '菜单类型表';
COMMENT ON COLUMN sys_menu_type.display_type IS '显示类型（hover=悬浮，rightclick=右键）';
COMMENT ON COLUMN sys_menu_type.float_position IS '悬浮位置';

-- 创建序列并设置默认值
CREATE SEQUENCE IF NOT EXISTS seq_sys_menu_type START WITH 1 INCREMENT BY 1;
ALTER TABLE sys_menu_type ALTER COLUMN type_id SET DEFAULT nextval('seq_sys_menu_type'::regclass);

-- 索引
CREATE INDEX IF NOT EXISTS idx_sys_menu_type_del_flag ON sys_menu_type(del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_menu_type_status ON sys_menu_type(status);
CREATE INDEX IF NOT EXISTS idx_sys_menu_type_is_default ON sys_menu_type(is_default);
CREATE INDEX IF NOT EXISTS idx_sys_menu_type_order_num ON sys_menu_type(order_num);

-- 初始化默认菜单类型
INSERT INTO sys_menu_type (type_id, name, sub_name_one, layout, structure, level, display_type, float_position, is_default, order_num, status, create_by, create_time) VALUES
(nextval('seq_sys_menu_type'), '顶部左侧菜单', '主导航', 'left', 'horizontal', 1, 'hover', 'left-center', '1', 1, '0', 'admin', CURRENT_TIMESTAMP),
(nextval('seq_sys_menu_type'), '顶部右侧菜单', '快捷菜单', 'right', 'horizontal', 1, 'hover', 'right-center', '0', 2, '0', 'admin', CURRENT_TIMESTAMP),
(nextval('seq_sys_menu_type'), '左侧菜单', '侧边栏导航', 'left', 'vertical', 2, 'hover', 'left-bottom', '0', 3, '0', 'admin', CURRENT_TIMESTAMP),
(nextval('seq_sys_menu_type'), '混合模式菜单', '混合导航', 'center', 'horizontal', 1, 'hover', 'left-center', '0', 4, '0', 'admin', CURRENT_TIMESTAMP);

-- ----------------------------
-- 菜单与菜单类型关联表
-- ----------------------------
DROP TABLE IF EXISTS sys_menu_menu_type CASCADE;
CREATE TABLE sys_menu_menu_type (
    id              BIGINT PRIMARY KEY,
    menu_id         BIGINT NOT NULL DEFAULT 0,
    type_id         BIGINT NOT NULL DEFAULT 0,
    del_flag        VARCHAR(2) DEFAULT '0'::VARCHAR,
    create_by       VARCHAR(64) DEFAULT ''::VARCHAR,
    create_time     TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE sys_menu_menu_type IS '菜单与菜单类型关联表';

-- 创建序列并设置默认值
CREATE SEQUENCE IF NOT EXISTS seq_sys_menu_menu_type START WITH 1 INCREMENT BY 1;
ALTER TABLE sys_menu_menu_type ALTER COLUMN id SET DEFAULT nextval('seq_sys_menu_menu_type'::regclass);

-- 索引
CREATE INDEX IF NOT EXISTS idx_sys_mmt_menu_id ON sys_menu_menu_type(menu_id);
CREATE INDEX IF NOT EXISTS idx_sys_mmt_type_id ON sys_menu_menu_type(type_id);
CREATE UNIQUE INDEX IF NOT EXISTS idx_sys_mmt_unique ON sys_menu_menu_type(menu_id, type_id);
