-- ============================================================================
-- 20261110-chenweihua：OKR 通用关联权限点
--
-- 背景：
--   RelationController（/okr/relation）是独立的一组端点。复用 okr:goal:* 会带来两个方向的错配：
--     ① 过宽：能改目标的人自动能改目标挂出去的项目/合同关联，而关联涉及跨域对象的可见性；
--     ② 过窄：只授予查看权限的角色无法在 OKR 卡片上挂/摘业务对象。
--   故单独成组：
--     okr:relation:list   —— 关联列表
--     okr:relation:add    —— 新增关联（含批量）
--     okr:relation:remove —— 删除关联
--
-- 约定（与 V20261107_02__okr_reply_permissions.sql 同风格）：
--   幂等（WHERE NOT EXISTS 按 perms 判重）、事务包裹；
--   menu_type='F'（纯权限点，不进侧边栏）、parent_id=1；
--   menu_id 取 10320 起（10300-10301 已被 changelog 占用、10310-10312 已被目标回复占用）；
--   sort 接在目标回复的 274 之后。
--
-- 说明：本模块的 OkrPermissionCoverageTest 只校验 Controller 上的注解存在与命名格式，
--   不比对种子文件，因此权限点按迁移规范新建当天文件追加，不回改历史迁移 V20261020_31。
-- ============================================================================

BEGIN;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10320, 'OKR关联查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:relation:list', '#', 1, NOW(), 'OKR 目标/关键结果的通用关联列表', 275, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:relation:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10321, 'OKR关联新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:relation:add', '#', 1, NOW(), 'OKR 新增关联（单条/批量）', 276, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:relation:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10322, 'OKR关联删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:relation:remove', '#', 1, NOW(), 'OKR 删除关联', 277, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:relation:remove');

-- ----------------------------------------------------------------------------
-- 角色绑定
-- ① 超级管理员 role_id=1（与既有 OKR 权限点同口径）；
-- ② 已持有 okr:goal:list 的角色同步补 okr:relation:list ——
--    关联面板挂在目标/KR 详情页上，这批人本来就能看详情，不补会让面板整体 403；
--    写权限（add/remove）不参与继承：挂/摘业务对象需要显式授予。
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id IN (10320, 10321, 10322)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT src.role_id, 10320
FROM sys_role_menu src
WHERE src.menu_id = (SELECT menu_id FROM sys_menu WHERE perms = 'okr:goal:list')
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = src.role_id AND rm.menu_id = 10320);

-- ----------------------------------------------------------------------------
-- 迁移后自检：三个权限点必须存在且已绑定超级管理员，否则回滚
-- ----------------------------------------------------------------------------
DO $$
DECLARE
    v_perm_cnt int;
    v_bind_cnt int;
BEGIN
    SELECT count(*) INTO v_perm_cnt
    FROM sys_menu
    WHERE perms IN ('okr:relation:list', 'okr:relation:add', 'okr:relation:remove');
    IF v_perm_cnt <> 3 THEN
        RAISE EXCEPTION 'okr relation 权限点种子失败：期望 3 条，实际 % 条', v_perm_cnt;
    END IF;

    SELECT count(*) INTO v_bind_cnt
    FROM sys_role_menu rm
             JOIN sys_menu m ON m.menu_id = rm.menu_id
    WHERE rm.role_id = 1
      AND m.perms IN ('okr:relation:list', 'okr:relation:add', 'okr:relation:remove');
    IF v_bind_cnt <> 3 THEN
        RAISE EXCEPTION 'okr relation 权限点未绑定超级管理员：期望 3 条，实际 % 条', v_bind_cnt;
    END IF;
END
$$;

COMMIT;
