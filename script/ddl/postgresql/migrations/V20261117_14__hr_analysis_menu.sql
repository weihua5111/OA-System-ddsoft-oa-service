-- ============================================================================
-- V20261117_14 人事管理 · 门户分析域权限点菜单（20261117-chenweihua）
--
-- 依据：b4-t1-brief.md；权限码真源 D:\dev\oa-web\src\views\hr\core\perms.ts HR_PERMS
--   hr:por:view（POR_VIEW，自助门户 7 页查看，employee/deptManager/hrAdmin 均持）
--   + hr:analysis:view（ANALYSIS_VIEW，驾驶舱/报表查看，仅 hrAdmin/deptManager），
--   2 码逐字一致，不臆造 CRUD 通配。开工 psql 实测活库两码均不存在（空集）。
--
-- 约定（照 V20261117_12__hr_talent_menu.sql）：
--   全部 menu_type='F'（纯权限点，parent_id=1，不新增侧边栏——人事路由由前端
--   customRoutes 声明，照 partner/B0 口径）；
--   幂等 WHERE NOT EXISTS by perms；事务包裹；
--   menu_id 12448~12449（开工 psql 实测活库：12400~12600 段 max=12447，
--   12448~12470 全空闲，取 12448 起，12450+ 留给本域后续追加）；
--   sort 948 起（B0 已用 900~917，B1 已用 920~925，B2 已用 930~935，
--   B3 已用 940~947，实测 hr:% max=947）；
--   超级管理员 role_id=1 同步绑定本批。
--
-- 号段说明：flyway history 已应用至 20261118.01（他人 fe_app 迁移），本脚本
--   20261117.14 属 out-of-order 补跑——application.yml flyway.out-of-order=true
--   （20261018 归档迁移先例已开启），启动时按序补应用，幂等重放安全。
--
-- 角色口径（perms.ts 注释，绑定关系由角色管理维护，本脚本只登记权限点+超管）：
--   employee 持 POR_VIEW（自助页接口侧再强制 userId 本人），不持 ANALYSIS_VIEW；
--   deptManager 持 POR_VIEW + ANALYSIS_VIEW（驾驶舱/报表本部门子树口径由服务端过滤）；
--   hrAdmin 全持。
-- ============================================================================

BEGIN;

-- ----------------------------------------------------------------------------
-- hr:por:view / hr:analysis:view —— 自助门户查看、驾驶舱报表查看（12448~12449）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12448, '人事-自助门户-查看', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:por:view', '#', 1, NOW(), '人事门户分析域权限点（HR_PERMS.POR_VIEW，自助门户 7 页查看；employee/deptManager/hrAdmin 均持，页面/接口侧再强制 userId 本人）', 948, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:por:view');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12449, '人事-分析-查看', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:analysis:view', '#', 1, NOW(), '人事门户分析域权限点（HR_PERMS.ANALYSIS_VIEW，驾驶舱/六报表查看与导出；仅 hrAdmin/deptManager，deptManager 本部门子树口径由服务端过滤）', 949, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:analysis:view');

-- ----------------------------------------------------------------------------
-- 超级管理员 role_id=1 绑定本批（若已有则跳过）
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 12448 AND 12449
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

COMMIT;
