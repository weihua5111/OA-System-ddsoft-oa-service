-- 20261003-chenweihua：Avue 可视化表格（配置器 + 运行时数据）权限码种子
-- 背景：AvueConfigController 此前没有任何权限注解，/avue/config/* 对已登录用户全开；
--       本次新增的 /avue/meta/** /avue/binding/** /avue/data/** 又带上了 avue:crud:* 等注解，
--       未在 sys_menu 登记前，除超管外任何角色都拿不到这些功能。
-- 约定：与 20261002_sys_icon_permissions.sql 同风格——幂等（WHERE NOT EXISTS）、事务包裹；
--       全部 menu_type='F'（纯权限点，不新增侧边栏菜单、不改现有界面）；
--       menu_id 取 9621-9628（9xxx 区间已被占用的是 9000/9601/9602/9611-9615）；
--       超级管理员 role_id=1 同步绑定。

BEGIN;

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9621, 'Avue配置查询', 1, '', NULL, '1', '0',
       'F', '0', '0', 'avue:config:query', '#', 1, NOW(),
       'Avue表格配置与字段来源查询', 101, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'avue:config:query');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9622, 'Avue配置新增', 1, '', NULL, '1', '0',
       'F', '0', '0', 'avue:config:add', '#', 1, NOW(),
       'Avue表格配置新增', 102, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'avue:config:add');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9623, 'Avue配置修改', 1, '', NULL, '1', '0',
       'F', '0', '0', 'avue:config:edit', '#', 1, NOW(),
       'Avue表格配置修改与保存', 103, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'avue:config:edit');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9624, 'Avue配置删除', 1, '', NULL, '1', '0',
       'F', '0', '0', 'avue:config:remove', '#', 1, NOW(),
       'Avue表格配置删除', 104, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'avue:config:remove');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9625, 'Avue数据查询', 1, '', NULL, '1', '0',
       'F', '0', '0', 'avue:crud:query', '#', 1, NOW(),
       'Avue表格运行时数据查询', 105, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'avue:crud:query');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9626, 'Avue数据新增', 1, '', NULL, '1', '0',
       'F', '0', '0', 'avue:crud:add', '#', 1, NOW(),
       'Avue表格新建（含自由流提交与流程发起）', 106, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'avue:crud:add');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9627, 'Avue数据修改', 1, '', NULL, '1', '0',
       'F', '0', '0', 'avue:crud:edit', '#', 1, NOW(),
       'Avue表格数据修改', 107, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'avue:crud:edit');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9628, 'Avue数据删除', 1, '', NULL, '1', '0',
       'F', '0', '0', 'avue:crud:remove', '#', 1, NOW(),
       'Avue表格数据删除', 108, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'avue:crud:remove');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9629, 'Avue数据绑定', 1, '', NULL, '1', '0',
       'F', '0', '0', 'avue:binding:edit', '#', 1, NOW(),
       'Avue表格与表单/流程步骤的绑定配置', 109, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'avue:binding:edit');

-- 超级管理员 role_id=1 绑定（若已有则跳过）
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 9621 AND 9629
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

COMMIT;
