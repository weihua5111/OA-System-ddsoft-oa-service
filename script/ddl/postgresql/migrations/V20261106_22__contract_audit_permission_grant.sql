-- ============================================================
-- 20261106-chenweihua 补登 oa:contract:audit 权限点（DEF-01）
-- 背景：
--   SysContractSubController.java:237 的审批变更端点已使用 @SaCheckPermission("oa:contract:audit")，
--   但 sys_menu 实测只有 add/edit/list/query/remove/submit 六个 oa:contract:* 权限码，
--   oa:contract:audit 全仓 sql/script grep 0 命中 -> 该端点对所有账号恒 403（含超管），
--   变更审批功能不可用。本迁移按 V20261020_35 同款范式补登权限点并绑定 role_id=1。
-- 约定（与 V20261020_35 一致）：
--   幂等：perms 判重 + menu_id 判重双守卫；事务包裹；
--   menu_type='F'（纯权限点，不新增侧边栏菜单、不改现有界面）；
--   menu_id=9969：查库实测 9000-9999 段 9968/9969 空闲（9967/9970 已被占），
--   避开 V20261020_35 使用的 9720-9954 与 9972-9974；
--   超级管理员 role_id=1 同步绑定；
--   🔴 业务角色授权见文件末尾 TODO：仅绑 role_id=1 会导致普通 OA 用户 403，
--      需按线上实际角色（sys_role）补 sys_role_menu 授权后再上线（同 V20261020_35 头注）。
-- 迁移号说明：V20261106_01–05 已被 okr/info/im/file_manager 占用并 applied，
-- 本批按方案 §3.1 号段整体 +5 顺延（risk=06、dispute=07、stamp=08…audit=22、seed=23）。
-- ============================================================

BEGIN;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9969, 'contract audit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:contract:audit', '#', 1, NOW(), 'SysContractSubController.java /change/{id}/approve（DEF-01 补登）', 26, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:contract:audit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 9969);

-- ----------------------------------------------------------------------------
-- 超级管理员 role_id=1 绑定（若已有则跳过）
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, 9969
WHERE EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 9969 AND del_flag = '0')
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = 9969);

-- ----------------------------------------------------------------------------
-- 🔴 TODO（部署/运维必做）：业务角色授权
-- 上面的绑定只给了超级管理员。若线上 OA 用户使用的是其他角色，
-- 变更审批操作会 403。请按实际角色补授权，模板（同 V20261020_35 末尾）：
--
--   INSERT INTO sys_role_menu (role_id, menu_id)
--   SELECT <业务角色role_id>, m.menu_id
--   FROM sys_menu m
--   WHERE m.perms = 'oa:contract:audit'
--     AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
--                     WHERE rm.role_id = <业务角色role_id> AND rm.menu_id = m.menu_id);
--
-- 授权后务必用一个普通角色账号回归登录 -> 打开合同详情变更审批页验证。
COMMIT;