-- DCIM 动环采集网关权限（南向适配器查询 + 北向测点上报）
-- 幂等：WHERE NOT EXISTS 避免重复插入；超管按 perms 前缀补绑。
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12780, '资产-DCIM-动环网关-适配器查询', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:gateway:list', '#', 1, NOW(), 'DCIM 动环网关：asset:dcim:gateway:list', 1151, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:gateway:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12781, '资产-DCIM-动环网关-测点上报', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:gateway:report', '#', 1, NOW(), 'DCIM 动环网关：asset:dcim:gateway:report', 1152, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:gateway:report');

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, menu_id FROM sys_menu
WHERE perms LIKE 'asset:dcim:gateway:%'
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                  WHERE rm.role_id = 1 AND rm.menu_id = sys_menu.menu_id);
