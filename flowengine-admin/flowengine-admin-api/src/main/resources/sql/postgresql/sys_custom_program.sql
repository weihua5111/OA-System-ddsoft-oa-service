-- ============================================
-- 自定义应用配置表 SQL脚本 (PostgreSQL)
-- 生成日期: 2026-04-01
-- 说明: 参照旧OA configuration模块 自定义应用配置
-- ============================================

-- ----------------------------
-- 自定义应用配置表
-- ----------------------------
DROP TABLE IF EXISTS sys_custom_program CASCADE;
CREATE TABLE sys_custom_program (
    id                  BIGINT PRIMARY KEY,
    program_name        VARCHAR(100) NOT NULL DEFAULT ''::VARCHAR,
    program_code        VARCHAR(50) NOT NULL DEFAULT ''::VARCHAR,
    program_type        VARCHAR(20) DEFAULT 'app'::VARCHAR,
    category_id         BIGINT,
    icon_url            VARCHAR(500) DEFAULT ''::VARCHAR,
    icon_color          VARCHAR(20) DEFAULT ''::VARCHAR,
    app_url             VARCHAR(500) DEFAULT ''::VARCHAR,
    pc_url              VARCHAR(500) DEFAULT ''::VARCHAR,
    target              VARCHAR(20) DEFAULT '_self'::VARCHAR,
    params              TEXT DEFAULT ''::TEXT,
    description         VARCHAR(500) DEFAULT ''::VARCHAR,
    version             VARCHAR(20) DEFAULT ''::VARCHAR,
    author              VARCHAR(100) DEFAULT ''::VARCHAR,
    size                VARCHAR(20) DEFAULT ''::VARCHAR,
    permission          VARCHAR(200) DEFAULT ''::VARCHAR,
    required_roles      VARCHAR(200) DEFAULT ''::VARCHAR,
    required_depts      VARCHAR(200) DEFAULT ''::VARCHAR,
    is_external         VARCHAR(2) DEFAULT '0'::VARCHAR,
    is_fullscreen       VARCHAR(2) DEFAULT '0'::VARCHAR,
    show_in_menu        VARCHAR(2) DEFAULT '1'::VARCHAR,
    show_in_desktop     VARCHAR(2) DEFAULT '1'::VARCHAR,
    quick_app           VARCHAR(2) DEFAULT '0'::VARCHAR,
    order_num           INTEGER DEFAULT 0,
    status              VARCHAR(2) DEFAULT '1'::VARCHAR,
    del_flag            VARCHAR(2) DEFAULT '0'::VARCHAR,
    create_by           VARCHAR(64) DEFAULT ''::VARCHAR,
    create_time         TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by           VARCHAR(64) DEFAULT ''::VARCHAR,
    update_time         TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    remark              VARCHAR(500) DEFAULT ''::VARCHAR
);

COMMENT ON TABLE sys_custom_program IS '自定义应用配置表';
COMMENT ON COLUMN sys_custom_program.program_type IS '程序类型（app=应用，plugin=插件，widget=小组件）';
COMMENT ON COLUMN sys_custom_program.target IS '打开方式（_self=当前页，_blank=新窗口）';
COMMENT ON COLUMN sys_custom_program.is_external IS '是否外部链接（0=否，1=是）';
COMMENT ON COLUMN sys_custom_program.quick_app IS '是否快捷应用（0=否，1=是）';

CREATE SEQUENCE IF NOT EXISTS seq_sys_custom_program START WITH 1 INCREMENT BY 1;
ALTER TABLE sys_custom_program ALTER COLUMN id SET DEFAULT nextval('seq_sys_custom_program'::regclass);

CREATE INDEX IF NOT EXISTS idx_sys_custom_program_del_flag ON sys_custom_program(del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_custom_program_status ON sys_custom_program(status);
CREATE INDEX IF NOT EXISTS idx_sys_custom_program_program_code ON sys_custom_program(program_code);
CREATE INDEX IF NOT EXISTS idx_sys_custom_program_category_id ON sys_custom_program(category_id);
CREATE UNIQUE INDEX IF NOT EXISTS idx_sys_custom_program_code_unique ON sys_custom_program(program_code, del_flag);

-- 初始化示例应用
INSERT INTO sys_custom_program (id, program_name, program_code, program_type, icon_color, description, is_external, show_in_menu, show_in_desktop, quick_app, order_num, status, create_by, create_time) VALUES
(nextval('seq_sys_custom_program'), '百度', 'baidu', 'app', '#4E6EF2', '百度搜索引擎', '1', '1', '1', '1', 1, '1', 'admin', CURRENT_TIMESTAMP),
(nextval('seq_sys_custom_program'), '计算器', 'calculator', 'widget', '#07C160', '简易计算器', '0', '1', '1', '1', 2, '1', 'admin', CURRENT_TIMESTAMP),
(nextval('seq_sys_custom_program'), '待办事项', 'todo', 'app', '#FF6B6B', '待办事项管理', '0', '1', '1', '1', 3, '1', 'admin', CURRENT_TIMESTAMP);

-- ----------------------------
-- 自定义应用分类表
-- ----------------------------
DROP TABLE IF EXISTS sys_program_category CASCADE;
CREATE TABLE sys_program_category (
    id                  BIGINT PRIMARY KEY,
    parent_id           BIGINT NOT NULL DEFAULT 0,
    category_name       VARCHAR(100) NOT NULL DEFAULT ''::VARCHAR,
    category_code       VARCHAR(50) DEFAULT ''::VARCHAR,
    icon_url            VARCHAR(500) DEFAULT ''::VARCHAR,
    order_num           INTEGER DEFAULT 0,
    status              VARCHAR(2) DEFAULT '1'::VARCHAR,
    del_flag            VARCHAR(2) DEFAULT '0'::VARCHAR,
    create_by           VARCHAR(64) DEFAULT ''::VARCHAR,
    create_time         TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by           VARCHAR(64) DEFAULT ''::VARCHAR,
    update_time         TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    remark              VARCHAR(500) DEFAULT ''::VARCHAR
);

COMMENT ON TABLE sys_program_category IS '自定义应用分类表';

CREATE SEQUENCE IF NOT EXISTS seq_sys_program_category START WITH 1 INCREMENT BY 1;
ALTER TABLE sys_program_category ALTER COLUMN id SET DEFAULT nextval('seq_sys_program_category'::regclass);

CREATE INDEX IF NOT EXISTS idx_sys_program_category_parent_id ON sys_program_category(parent_id);
CREATE INDEX IF NOT EXISTS idx_sys_program_category_del_flag ON sys_program_category(del_flag);

-- 初始化默认分类
INSERT INTO sys_program_category (id, parent_id, category_name, category_code, order_num, status, create_by, create_time) VALUES
(nextval('seq_sys_program_category'), 0, '常用应用', 'common', 1, '1', 'admin', CURRENT_TIMESTAMP),
(nextval('seq_sys_program_category'), 0, '办公工具', 'office', 2, '1', 'admin', CURRENT_TIMESTAMP),
(nextval('seq_sys_program_category'), 0, '开发工具', 'devtools', 3, '1', 'admin', CURRENT_TIMESTAMP),
(nextval('seq_sys_program_category'), 0, '外部链接', 'external', 4, '1', 'admin', CURRENT_TIMESTAMP);

-- ----------------------------
-- 用户应用收藏表
-- ----------------------------
DROP TABLE IF EXISTS sys_user_program_favorite CASCADE;
CREATE TABLE sys_user_program_favorite (
    id                  BIGINT PRIMARY KEY,
    user_id             BIGINT NOT NULL DEFAULT 0,
    program_id          BIGINT NOT NULL DEFAULT 0,
    order_num           INTEGER DEFAULT 0,
    status              VARCHAR(2) DEFAULT '1'::VARCHAR,
    del_flag            VARCHAR(2) DEFAULT '0'::VARCHAR,
    create_by           VARCHAR(64) DEFAULT ''::VARCHAR,
    create_time         TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by           VARCHAR(64) DEFAULT ''::VARCHAR,
    update_time         TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    remark              VARCHAR(500) DEFAULT ''::VARCHAR
);

COMMENT ON TABLE sys_user_program_favorite IS '用户应用收藏表';

CREATE SEQUENCE IF NOT EXISTS seq_sys_user_program_favorite START WITH 1 INCREMENT BY 1;
ALTER TABLE sys_user_program_favorite ALTER COLUMN id SET DEFAULT nextval('seq_sys_user_program_favorite'::regclass);

CREATE INDEX IF NOT EXISTS idx_sys_user_program_favorite_user_id ON sys_user_program_favorite(user_id);
CREATE INDEX IF NOT EXISTS idx_sys_user_program_favorite_program_id ON sys_user_program_favorite(program_id);
CREATE UNIQUE INDEX IF NOT EXISTS idx_sys_user_program_favorite_unique ON sys_user_program_favorite(user_id, program_id, del_flag);
