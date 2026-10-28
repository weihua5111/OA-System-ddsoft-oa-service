-- =============================================================================
-- 20261025-chenweihua-补偿：补插 3 个因 menu_id 冲突被跳过的 oa:* 权限点。
--
-- 背景（20261025，Flyway 机制修复 + 91 个历史迁移重放时实测）：
--   V20261020_35__oa_c_permissions.sql 声明了 235 个 oa:* 权限点，
--   全部采用「perms 判重 AND menu_id 判重」双守卫。
--   其中 3 个的 menu_id 与已生效的 V20261017_01__attendance_admin_permissions.sql
--   撞号（考勤模块占了 9810/9811/9812），守卫按设计跳过 ⇒ 这 3 个权限点
--   在 sys_menu 里缺失，而代码侧已加好 @SaCheckPermission 注解。
--   后果（正是《按钮权限开发规范》§1 说的那类欠账）：
--   给角色授权时授权树渲染不出这三个按钮，按钮不受控。
--
-- 被跳过的三个（连 PostgreSQL 18.6 实测，命中数 232/235）：
--   oa:product:categoryList   原 menu_id=9810 → 已被 attendance:admin:add    占用
--   oa:product:categoryRemove 原 menu_id=9811 → 已被 attendance:admin:edit   占用
--   oa:product:edit            原 menu_id=9812 → 已被 attendance:admin:remove 占用
--
-- 修法：平移到空闲段 9997/9998/9999（实测 9997 起连续空闲至 10060），
--   保持与原脚本一致的字段与排序，幂等守卫照旧（perms + menu_id 双判重）。
--   绑定 role_id=1（超管），与 V20261020_35 的绑定范围一致。
--
-- 【为什么不再改原脚本】原脚本已被 Flyway 记录执行，修改它会导致
--   checksum 失配，validate 直接失败。补偿必须用新版本号的增量脚本。
-- =============================================================================

BEGIN;

-- ① oa:product:categoryList
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9997, 'product categoryList', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:product:categoryList', '#', 1, NOW(),
       'CommunityOaProductController.java /category/list', 110, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:product:categoryList')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 9997);

-- ② oa:product:categoryRemove
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9998, 'product categoryRemove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:product:categoryRemove', '#', 1, NOW(),
       'CommunityOaProductController.java /category/delete/{id}', 111, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:product:categoryRemove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 9998);

-- ③ oa:product:edit
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9999, 'product edit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:product:edit', '#', 1, NOW(),
       'CommunityOaProductController.java /update/{id}', 112, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:product:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 9999);

-- 超级管理员（role_id=1）绑定，与 V20261020_35 的绑定口径保持一致
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id IN (9997, 9998, 9999)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

COMMIT;
