-- ============================================================================
-- 20261110-chenweihua：OKR 计划层权限点
--
-- 背景：
--   V20261110_09 建了 fe_okr_plan、PlanController 上线了 5 个端点，
--   但当时只在代码里写了 @SaCheckPermission("okr:plan:*")，没有配套种子迁移
--   （全库检索 `okr:plan:` 只命中 PlanController.java，sys_menu 里一条都没有）。
--   后果：sa-token 的权限来自 sys_menu.perms → 角色绑定，库里查不到这个 perms，
--   于是除「超级管理员（权限是 * 通配）」之外，任何角色调 /okr/plan/* 都是 403 ——
--   表现就是「甘特/四级执行清单打不开、KR 详情里的计划区块报错、新建计划保存失败」，
--   而这正是本次「每个 KR 必须有计划、每个计划必须有任务」的主链路。
--
-- 权限点（与 PlanController 逐一对应，不多不少）：
--   okr:plan:list   —— /okr/plan/tree、/okr/plan/list/{krId}（只读聚合视图）
--   okr:plan:save   —— POST /okr/plan、POST /okr/plan/update（新建与改同名同权重，
--                      计划没有独立状态机，一次「保存」就是一次完整覆盖）
--   okr:plan:remove —— POST /okr/plan/{id}/remove
--
-- 命名说明：写动作用 :save 而不是 :add/:edit，是因为这两个端点在后端本就是同一方法
--   （PlanController#create / #update 共用 PlanApplicationService 的同一套校验），
--   拆成 add+edit 会凭空多一个「能新建不能改」的无意义档位。
--
-- 约定（与 V20261110_03 / V20261110_06 同风格）：
--   幂等（WHERE NOT EXISTS 按 perms 判重）、事务包裹；
--   menu_type='F'（纯权限点，不进侧边栏）、parent_id=1；
--   menu_id 取 10340 起（10300-10301 changelog、10310-10312 目标回复、
--     10320-10322 relation、10330-10333 report，1034x 全库检索无冲突）；
--   sort 接在 okr:report:* 的 281 之后，从 282 起。
--
-- 角色绑定口径：
--   ① 超级管理员 role_id=1 全量绑定；
--   ② 只读继承：已持有 okr:goal:list 的角色补 okr:plan:list ——
--      计划区块直接嵌在目标/KR 详情页与 /okr/gantt 上，能看到目标却看不到计划，
--      等于页面缺一块且没有任何提示，属于「权限漏配」而不是「有意收紧」；
--   ③ 写权限（save/remove）不参与继承，需显式授予 —— 与 relation/report 两组保持一致，
--      否则「能看别人目标的人」自动获得在别人 KR 下建计划的权力。
--
-- OkrPermissionCoverageTest 只校验注解存在与命名格式，不比对种子，故按迁移规范新增文件，
-- 不回改 V20261110_09（已执行的迁移改了不会被重新应用）。
-- ============================================================================

BEGIN;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10340, 'OKR计划查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:plan:list', '#', 1, NOW(), 'OKR 五级树与 KR 下计划列表（只读聚合视图）', 282, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:plan:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10341, 'OKR计划保存', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:plan:save', '#', 1, NOW(), 'OKR 新建/修改计划（新建 KR 带计划、打卡选计划任务也走本权限）', 283, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:plan:save');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10342, 'OKR计划删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:plan:remove', '#', 1, NOW(), 'OKR 删除计划（计划下仍有支撑任务时后端拒绝）', 284, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:plan:remove');

-- ----------------------------------------------------------------------------
-- 角色绑定：超管全量 + okr:goal:list 持有者继承只读
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id IN (10340, 10341, 10342)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT src.role_id, 10340
FROM sys_role_menu src
-- 20261110-chenweihua（审计 C6）：标量子查询必须保证「最多一行」，否则整条 INSERT 直接报
-- more than one row returned by a subquery；现网若存在同 perms 的历史软删行也会命中。
-- 补 del_flag='0' 排除软删，补 LIMIT 1 兜住重复种子，两者都不改变「继承只读」的语义。
WHERE src.menu_id = (SELECT menu_id FROM sys_menu WHERE perms = 'okr:goal:list' AND del_flag = '0' LIMIT 1)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = src.role_id AND rm.menu_id = 10340);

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
    WHERE perms IN ('okr:plan:list', 'okr:plan:save', 'okr:plan:remove');
    IF v_perm_cnt <> 3 THEN
        RAISE EXCEPTION 'okr plan 权限点种子失败：期望 3 条，实际 % 条', v_perm_cnt;
    END IF;

    SELECT count(*) INTO v_bind_cnt
    FROM sys_role_menu rm
             JOIN sys_menu m ON m.menu_id = rm.menu_id
    WHERE rm.role_id = 1
      AND m.perms IN ('okr:plan:list', 'okr:plan:save', 'okr:plan:remove');
    IF v_bind_cnt <> 3 THEN
        RAISE EXCEPTION 'okr plan 权限点未绑定超级管理员：期望 3 条，实际 % 条', v_bind_cnt;
    END IF;
END
$$;

COMMIT;
