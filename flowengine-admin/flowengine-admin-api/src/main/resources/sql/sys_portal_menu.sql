-- =============================================
-- 门户模块菜单权限SQL
-- FlowEngine 门户仪表盘模块
-- 生成时间：2026-04-20
-- =============================================

-- 注意：menu_name 必须与 sys_menu 表中的菜单名称一致
-- 如果是新增顶级菜单，请使用独立的菜单ID

-- 方式一：如果已有门户菜单，直接在该菜单下添加按钮
-- 方式二：执行以下SQL创建菜单结构（需要根据实际情况调整parent_id）

-- =============================================
-- 方案：创建门户菜单及其子菜单
-- 请根据实际情况将 parent_id 替换为实际的上级菜单ID
-- =============================================

-- 假设 parent_id = 1 是系统管理菜单，实际使用时需要替换

-- 1. 创建门户管理一级菜单（如果不存在）
-- INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, create_by)
-- SELECT 2000, '门户管理', 1, 20, 'portal', NULL, 'M', '0', '0', '', 'i-carbon:home', 'system'
-- WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_name = '门户管理' AND parent_id = 1);

-- 2. 创建门户面板管理菜单
-- INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, create_by)
-- SELECT 2001, '门户面板', 2000, 1, 'panel', 'portal/panel/index', 'C', '0', '0', 'portal:panel:list', 'i-carbon:widget', 'system'
-- WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_name = '门户面板' AND parent_id = 2000);

-- 3. 创建门户布局管理菜单
-- INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, create_by)
-- SELECT 2002, '门户布局', 2000, 2, 'layout', 'portal/layout/index', 'C', '0', '0', 'portal:layout:list', 'i-carbon:layout', 'system'
-- WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_name = '门户布局' AND parent_id = 2000);

-- 4. 创建门户快捷方式菜单
-- INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, create_by)
-- SELECT 2003, '快捷方式', 2000, 3, 'shortcut', 'portal/shortcut/index', 'C', '0', '0', 'portal:shortcut:list', 'i-carbon:app', 'system'
-- WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_name = '快捷方式' AND parent_id = 2000);

-- =============================================
-- 方案二：直接使用SQL添加权限标识到现有菜单
-- =============================================

-- 为门户面板添加权限（需要在 sys_menu 表中先存在门户相关菜单）
-- UPDATE sys_menu SET perms = 'portal:panel:list' WHERE menu_name = '门户面板' AND perms IS NULL;
-- UPDATE sys_menu SET perms = 'portal:panel:query' WHERE menu_name = '门户面板详情' AND perms IS NULL;

-- =============================================
-- 方案三：创建按钮级别的权限
-- =============================================

-- 1. 面板管理按钮权限
-- INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, create_by)
-- SELECT 2001001, '查询面板', 2001, 1, '', NULL, 'F', '0', '0', 'portal:panel:query', '#', 'system'
-- WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'portal:panel:query');

-- INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, create_by)
-- SELECT 2001002, '新增面板', 2001, 2, '', NULL, 'F', '0', '0', 'portal:panel:add', '#', 'system'
-- WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'portal:panel:add');

-- INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, create_by)
-- SELECT 2001003, '修改面板', 2001, 3, '', NULL, 'F', '0', '0', 'portal:panel:edit', '#', 'system'
-- WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'portal:panel:edit');

-- INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, create_by)
-- SELECT 2001004, '删除面板', 2001, 4, '', NULL, 'F', '0', '0', 'portal:panel:remove', '#', 'system'
-- WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'portal:panel:remove');

-- 2. 布局管理按钮权限
-- INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, create_by)
-- SELECT 2002001, '查询布局', 2002, 1, '', NULL, 'F', '0', '0', 'portal:layout:query', '#', 'system'
-- WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'portal:layout:query');

-- INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, create_by)
-- SELECT 2002002, '新增布局', 2002, 2, '', NULL, 'F', '0', '0', 'portal:layout:add', '#', 'system'
-- WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'portal:layout:add');

-- INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, create_by)
-- SELECT 2002003, '修改布局', 2002, 3, '', NULL, 'F', '0', '0', 'portal:layout:edit', '#', 'system'
-- WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'portal:layout:edit');

-- INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, create_by)
-- SELECT 2002004, '删除布局', 2002, 4, '', NULL, 'F', '0', '0', 'portal:layout:remove', '#', 'system'
-- WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'portal:layout:remove');

-- 3. 快捷方式按钮权限
-- INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, create_by)
-- SELECT 2003001, '查询快捷方式', 2003, 1, '', NULL, 'F', '0', '0', 'portal:shortcut:query', '#', 'system'
-- WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'portal:shortcut:query');

-- INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, create_by)
-- SELECT 2003002, '新增快捷方式', 2003, 2, '', NULL, 'F', '0', '0', 'portal:shortcut:add', '#', 'system'
-- WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'portal:shortcut:add');

-- INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, create_by)
-- SELECT 2003003, '修改快捷方式', 2003, 3, '', NULL, 'F', '0', '0', 'portal:shortcut:edit', '#', 'system'
-- WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'portal:shortcut:edit');

-- INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, visible, status, perms, icon, create_by)
-- SELECT 2003004, '删除快捷方式', 2003, 4, '', NULL, 'F', '0', '0', 'portal:shortcut:remove', '#', 'system'
-- WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'portal:shortcut:remove');

-- =============================================
-- 方案四：角色权限绑定（为管理员角色添加所有权限）
-- =============================================

-- INSERT INTO sys_role_menu (role_id, menu_id)
-- SELECT 1, menu_id FROM sys_menu WHERE perms LIKE 'portal:%';

-- =============================================
-- 方案五：为所有用户角色添加基础查看权限
-- =============================================

-- INSERT INTO sys_role_menu (role_id, menu_id)
-- SELECT 2, menu_id FROM sys_menu WHERE perms IN ('portal:panel:list', 'portal:layout:list', 'portal:shortcut:list')
-- AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 2 AND menu_id = sys_menu.menu_id);
