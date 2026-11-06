-- ============================================================================
-- 20261106-chenweihua：OKR 变更留痕（changelog）独立权限点
--
-- 背景：
--   ChangeLogController 的 4 个端点此前全部复用 okr:cycle:query。
--   其中 POST /okr/changelog（20261104 补的「手动补记」）是写操作，
--   用只读权限守护等于「能看留痕的人就能伪造留痕」——留痕是审计证据，
--   一旦被前端随意写入就失去全部价值。
--   OkrPermissionCoverageTest#writeEndpointsMustNotUseListPermission 已就此报红。
--
-- 处置：
--   把留痕域从「周期配置权限」里拆出来单独成组：
--     okr:changelog:list —— 三个只读端点（分页 / 历史 / 周期全量）
--     okr:changelog:add  —— 手动补记（目标放弃、阻塞升级等非新建操作）
--   读端点原先挂在 okr:cycle:query 上，实际语义是「看某张目标改过什么」，
--   与「看周期配置」无关，拆分后授权粒度才正确。
--
-- 约定（与 V20261020_31__okr_permissions.sql 同风格）：
--   幂等（WHERE NOT EXISTS 按 perms 判重）、事务包裹；
--   menu_type='F'（纯权限点，不进侧边栏）；
--   menu_id 取 10300 起（现有小 id 已占至 10208，见 sys_menu 实测 max）。
-- ============================================================================

BEGIN;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10300, 'OKR变更留痕查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:changelog:list', '#', 1, NOW(), 'OKR 变更留痕只读（分页/历史/周期全量）', 270, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:changelog:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10301, 'OKR变更留痕补记', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:changelog:add', '#', 1, NOW(), '手动补记留痕（放弃/阻塞升级等非新建操作）', 271, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:changelog:add');

-- ----------------------------------------------------------------------------
-- 角色绑定
-- ① 超级管理员 role_id=1（与既有 OKR 权限点同口径）；
-- ② 已经持有 okr:cycle:query 的角色同步补上 okr:changelog:list——
--    这批人原本就能看留痕，不补会让他们的只读视图回归成 403。
--    写权限 okr:changelog:add 不参与继承：伪造留痕的能力必须显式授予。
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id IN (10300, 10301)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT src.role_id, 10300
FROM sys_role_menu src
WHERE src.menu_id = (SELECT menu_id FROM sys_menu WHERE perms = 'okr:cycle:query')
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = src.role_id AND rm.menu_id = 10300);

-- ----------------------------------------------------------------------------
-- 迁移后自检：两个权限点必须存在且已绑定超管，否则回滚
-- ----------------------------------------------------------------------------
DO $$
DECLARE
    v_perm_cnt  int;
    v_bind_cnt  int;
BEGIN
    SELECT count(*) INTO v_perm_cnt FROM sys_menu WHERE perms IN ('okr:changelog:list', 'okr:changelog:add');
    IF v_perm_cnt <> 2 THEN
        RAISE EXCEPTION 'okr changelog 权限点种子失败：期望 2 条，实际 % 条', v_perm_cnt;
    END IF;

    SELECT count(*) INTO v_bind_cnt
    FROM sys_role_menu rm
             JOIN sys_menu m ON m.menu_id = rm.menu_id
    WHERE rm.role_id = 1
      AND m.perms IN ('okr:changelog:list', 'okr:changelog:add');
    IF v_bind_cnt <> 2 THEN
        RAISE EXCEPTION 'okr changelog 权限点未绑定超级管理员：期望 2 条，实际 % 条', v_bind_cnt;
    END IF;
END
$$;

COMMIT;
