-- 20260912：IM 运维权限种子（适配本库 sys_menu 实表：无 order_num，create_by 为 bigint）
-- 父菜单：系统监控 parent_id=2；按钮权限挂在「在线用户」109 下（同 monitor 功能权限风格）

BEGIN;

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9601, 'IM推送统计', 109, '', NULL, '1', '0',
       'F', '0', '0', 'monitor:im:stats', '#', 1, NOW(),
       'IM 集群推送/背压统计', 80, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'monitor:im:stats');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9602, 'IM动态配置', 109, '', NULL, '1', '0',
       'F', '0', '0', 'monitor:im:config', '#', 1, NOW(),
       'IM 动态配置调参', 81, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'monitor:im:config');

-- 超级管理员 role_id=1 绑定（若已有则跳过）
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, 9601
WHERE EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 9601)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 1 AND menu_id = 9601);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, 9602
WHERE EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 9602)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 1 AND menu_id = 9602);

COMMIT;
