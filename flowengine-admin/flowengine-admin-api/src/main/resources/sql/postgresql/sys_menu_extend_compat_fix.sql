-- ===============================================================
-- 20260519-陈伟华-菜单管理100%对齐：sys_menu_extend结构补齐脚本
-- 适用场景：历史库缺少 sys_menu_extend 表，导致菜单扩展字段无法落库/回显
-- ===============================================================

CREATE TABLE IF NOT EXISTS sys_menu_extend (
    menu_id BIGINT PRIMARY KEY,
    verify_type INTEGER,
    verify_password VARCHAR(255),
    verify_cache_minutes INTEGER,
    verify_user_ids TEXT,
    verify_dept_ids TEXT,
    verify_role_ids TEXT,
    selected_color VARCHAR(50),
    selected_font_size VARCHAR(50),
    selected_font_weight VARCHAR(50),
    background_color VARCHAR(50),
    font_size VARCHAR(50),
    icon_type VARCHAR(20),
    microscale VARCHAR(20),
    microscale_url VARCHAR(500),
    microscale_method VARCHAR(20),
    microscale_interval INTEGER,
    badge_format VARCHAR(50),
    badge_position VARCHAR(50),
    context_menu_id BIGINT,
    more_type VARCHAR(50),
    more_url VARCHAR(500),
    more_css VARCHAR(255),
    ext_data TEXT,
    create_by VARCHAR(64),
    create_time TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sys_menu_extend_context_menu_id ON sys_menu_extend(context_menu_id);
CREATE INDEX IF NOT EXISTS idx_sys_menu_extend_verify_type ON sys_menu_extend(verify_type);

COMMENT ON TABLE sys_menu_extend IS '菜单扩展表（验证、样式、微标、更多菜单等）';
COMMENT ON COLUMN sys_menu_extend.menu_id IS '菜单ID，与sys_menu.menu_id一致';
