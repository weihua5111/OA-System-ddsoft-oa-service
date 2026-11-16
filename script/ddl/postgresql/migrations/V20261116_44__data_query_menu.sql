-- ============================================================================
-- V20261116_44 数据查询系统：权限点 + 超管绑定
--
-- 依据：V20261116_43（DDL）+ 本模块 Controller 的 @SaCheckPermission 取值。
-- 约定（与 V20261116_29 同风格）：
--   幂等（WHERE NOT EXISTS 按 perms 判重）；
--   不写 BEGIN/COMMIT（Flyway 自动包事务）；
--   全部 menu_type='F'（纯权限点，不新增侧边栏菜单——侧边栏由前端
--   customRoutes + meta.title 声明，见 oa-web src/router/routes/index.ts）；
--   menu_id 12218 起（现存最大 12217），sort 618 起；
--   超级管理员 role_id=1 同步绑定。
-- ============================================================================

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12218, '数据查询列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'dataquery:manage:list', '#', 1, NOW(), '数据查询系统 列表/日志', 618, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'dataquery:manage:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12219, '数据查询详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'dataquery:manage:query', '#', 1, NOW(), '数据查询系统 详情', 619, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'dataquery:manage:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12220, '数据查询新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'dataquery:manage:add', '#', 1, NOW(), '数据查询系统 新增（含表格预解析）', 620, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'dataquery:manage:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12221, '数据查询修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'dataquery:manage:edit', '#', 1, NOW(), '数据查询系统 编辑/启停用', 621, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'dataquery:manage:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12222, '数据查询删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'dataquery:manage:remove', '#', 1, NOW(), '数据查询系统 删除', 622, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'dataquery:manage:remove');

-- 超级管理员绑定（role_id=1）
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 12218 AND 12222
  AND EXISTS (SELECT 1 FROM sys_role r WHERE r.role_id = 1 AND r.del_flag = '0')
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id
  );
