-- =====================================================================
-- 20261017-chenweihua：补齐考勤管理端权限串（attendance:admin:*）
--
-- 背景（后端安全审计 N-49 / P0）：
--   /attendance/** 原先在 security.excludes 里整段放行，导致
--   /attendance/admin/** 的考勤地点、考勤组、考勤规则的增删改
--   **完全匿名**可写 —— 未登录即可创建任意 GPS 打卡点、清空考勤规则。
--
--   关键机制提醒：命中 excludePathPatterns 的请求整条 SaInterceptor 不执行，
--   所以仅给 AttendanceAdminController 补 @SaCheckPermission 是无效的，
--   必须同时删掉那条排除规则（已在 application.yml 完成）。
--
-- 本脚本做什么：
--   AttendanceAdminController 的 9 个写端点已补 attendance:admin:add|edit|remove，
--   但 sys_menu 表里并不存在这三个权限串（实测该表只有 okr:/system:/workflow:/
--   database:/form:/avue:/task:/tool:/monitor:/demo: 等前缀，无 attendance: 前缀）。
--   Sa-Token 的 @SaCheckPermission 是拿注解值去比对用户权限集合，
--   权限串不存在 ⇒ 集合里永远没有 ⇒ 除 superadmin（持 *:*:* 通配）外一律 403。
--   本脚本把权限串播种进 sys_menu，并授权给角色，使功能真正可用。
--
-- 幂等：全部使用 WHERE NOT EXISTS / ON CONFLICT，重复执行安全。
-- =====================================================================

BEGIN;

-- ---------------------------------------------------------------
-- 一、权限串播种（menu_type = 'F' 按钮型，parent_id = 0 表示挂在根下，
--     不出现在菜单树上，只承担权限判定，与 system:role:* 的用法一致）
--
-- 20261017-chenweihua-审计修正：menu_id 原用 9810/9811/9812，与已入库的
-- db/migration/20261017_oa_c_permissions.sql（oa:product:categoryList /
-- categoryRemove / edit，正好占用这三个 id）冲突。守卫只按 perms 去重，
-- 目标库若跑过那份种子，守卫成立、INSERT 仍会撞主键 → 配合 Flyway
-- validate-on-migrate 导致启动失败。改用 9900 段并在守卫里同时判 menu_id。
-- ---------------------------------------------------------------

-- 9900 考勤管理新增
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 9900, '考勤管理新增', 0, '', 'F', '0', '0', 'attendance:admin:add', 1, '考勤地点/组/规则新增', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'attendance:admin:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 9900);

-- 9901 考勤管理修改
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 9901, '考勤管理修改', 0, '', 'F', '0', '0', 'attendance:admin:edit', 2, '考勤地点/组/规则修改', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'attendance:admin:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 9901);

-- 9902 考勤管理删除
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 9902, '考勤管理删除', 0, '', 'F', '0', '0', 'attendance:admin:remove', 3, '考勤地点/组/规则删除', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'attendance:admin:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 9902);

-- ---------------------------------------------------------------
-- 二、授权
--   授予 role_id=3：这是本环境中除 superadmin 外唯一持有 system:* 权限
--   （实测持有 87 条权限、覆盖 system/monitor/demo）的管理型角色，
--   与既有 system:role:* / system:dept:* 的授权对象保持一致。
--   超级管理员（role_id=1，role_key=superadmin）无需在此授权 ——
--   SysPermissionServiceImpl 对其直接授予 *:*:* 通配。
--
--   ⚠️ 其余环境若使用不同的管理角色，请按同样方式追加 INSERT，
--      不要把本段的 role_id 写死当成全局约定。
-- ---------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
         CROSS JOIN sys_menu m
WHERE r.role_id = 3
  AND m.perms IN ('attendance:admin:add', 'attendance:admin:edit', 'attendance:admin:remove')
  AND NOT EXISTS (
    SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id
  );

COMMIT;
