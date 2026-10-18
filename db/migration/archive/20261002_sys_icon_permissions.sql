-- 20261002-chenweihua：图标管理（SysIconController /fe/business/icon）权限码种子
-- 背景：controller 使用 system:icon:list/query/add/edit/remove 五个权限码，
--       但 sys_menu 从未登记，非超管角色无法被分配该功能权限。
-- 约定：与 20260912_im_monitor_permissions.sql 同风格——幂等（WHERE NOT EXISTS）、
--       事务包裹；全部 menu_type='F'（纯权限点，不新增侧边栏菜单、不改现有界面）；
--       menu_id 取 9611-9615（9xxx 区间现仅 9000/9601/9602 被占用）；
--       超级管理员 role_id=1 同步绑定。

BEGIN;

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9611, '图标查询', 1, '', NULL, '1', '0',
       'F', '0', '0', 'system:icon:list', '#', 1, NOW(),
       '图标列表/分类查询', 91, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'system:icon:list');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9612, '图标详情', 1, '', NULL, '1', '0',
       'F', '0', '0', 'system:icon:query', '#', 1, NOW(),
       '图标单条查询', 92, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'system:icon:query');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9613, '图标新增', 1, '', NULL, '1', '0',
       'F', '0', '0', 'system:icon:add', '#', 1, NOW(),
       '图标上传/新增', 93, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'system:icon:add');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9614, '图标修改', 1, '', NULL, '1', '0',
       'F', '0', '0', 'system:icon:edit', '#', 1, NOW(),
       '图标信息修改', 94, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'system:icon:edit');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9615, '图标删除', 1, '', NULL, '1', '0',
       'F', '0', '0', 'system:icon:remove', '#', 1, NOW(),
       '图标删除', 95, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'system:icon:remove');

-- 超级管理员 role_id=1 绑定（若已有则跳过）
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 9611 AND 9615
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

COMMIT;
