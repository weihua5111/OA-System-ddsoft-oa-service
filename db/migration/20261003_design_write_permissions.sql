-- 表单设计 / 设计器 写接口的权限码种子
-- 背景：这几个 Controller 此前只依赖全局登录拦截器（部分方法额外标了 @SaCheckLogin），
--       即"任何已登录用户都能写"。而它们保存的内容会被前端以 eval / new Function 执行：
--         表单设计内容 → 宏控件回调脚本（macroCommon.eval）
--         设计页面/全量设计数据 → 事件动作表达式（useEventExecutor 的 new Function）
--       也就是说"能写设计"等价于"能在其他用户的浏览器里执行 JS"，必须收口到授权角色。
-- 取舍：只给写操作加门禁。getFormContent / getFormFields / getDesignPage 等读接口
--       同时被流程表单渲染等普通业务页面调用，加权限码会导致全员打不开表单，故保持原状。
-- 约定：与 20261003_chenweihua_avue_permissions.sql 同风格——幂等（WHERE NOT EXISTS）、事务包裹；
--       全部 menu_type='F'（纯权限点，不改侧边栏与现有界面）；
--       menu_id 取 9632-9640（9621-9631 已被 avue 权限点占用）；超级管理员 role_id=1 同步绑定。

BEGIN;

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9632, '表单设计保存', 1, '', NULL, '1', '0',
       'F', '0', '0', 'form:design:save', '#', 1, NOW(),
       '表单基本信息与内容保存（内容含宏控件回调脚本，前端 eval 执行）', 111, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'form:design:save');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9633, '表单设计删除', 1, '', NULL, '1', '0',
       'F', '0', '0', 'form:design:remove', '#', 1, NOW(),
       '表单与表单内容删除', 112, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'form:design:remove');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9634, '表单发布下线', 1, '', NULL, '1', '0',
       'F', '0', '0', 'form:design:publish', '#', 1, NOW(),
       '表单发布与下线（发布后脚本影响全部填表人）', 113, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'form:design:publish');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9635, '设计页面保存', 1, '', NULL, '1', '0',
       'F', '0', '0', 'design:page:save', '#', 1, NOW(),
       '设计页面与版本快照保存（含事件动作脚本）', 114, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'design:page:save');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9636, '设计页面删除', 1, '', NULL, '1', '0',
       'F', '0', '0', 'design:page:remove', '#', 1, NOW(),
       '设计页面与版本删除', 115, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'design:page:remove');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9637, '设计数据保存', 1, '', NULL, '1', '0',
       'F', '0', '0', 'design:data:save', '#', 1, NOW(),
       '全量设计数据保存（templates/globalSettings/userPreferences）', 116, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'design:data:save');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9638, '设计菜单设置', 1, '', NULL, '1', '0',
       'F', '0', '0', 'design:menu:edit', '#', 1, NOW(),
       '设计入口菜单指向设置，影响全员设计入口', 117, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'design:menu:edit');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9639, '设计模板保存', 1, '', NULL, '1', '0',
       'F', '0', '0', 'design:template:save', '#', 1, NOW(),
       '设计模板保存（公开模板会被他人套用）', 118, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'design:template:save');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9640, '设计模板删除', 1, '', NULL, '1', '0',
       'F', '0', '0', 'design:template:remove', '#', 1, NOW(),
       '设计模板删除', 119, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'design:template:remove');

-- 超级管理员 role_id=1 绑定（若已有则跳过）
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 9632 AND 9640
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

COMMIT;
