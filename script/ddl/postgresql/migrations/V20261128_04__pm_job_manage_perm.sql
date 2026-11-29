-- 20261128-chenweihua: 定时任务运维权限（pm:job:manage）
-- 背景：PmAdminController 提供「运行记录查询 / 人工重跑」，属运维动作，只授予超级管理员角色。
-- 幂等：按 perms 存在性判重，重放安全；不写 BEGIN/COMMIT（Flyway 自动包事务）。
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, menu_type, sort, perms, status, del_flag,
                      open_way, create_time)
SELECT 10990, 'PMjobmanage', 1, '', NULL, 'F', 990, 'pm:job:manage', '0', '0', 'self', CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:job:manage');

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.perms = 'pm:job:manage'
  AND NOT EXISTS (
    SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id
  );
