-- ============================================================================
-- V20261026_02 CRM 客户关系管理中台权限码种子（crm:*）
--
-- 依据文档：docs/20261026-CMR模块-前后端对接契约.md §1.3 / §4
--
-- 背景：
--   实测 select count(*) from sys_menu where perms like 'crm:%' → 0
--   即 CRM 域自建立起就没有任何权限点登记，任何非超管角色都拿不到 CRM 功能。
--
-- 约定（与 V20261020_31__okr_permissions.sql 同风格）：
--   幂等（WHERE NOT EXISTS 按 perms 判重）、事务包裹；
--   全部 menu_type='F'（纯权限点，不新增侧边栏菜单 —— 侧边栏由前端
--   src/router/routes/index.ts 的 customRoutes 声明，与 okr 域保持一致）；
--   menu_id 从 10000 起续排（实测 10000~100000 区间完全空闲，
--   既有小号段已用到 9999，雪花号段被业务数据占用，不适合手写固定值）；
--   超级管理员 role_id=1 同步绑定。
-- ============================================================================

BEGIN;

-- ----------------------------------------------------------------------------
-- crm:customer:* —— 客户（menu_id 10000 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10000, '客户查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:customer:list', '#', 1, NOW(), 'CRM 客户 查询', 300, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:customer:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10001, '客户详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:customer:query', '#', 1, NOW(), 'CRM 客户 详情', 301, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:customer:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10002, '客户新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:customer:add', '#', 1, NOW(), 'CRM 客户 新增', 302, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:customer:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10003, '客户修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:customer:edit', '#', 1, NOW(), 'CRM 客户 修改', 303, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:customer:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10004, '客户删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:customer:remove', '#', 1, NOW(), 'CRM 客户 删除', 304, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:customer:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10005, '客户转移', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:customer:transfer', '#', 1, NOW(), 'CRM 客户 转移', 305, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:customer:transfer');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10006, '客户领取', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:customer:claim', '#', 1, NOW(), 'CRM 客户 领取', 306, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:customer:claim');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10007, '客户合并', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:customer:merge', '#', 1, NOW(), 'CRM 客户 合并', 307, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:customer:merge');


-- ----------------------------------------------------------------------------
-- crm:lead:* —— 线索（menu_id 10008 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10008, '线索查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:lead:list', '#', 1, NOW(), 'CRM 线索 查询', 308, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:lead:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10009, '线索详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:lead:query', '#', 1, NOW(), 'CRM 线索 详情', 309, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:lead:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10010, '线索新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:lead:add', '#', 1, NOW(), 'CRM 线索 新增', 310, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:lead:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10011, '线索修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:lead:edit', '#', 1, NOW(), 'CRM 线索 修改', 311, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:lead:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10012, '线索删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:lead:remove', '#', 1, NOW(), 'CRM 线索 删除', 312, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:lead:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10013, '线索转换', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:lead:convert', '#', 1, NOW(), 'CRM 线索 转换', 313, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:lead:convert');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10014, '线索领取', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:lead:claim', '#', 1, NOW(), 'CRM 线索 领取', 314, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:lead:claim');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10015, '线索转移', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:lead:transfer', '#', 1, NOW(), 'CRM 线索 转移', 315, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:lead:transfer');


-- ----------------------------------------------------------------------------
-- crm:contact:* —— 联系人（menu_id 10016 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10016, '联系人查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:contact:list', '#', 1, NOW(), 'CRM 联系人 查询', 316, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:contact:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10017, '联系人详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:contact:query', '#', 1, NOW(), 'CRM 联系人 详情', 317, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:contact:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10018, '联系人新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:contact:add', '#', 1, NOW(), 'CRM 联系人 新增', 318, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:contact:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10019, '联系人修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:contact:edit', '#', 1, NOW(), 'CRM 联系人 修改', 319, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:contact:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10020, '联系人删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:contact:remove', '#', 1, NOW(), 'CRM 联系人 删除', 320, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:contact:remove');


-- ----------------------------------------------------------------------------
-- crm:followup:* —— 跟进记录（menu_id 10021 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10021, '跟进记录查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:followup:list', '#', 1, NOW(), 'CRM 跟进记录 查询', 321, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:followup:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10022, '跟进记录详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:followup:query', '#', 1, NOW(), 'CRM 跟进记录 详情', 322, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:followup:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10023, '跟进记录新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:followup:add', '#', 1, NOW(), 'CRM 跟进记录 新增', 323, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:followup:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10024, '跟进记录修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:followup:edit', '#', 1, NOW(), 'CRM 跟进记录 修改', 324, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:followup:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10025, '跟进记录删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:followup:remove', '#', 1, NOW(), 'CRM 跟进记录 删除', 325, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:followup:remove');


-- ----------------------------------------------------------------------------
-- crm:opportunity:* —— 商机（menu_id 10026 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10026, '商机查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:opportunity:list', '#', 1, NOW(), 'CRM 商机 查询', 326, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:opportunity:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10027, '商机详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:opportunity:query', '#', 1, NOW(), 'CRM 商机 详情', 327, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:opportunity:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10028, '商机新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:opportunity:add', '#', 1, NOW(), 'CRM 商机 新增', 328, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:opportunity:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10029, '商机修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:opportunity:edit', '#', 1, NOW(), 'CRM 商机 修改', 329, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:opportunity:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10030, '商机删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:opportunity:remove', '#', 1, NOW(), 'CRM 商机 删除', 330, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:opportunity:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10031, '商机转移', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:opportunity:transfer', '#', 1, NOW(), 'CRM 商机 转移', 331, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:opportunity:transfer');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10032, '商机转换', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:opportunity:convert', '#', 1, NOW(), 'CRM 商机 转换', 332, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:opportunity:convert');


-- ----------------------------------------------------------------------------
-- crm:order:* —— 订单（menu_id 10033 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10033, '订单查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:order:list', '#', 1, NOW(), 'CRM 订单 查询', 333, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:order:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10034, '订单详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:order:query', '#', 1, NOW(), 'CRM 订单 详情', 334, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:order:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10035, '订单新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:order:add', '#', 1, NOW(), 'CRM 订单 新增', 335, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:order:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10036, '订单修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:order:edit', '#', 1, NOW(), 'CRM 订单 修改', 336, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:order:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10037, '订单删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:order:remove', '#', 1, NOW(), 'CRM 订单 删除', 337, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:order:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10038, '订单提交审批', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:order:submit', '#', 1, NOW(), 'CRM 订单 提交审批', 338, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:order:submit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10039, '订单审批', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:order:approve', '#', 1, NOW(), 'CRM 订单 审批', 339, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:order:approve');


-- ----------------------------------------------------------------------------
-- crm:approval:* —— 审批单（menu_id 10040 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10040, '审批单查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:approval:list', '#', 1, NOW(), 'CRM 审批单 查询', 340, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:approval:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10041, '审批单详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:approval:query', '#', 1, NOW(), 'CRM 审批单 详情', 341, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:approval:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10042, '审批单新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:approval:add', '#', 1, NOW(), 'CRM 审批单 新增', 342, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:approval:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10043, '审批单修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:approval:edit', '#', 1, NOW(), 'CRM 审批单 修改', 343, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:approval:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10044, '审批单删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:approval:remove', '#', 1, NOW(), 'CRM 审批单 删除', 344, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:approval:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10045, '审批单审批', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:approval:approve', '#', 1, NOW(), 'CRM 审批单 审批', 345, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:approval:approve');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10046, '审批单撤销', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:approval:revoke', '#', 1, NOW(), 'CRM 审批单 撤销', 346, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:approval:revoke');


-- ----------------------------------------------------------------------------
-- crm:payment-plan:* —— 回款计划（menu_id 10047 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10047, '回款计划查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:payment-plan:list', '#', 1, NOW(), 'CRM 回款计划 查询', 347, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:payment-plan:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10048, '回款计划详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:payment-plan:query', '#', 1, NOW(), 'CRM 回款计划 详情', 348, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:payment-plan:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10049, '回款计划新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:payment-plan:add', '#', 1, NOW(), 'CRM 回款计划 新增', 349, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:payment-plan:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10050, '回款计划修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:payment-plan:edit', '#', 1, NOW(), 'CRM 回款计划 修改', 350, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:payment-plan:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10051, '回款计划删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:payment-plan:remove', '#', 1, NOW(), 'CRM 回款计划 删除', 351, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:payment-plan:remove');


-- ----------------------------------------------------------------------------
-- crm:payment:* —— 回款单（menu_id 10052 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10052, '回款单查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:payment:list', '#', 1, NOW(), 'CRM 回款单 查询', 352, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:payment:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10053, '回款单详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:payment:query', '#', 1, NOW(), 'CRM 回款单 详情', 353, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:payment:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10054, '回款单新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:payment:add', '#', 1, NOW(), 'CRM 回款单 新增', 354, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:payment:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10055, '回款单修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:payment:edit', '#', 1, NOW(), 'CRM 回款单 修改', 355, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:payment:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10056, '回款单删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:payment:remove', '#', 1, NOW(), 'CRM 回款单 删除', 356, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:payment:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10057, '回款单提交审批', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:payment:submit', '#', 1, NOW(), 'CRM 回款单 提交审批', 357, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:payment:submit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10058, '回款单审批', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:payment:approve', '#', 1, NOW(), 'CRM 回款单 审批', 358, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:payment:approve');


-- ----------------------------------------------------------------------------
-- crm:refund:* —— 退款单（menu_id 10059 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10059, '退款单查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:refund:list', '#', 1, NOW(), 'CRM 退款单 查询', 359, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:refund:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10060, '退款单详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:refund:query', '#', 1, NOW(), 'CRM 退款单 详情', 360, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:refund:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10061, '退款单新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:refund:add', '#', 1, NOW(), 'CRM 退款单 新增', 361, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:refund:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10062, '退款单修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:refund:edit', '#', 1, NOW(), 'CRM 退款单 修改', 362, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:refund:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10063, '退款单删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:refund:remove', '#', 1, NOW(), 'CRM 退款单 删除', 363, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:refund:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10064, '退款单提交审批', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:refund:submit', '#', 1, NOW(), 'CRM 退款单 提交审批', 364, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:refund:submit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10065, '退款单审批', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:refund:approve', '#', 1, NOW(), 'CRM 退款单 审批', 365, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:refund:approve');


-- ----------------------------------------------------------------------------
-- crm:invoice:* —— 发票（menu_id 10066 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10066, '发票查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:invoice:list', '#', 1, NOW(), 'CRM 发票 查询', 366, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:invoice:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10067, '发票详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:invoice:query', '#', 1, NOW(), 'CRM 发票 详情', 367, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:invoice:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10068, '发票新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:invoice:add', '#', 1, NOW(), 'CRM 发票 新增', 368, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:invoice:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10069, '发票修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:invoice:edit', '#', 1, NOW(), 'CRM 发票 修改', 369, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:invoice:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10070, '发票删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:invoice:remove', '#', 1, NOW(), 'CRM 发票 删除', 370, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:invoice:remove');


-- ----------------------------------------------------------------------------
-- crm:expense:* —— 费用（menu_id 10071 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10071, '费用查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:expense:list', '#', 1, NOW(), 'CRM 费用 查询', 371, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:expense:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10072, '费用详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:expense:query', '#', 1, NOW(), 'CRM 费用 详情', 372, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:expense:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10073, '费用新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:expense:add', '#', 1, NOW(), 'CRM 费用 新增', 373, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:expense:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10074, '费用修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:expense:edit', '#', 1, NOW(), 'CRM 费用 修改', 374, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:expense:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10075, '费用删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:expense:remove', '#', 1, NOW(), 'CRM 费用 删除', 375, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:expense:remove');


-- ----------------------------------------------------------------------------
-- crm:reimbursement:* —— 报销单（menu_id 10076 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10076, '报销单查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:reimbursement:list', '#', 1, NOW(), 'CRM 报销单 查询', 376, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:reimbursement:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10077, '报销单详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:reimbursement:query', '#', 1, NOW(), 'CRM 报销单 详情', 377, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:reimbursement:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10078, '报销单新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:reimbursement:add', '#', 1, NOW(), 'CRM 报销单 新增', 378, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:reimbursement:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10079, '报销单修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:reimbursement:edit', '#', 1, NOW(), 'CRM 报销单 修改', 379, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:reimbursement:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10080, '报销单删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:reimbursement:remove', '#', 1, NOW(), 'CRM 报销单 删除', 380, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:reimbursement:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10081, '报销单提交审批', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:reimbursement:submit', '#', 1, NOW(), 'CRM 报销单 提交审批', 381, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:reimbursement:submit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10082, '报销单审批', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:reimbursement:approve', '#', 1, NOW(), 'CRM 报销单 审批', 382, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:reimbursement:approve');


-- ----------------------------------------------------------------------------
-- crm:work-order:* —— 工单（menu_id 10083 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10083, '工单查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:work-order:list', '#', 1, NOW(), 'CRM 工单 查询', 383, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:work-order:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10084, '工单详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:work-order:query', '#', 1, NOW(), 'CRM 工单 详情', 384, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:work-order:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10085, '工单新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:work-order:add', '#', 1, NOW(), 'CRM 工单 新增', 385, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:work-order:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10086, '工单修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:work-order:edit', '#', 1, NOW(), 'CRM 工单 修改', 386, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:work-order:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10087, '工单删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:work-order:remove', '#', 1, NOW(), 'CRM 工单 删除', 387, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:work-order:remove');


-- ----------------------------------------------------------------------------
-- crm:task:* —— 任务（menu_id 10088 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10088, '任务查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:task:list', '#', 1, NOW(), 'CRM 任务 查询', 388, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:task:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10089, '任务详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:task:query', '#', 1, NOW(), 'CRM 任务 详情', 389, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:task:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10090, '任务新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:task:add', '#', 1, NOW(), 'CRM 任务 新增', 390, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:task:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10091, '任务修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:task:edit', '#', 1, NOW(), 'CRM 任务 修改', 391, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:task:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10092, '任务删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:task:remove', '#', 1, NOW(), 'CRM 任务 删除', 392, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:task:remove');


-- ----------------------------------------------------------------------------
-- crm:schedule:* —— 日程（menu_id 10093 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10093, '日程查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:schedule:list', '#', 1, NOW(), 'CRM 日程 查询', 393, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:schedule:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10094, '日程详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:schedule:query', '#', 1, NOW(), 'CRM 日程 详情', 394, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:schedule:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10095, '日程新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:schedule:add', '#', 1, NOW(), 'CRM 日程 新增', 395, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:schedule:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10096, '日程修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:schedule:edit', '#', 1, NOW(), 'CRM 日程 修改', 396, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:schedule:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10097, '日程删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:schedule:remove', '#', 1, NOW(), 'CRM 日程 删除', 397, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:schedule:remove');


-- ----------------------------------------------------------------------------
-- crm:work-report:* —— 工作报告（menu_id 10098 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10098, '工作报告查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:work-report:list', '#', 1, NOW(), 'CRM 工作报告 查询', 398, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:work-report:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10099, '工作报告详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:work-report:query', '#', 1, NOW(), 'CRM 工作报告 详情', 399, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:work-report:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10100, '工作报告新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:work-report:add', '#', 1, NOW(), 'CRM 工作报告 新增', 400, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:work-report:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10101, '工作报告修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:work-report:edit', '#', 1, NOW(), 'CRM 工作报告 修改', 401, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:work-report:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10102, '工作报告删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:work-report:remove', '#', 1, NOW(), 'CRM 工作报告 删除', 402, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:work-report:remove');


-- ----------------------------------------------------------------------------
-- crm:target:* —— 业绩目标（menu_id 10103 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10103, '业绩目标查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:target:list', '#', 1, NOW(), 'CRM 业绩目标 查询', 403, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:target:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10104, '业绩目标详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:target:query', '#', 1, NOW(), 'CRM 业绩目标 详情', 404, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:target:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10105, '业绩目标新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:target:add', '#', 1, NOW(), 'CRM 业绩目标 新增', 405, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:target:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10106, '业绩目标修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:target:edit', '#', 1, NOW(), 'CRM 业绩目标 修改', 406, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:target:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10107, '业绩目标删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:target:remove', '#', 1, NOW(), 'CRM 业绩目标 删除', 407, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:target:remove');


-- ----------------------------------------------------------------------------
-- crm:campaign:* —— 营销活动（menu_id 10108 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10108, '营销活动查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:campaign:list', '#', 1, NOW(), 'CRM 营销活动 查询', 408, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:campaign:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10109, '营销活动详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:campaign:query', '#', 1, NOW(), 'CRM 营销活动 详情', 409, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:campaign:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10110, '营销活动新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:campaign:add', '#', 1, NOW(), 'CRM 营销活动 新增', 410, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:campaign:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10111, '营销活动修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:campaign:edit', '#', 1, NOW(), 'CRM 营销活动 修改', 411, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:campaign:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10112, '营销活动删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:campaign:remove', '#', 1, NOW(), 'CRM 营销活动 删除', 412, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:campaign:remove');


-- ----------------------------------------------------------------------------
-- crm:competitor:* —— 竞争对手（menu_id 10113 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10113, '竞争对手查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:competitor:list', '#', 1, NOW(), 'CRM 竞争对手 查询', 413, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:competitor:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10114, '竞争对手详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:competitor:query', '#', 1, NOW(), 'CRM 竞争对手 详情', 414, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:competitor:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10115, '竞争对手新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:competitor:add', '#', 1, NOW(), 'CRM 竞争对手 新增', 415, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:competitor:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10116, '竞争对手修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:competitor:edit', '#', 1, NOW(), 'CRM 竞争对手 修改', 416, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:competitor:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10117, '竞争对手删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:competitor:remove', '#', 1, NOW(), 'CRM 竞争对手 删除', 417, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:competitor:remove');


-- ----------------------------------------------------------------------------
-- crm:customer-care:* —— 客户关怀（menu_id 10118 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10118, '客户关怀查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:customer-care:list', '#', 1, NOW(), 'CRM 客户关怀 查询', 418, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:customer-care:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10119, '客户关怀详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:customer-care:query', '#', 1, NOW(), 'CRM 客户关怀 详情', 419, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:customer-care:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10120, '客户关怀新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:customer-care:add', '#', 1, NOW(), 'CRM 客户关怀 新增', 420, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:customer-care:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10121, '客户关怀修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:customer-care:edit', '#', 1, NOW(), 'CRM 客户关怀 修改', 421, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:customer-care:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10122, '客户关怀删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:customer-care:remove', '#', 1, NOW(), 'CRM 客户关怀 删除', 422, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:customer-care:remove');


-- ----------------------------------------------------------------------------
-- crm:sms-task:* —— 短信群发（menu_id 10123 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10123, '短信群发查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:sms-task:list', '#', 1, NOW(), 'CRM 短信群发 查询', 423, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:sms-task:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10124, '短信群发详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:sms-task:query', '#', 1, NOW(), 'CRM 短信群发 详情', 424, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:sms-task:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10125, '短信群发新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:sms-task:add', '#', 1, NOW(), 'CRM 短信群发 新增', 425, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:sms-task:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10126, '短信群发修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:sms-task:edit', '#', 1, NOW(), 'CRM 短信群发 修改', 426, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:sms-task:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10127, '短信群发删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:sms-task:remove', '#', 1, NOW(), 'CRM 短信群发 删除', 427, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:sms-task:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10128, '短信群发审核', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:sms-task:audit', '#', 1, NOW(), 'CRM 短信群发 审核', 428, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:sms-task:audit');


-- ----------------------------------------------------------------------------
-- crm:email-task:* —— 邮件群发（menu_id 10129 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10129, '邮件群发查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:email-task:list', '#', 1, NOW(), 'CRM 邮件群发 查询', 429, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:email-task:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10130, '邮件群发详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:email-task:query', '#', 1, NOW(), 'CRM 邮件群发 详情', 430, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:email-task:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10131, '邮件群发新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:email-task:add', '#', 1, NOW(), 'CRM 邮件群发 新增', 431, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:email-task:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10132, '邮件群发修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:email-task:edit', '#', 1, NOW(), 'CRM 邮件群发 修改', 432, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:email-task:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10133, '邮件群发删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:email-task:remove', '#', 1, NOW(), 'CRM 邮件群发 删除', 433, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:email-task:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10134, '邮件群发审核', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:email-task:audit', '#', 1, NOW(), 'CRM 邮件群发 审核', 434, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:email-task:audit');


-- ----------------------------------------------------------------------------
-- crm:call-record:* —— 通话记录（menu_id 10135 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10135, '通话记录查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:call-record:list', '#', 1, NOW(), 'CRM 通话记录 查询', 435, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:call-record:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10136, '通话记录详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:call-record:query', '#', 1, NOW(), 'CRM 通话记录 详情', 436, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:call-record:query');


-- ----------------------------------------------------------------------------
-- crm:sms-record:* —— 短信记录（menu_id 10137 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10137, '短信记录查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:sms-record:list', '#', 1, NOW(), 'CRM 短信记录 查询', 437, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:sms-record:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10138, '短信记录详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:sms-record:query', '#', 1, NOW(), 'CRM 短信记录 详情', 438, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:sms-record:query');


-- ----------------------------------------------------------------------------
-- crm:import-record:* —— 导入记录（menu_id 10139 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10139, '导入记录查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:import-record:list', '#', 1, NOW(), 'CRM 导入记录 查询', 439, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:import-record:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10140, '导入记录详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:import-record:query', '#', 1, NOW(), 'CRM 导入记录 详情', 440, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:import-record:query');


-- ----------------------------------------------------------------------------
-- crm:export-record:* —— 导出记录（menu_id 10141 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10141, '导出记录查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:export-record:list', '#', 1, NOW(), 'CRM 导出记录 查询', 441, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:export-record:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10142, '导出记录详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:export-record:query', '#', 1, NOW(), 'CRM 导出记录 详情', 442, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:export-record:query');


-- ----------------------------------------------------------------------------
-- crm:stat:* —— 统计报表（menu_id 10143 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10143, '统计报表查看', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:stat:view', '#', 1, NOW(), 'CRM 统计报表 查看', 443, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:stat:view');

-- ----------------------------------------------------------------------------
-- 超级管理员 role_id=1 绑定（若已有则跳过）
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 10000 AND 10143
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

COMMIT;