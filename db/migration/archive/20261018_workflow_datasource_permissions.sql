-- ============================================================================
-- 20261018-chenweihua：工作流步骤表单数据源权限码种子（M-02 整改配套）
--
-- 背景：
--   docs/20261017-后端全面安全审计报告-合并版-v2.md M-02 确认：
--   /workflow/step-datasource 全类零权限注解，任意登录用户可「保存任意 SQL →
--   按 ID 执行 → 原样取回结果」，等价于一个全库可读的 SQL 执行器；
--   sourceType=2 还是非盲 SSRF 入口。
--
--   代码侧已完成的加固（StepFormDataSourceController / StepFormDataSourceService）：
--     1) 写操作补 workflow:datasource:edit，读操作补 workflow:datasource:query；
--     2) 保存与执行两个时点都做「单条只读 SELECT」校验（SqlSelectGuard）；
--     3) sourceType=2 过统一 SSRF 守卫（SsrfGuard），且不跟随重定向；
--     4) JDBC 执行加 10s 超时与 1000 行上限。
--   本文件只负责把两个权限点登记进 sys_menu，并按角色授权。
--
-- 🔴 上线顺序（重要）：
--   必须先执行本脚本、确认角色绑定结果，再发布带 @SaCheckPermission 的代码。
--   顺序颠倒 = 除超级管理员外所有设计者在发布瞬间 403。
--
-- 约定（与历史迁移一致）：
--   幂等（WHERE NOT EXISTS 按 perms 判重）、事务包裹；
--   menu_type='F'（纯权限点，不新增侧边栏菜单）；
--   menu_id 从 9970 起续排（20261017_recruit_permissions.sql 用到 9967）。
-- ============================================================================

BEGIN;

-- ----------------------------------------------------------------------------
-- 1. 权限点登记
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9970, '数据源查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'workflow:datasource:query', '#', 1, NOW(),
       'StepFormDataSourceController.java GET /list /proc-list /query', 50, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'workflow:datasource:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9971, '数据源配置', 1, '', NULL, '1', '0', 'F', '0', '0', 'workflow:datasource:edit', '#', 1, NOW(),
       'StepFormDataSourceController.java POST /save /batch-save DELETE /{id}', 51, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'workflow:datasource:edit');

-- ----------------------------------------------------------------------------
-- 2. 超级管理员授权（role_id = 1，与历史迁移同口径）
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id IN (9970, 9971)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

-- ----------------------------------------------------------------------------
-- 3. 设计者角色授权 —— 不写死 role_id，按「已有流程建模权限」反查
--
--    为什么不用 role_id：
--      role_id 是各环境自增出来的，dev / 测试 / 生产的同一个「流程管理员」
--      往往不是同一个数字。写死 role_id 的脚本只能在写它的那台机器上正确，
--      换环境要么漏授（设计者 403）要么错授（把权限给了别的角色）。
--
--    为什么不用 role_key：
--      role_key 虽然跨环境稳定，但本仓库没有角色命名规范，
--      线上到底叫 'workflow' / 'designer' / 'pmo' 无法从代码静态判定。
--
--    实际采用：以「已拥有流程建模 / 流程管理入口的角色」为锚点做集合推导——
--      能建模流程的人，就是需要配置步骤数据源的人。这条推导不依赖任何
--      环境相关的字面量，且语义上恰好正确。
--
--    锚点为何不止 flow:model:*：
--      2026-10-18 在 dev 库实测发现，flow:model:edit / flow:model:deploy 虽然被
--      FlowModelController、ModelController 大量 @SaCheckPermission 引用，
--      但 sys_menu 里从未登记过这两个权限码（dev 库 perms 前缀分布中没有 flow:），
--      因此「只按 flow:model:* 推导」在本库永远命中 0 行。
--      这里补上 workflow:formTable:* 与 path/component 含 workflow 的菜单作为
--      并列锚点：它们代表同一批人（能进流程管理后台的人），且在已正常初始化
--      菜单的环境里稳定存在。锚点之间是 OR 关系，任一命中即可。
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id, target.menu_id
FROM sys_role_menu rm
JOIN sys_menu anchor
  ON anchor.menu_id = rm.menu_id
 AND (
      anchor.perms IN ('flow:model:edit', 'flow:model:deploy', 'workflow:admin',
                       'workflow:formTable:list', 'workflow:formTable:migrate')
      OR anchor.path LIKE '%workflow%'
      OR anchor.component LIKE '%workflow%'
     )
JOIN sys_menu target
  ON target.perms IN ('workflow:datasource:query', 'workflow:datasource:edit')
WHERE NOT EXISTS (
    SELECT 1 FROM sys_role_menu exists_rm
    WHERE exists_rm.role_id = rm.role_id AND exists_rm.menu_id = target.menu_id
);

COMMIT;

-- ============================================================================
-- 4. 上线前核对（请逐条执行并把结果贴进变更单）
-- ============================================================================

-- 4.1 两个权限点是否登记成功（期望 2 行）
-- SELECT menu_id, menu_name, perms FROM sys_menu
--  WHERE perms IN ('workflow:datasource:query', 'workflow:datasource:edit');

-- 4.2 哪些角色拿到了权限（期望：至少包含超级管理员与流程设计者角色）
-- SELECT r.role_id, r.role_key, r.role_name, m.perms
--   FROM sys_role_menu rm
--   JOIN sys_role r ON r.role_id = rm.role_id
--   JOIN sys_menu m ON m.menu_id = rm.menu_id
--  WHERE m.perms IN ('workflow:datasource:query', 'workflow:datasource:edit')
--  ORDER BY r.role_id, m.perms;

-- 4.3 若 4.2 结果缺少某个已知的设计者角色，用下面语句按 role_key 补授（改 key 后执行）
-- INSERT INTO sys_role_menu (role_id, menu_id)
-- SELECT r.role_id, m.menu_id
--   FROM sys_role r
--  CROSS JOIN sys_menu m
--  WHERE r.role_key IN ('<设计者role_key>')
--    AND r.del_flag = '0' AND r.status = '0'
--    AND m.perms IN ('workflow:datasource:query', 'workflow:datasource:edit')
--    AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
--                     WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id);

-- 4.4 发布后验证（普通员工令牌应 403，设计者令牌应 200）
--    curl -s -o /dev/null -w '%{http_code}\n' \
--      -H "Authorization: Bearer <普通员工令牌>" \
--      'http://<host>/workflow/step-datasource/list?stepId=probe'
--    # 期望 403
