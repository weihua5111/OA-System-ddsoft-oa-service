-- ============================================================================
-- 20261107-chenweihua：OKR 目标回复独立权限点
--
-- 背景：
--   ObjectiveReplyController 新增的三个端点若复用 okr:goal:*，
--   会出现「能改目标的人才能回复」的过宽授权，以及「只读成员无法参与讨论」的过窄授权。
--   回复是独立业务动作，单独成组：
--     okr:reply:list   —— 回复列表
--     okr:reply:add    —— 新增回复
--     okr:reply:remove —— 删除回复（服务层再校验仅本人/目标相关人可删）
--
-- 约定（与 V20261106_01__okr_changelog_permissions.sql 同风格）：
--   幂等（WHERE NOT EXISTS 按 perms 判重）、事务包裹；
--   menu_type='F'（纯权限点，不进侧边栏）；
--   menu_id 取 10310 起（10300-10301 已被 changelog 占用）。
-- ============================================================================

BEGIN;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10310, 'OKR目标回复查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:reply:list', '#', 1, NOW(), 'OKR 目标回复列表', 272, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:reply:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10311, 'OKR目标回复新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:reply:add', '#', 1, NOW(), 'OKR 目标回复新增', 273, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:reply:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10312, 'OKR目标回复删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:reply:remove', '#', 1, NOW(), 'OKR 目标回复删除', 274, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:reply:remove');

-- ----------------------------------------------------------------------------
-- 角色绑定
-- ① 超级管理员 role_id=1（与既有 OKR 权限点同口径）；
-- ② 已经持有 okr:goal:list 的角色同步补上 okr:reply:list——
--    这批人原本就能看目标，不补会让他们的回复面板整体 403；
--    写权限（add/remove）不参与继承：发言与删帖需要显式授予。
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id IN (10310, 10311, 10312)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT src.role_id, 10310
FROM sys_role_menu src
WHERE src.menu_id = (SELECT menu_id FROM sys_menu WHERE perms = 'okr:goal:list')
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = src.role_id AND rm.menu_id = 10310);

-- ----------------------------------------------------------------------------
-- 迁移后自检：三个权限点必须存在且已绑定超管，否则回滚
-- ----------------------------------------------------------------------------
DO $$
DECLARE
    v_perm_cnt int;
    v_bind_cnt int;
BEGIN
    SELECT count(*) INTO v_perm_cnt
    FROM sys_menu
    WHERE perms IN ('okr:reply:list', 'okr:reply:add', 'okr:reply:remove');
    IF v_perm_cnt <> 3 THEN
        RAISE EXCEPTION 'okr reply 权限点种子失败：期望 3 条，实际 % 条', v_perm_cnt;
    END IF;

    SELECT count(*) INTO v_bind_cnt
    FROM sys_role_menu rm
             JOIN sys_menu m ON m.menu_id = rm.menu_id
    WHERE rm.role_id = 1
      AND m.perms IN ('okr:reply:list', 'okr:reply:add', 'okr:reply:remove');
    IF v_bind_cnt <> 3 THEN
        RAISE EXCEPTION 'okr reply 权限点未绑定超级管理员：期望 3 条，实际 % 条', v_bind_cnt;
    END IF;
END
$$;

COMMIT;
