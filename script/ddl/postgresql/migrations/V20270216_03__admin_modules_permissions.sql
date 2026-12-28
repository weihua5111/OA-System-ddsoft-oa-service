-- 20261228-ROOT-MERGE 管理模块（APP-ADMIN / BASIC-SETTINGS）权限码补登
--
-- 问题：
--   1) spec/actions/app.*.json 与 app.classify.*.json 声明权限码 sys:app:add/edit/remove、
--      sys:appClassify:add/remove，控制器 @SaCheckPermission 亦有校验，但 sys_menu 从未登记
--      这些权限码 ⇒ 非超管角色无法被授予，/app-admin 经典接口与 Action 网关均只有超管可用。
--   2) SettingsActionService（settings.config.*）声明权限码 system:user-config:query/save，
--      控制器 @SaCheckPermission 校验，但 sys_menu 同样缺失 ⇒ 非超管调用 settings.config.* 被
--      Action 网关 hasAnyPermission 拒绝。
--
-- 口径（对齐 V20270216_02__im_ai_workspace_permissions.sql 先例）：
--   上述权限属于「管理入口/个人设置入口」权限，默认对启用中的角色开箱可用（管理员可在
--   「系统管理-角色管理」按角色随时收回）；Action 网关自身的风险分级 / HITL / 幂等 /
--   策略内核仍在每次调用时按 Manifest 与 subject 逐次鉴权，不因本迁移放宽。
--   个人设置端口仍强制「仅本人」：只读写当前登录用户自己的配置，跨用户请求拒绝。
--
-- 幂等：menu 按 menu_id / perms 判重；role_menu 按 (role_id, menu_id) 判重；可重放。
-- 不写 BEGIN/COMMIT（Flyway 自动包事务）。

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 1992000000000009201::bigint, '应用新增'::varchar, 1::bigint, ''::varchar, NULL::varchar, '1', '0',
       'F'::varchar, '0', '0', 'sys:app:add'::varchar, '#'::varchar, 1, NOW(),
       '应用管理（/app-admin）新增权限'::varchar, 21, '0', 1
WHERE NOT EXISTS (
  SELECT 1 FROM sys_menu m WHERE m.menu_id = 1992000000000009201 OR m.perms = 'sys:app:add'
);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 1992000000000009202::bigint, '应用编辑'::varchar, 1::bigint, ''::varchar, NULL::varchar, '1', '0',
       'F'::varchar, '0', '0', 'sys:app:edit'::varchar, '#'::varchar, 1, NOW(),
       '应用管理（/app-admin）编辑/启停/列表权限'::varchar, 22, '0', 1
WHERE NOT EXISTS (
  SELECT 1 FROM sys_menu m WHERE m.menu_id = 1992000000000009202 OR m.perms = 'sys:app:edit'
);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 1992000000000009203::bigint, '应用删除'::varchar, 1::bigint, ''::varchar, NULL::varchar, '1', '0',
       'F'::varchar, '0', '0', 'sys:app:remove'::varchar, '#'::varchar, 1, NOW(),
       '应用管理（/app-admin）删除权限（L4 人工审批）'::varchar, 23, '0', 1
WHERE NOT EXISTS (
  SELECT 1 FROM sys_menu m WHERE m.menu_id = 1992000000000009203 OR m.perms = 'sys:app:remove'
);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 1992000000000009204::bigint, '应用分类新增'::varchar, 1::bigint, ''::varchar, NULL::varchar, '1', '0',
       'F'::varchar, '0', '0', 'sys:appClassify:add'::varchar, '#'::varchar, 1, NOW(),
       '应用分类新增/保存权限'::varchar, 24, '0', 1
WHERE NOT EXISTS (
  SELECT 1 FROM sys_menu m WHERE m.menu_id = 1992000000000009204 OR m.perms = 'sys:appClassify:add'
);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 1992000000000009205::bigint, '应用分类删除'::varchar, 1::bigint, ''::varchar, NULL::varchar, '1', '0',
       'F'::varchar, '0', '0', 'sys:appClassify:remove'::varchar, '#'::varchar, 1, NOW(),
       '应用分类删除权限'::varchar, 25, '0', 1
WHERE NOT EXISTS (
  SELECT 1 FROM sys_menu m WHERE m.menu_id = 1992000000000009205 OR m.perms = 'sys:appClassify:remove'
);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 1992000000000009206::bigint, '个人配置查询'::varchar, 1::bigint, ''::varchar, NULL::varchar, '1', '0',
       'F'::varchar, '0', '0', 'system:user-config:query'::varchar, '#'::varchar, 1, NOW(),
       '基础设置（/svc/basic）个人配置查询权限（仅本人）'::varchar, 26, '0', 1
WHERE NOT EXISTS (
  SELECT 1 FROM sys_menu m WHERE m.menu_id = 1992000000000009206 OR m.perms = 'system:user-config:query'
);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 1992000000000009207::bigint, '个人配置保存'::varchar, 1::bigint, ''::varchar, NULL::varchar, '1', '0',
       'F'::varchar, '0', '0', 'system:user-config:save'::varchar, '#'::varchar, 1, NOW(),
       '基础设置（/svc/basic）个人配置保存权限（仅本人）'::varchar, 27, '0', 1
WHERE NOT EXISTS (
  SELECT 1 FROM sys_menu m WHERE m.menu_id = 1992000000000009207 OR m.perms = 'system:user-config:save'
);

-- 默认发放给启用中的角色（管理入口/个人设置入口，可按角色收回）
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
CROSS JOIN sys_menu m
WHERE r.status = '0'
  AND r.del_flag = '0'
  AND m.status = '0'
  AND m.del_flag = '0'
  AND m.perms IN ('sys:app:add', 'sys:app:edit', 'sys:app:remove',
                  'sys:appClassify:add', 'sys:appClassify:remove',
                  'system:user-config:query', 'system:user-config:save')
  AND NOT EXISTS (
    SELECT 1 FROM sys_role_menu rm
    WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id
  );
