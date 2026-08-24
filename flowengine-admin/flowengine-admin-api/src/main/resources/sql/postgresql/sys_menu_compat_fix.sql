-- ===============================================================
-- 20260519-陈伟华-菜单管理100%对齐：sys_menu结构补齐脚本（PostgreSQL）
-- 适用场景：历史库的sys_menu缺少兼容层所需字段，导致菜单管理查询/保存报“column does not exist”
-- 执行说明：可重复执行（ADD COLUMN IF NOT EXISTS）
-- ===============================================================

ALTER TABLE sys_menu
    ADD COLUMN IF NOT EXISTS type BIGINT,
    ADD COLUMN IF NOT EXISTS sort INTEGER,
    ADD COLUMN IF NOT EXISTS route_name VARCHAR(100),
    ADD COLUMN IF NOT EXISTS href VARCHAR(500),
    ADD COLUMN IF NOT EXISTS target VARCHAR(20),
    ADD COLUMN IF NOT EXISTS top_menu_id BIGINT,
    ADD COLUMN IF NOT EXISTS app_icon VARCHAR(255),
    ADD COLUMN IF NOT EXISTS is_folding VARCHAR(1) DEFAULT '0',
    ADD COLUMN IF NOT EXISTS folding_type INTEGER DEFAULT 0,
    ADD COLUMN IF NOT EXISTS menu_address VARCHAR(255),
    ADD COLUMN IF NOT EXISTS menu_category VARCHAR(100),
    ADD COLUMN IF NOT EXISTS is_show INTEGER DEFAULT 1,
    ADD COLUMN IF NOT EXISTS use_user_ids TEXT,
    ADD COLUMN IF NOT EXISTS use_office_ids TEXT,
    ADD COLUMN IF NOT EXISTS use_role_ids TEXT,
    ADD COLUMN IF NOT EXISTS children TEXT,
    ADD COLUMN IF NOT EXISTS has_children BOOLEAN DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS del_flag CHAR(1) DEFAULT '0';

-- 20260519-陈伟华-兼容历史数据：为空时初始化默认值，避免旧数据参与查询时异常
UPDATE sys_menu
SET del_flag = COALESCE(del_flag, '0')
WHERE del_flag IS NULL;

UPDATE sys_menu
SET is_show = COALESCE(is_show, 1)
WHERE is_show IS NULL;

UPDATE sys_menu
SET has_children = COALESCE(has_children, FALSE)
WHERE has_children IS NULL;

-- 20260519-陈伟华-菜单管理查询性能索引
CREATE INDEX IF NOT EXISTS idx_sys_menu_type ON sys_menu(type);
CREATE INDEX IF NOT EXISTS idx_sys_menu_parent_id ON sys_menu(parent_id);
CREATE INDEX IF NOT EXISTS idx_sys_menu_is_show ON sys_menu(is_show);
CREATE INDEX IF NOT EXISTS idx_sys_menu_del_flag ON sys_menu(del_flag);

COMMENT ON COLUMN sys_menu.type IS '菜单类型ID（对应sys_menu_type.type_id）';
COMMENT ON COLUMN sys_menu.sort IS '排序字段（兼容j系统）';
COMMENT ON COLUMN sys_menu.route_name IS '路由名称';
COMMENT ON COLUMN sys_menu.href IS '对应链接';
COMMENT ON COLUMN sys_menu.target IS '打开方式';
COMMENT ON COLUMN sys_menu.top_menu_id IS '顶部菜单ID';
COMMENT ON COLUMN sys_menu.app_icon IS '应用图标';
COMMENT ON COLUMN sys_menu.is_folding IS '是否折叠（0否1是）';
COMMENT ON COLUMN sys_menu.folding_type IS '折叠方式';
COMMENT ON COLUMN sys_menu.menu_address IS '菜单位置';
COMMENT ON COLUMN sys_menu.menu_category IS '菜单分类';
COMMENT ON COLUMN sys_menu.is_show IS '是否显示（1显示0隐藏）';
COMMENT ON COLUMN sys_menu.use_user_ids IS '可见用户ID串';
COMMENT ON COLUMN sys_menu.use_office_ids IS '可见部门ID串';
COMMENT ON COLUMN sys_menu.use_role_ids IS '可见角色ID串';
COMMENT ON COLUMN sys_menu.children IS '子节点缓存（兼容字段）';
COMMENT ON COLUMN sys_menu.has_children IS '是否有子节点';
COMMENT ON COLUMN sys_menu.del_flag IS '删除标志（0正常1删除）';
