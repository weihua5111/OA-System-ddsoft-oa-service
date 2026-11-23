-- =====================================================================
-- 20261123-chenweihua：补齐 CRM 记录域三个「删除」权限串
--
-- 背景：
--   CallRecordController / SmsRecordController / ExportRecordController 的
--   POST /crm/{module}/{id}/remove 已挂 @SaCheckPermission("crm:{module}:remove")，
--   sys_menu 里却只有这三个模块的 list / query 两行，没有 remove 行。
--   Sa-Token 是拿注解值比对用户权限集合：权限串不在表里 ⇒ 任何角色都配置不出来
--   ⇒ 除 superadmin（*:*:* 通配）外一律 403。前端 record/perms.ts 已如实写了这条差距
--   （「按钮对普通成员不显示」），本脚本把它补齐。
--
--   同时补 add / edit：两个写端点在后端存在（记录可由通话/短信通道回写，也可人工补录），
--   缺权限串时同样只有超级管理员能调用。
--
-- 幂等：全部 WHERE NOT EXISTS + menu_id 双重守卫（同 V20261017_01 的处置，
--       避免目标库已手工播种过同 perms 时撞主键）。
--
-- 不自动授权：本环境 sys_role 里除 superadmin 外没有任何角色持有 crm:* 权限，
--   给谁授权是运维决策，交由「系统管理 → 角色」界面勾选，不在迁移里写死 role_id。
-- =====================================================================

BEGIN;

-- 通话记录
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10174, '通话记录新增', 1, '', 'F', '0', '0', 'crm:call-record:add', 1, 'CRM 通话记录补录', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:call-record:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10174);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10175, '通话记录修改', 1, '', 'F', '0', '0', 'crm:call-record:edit', 2, 'CRM 通话记录补录', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:call-record:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10175);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10176, '通话记录删除', 1, '', 'F', '0', '0', 'crm:call-record:remove', 3, 'CRM 通话记录删除', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:call-record:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10176);

-- 短信记录
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10177, '短信记录新增', 1, '', 'F', '0', '0', 'crm:sms-record:add', 4, 'CRM 短信记录补录', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:sms-record:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10177);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10178, '短信记录修改', 1, '', 'F', '0', '0', 'crm:sms-record:edit', 5, 'CRM 短信记录补录', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:sms-record:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10178);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10179, '短信记录删除', 1, '', 'F', '0', '0', 'crm:sms-record:remove', 6, 'CRM 短信记录删除', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:sms-record:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10179);

-- 导出记录
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10180, '导出记录新增', 1, '', 'F', '0', '0', 'crm:export-record:add', 7, 'CRM 导出任务登记', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:export-record:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10180);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10181, '导出记录修改', 1, '', 'F', '0', '0', 'crm:export-record:edit', 8, 'CRM 导出任务修改', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:export-record:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10181);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10182, '导出记录删除', 1, '', 'F', '0', '0', 'crm:export-record:remove', 9, 'CRM 导出记录删除', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:export-record:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10182);

COMMIT;
