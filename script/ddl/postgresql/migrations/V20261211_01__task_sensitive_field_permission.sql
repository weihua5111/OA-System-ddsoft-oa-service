-- T2.2 决议B（只拆字段遮蔽）：把「敏感字段可见」从数据范围里拆出来，成为独立权限项
--
-- 背景：OaTaskPermServiceImpl.canViewField 原先写的是 "all".equals(resolveKind())，
-- 即从角色的数据范围推导。后果是管理员在后台把某角色数据范围从「本部门」改成「全部」，
-- 会连带让他看到 cost / actualHours / project 三列。
-- 业务上存在「跨部门协调员要看全公司任务、但不该看成本」这类人，
-- 两件事绑在一个开关上表达不了（用户 2026-12-11 确认拆开）。
--
-- 监控页特权与分享特权仍跟随数据范围，本次不动——那两件事的语义确实是管辖范围。
--
-- 为什么要带授权语句：拆开后，原先靠「数据范围=全部」看到成本的人会突然看不到。
-- 所以把新权限授予当前 data_scope='1'（全部数据权限）的角色，保证平移不丢权限；
-- 之后管理员可以单独收回某角色的敏感字段权限，而不影响它能看哪些任务。

-- 1. 权限项（按钮级，挂在任务菜单下，与既有 task:* 权限同结构）
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11090, '任务敏感字段查看', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:sensitive:view', '#', 1, NOW(),
       '成本/实际工时/所属项目的可见性，与数据范围解耦', 90, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:sensitive:view');

-- 2. 平移授权：当前拥有「全部数据权限」的角色继续能看敏感字段。
--    只按 data_scope 判定，不写死 role_id —— 各环境的角色 id 不一样。
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
CROSS JOIN sys_menu m
WHERE r.data_scope = '1'
  AND r.del_flag = '0'
  AND m.perms = 'task:sensitive:view'
  AND NOT EXISTS (
        SELECT 1 FROM sys_role_menu rm
        WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id
  );
