-- ============================================================================
-- V20261116_27 伙伴关系管理 · 治理域收尾权限点：参与度指标 + QBR 评审
--
-- 依据文档：D:\dev\oa-web\docs\partner-backend-contract\ v1.1（唯一契约真源）
--   01 卷 §1.1（engagementMetric / qbrReview 资源行）§1.3（QBR item / publish 动作）。
-- 背景：迁移 11 已落 info / contact / qualification / admission / blacklist /
--   invitation / follow / changelog / contractRel / relation / category / tag /
--   tier / review-plan / sensitive-change 权限点（menu_id 12000~12080）；
--   engagementMetric / qbrReview 两资源当时未启用，本批次（01 卷尾部）补齐。
--
-- 约定（与 V20261115_11 同风格）：
--   幂等（WHERE NOT EXISTS 按 perms 判重）；不写 BEGIN/COMMIT（Flyway 自动包事务，
--   与 V20261116_26 口径一致）；全部 menu_type='F'（纯权限点，不新增侧边栏菜单——
--   侧边栏由前端 customRoutes 声明）；menu_id 12081 起续排（12000~12999 号段，
--   迁移 11 止于 12080）；sort 581 起续排；超级管理员 role_id=1 同步绑定。
--   权限点命名沿用迁移 11 的 kebab-case 资源段：partner:engagement-metric:* /
--   partner:qbr-review:*（控制器路径仍是契约桥接名 /partner/engagementMetric、
--   /partner/qbrReview，权限段与路径段不必同形，迁移 11 tier/review-plan 同例）。
--   字典不新增：§1.5 枚举表未列 engagement_level / qbr 状态组，迁移 11 的 19 组已覆盖契约。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- partner:engagement-metric:* —— 参与度指标（menu_id 12081 起，无专用动作）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12081, '参与度指标查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:engagement-metric:list', '#', 1, NOW(), '伙伴参与度指标 查询', 581, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:engagement-metric:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12082, '参与度指标详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:engagement-metric:query', '#', 1, NOW(), '伙伴参与度指标 详情', 582, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:engagement-metric:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12083, '参与度指标新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:engagement-metric:add', '#', 1, NOW(), '伙伴参与度指标 新增', 583, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:engagement-metric:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12084, '参与度指标修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:engagement-metric:edit', '#', 1, NOW(), '伙伴参与度指标 修改', 584, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:engagement-metric:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12085, '参与度指标删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:engagement-metric:remove', '#', 1, NOW(), '伙伴参与度指标 删除', 585, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:engagement-metric:remove');


-- ----------------------------------------------------------------------------
-- partner:qbr-review:* —— QBR 季度业务评审（menu_id 12086 起，含改进项/发布动作）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12086, 'QBR评审查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:qbr-review:list', '#', 1, NOW(), '伙伴QBR评审 查询', 586, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:qbr-review:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12087, 'QBR评审详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:qbr-review:query', '#', 1, NOW(), '伙伴QBR评审 详情', 587, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:qbr-review:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12088, 'QBR评审新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:qbr-review:add', '#', 1, NOW(), '伙伴QBR评审 新增（强制 draft/items=[]）', 588, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:qbr-review:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12089, 'QBR评审修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:qbr-review:edit', '#', 1, NOW(), '伙伴QBR评审 修改', 589, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:qbr-review:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12090, 'QBR评审删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:qbr-review:remove', '#', 1, NOW(), '伙伴QBR评审 删除', 590, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:qbr-review:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12091, 'QBR改进项保存', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:qbr-review:item', '#', 1, NOW(), '伙伴QBR评审 改进项 upsert', 591, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:qbr-review:item');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12092, 'QBR发布', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:qbr-review:publish', '#', 1, NOW(), '伙伴QBR评审 发布（置 published，无状态守卫）', 592, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:qbr-review:publish');


-- ----------------------------------------------------------------------------
-- 超级管理员 role_id=1 绑定（若已有则跳过）
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 12081 AND 12092
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);