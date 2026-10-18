-- ============================================================================
-- 20261018-chenweihua：OA 任务权限码种子（M-6 整改配套）
--
-- 背景：
--   docs/20261017-安全审计报告-全量复核与盲区补扫.md M-6 确认：
--   OaTaskController（/fe/oa/task）16 个端点零权限注解，任意登录用户均可调。
--   当前 Service 仍是 log.info 桩实现（返回空列表 / null / 随机 UUID，不碰数据），
--   补注解不会造成可观测的功能损失；但桩一旦补实，没有权限码就直接等于
--   一个「登录即可全量增删改工单」的接口，因此在补实之前先把权限立住。
--
--   代码侧已完成的加固（OaTaskController）：读方法 oa:task:query、
--   新增 oa:task:add、修改 oa:task:edit、删除 oa:task:remove。
--   本文件只负责把这些权限点登记进 sys_menu 并按角色授权。
--
-- 🔴 上线顺序（重要）：
--   必须先执行本脚本、确认角色绑定结果，再发布带 @SaCheckPermission 的代码。
--   顺序颠倒 = 除超级管理员外所有能进 OA 模块的人发布瞬间 403。
--
-- 约定（与 V20261020_34__workflow_datasource_permissions.sql 一致）：
--   幂等（WHERE NOT EXISTS 按 perms 判重）、事务包裹；
--   menu_type='F'（纯权限点，不新增侧边栏菜单）；
--   menu_id 取 9975-9978。**不要顺排到 9980**：dev 库实测 9980-9996 已被
--   carousel / ebook / questionnaire / vote / wiki / file:permission / report
--   等权限点占用，硬写会直接撞 sys_menu_pk。可用
--   SELECT menu_id FROM sys_menu WHERE menu_id BETWEEN 9960 AND 9999 ORDER BY menu_id;
--   复核空闲段后再落号。
-- ============================================================================

BEGIN;

-- ----------------------------------------------------------------------------
-- 1. 权限点登记
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9975, 'OA任务查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:query', '#', 1, NOW(),
       'OaTaskController.java GET /list /{id} /count /statistics /month /view/tree /stages 与 POST /listNum', 60, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9976, 'OA任务新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:add', '#', 1, NOW(),
       'OaTaskController.java POST / 与 POST /stages', 61, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9977, 'OA任务修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:edit', '#', 1, NOW(),
       'OaTaskController.java PUT /{id} /{id}/status /{id}/finish 与 PUT /stages/{id}', 62, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9978, 'OA任务删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:remove', '#', 1, NOW(),
       'OaTaskController.java DELETE /{id} 与 DELETE /stages/{id}', 63, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:remove');

-- ----------------------------------------------------------------------------
-- 2. 超级管理员授权（role_id = 1，与历史迁移同口径）
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id IN (9975, 9976, 9977, 9978)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

-- ----------------------------------------------------------------------------
-- 3. 其他角色授权 —— 不写死 role_id，按「已能进 OA 项目」反查
--
--    锚点选择：oa:project:member（已存在于 sys_menu，实测仅 superadmin 持有，
--    但在已正常初始化菜单的环境里代表「项目管理/PMO」这一类角色），
--    以及路径或组件名含 oa/project 的菜单。锚点之间是 OR 关系。
--
--    这里刻意**不下推写权限**：createStage / updateStage / deleteStage 属于
--    项目结构变更，只有项目管理角色才该拿到。普通成员的任务读写如果后续
--    需要放开，请单独在页面上按角色授权，不要在这里全量下发。
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id, target.menu_id
FROM sys_role_menu rm
JOIN sys_menu anchor
  ON anchor.menu_id = rm.menu_id
 AND (
      anchor.perms = 'oa:project:member'
      OR anchor.path LIKE '%oa/project%'
      OR anchor.component LIKE '%oa/project%'
     )
JOIN sys_menu target
  ON target.perms IN ('oa:task:query', 'oa:task:add', 'oa:task:edit', 'oa:task:remove')
WHERE NOT EXISTS (
    SELECT 1 FROM sys_role_menu exists_rm
    WHERE exists_rm.role_id = rm.role_id AND exists_rm.menu_id = target.menu_id
);

COMMIT;

-- ============================================================================
-- 4. 上线前核对（请逐条执行并把结果贴进变更单）
-- ============================================================================

-- 4.1 四个权限点是否登记成功（期望 4 行）
-- SELECT menu_id, menu_name, perms FROM sys_menu
--  WHERE perms LIKE 'oa:task:%' ORDER BY menu_id;

-- 4.2 哪些角色拿到了权限（期望：至少包含超级管理员与项目管理角色）
-- SELECT r.role_id, r.role_key, r.role_name, m.perms
--   FROM sys_role_menu rm
--   JOIN sys_role r ON r.role_id = rm.role_id
--   JOIN sys_menu m ON m.menu_id = rm.menu_id
--  WHERE m.perms LIKE 'oa:task:%'
--  ORDER BY r.role_id, m.perms;

-- 4.3 若 4.2 结果缺少某个已知角色，用下面语句按 role_key 补授（改 key 后执行）
-- INSERT INTO sys_role_menu (role_id, menu_id)
-- SELECT r.role_id, m.menu_id
--   FROM sys_role r
--  CROSS JOIN sys_menu m
--  WHERE r.role_key IN ('<项目管理role_key>')
--    AND r.del_flag = '0' AND r.status = '0'
--    AND m.perms LIKE 'oa:task:%'
--    AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
--                     WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id);

-- 4.4 发布后验证（普通员工令牌应 403，项目管理令牌应 200）
--    curl -s -o /dev/null -w '%{http_code}\n' \
--      -H "Authorization: Bearer <普通员工令牌>" \
--      'http://<host>/fe/oa/task/list'
--    # 期望 403
