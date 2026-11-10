-- ============================================================================
-- 20261110-chenweihua：OKR 报告权限点
--
-- 背景：
--   ReportController（/okr/report）是一组独立端点，理由与 V20261110_03 里 okr:relation:* 单独成组
--   完全一样：复用 okr:goal:* 会双向错配 —— 能改目标的人不该自动能改别人目标下的报告正文，
--   而只有查看权限的角色又写不了自己的日报。权限点：
--     okr:report:list   —— 报告列表 / 详情
--     okr:report:add    —— 新建报告
--     okr:report:edit   —— 修改报告、草稿提交
--     okr:report:remove —— 删除报告
--
-- 约定（与 V20261110_03__okr_relation_permissions.sql 同风格）：
--   幂等（WHERE NOT EXISTS 按 perms 判重）、事务包裹；
--   menu_type='F'（纯权限点，不进侧边栏）、parent_id=1；
--   menu_id 取 10330 起（10320-10322 已被 okr:relation:* 占用，全库检索 1033x 无冲突）；
--   sort 接在 okr:relation:* 的 277 之后，从 278 起。
--
-- 说明：写动作不复用 okr:report:list，否则等于没有权限（OkrPermissionCoverageTest 有这条检查）。
-- ============================================================================

BEGIN;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10330, 'OKR报告查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:report:list', '#', 1, NOW(), 'OKR 日报/周报/月报/复盘的列表与详情', 278, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:report:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10331, 'OKR报告新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:report:add', '#', 1, NOW(), 'OKR 新建报告（默认草稿）', 279, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:report:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10332, 'OKR报告修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:report:edit', '#', 1, NOW(), 'OKR 修改报告与草稿提交', 280, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:report:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10333, 'OKR报告删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:report:remove', '#', 1, NOW(), 'OKR 删除报告', 281, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:report:remove');

-- ----------------------------------------------------------------------------
-- 角色绑定
-- ① 超级管理员 role_id=1（与既有 OKR 权限点同口径）；
-- ② 已持有 okr:goal:list 的角色同步补 okr:report:list ——
--    报告面板挂在目标/KR 详情页上，这批人本来就能看详情，不补会让面板整体 403；
--    写权限（add/edit/remove）不参与继承：写别人的目标下的报告需要显式授予。
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id IN (10330, 10331, 10332, 10333)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT src.role_id, 10330
FROM sys_role_menu src
WHERE src.menu_id = (SELECT menu_id FROM sys_menu WHERE perms = 'okr:goal:list')
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = src.role_id AND rm.menu_id = 10330);

-- ----------------------------------------------------------------------------
-- 迁移后自检：四个权限点必须存在且已绑定超级管理员，否则回滚
-- ----------------------------------------------------------------------------
DO $$
DECLARE
    v_perm_cnt int;
    v_bind_cnt int;
BEGIN
    SELECT count(*) INTO v_perm_cnt
    FROM sys_menu
    WHERE perms IN ('okr:report:list', 'okr:report:add', 'okr:report:edit', 'okr:report:remove');
    IF v_perm_cnt <> 4 THEN
        RAISE EXCEPTION 'okr report 权限点种子失败：期望 4 条，实际 % 条', v_perm_cnt;
    END IF;

    SELECT count(*) INTO v_bind_cnt
    FROM sys_role_menu rm
             JOIN sys_menu m ON m.menu_id = rm.menu_id
    WHERE rm.role_id = 1
      AND m.perms IN ('okr:report:list', 'okr:report:add', 'okr:report:edit', 'okr:report:remove');
    IF v_bind_cnt <> 4 THEN
        RAISE EXCEPTION 'okr report 权限点未绑定超级管理员：期望 4 条，实际 % 条', v_bind_cnt;
    END IF;
END
$$;

COMMIT;
