-- ============================================================================
-- V20261115_11 伙伴关系管理 · 权限点与字典种子（20261115-chenweihua）
--
-- 依据文档：D:\dev\oa-web\docs\partner-backend-contract\ v1.1
--   权限点命名沿用 crm 惯例 partner:{resource}:{action}（kebab-case 资源段）；
--   字典 19 组来自 01 卷 §1.5，其中 sensitive_change_status / review_plan_status
--   以前端类型为准（附录 A 直接引用前端类型，§1.5 表与前端不一致处回填修正）。
--
-- 约定（与 V20261026_02__crm_permissions.sql 同风格）：
--   幂等（WHERE NOT EXISTS 判重）、事务包裹；
--   全部 menu_type='F'（纯权限点，不新增侧边栏菜单——侧边栏由前端 customRoutes 声明）；
--   menu_id 12000 起续排（实测 12000~12999 空闲；crm 10000~10167、collab 11000+）；
--   超级管理员 role_id=1 同步绑定。
--
-- 字典表实测结构（活库 information_schema）：
--   sys_dict_type / sys_dict_data 主键无 identity 无默认值 ⇒ 手工赋号：
--   dict_id 100~118（实测 max=12）、dict_code 1000~1080（实测 max=29）；
--   两表均无 status 列，create_by 是 bigint（用 1=admin），tenant_id 默认 '000000'。
-- ============================================================================

BEGIN;

-- ----------------------------------------------------------------------------
-- partner:info:* —— 伙伴主档（menu_id 12000 起，含状态流转/合并/调级专用动作）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12000, '伙伴主档查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:info:list', '#', 1, NOW(), '伙伴主档 查询', 500, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:info:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12001, '伙伴主档详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:info:query', '#', 1, NOW(), '伙伴主档 详情', 501, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:info:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12002, '伙伴主档新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:info:add', '#', 1, NOW(), '伙伴主档 新增', 502, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:info:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12003, '伙伴主档修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:info:edit', '#', 1, NOW(), '伙伴主档 修改', 503, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:info:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12004, '伙伴主档删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:info:remove', '#', 1, NOW(), '伙伴主档 删除', 504, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:info:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12005, '伙伴状态流转', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:info:status', '#', 1, NOW(), '伙伴主档 状态流转（必带原因，写变更流水）', 505, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:info:status');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12006, '伙伴档案合并', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:info:merge', '#', 1, NOW(), '伙伴主档 档案合并', 506, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:info:merge');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12007, '伙伴角色调级', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:info:grade', '#', 1, NOW(), '伙伴主档 按角色调整等级（写等级流水）', 507, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:info:grade');

-- ----------------------------------------------------------------------------
-- partner:contact:* —— 联系人（menu_id 12008 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12008, '联系人查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:contact:list', '#', 1, NOW(), '伙伴联系人 查询', 508, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:contact:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12009, '联系人详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:contact:query', '#', 1, NOW(), '伙伴联系人 详情', 509, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:contact:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12010, '联系人新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:contact:add', '#', 1, NOW(), '伙伴联系人 新增', 510, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:contact:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12011, '联系人修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:contact:edit', '#', 1, NOW(), '伙伴联系人 修改', 511, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:contact:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12012, '联系人删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:contact:remove', '#', 1, NOW(), '伙伴联系人 删除', 512, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:contact:remove');

-- ----------------------------------------------------------------------------
-- partner:qualification:* —— 资质证照（menu_id 12013 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12013, '资质查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:qualification:list', '#', 1, NOW(), '伙伴资质 查询', 513, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:qualification:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12014, '资质详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:qualification:query', '#', 1, NOW(), '伙伴资质 详情', 514, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:qualification:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12015, '资质新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:qualification:add', '#', 1, NOW(), '伙伴资质 新增', 515, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:qualification:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12016, '资质修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:qualification:edit', '#', 1, NOW(), '伙伴资质 修改', 516, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:qualification:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12017, '资质删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:qualification:remove', '#', 1, NOW(), '伙伴资质 删除', 517, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:qualification:remove');

-- ----------------------------------------------------------------------------
-- partner:admission:* —— 准入申请（menu_id 12018 起，含审核动作）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12018, '准入查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:admission:list', '#', 1, NOW(), '伙伴准入 查询', 518, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:admission:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12019, '准入详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:admission:query', '#', 1, NOW(), '伙伴准入 详情', 519, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:admission:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12020, '准入新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:admission:add', '#', 1, NOW(), '伙伴准入 新增', 520, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:admission:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12021, '准入修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:admission:edit', '#', 1, NOW(), '伙伴准入 修改', 521, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:admission:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12022, '准入删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:admission:remove', '#', 1, NOW(), '伙伴准入 删除', 522, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:admission:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12023, '准入审核', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:admission:review', '#', 1, NOW(), '伙伴准入 审核（通过/驳回，X4 门禁）', 523, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:admission:review');

-- ----------------------------------------------------------------------------
-- partner:blacklist:* —— 黑名单（menu_id 12024 起，含解禁动作）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12024, '黑名单查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:blacklist:list', '#', 1, NOW(), '伙伴黑名单 查询', 524, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:blacklist:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12025, '黑名单详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:blacklist:query', '#', 1, NOW(), '伙伴黑名单 详情', 525, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:blacklist:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12026, '黑名单列入', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:blacklist:add', '#', 1, NOW(), '伙伴黑名单 列入', 526, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:blacklist:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12027, '黑名单修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:blacklist:edit', '#', 1, NOW(), '伙伴黑名单 修改', 527, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:blacklist:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12028, '黑名单删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:blacklist:remove', '#', 1, NOW(), '伙伴黑名单 删除', 528, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:blacklist:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12029, '黑名单解禁', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:blacklist:release', '#', 1, NOW(), '伙伴黑名单 解禁（主档回 frozen）', 529, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:blacklist:release');

-- ----------------------------------------------------------------------------
-- partner:invitation:* —— 邀请（menu_id 12030 起，remove=取消邀请）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12030, '邀请查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:invitation:list', '#', 1, NOW(), '伙伴邀请 查询', 530, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:invitation:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12031, '邀请详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:invitation:query', '#', 1, NOW(), '伙伴邀请 详情', 531, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:invitation:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12032, '邀请新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:invitation:add', '#', 1, NOW(), '伙伴邀请 生成邀请', 532, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:invitation:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12033, '邀请修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:invitation:edit', '#', 1, NOW(), '伙伴邀请 修改', 533, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:invitation:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12034, '邀请取消', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:invitation:remove', '#', 1, NOW(), '伙伴邀请 取消（仅 pending）', 534, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:invitation:remove');

-- ----------------------------------------------------------------------------
-- partner:follow:* —— 跟进记录（menu_id 12035 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12035, '跟进查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:follow:list', '#', 1, NOW(), '伙伴跟进 查询', 535, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:follow:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12036, '跟进详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:follow:query', '#', 1, NOW(), '伙伴跟进 详情', 536, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:follow:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12037, '跟进新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:follow:add', '#', 1, NOW(), '伙伴跟进 新增', 537, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:follow:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12038, '跟进修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:follow:edit', '#', 1, NOW(), '伙伴跟进 修改', 538, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:follow:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12039, '跟进删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:follow:remove', '#', 1, NOW(), '伙伴跟进 删除', 539, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:follow:remove');

-- ----------------------------------------------------------------------------
-- partner:changelog:* —— 变更流水（menu_id 12040 起；只写不改，无写权限点）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12040, '变更流水查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:changelog:list', '#', 1, NOW(), '伙伴变更流水 查询（只读）', 540, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:changelog:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12041, '变更流水详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:changelog:query', '#', 1, NOW(), '伙伴变更流水 详情（只读）', 541, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:changelog:query');

-- ----------------------------------------------------------------------------
-- partner:contract-rel:* —— 合同/客户关联（menu_id 12042 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12042, '合同关联查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:contract-rel:list', '#', 1, NOW(), '伙伴合同关联 查询', 542, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:contract-rel:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12043, '合同关联详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:contract-rel:query', '#', 1, NOW(), '伙伴合同关联 详情', 543, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:contract-rel:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12044, '合同关联新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:contract-rel:add', '#', 1, NOW(), '伙伴合同关联 新增', 544, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:contract-rel:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12045, '合同关联修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:contract-rel:edit', '#', 1, NOW(), '伙伴合同关联 修改', 545, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:contract-rel:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12046, '合同关联删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:contract-rel:remove', '#', 1, NOW(), '伙伴合同关联 删除', 546, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:contract-rel:remove');

-- ----------------------------------------------------------------------------
-- partner:relation:* —— 伙伴间关系（menu_id 12047 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12047, '伙伴关系查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:relation:list', '#', 1, NOW(), '伙伴间关系 查询', 547, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:relation:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12048, '伙伴关系详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:relation:query', '#', 1, NOW(), '伙伴间关系 详情', 548, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:relation:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12049, '伙伴关系新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:relation:add', '#', 1, NOW(), '伙伴间关系 新增', 549, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:relation:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12050, '伙伴关系修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:relation:edit', '#', 1, NOW(), '伙伴间关系 修改', 550, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:relation:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12051, '伙伴关系删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:relation:remove', '#', 1, NOW(), '伙伴间关系 删除', 551, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:relation:remove');

-- ----------------------------------------------------------------------------
-- partner:category:* —— 分类树（menu_id 12052 起，company 档）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12052, '分类查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:category:list', '#', 1, NOW(), '伙伴分类 查询', 552, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:category:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12053, '分类详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:category:query', '#', 1, NOW(), '伙伴分类 详情', 553, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:category:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12054, '分类新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:category:add', '#', 1, NOW(), '伙伴分类 新增', 554, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:category:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12055, '分类修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:category:edit', '#', 1, NOW(), '伙伴分类 修改', 555, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:category:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12056, '分类删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:category:remove', '#', 1, NOW(), '伙伴分类 删除', 556, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:category:remove');

-- ----------------------------------------------------------------------------
-- partner:tag:* —— 标签（menu_id 12057 起，company 档）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12057, '标签查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:tag:list', '#', 1, NOW(), '伙伴标签 查询', 557, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:tag:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12058, '标签详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:tag:query', '#', 1, NOW(), '伙伴标签 详情', 558, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:tag:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12059, '标签新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:tag:add', '#', 1, NOW(), '伙伴标签 新增', 559, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:tag:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12060, '标签修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:tag:edit', '#', 1, NOW(), '伙伴标签 修改', 560, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:tag:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12061, '标签删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:tag:remove', '#', 1, NOW(), '伙伴标签 删除', 561, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:tag:remove');

-- ----------------------------------------------------------------------------
-- partner:tier:* —— Kraljic 分层（menu_id 12062 起，含分层调整动作）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12062, '分层查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:tier:list', '#', 1, NOW(), '伙伴分层 查询', 562, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:tier:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12063, '分层详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:tier:query', '#', 1, NOW(), '伙伴分层 详情', 563, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:tier:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12064, '分层新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:tier:add', '#', 1, NOW(), '伙伴分层 新增', 564, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:tier:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12065, '分层修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:tier:edit', '#', 1, NOW(), '伙伴分层 修改', 565, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:tier:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12066, '分层删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:tier:remove', '#', 1, NOW(), '伙伴分层 删除', 566, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:tier:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12067, '分层调整', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:tier:adjust', '#', 1, NOW(), '伙伴分层 Kraljic 调整（必带原因）', 567, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:tier:adjust');

-- ----------------------------------------------------------------------------
-- partner:review-plan:* —— 复审计划（menu_id 12068 起，含复审完成动作）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12068, '复审计划查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:review-plan:list', '#', 1, NOW(), '伙伴复审计划 查询', 568, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:review-plan:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12069, '复审计划详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:review-plan:query', '#', 1, NOW(), '伙伴复审计划 详情', 569, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:review-plan:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12070, '复审计划新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:review-plan:add', '#', 1, NOW(), '伙伴复审计划 新增', 570, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:review-plan:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12071, '复审计划修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:review-plan:edit', '#', 1, NOW(), '伙伴复审计划 修改', 571, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:review-plan:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12072, '复审计划删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:review-plan:remove', '#', 1, NOW(), '伙伴复审计划 删除', 572, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:review-plan:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12073, '复审完成', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:review-plan:complete', '#', 1, NOW(), '伙伴复审计划 完成（联动资质状态）', 573, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:review-plan:complete');

-- ----------------------------------------------------------------------------
-- partner:sensitive-change:* —— 敏感变更（menu_id 12074 起，含双人复核审批）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12074, '敏感变更查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:sensitive-change:list', '#', 1, NOW(), '伙伴敏感变更 查询', 574, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:sensitive-change:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12075, '敏感变更详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:sensitive-change:query', '#', 1, NOW(), '伙伴敏感变更 详情', 575, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:sensitive-change:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12076, '敏感变更申请', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:sensitive-change:add', '#', 1, NOW(), '伙伴敏感变更 提交申请', 576, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:sensitive-change:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12077, '敏感变更修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:sensitive-change:edit', '#', 1, NOW(), '伙伴敏感变更 修改', 577, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:sensitive-change:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12078, '敏感变更删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:sensitive-change:remove', '#', 1, NOW(), '伙伴敏感变更 删除', 578, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:sensitive-change:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12079, '敏感变更通过', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:sensitive-change:approve', '#', 1, NOW(), '伙伴敏感变更 审批通过（双人复核）', 579, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:sensitive-change:approve');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12080, '敏感变更驳回', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:sensitive-change:reject', '#', 1, NOW(), '伙伴敏感变更 审批驳回（必填原因）', 580, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:sensitive-change:reject');

-- ----------------------------------------------------------------------------
-- 超级管理员 role_id=1 绑定（若已有则跳过）
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 12000 AND 12080
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);


-- ============================================================================
-- 字典类型（dict_id 100~118，实测 max=12，号段空闲；主键无 identity 手工赋号）
-- ============================================================================
INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 100, '000000', '伙伴生命周期', 'partner_status', 1, NOW(), '伙伴主档 status（01 卷 §1.5）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 101, '000000', '伙伴角色类型', 'partner_role_type', 1, NOW(), '伙伴角色（01 卷 §1.5）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_role_type');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 102, '000000', '伙伴等级', 'partner_grade', 1, NOW(), '按角色独立评级 A~E（01 卷 §1.5）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_grade');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 103, '000000', '伙伴角色启停', 'partner_role_status', 1, NOW(), '角色 status（01 卷 §1.5）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_role_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 104, '000000', '伙伴来源', 'partner_source', 1, NOW(), '主档与准入 source（01 卷 §1.5）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_source');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 105, '000000', '伙伴地址类型', 'partner_address_type', 1, NOW(), '地址类型（01 卷 §1.5，地址资源后续期次）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_address_type');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 106, '000000', '联系人决策链角色', 'partner_decision_role', 1, NOW(), '联系人 decisionRole（01 卷 §1.5）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_decision_role');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 107, '000000', '伙伴间关系类型', 'partner_relation_type', 1, NOW(), '关系 relationType（01 卷 §1.5）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_relation_type');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 108, '000000', '跟进方式', 'partner_follow_type', 1, NOW(), '跟进 followType（01 卷 §1.5）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_follow_type');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 109, '000000', '伙伴分类类型', 'partner_category_type', 1, NOW(), '分类树 type（01 卷 §1.5）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_category_type');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 110, '000000', '准入申请状态', 'admission_status', 1, NOW(), '准入 status（01 卷 §1.5）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'admission_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 111, '000000', '资质证照状态', 'qualification_status', 1, NOW(), '资质 status（01 卷 §1.5）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'qualification_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 112, '000000', '邀请状态', 'invitation_status', 1, NOW(), '邀请 status（01 卷 §1.5）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'invitation_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 113, '000000', '黑名单类型', 'blacklist_type', 1, NOW(), '黑/灰名单 type（01 卷 §1.5）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'blacklist_type');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 114, '000000', '黑名单状态', 'blacklist_status', 1, NOW(), '黑名单 status（01 卷 §1.5）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'blacklist_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 115, '000000', '敏感变更状态', 'sensitive_change_status', 1, NOW(), '以前端 SensitiveChangeStatus 5 值为准（含冷静期；§1.5 表 3 值待回填修正）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'sensitive_change_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 116, '000000', '复审计划状态', 'review_plan_status', 1, NOW(), '以前端 ReviewStatus 为准 in_progress（§1.5 表 doing 待回填修正）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'review_plan_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 117, '000000', '伙伴Kraljic分层', 'partner_tier', 1, NOW(), '分层 quadrant（01 卷 §1.5）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_tier');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 118, '000000', '状态流转原因码', 'status_transition_reason', 1, NOW(), '状态流转原因码 N10（01 卷 §1.5）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'status_transition_reason');


-- ============================================================================
-- 字典数据（dict_code 1000~1080，实测 max=29，号段空闲）
-- ============================================================================

-- partner_status（1000~1006）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1000, '000000', 1, '潜在', 'potential', 'partner_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_status' AND dict_value = 'potential');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1001, '000000', 2, '已注册', 'registered', 'partner_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_status' AND dict_value = 'registered');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1002, '000000', 3, '审核中', 'auditing', 'partner_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_status' AND dict_value = 'auditing');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1003, '000000', 4, '合格', 'qualified', 'partner_status', '', 'success', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_status' AND dict_value = 'qualified');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1004, '000000', 5, '冻结', 'frozen', 'partner_status', '', 'warning', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_status' AND dict_value = 'frozen');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1005, '000000', 6, '已拉黑', 'blacklisted', 'partner_status', '', 'danger', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_status' AND dict_value = 'blacklisted');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1006, '000000', 7, '已退出', 'exited', 'partner_status', '', 'info', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_status' AND dict_value = 'exited');

-- partner_role_type（1007~1013）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1007, '000000', 1, '供应商', 'supplier', 'partner_role_type', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_role_type' AND dict_value = 'supplier');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1008, '000000', 2, '经销商', 'dealer', 'partner_role_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_role_type' AND dict_value = 'dealer');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1009, '000000', 3, '服务商', 'service', 'partner_role_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_role_type' AND dict_value = 'service');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1010, '000000', 4, '代理商', 'agent', 'partner_role_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_role_type' AND dict_value = 'agent');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1011, '000000', 5, 'ISV', 'isv', 'partner_role_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_role_type' AND dict_value = 'isv');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1012, '000000', 6, '外包商', 'outsourcer', 'partner_role_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_role_type' AND dict_value = 'outsourcer');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1013, '000000', 7, '战略伙伴', 'strategic', 'partner_role_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_role_type' AND dict_value = 'strategic');

-- partner_grade（1014~1018）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1014, '000000', 1, 'A 战略', 'A', 'partner_grade', '', 'success', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_grade' AND dict_value = 'A');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1015, '000000', 2, 'B 核心（优选）', 'B', 'partner_grade', '', 'success', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_grade' AND dict_value = 'B');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1016, '000000', 3, 'C 普通（合格）', 'C', 'partner_grade', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_grade' AND dict_value = 'C');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1017, '000000', 4, 'D 观察', 'D', 'partner_grade', '', 'warning', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_grade' AND dict_value = 'D');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1018, '000000', 5, 'E 淘汰预警', 'E', 'partner_grade', '', 'danger', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_grade' AND dict_value = 'E');

-- partner_role_status（1019~1020）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1019, '000000', 1, '启用', 'active', 'partner_role_status', '', 'success', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_role_status' AND dict_value = 'active');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1020, '000000', 2, '停用', 'suspended', 'partner_role_status', '', 'info', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_role_status' AND dict_value = 'suspended');

-- partner_source（1021~1024）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1021, '000000', 1, '手动录入', 'manual', 'partner_source', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_source' AND dict_value = 'manual');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1022, '000000', 2, '导入', 'import', 'partner_source', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_source' AND dict_value = 'import');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1023, '000000', 3, '邀请', 'invite', 'partner_source', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_source' AND dict_value = 'invite');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1024, '000000', 4, '门户自助', 'portal', 'partner_source', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_source' AND dict_value = 'portal');

-- partner_address_type（1025~1028）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1025, '000000', 1, '注册地址', 'register', 'partner_address_type', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_address_type' AND dict_value = 'register');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1026, '000000', 2, '经营地址', 'business', 'partner_address_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_address_type' AND dict_value = 'business');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1027, '000000', 3, '收货地址', 'delivery', 'partner_address_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_address_type' AND dict_value = 'delivery');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1028, '000000', 4, '退货地址', 'return', 'partner_address_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_address_type' AND dict_value = 'return');

-- partner_decision_role（1029~1031）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1029, '000000', 1, '决策人', 'decision', 'partner_decision_role', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_decision_role' AND dict_value = 'decision');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1030, '000000', 2, '使用人', 'user', 'partner_decision_role', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_decision_role' AND dict_value = 'user');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1031, '000000', 3, '财务', 'finance', 'partner_decision_role', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_decision_role' AND dict_value = 'finance');

-- partner_relation_type（1032~1035）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1032, '000000', 1, '股权关联', 'equity', 'partner_relation_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_relation_type' AND dict_value = 'equity');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1033, '000000', 2, '母子公司', 'parent_child', 'partner_relation_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_relation_type' AND dict_value = 'parent_child');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1034, '000000', 3, '同一法人', 'same_legal', 'partner_relation_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_relation_type' AND dict_value = 'same_legal');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1035, '000000', 4, '其他', 'other', 'partner_relation_type', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_relation_type' AND dict_value = 'other');

-- partner_follow_type（1036~1040）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1036, '000000', 1, '电话', 'phone', 'partner_follow_type', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_follow_type' AND dict_value = 'phone');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1037, '000000', 2, '拜访', 'visit', 'partner_follow_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_follow_type' AND dict_value = 'visit');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1038, '000000', 3, '线上', 'online', 'partner_follow_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_follow_type' AND dict_value = 'online');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1039, '000000', 4, '会议', 'meeting', 'partner_follow_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_follow_type' AND dict_value = 'meeting');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1040, '000000', 5, '其他', 'other', 'partner_follow_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_follow_type' AND dict_value = 'other');

-- partner_category_type（1041~1042）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1041, '000000', 1, '采购品类', 'purchase', 'partner_category_type', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_category_type' AND dict_value = 'purchase');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1042, '000000', 2, '渠道类型', 'channel', 'partner_category_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_category_type' AND dict_value = 'channel');

-- admission_status（1043~1047）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1043, '000000', 1, '草稿', 'draft', 'admission_status', '', 'info', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'admission_status' AND dict_value = 'draft');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1044, '000000', 2, '已提交', 'submitted', 'admission_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'admission_status' AND dict_value = 'submitted');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1045, '000000', 3, '已通过', 'approved', 'admission_status', '', 'success', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'admission_status' AND dict_value = 'approved');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1046, '000000', 4, '已驳回', 'rejected', 'admission_status', '', 'danger', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'admission_status' AND dict_value = 'rejected');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1047, '000000', 5, '已取消', 'cancelled', 'admission_status', '', 'info', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'admission_status' AND dict_value = 'cancelled');

-- qualification_status（1048~1051）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1048, '000000', 1, '有效', 'valid', 'qualification_status', '', 'success', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'qualification_status' AND dict_value = 'valid');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1049, '000000', 2, '临期', 'expiring', 'qualification_status', '', 'warning', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'qualification_status' AND dict_value = 'expiring');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1050, '000000', 3, '已过期', 'expired', 'qualification_status', '', 'danger', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'qualification_status' AND dict_value = 'expired');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1051, '000000', 4, '已吊销', 'revoked', 'qualification_status', '', 'danger', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'qualification_status' AND dict_value = 'revoked');

-- invitation_status（1052~1055）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1052, '000000', 1, '待接受', 'pending', 'invitation_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'invitation_status' AND dict_value = 'pending');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1053, '000000', 2, '已接受', 'accepted', 'invitation_status', '', 'success', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'invitation_status' AND dict_value = 'accepted');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1054, '000000', 3, '已过期', 'expired', 'invitation_status', '', 'info', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'invitation_status' AND dict_value = 'expired');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1055, '000000', 4, '已取消', 'cancelled', 'invitation_status', '', 'info', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'invitation_status' AND dict_value = 'cancelled');

-- blacklist_type（1056~1057）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1056, '000000', 1, '黑名单', 'black', 'blacklist_type', '', 'danger', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'blacklist_type' AND dict_value = 'black');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1057, '000000', 2, '灰名单', 'gray', 'blacklist_type', '', 'warning', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'blacklist_type' AND dict_value = 'gray');

-- blacklist_status（1058~1059）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1058, '000000', 1, '生效中', 'active', 'blacklist_status', '', 'danger', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'blacklist_status' AND dict_value = 'active');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1059, '000000', 2, '已解除', 'released', 'blacklist_status', '', 'info', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'blacklist_status' AND dict_value = 'released');

-- sensitive_change_status（1060~1064，前端 5 值含冷静期）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1060, '000000', 1, '待复核', 'pending', 'sensitive_change_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'sensitive_change_status' AND dict_value = 'pending');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1061, '000000', 2, '已通过', 'approved', 'sensitive_change_status', '', 'success', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'sensitive_change_status' AND dict_value = 'approved');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1062, '000000', 3, '冷静期', 'cooling', 'sensitive_change_status', '', 'warning', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'sensitive_change_status' AND dict_value = 'cooling');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1063, '000000', 4, '已驳回', 'rejected', 'sensitive_change_status', '', 'danger', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'sensitive_change_status' AND dict_value = 'rejected');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1064, '000000', 5, '已生效', 'effective', 'sensitive_change_status', '', 'success', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'sensitive_change_status' AND dict_value = 'effective');

-- review_plan_status（1065~1068，前端 ReviewStatus：in_progress）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1065, '000000', 1, '待复审', 'pending', 'review_plan_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'review_plan_status' AND dict_value = 'pending');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1066, '000000', 2, '复审中', 'in_progress', 'review_plan_status', '', 'warning', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'review_plan_status' AND dict_value = 'in_progress');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1067, '000000', 3, '已完成', 'done', 'review_plan_status', '', 'success', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'review_plan_status' AND dict_value = 'done');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1068, '000000', 4, '已逾期', 'overdue', 'review_plan_status', '', 'danger', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'review_plan_status' AND dict_value = 'overdue');

-- partner_tier（1069~1072）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1069, '000000', 1, '战略型', 'strategic', 'partner_tier', '', 'danger', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_tier' AND dict_value = 'strategic');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1070, '000000', 2, '杠杆型', 'leverage', 'partner_tier', '', 'success', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_tier' AND dict_value = 'leverage');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1071, '000000', 3, '瓶颈型', 'bottleneck', 'partner_tier', '', 'warning', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_tier' AND dict_value = 'bottleneck');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1072, '000000', 4, '常规型', 'routine', 'partner_tier', '', 'info', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_tier' AND dict_value = 'routine');

-- status_transition_reason（1073~1080）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1073, '000000', 1, '配额超限', 'quota_exceeded', 'status_transition_reason', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'status_transition_reason' AND dict_value = 'quota_exceeded');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1074, '000000', 2, '信用超限', 'credit_exceeded', 'status_transition_reason', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'status_transition_reason' AND dict_value = 'credit_exceeded');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1075, '000000', 3, '合规冻结', 'compliance_frozen', 'status_transition_reason', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'status_transition_reason' AND dict_value = 'compliance_frozen');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1076, '000000', 4, '风险复审', 'risk_review', 'status_transition_reason', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'status_transition_reason' AND dict_value = 'risk_review');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1077, '000000', 5, '无业务往来', 'no_business', 'status_transition_reason', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'status_transition_reason' AND dict_value = 'no_business');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1078, '000000', 6, '合同到期', 'contract_expired', 'status_transition_reason', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'status_transition_reason' AND dict_value = 'contract_expired');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1079, '000000', 7, '手动调整', 'manual', 'status_transition_reason', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'status_transition_reason' AND dict_value = 'manual');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1080, '000000', 8, '列入黑名单', 'blacklist', 'status_transition_reason', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'status_transition_reason' AND dict_value = 'blacklist');

COMMIT;