-- ============================================================================
-- V20261117_09 人事管理 · 薪酬福利域权限点菜单（20261117-chenweihua）
--
-- 依据：b2-t1-brief.md；权限码真源 D:\dev\oa-web\src\views\hr\core\perms.ts HR_PERMS
--   hr:pay:* 5 码（PAY_VIEW/PAY_EDIT/PAY_RUN/PAY_PAYSLIP/PAY_EXPORT）
--   + SALARY_VIEW='hr:payroll:salary:view'（B0 裁决遗留，本次登记），
--   6 码逐字一致，不臆造 CRUD 通配。
--
-- 约定（照 V20261117_05__hr_attendance_menu.sql）：
--   全部 menu_type='F'（纯权限点，parent_id=1，不新增侧边栏——人事路由由前端
--   customRoutes 声明，照 partner/B0 口径）；
--   幂等 WHERE NOT EXISTS by perms；事务包裹；
--   menu_id 12430~12435（开工实测活库：12400~12425 已被 B0/B1 占用，
--   12426~12445 空闲，取候选段 12430 起，留 12436+ 给薪酬后续追加）；
--   sort 930 起（B0 已用 900~917，B1 已用 920~925）；超级管理员 role_id=1 同步绑定本批。
--
-- 薪资隔离口径（perms.ts 注释）：定薪金额字段级权限仅 hr:payroll:salary:view 可见；
--   employee 仅 PAY_PAYSLIP（本人工资条，页面/接口侧再强制 userId 本人）。
-- ============================================================================

BEGIN;

-- ----------------------------------------------------------------------------
-- hr:pay:view / edit / run —— 查看、制度维护、核算（12430~12432）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12430, '人事-薪酬-查看', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:pay:view', '#', 1, NOW(), '人事薪酬福利域权限点（HR_PERMS.PAY_VIEW，核算单/明细/社保/扣除查看）', 930, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:pay:view');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12431, '人事-薪酬-编辑', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:pay:edit', '#', 1, NOW(), '人事薪酬福利域权限点（HR_PERMS.PAY_EDIT，薪资结构/定薪档案/社保方案/参保/专项扣除维护）', 931, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:pay:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12432, '人事-薪酬-核算', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:pay:run', '#', 1, NOW(), '人事薪酬福利域权限点（HR_PERMS.PAY_RUN，核算单创建/一键核算/重算/审批/归档/发放）', 932, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:pay:run');

-- ----------------------------------------------------------------------------
-- hr:pay:payslip / export + hr:payroll:salary:view —— 工资条、银行导出、定薪可见（12433~12435）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12433, '人事-薪酬-工资条', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:pay:payslip', '#', 1, NOW(), '人事薪酬福利域权限点（HR_PERMS.PAY_PAYSLIP，本人工资条查看/签收，接口侧强制 userId 本人；HR 侧签收率统计）', 933, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:pay:payslip');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12434, '人事-薪酬-银行导出', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:pay:export', '#', 1, NOW(), '人事薪酬福利域权限点（HR_PERMS.PAY_EXPORT，银行代发文件导出/专项扣除申报导出，导出留痕）', 934, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:pay:export');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12435, '人事-薪酬-定薪可见', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:payroll:salary:view', '#', 1, NOW(), '人事薪酬福利域权限点（HR_PERMS.SALARY_VIEW，B0 裁决遗留本次登记；定薪金额字段级权限，仅此码可见薪资金额）', 935, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:payroll:salary:view');

-- ----------------------------------------------------------------------------
-- 超级管理员 role_id=1 绑定本批（若已有则跳过）
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 12430 AND 12435
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

COMMIT;