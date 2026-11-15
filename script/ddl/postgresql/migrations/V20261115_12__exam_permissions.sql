-- 20261115-chenweihua：考试管理系统权限码种子（决策 E1 后端落地，企业级越权防护）。
-- 背景：ExamController 原仅 @SaCheckLogin，对已登录用户全开；本次补 @SaCheckPermission 注解，
--       未在 sys_menu 登记前除超管外任何角色拿不到这些功能。
-- 约定：与 V20261020_28__avue_permissions.sql 同风格——幂等（WHERE NOT EXISTS）、事务包裹；
--       全部 menu_type='F'（纯权限点，不新增侧边栏菜单）；menu_id 取 9671-9675（9670 已占用）；
--       超级管理员 role_id=1 同步绑定。

BEGIN;

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9671, '考试管理查询', 1, '', NULL, '1', '0',
       'F', '0', '0', 'exam:manage:query', '#', 1, NOW(),
       '考试题库/试卷/考试/成绩/统计查询', 101, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'exam:manage:query');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9672, '考试管理新增', 1, '', NULL, '1', '0',
       'F', '0', '0', 'exam:manage:add', '#', 1, NOW(),
       '考试题库/试卷/考试/考生新增', 102, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'exam:manage:add');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9673, '考试管理修改', 1, '', NULL, '1', '0',
       'F', '0', '0', 'exam:manage:edit', '#', 1, NOW(),
       '考试编辑/发布/流转/阅卷/成绩发布/申诉复核', 103, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'exam:manage:edit');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9674, '考试管理删除', 1, '', NULL, '1', '0',
       'F', '0', '0', 'exam:manage:remove', '#', 1, NOW(),
       '考试题库/试卷/考试/考生删除', 104, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'exam:manage:remove');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9675, '考试参加', 1, '', NULL, '1', '0',
       'F', '0', '0', 'exam:take:answer', '#', 1, NOW(),
       '考生入场/答题/标记/交卷/申诉提交', 105, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'exam:take:answer');

-- 超级管理员 role_id=1 绑定（若已有则跳过）
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 9671 AND 9675
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

COMMIT;