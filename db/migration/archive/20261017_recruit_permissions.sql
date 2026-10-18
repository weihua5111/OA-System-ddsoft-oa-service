-- ============================================================================
-- 20261017-chenweihua：招聘与 OA 项目成员模块权限码种子（F-08/F-09/F-10 整改配套）
--
-- 背景：
--   2026-10-17 安全审计（docs/20261017-后端安全审计报告.md F-08~F-10）确认：
--   /fe/oa/recruit/resume、/fe/oa/recruit/post、/fe/oa/recruit/interview、
--   /fe/oa/project 成员变更接口此前只依赖登录态，任意登录用户可读写删他人简历/招聘信息，
--   且 sys_menu 无对应权限登记。本轮已为端点补 @SaCheckPermission / 归属校验，
--   本文件按 20261010_okr_permissions.sql 同款约定登记权限点。
--
-- 约定（与历史迁移一致）：
--   幂等（WHERE NOT EXISTS 按 perms 判重）、事务包裹；
--   全部 menu_type='F'（纯权限点，不新增侧边栏菜单、不改现有界面）；
--   menu_id 从 9955 起续排（20261017_oa_c_permissions.sql 用到 9954）；
--   超级管理员 role_id=1 同步绑定；
--   业务角色授权见文件末尾第 2 段：按「已有招聘/项目页面可见性」反查，不写死 role_id。
-- ============================================================================

BEGIN;

-- ----------------------------------------------------------------------------
-- recruit:resume:* 权限点（F-08 简历管理，含 PII 归属校验）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9955, '简历查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'recruit:resume:query', '#', 1, NOW(), 'ResumeController.java /list /detail /statistics /post/{postId}', 10, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'recruit:resume:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9956, '简历修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'recruit:resume:edit', '#', 1, NOW(), 'ResumeController.java /update', 11, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'recruit:resume:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9957, '简历删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'recruit:resume:remove', '#', 1, NOW(), 'ResumeController.java /{id}', 12, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'recruit:resume:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9958, '简历审核', 1, '', NULL, '1', '0', 'F', '0', '0', 'recruit:resume:audit', '#', 1, NOW(), 'ResumeController.java /{id}/audit', 13, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'recruit:resume:audit');

-- ----------------------------------------------------------------------------
-- recruit:post:* 权限点（F-10 招聘信息）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9959, '招聘信息查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'recruit:post:query', '#', 1, NOW(), 'RecruitPostController.java /list /{id}', 20, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'recruit:post:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9960, '招聘信息新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'recruit:post:add', '#', 1, NOW(), 'RecruitPostController.java POST /', 21, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'recruit:post:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9961, '招聘信息修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'recruit:post:edit', '#', 1, NOW(), 'RecruitPostController.java PUT / /{id}/status', 22, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'recruit:post:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9962, '招聘信息删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'recruit:post:remove', '#', 1, NOW(), 'RecruitPostController.java /{id} /batch', 23, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'recruit:post:remove');

-- ----------------------------------------------------------------------------
-- recruit:interview:* 权限点（F-10 面试安排）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9963, '面试查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'recruit:interview:query', '#', 1, NOW(), 'InterviewController.java /list /{id} /resume/{id} /interviewer/{id} /pending', 30, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'recruit:interview:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9964, '面试安排新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'recruit:interview:add', '#', 1, NOW(), 'InterviewController.java POST /', 31, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'recruit:interview:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9965, '面试安排修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'recruit:interview:edit', '#', 1, NOW(), 'InterviewController.java PUT / /{id}/result', 32, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'recruit:interview:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9966, '面试安排删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'recruit:interview:remove', '#', 1, NOW(), 'InterviewController.java /{id}', 33, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'recruit:interview:remove');

-- ----------------------------------------------------------------------------
-- oa:project:member 权限点（F-09 项目成员变更，项目负责人自动豁免）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9967, '项目成员管理', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:project:member', '#', 1, NOW(), 'OaProjectController.java /member（项目负责人自动放行，无需授权）', 40, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:project:member');

-- ----------------------------------------------------------------------------
-- 超级管理员 role_id=1 绑定（若已有则跳过）
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 9955 AND 9967
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

-- ----------------------------------------------------------------------------
-- 第 2 段：HR / PMO 业务角色授权（不写死 role_id）
--
-- 为什么不用 role_id：
--   role_id 是各环境自增出来的。dev 里的「HR」是 3，生产里可能是 7。
--   写死数字的脚本只对写它的那台机器成立，换环境要么漏授（HR 全员 403），
--   要么把权限错授给同号的其他角色（更糟：越权）。
--
-- 为什么不用 role_key：
--   role_key 跨环境稳定，但本仓库没有角色命名规范，线上到底叫
--   'hr' / 'hrm' / 'recruiter' 无法从代码静态判定，猜错同样是漏授。
--
-- 实际采用：以「能看到招聘页面 / 项目页面的角色」为锚点做集合推导。
--   前端路由固定为 /recruit 与 /oa/oa/project（src/router/elegant/routes.ts），
--   sys_menu 里能打开这两个页面的角色，就是真正使用招聘与项目管理的人。
--   这条推导不依赖任何环境相关的字面量，语义上也恰好正确：
--   「能进招聘页面的人 = 需要招聘接口权限的人」。
-- ----------------------------------------------------------------------------

-- 2.1 招聘域：recruit:resume / post / interview（9955~9966）
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id, target.menu_id
FROM sys_menu anchor
JOIN sys_role_menu rm ON rm.menu_id = anchor.menu_id
JOIN sys_menu target ON target.menu_id BETWEEN 9955 AND 9966
WHERE (anchor.path LIKE '/recruit%' OR anchor.component LIKE '%recruit%')
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu exists_rm
      WHERE exists_rm.role_id = rm.role_id AND exists_rm.menu_id = target.menu_id
  );

-- 2.2 项目成员管理：oa:project:member（9967）
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id, target.menu_id
FROM sys_menu anchor
JOIN sys_role_menu rm ON rm.menu_id = anchor.menu_id
JOIN sys_menu target ON target.menu_id = 9967
WHERE (anchor.path LIKE '/oa/oa/project%' OR anchor.path LIKE '/oa/project%'
       OR anchor.component LIKE '%oa_project%' OR anchor.component LIKE '%oaproject%')
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu exists_rm
      WHERE exists_rm.role_id = rm.role_id AND exists_rm.menu_id = target.menu_id
  );

COMMIT;

-- ============================================================================
-- 第 3 段：上线前核对（请逐条执行并把结果贴进变更单）
-- ============================================================================

-- 3.1 权限点是否登记完整（期望 13 行：9955~9967）
-- SELECT menu_id, menu_name, perms FROM sys_menu
--  WHERE menu_id BETWEEN 9955 AND 9967 ORDER BY menu_id;

-- 3.2 授权结果（期望：超级管理员 + HR 角色 + 项目管理角色）
-- SELECT r.role_id, r.role_key, r.role_name, COUNT(*) AS perm_cnt
--   FROM sys_role_menu rm
--   JOIN sys_role r ON r.role_id = rm.role_id
--  WHERE rm.menu_id BETWEEN 9955 AND 9967
--  GROUP BY r.role_id, r.role_key, r.role_name ORDER BY r.role_id;

-- 3.3 反向核对：哪些角色能进招聘页面、却没拿到招聘权限（期望 0 行）
-- SELECT DISTINCT r.role_id, r.role_key, r.role_name
--   FROM sys_menu anchor
--   JOIN sys_role_menu rm ON rm.menu_id = anchor.menu_id
--   JOIN sys_role r ON r.role_id = rm.role_id
--  WHERE (anchor.path LIKE '/recruit%' OR anchor.component LIKE '%recruit%')
--    AND NOT EXISTS (SELECT 1 FROM sys_role_menu x
--                     WHERE x.role_id = rm.role_id AND x.menu_id = 9955);

-- 3.4 若 3.3 有结果，或线上角色命名已知，按 role_key 精确补授（改 key 后执行）
-- INSERT INTO sys_role_menu (role_id, menu_id)
-- SELECT r.role_id, m.menu_id
--   FROM sys_role r
--  CROSS JOIN sys_menu m
--  WHERE r.role_key IN ('<HR角色role_key>')
--    AND r.del_flag = '0' AND r.status = '0'
--    AND m.menu_id BETWEEN 9955 AND 9966
--    AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
--                     WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id);

-- 3.5 发布后验证（HR 令牌 200，普通员工令牌 403）
--    curl -s -o /dev/null -w '%{http_code}\n' \
--      -H "Authorization: Bearer <HR令牌>" \
--      'http://<host>/fe/oa/recruit/resume/list?pageNum=1&pageSize=10'
--    # 期望 200；换成普通员工令牌期望 403

