-- ============================================================================
-- 监控页权限点补齐（V20261219_04）
-- 20261219-chenweihua：监控页为外部链接菜单（perms 为空），接口权限由 sys_menu F 节点承载。
-- 1) 新增 monitor:redis:list F 节点，挂到「Redis管理控制台」菜单下；按 perms 幂等。
-- 2) 角色 3（本部门及以下）授予 Redis/缓存/IM 监控只读权限：页面菜单 + F 节点一起授，按 (role_id, menu_id) 幂等。
-- 说明：monitor:cache:list(113)、monitor:im:stats(9601) 已存在，仅补角色授权；超管走 bypass 无需授权。
-- ============================================================================

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 2064511866651000834, 'Redis查询', 2064511866651000833, '#', NULL, '1', '0',
       'F', '0', '0',
       'monitor:redis:list', '#', 1, NOW(), 'Redis 监控页只读查询权限', 1, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'monitor:redis:list');

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 3, m.menu_id
FROM sys_menu m
WHERE m.menu_id IN (2064511866651000833, 2064511866651000834, 113, 9601)
  AND NOT EXISTS (
    SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 3 AND rm.menu_id = m.menu_id
  );