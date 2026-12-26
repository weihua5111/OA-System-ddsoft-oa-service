-- 20261226-chenweihua Action 网关调用权限码补全
-- ActionGatewayController#invoke 校验 system:action:invoke，但 sys_menu 与既有迁移均未登记该权限码，
-- 非超管角色无法被授予动作调用权限。挂在「参数设置」(menu_id=106) 按钮下，由管理员按角色授予。
-- 幂等：menu_id 或 perms 已存在时跳过；不覆盖后台已调整的数据。
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 1992000000000009001::bigint, '动作调用'::varchar, 106::bigint, ''::varchar, NULL::varchar, '1', '0',
       'F'::varchar, '0', '0', 'system:action:invoke'::varchar, '#'::varchar, 1, NOW(),
       'Action 网关调用（POST /action/invoke）'::varchar, 10, '0', 1
WHERE NOT EXISTS (
  SELECT 1 FROM sys_menu m WHERE m.menu_id = 1992000000000009001 OR m.perms = 'system:action:invoke'
);
