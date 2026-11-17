-- ============================================================================
-- V20261117_12 人事管理 · 招聘绩效培训域权限点菜单（20261117-chenweihua）
--
-- 依据：b3-t1-brief.md；权限码真源 D:\dev\oa-web\src\views\hr\core\perms.ts HR_PERMS
--   hr:rec:* 3 码（REC_VIEW='hr:rec:view' / REC_EDIT='hr:rec:edit' / REC_APPROVE='hr:rec:approve'）
--   + hr:perf:* 3 码（PERF_VIEW='hr:perf:view' / PERF_EDIT='hr:perf:edit' / PERF_CALIBRATE='hr:perf:calibrate'）
--   + hr:trn:* 2 码（TRN_VIEW='hr:trn:view' / TRN_EDIT='hr:trn:edit'），
--   8 码逐字一致，不臆造 CRUD 通配。
--
-- 约定（照 V20261117_09__hr_payroll_menu.sql）：
--   全部 menu_type='F'（纯权限点，parent_id=1，不新增侧边栏——人事路由由前端
--   customRoutes 声明，照 partner/B0 口径）；
--   幂等 WHERE NOT EXISTS by perms；事务包裹；
--   menu_id 12440~12447（开工 psql 实测活库：12430~12435 已被 B2 占用，
--   12436~12459 全空闲，取简报候选段 12440 起，12448+ 留给本域后续追加）；
--   sort 940 起（B0 已用 900~917，B1 已用 920~925，B2 已用 930~935，实测 max=935）；
--   超级管理员 role_id=1 同步绑定本批。
--
-- 角色口径（perms.ts 注释，绑定关系由角色管理维护，本脚本只登记权限点+超管）：
--   employee 不进任何 REC 码（候选人隐私/Offer 薪资），仅 PERF_VIEW/TRN_VIEW 自助
--   （页面/接口侧再强制 userId 本人）；deptManager REC_VIEW/TRN_VIEW 只读 +
--   PERF_EDIT 限本部门上级评；REC_APPROVE/PERF_CALIBRATE/TRN_EDIT 仅 hrAdmin。
-- ============================================================================

BEGIN;

-- ----------------------------------------------------------------------------
-- hr:rec:view / edit / approve —— 招聘查看、维护、审批（12440~12442）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12440, '人事-招聘-查看', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:rec:view', '#', 1, NOW(), '人事招聘绩效培训域权限点（HR_PERMS.REC_VIEW，需求/职位/候选人/面试/Offer 查看；employee 不持有，deptManager 只读本部门）', 940, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:rec:view');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12441, '人事-招聘-编辑', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:rec:edit', '#', 1, NOW(), '人事招聘绩效培训域权限点（HR_PERMS.REC_EDIT，需求/职位/候选人/面试/Offer 维护，仅 hrAdmin）', 941, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:rec:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12442, '人事-招聘-审批', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:rec:approve', '#', 1, NOW(), '人事招聘绩效培训域权限点（HR_PERMS.REC_APPROVE，需求超编特批/Offer 审批，仅 hrAdmin；审批预留对接 Flowable）', 942, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:rec:approve');

-- ----------------------------------------------------------------------------
-- hr:perf:view / edit / calibrate —— 绩效查看、上级评、校准（12443~12445）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12443, '人事-绩效-查看', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:perf:view', '#', 1, NOW(), '人事招聘绩效培训域权限点（HR_PERMS.PERF_VIEW，指标/方案/任务/校准/确认查看；employee 本人自助，接口侧强制 userId 本人）', 943, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:perf:view');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12444, '人事-绩效-编辑', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:perf:edit', '#', 1, NOW(), '人事招聘绩效培训域权限点（HR_PERMS.PERF_EDIT，指标/方案维护仅 hrAdmin；deptManager 限本部门上级评 managerScore，页面侧强制部门过滤）', 944, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:perf:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12445, '人事-绩效-校准', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:perf:calibrate', '#', 1, NOW(), '人事招聘绩效培训域权限点（HR_PERMS.PERF_CALIBRATE，等级校准/强制分布校验，仅 hrAdmin）', 945, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:perf:calibrate');

-- ----------------------------------------------------------------------------
-- hr:trn:view / edit —— 培训查看、维护（12446~12447）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12446, '人事-培训-查看', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:trn:view', '#', 1, NOW(), '人事招聘绩效培训域权限点（HR_PERMS.TRN_VIEW，课程/计划/报名/档案查看；employee 本人查看+报名是页面动作不放开 EDIT）', 946, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:trn:view');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12447, '人事-培训-编辑', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:trn:edit', '#', 1, NOW(), '人事招聘绩效培训域权限点（HR_PERMS.TRN_EDIT，课程/培训计划维护，仅 hrAdmin）', 947, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:trn:edit');

-- ----------------------------------------------------------------------------
-- 超级管理员 role_id=1 绑定本批（若已有则跳过）
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 12440 AND 12447
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

COMMIT;