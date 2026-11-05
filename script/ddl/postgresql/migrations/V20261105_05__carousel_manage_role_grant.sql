-- ============================================================================
-- 轮播管理权限点补授（修复 /portal/portal/carousel 保存时 403 carousel:manage）
--
-- 原因：V20261020_38 第 4.1 段以 anchor.path LIKE '/carousel%' 反查业务角色，
--   但 sys_menu.path 存的是不带前导斜杠的相对路径（如 'user'），且门户轮播页
--   /portal/portal/carousel 是前端静态路由、在 sys_menu 里没有对应记录，
--   锚点永远匹配不到，carousel:manage 实际只授给了 role_id=1（超管）。
--   非超管进入页面后，所有写操作都被 SaCheckPermission 挡成 403。
--
-- 处理：给存量启用角色补授该权限点；新建角色默认仍无此权限，
--   可在「角色管理」里按需要收回或补授，保持权限可按角色收口。
-- 幂等：按 (role_id, menu_id) 判重，可随 Flyway 重复执行。
-- 前提：权限点由 V20261020_38 登记（menu_id 9980，perms='carousel:manage'）。
-- ============================================================================

BEGIN;

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
CROSS JOIN sys_menu m
WHERE m.perms = 'carousel:manage'
  AND r.status = '0'
  AND r.del_flag = '0'
  AND NOT EXISTS (
    SELECT 1 FROM sys_role_menu x
    WHERE x.role_id = r.role_id AND x.menu_id = m.menu_id
  );

COMMIT;

-- 核对：期望每个启用角色都有一行 carousel:manage
-- SELECT r.role_id, r.role_key, m.perms
--   FROM sys_role_menu rm
--   JOIN sys_role r ON r.role_id = rm.role_id
--   JOIN sys_menu m ON m.menu_id = rm.menu_id
--  WHERE m.perms = 'carousel:manage'
--  ORDER BY r.role_id;
