-- ============================================================================
-- V20261117_02 人事管理 · 核心域权限点菜单（20261117-chenweihua）
--
-- 依据：b0-t2-brief.md；权限码真源 D:\dev\oa-web\src\views\hr\core\perms.ts HR_PERMS，
--   逐字一致，仅登记 hr:core:* 18 个（hr:att/pay/rec/perf/trn/por/analysis/payroll
--   属后续阶段域，不在 B0 核心域范围）。简报中 roster:query/add/edit/remove 及
--   onboarding:* 等 CRUD 通配在 HR_PERMS 不存在，按「逐字一致」纪律不臆造。
--
-- 约定（照 V20261115_11__partner_menu_dict.sql / V20261116_61__procurement_menu.sql）：
--   全部 menu_type='F'（纯权限点，parent_id=1，不新增侧边栏——人事路由由前端
--   customRoutes 声明，见 oa-web/src/router/routes/index.ts 'hr' 段，照 partner 口径）；
--   幂等 WHERE NOT EXISTS by perms；事务包裹；
--   menu_id 12400 起（实测活库低号段 max=12379：partner 12000~12379 已占，
--   12400~12499 空闲，留余量给人事后续阶段）；sort 900 起；
--   超级管理员 role_id=1 同步绑定本批。
-- ============================================================================

BEGIN;

-- ----------------------------------------------------------------------------
-- hr:core:roster:* / profile / org / headcount —— 花名册与组织编制（12400~12405）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12400, '人事-花名册-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:core:roster:list', '#', 1, NOW(), '人事核心域权限点（HR_PERMS.ROSTER_LIST）', 900, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:core:roster:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12401, '人事-花名册-导出', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:core:roster:export', '#', 1, NOW(), '人事核心域权限点（HR_PERMS.ROSTER_EXPORT）', 901, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:core:roster:export');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12402, '人事-花名册-导入', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:core:roster:import', '#', 1, NOW(), '人事核心域权限点（HR_PERMS.ROSTER_IMPORT）', 902, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:core:roster:import');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12403, '人事-档案-编辑', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:core:profile:edit', '#', 1, NOW(), '人事核心域权限点（HR_PERMS.PROFILE_EDIT）', 903, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:core:profile:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12404, '人事-组织-编辑', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:core:org:edit', '#', 1, NOW(), '人事核心域权限点（HR_PERMS.ORG_EDIT，部门/岗位/职级维护）', 904, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:core:org:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12405, '人事-编制-编辑', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:core:headcount:edit', '#', 1, NOW(), '人事核心域权限点（HR_PERMS.HEADCOUNT_EDIT）', 905, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:core:headcount:edit');

-- ----------------------------------------------------------------------------
-- hr:core:onboarding/regularization/transfer/offboarding —— 单据发起（12406~12410）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12406, '人事-入职-发起', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:core:onboarding:create', '#', 1, NOW(), '人事核心域权限点（HR_PERMS.ONBOARDING_CREATE）', 906, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:core:onboarding:create');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12407, '人事-入职-生效', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:core:onboarding:effect', '#', 1, NOW(), '人事核心域权限点（HR_PERMS.ONBOARDING_EFFECT，建档开户）', 907, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:core:onboarding:effect');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12408, '人事-转正-发起', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:core:regularization:create', '#', 1, NOW(), '人事核心域权限点（HR_PERMS.REGULAR_CREATE）', 908, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:core:regularization:create');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12409, '人事-异动-发起', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:core:transfer:create', '#', 1, NOW(), '人事核心域权限点（HR_PERMS.TRANSFER_CREATE）', 909, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:core:transfer:create');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12410, '人事-离职-发起', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:core:offboarding:create', '#', 1, NOW(), '人事核心域权限点（HR_PERMS.OFFBOARD_CREATE）', 910, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:core:offboarding:create');

-- ----------------------------------------------------------------------------
-- hr:core:contract/rp/certificate —— 合同奖惩证照（12411~12413）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12411, '人事-合同-编辑', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:core:contract:edit', '#', 1, NOW(), '人事核心域权限点（HR_PERMS.CONTRACT_EDIT，含续签/终止）', 911, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:core:contract:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12412, '人事-奖惩-编辑', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:core:rp:edit', '#', 1, NOW(), '人事核心域权限点（HR_PERMS.RP_EDIT）', 912, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:core:rp:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12413, '人事-证照-编辑', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:core:certificate:edit', '#', 1, NOW(), '人事核心域权限点（HR_PERMS.CERT_EDIT）', 913, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:core:certificate:edit');

-- ----------------------------------------------------------------------------
-- hr:core:talent/blacklist/changelog/approve —— 查看与审批（12414~12417）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12414, '人事-人才库-查看', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:core:talent:view', '#', 1, NOW(), '人事核心域权限点（HR_PERMS.TALENT_VIEW）', 914, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:core:talent:view');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12415, '人事-黑名单-查看', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:core:blacklist:view', '#', 1, NOW(), '人事核心域权限点（HR_PERMS.BLACKLIST_VIEW）', 915, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:core:blacklist:view');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12416, '人事-变更留痕-查看', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:core:changelog:view', '#', 1, NOW(), '人事核心域权限点（HR_PERMS.CHANGELOG_VIEW，只读）', 916, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:core:changelog:view');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12417, '人事-单据-审批', 1, '', NULL, '1', '0', 'F', '0', '0', 'hr:core:approve', '#', 1, NOW(), '人事核心域权限点（HR_PERMS.DOC_APPROVE，六类单据统一审批）', 917, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'hr:core:approve');

-- ----------------------------------------------------------------------------
-- 超级管理员 role_id=1 绑定本批（若已有则跳过）
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 12400 AND 12417
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

COMMIT;