-- ============================================================================
-- V20261117_05 人事管理 · 考勤假期域权限点菜单（20261117-chenweihua）
--
-- 依据：b1-t1-brief.md；权限码真源 D:\dev\oa-web\src\views\hr\core\perms.ts HR_PERMS
--   hr:att:* 6 码（ATT_VIEW/ATT_EDIT/ATT_REQUEST/ATT_APPROVE/ATT_LOCK/ATT_BALANCE），
--   逐字一致，不臆造 CRUD 通配。
--
-- 约定（照 V20261117_02__hr_core_menu.sql）：
--   全部 menu_type='F'（纯权限点，parent_id=1，不新增侧边栏——人事路由由前端
--   customRoutes 声明，照 partner/B0 口径）；
--   幂等 WHERE NOT EXISTS by perms；事务包裹；
--   menu_id 12420~12425（开工实测活库：12400~12417 已被 B0 核心域占用，
--   12418~12440 空闲，取候选段 12420 起，留 12426+ 给考勤后续追加）；
--   sort 920 起（B0 已用 900~917）；超级管理员 role_id=1 同步绑定本批。
-- ============================================================================

BEGIN;

-- ----------------------------------------------------------------------------
-- hr:att:view / edit / request —— 查看、制度维护、单据发起（12420~12422）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12420, '人事-考勤-查看', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:att:view', '#', 1, NOW(), '人事考勤假期域权限点（HR_PERMS.ATT_VIEW，打卡/日汇总/月报/单据查看）', 920, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:att:view');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12421, '人事-考勤-编辑', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:att:edit', '#', 1, NOW(), '人事考勤假期域权限点（HR_PERMS.ATT_EDIT，班次/考勤组/假期类型/排班维护）', 921, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:att:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12422, '人事-考勤-发起', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:att:request', '#', 1, NOW(), '人事考勤假期域权限点（HR_PERMS.ATT_REQUEST，请假/出差/外出/加班/补卡单据发起）', 922, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:att:request');

-- ----------------------------------------------------------------------------
-- hr:att:approve / lock / balance —— 审批、月报锁定、余额管理（12423~12425）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12423, '人事-考勤-审批', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:att:approve', '#', 1, NOW(), '人事考勤假期域权限点（HR_PERMS.ATT_APPROVE，五类考勤单据统一审批）', 923, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:att:approve');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12424, '人事-考勤-月报锁定', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:att:lock', '#', 1, NOW(), '人事考勤假期域权限点（HR_PERMS.ATT_LOCK，月报锁定/解锁，锁定后作为薪酬输入禁改）', 924, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:att:lock');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12425, '人事-考勤-余额管理', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:att:balance', '#', 1, NOW(), '人事考勤假期域权限点（HR_PERMS.ATT_BALANCE，假期余额查看/调整与账本追溯）', 925, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:att:balance');

-- ----------------------------------------------------------------------------
-- 超级管理员 role_id=1 绑定本批（若已有则跳过）
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 12420 AND 12425
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

COMMIT;