-- =============================================================================
-- 20261128-chenweihua
-- 下线旧项目管理模块：清理菜单/权限、删除旧项目相关表与数据
--
-- 背景：
--   新项目管理系统（/pm/index，后端 flowengine-pm-*）已独立实现前端、后端与数据表。
--   旧项目模块（前端 /project/*、/oa/oa/project、/portal/portal/project-*；
--   后端 community /fe/oa-c/project 与 admin 遗留 comment/milestone Mapper）
--   已整体删除，本次同步清理数据库。
--
-- 保留项：
--   · /project/grid-design（网格设计器）：被首页模板列表（paneltable）引用，
--     属于独立功能，不属于项目管理域，菜单与视图均保留。
--   · pm_* 表为新项目管理系统，不在本脚本删除范围。
--   · fe_okr_objective.project_id 改为指向 pm_project.id，历史值可能悬空，
--     是否置空由业务方按需执行（见脚本末尾的可选项）。
-- =============================================================================

BEGIN;

-- -----------------------------------------------------------------------------
-- 1. 角色-菜单关联
-- -----------------------------------------------------------------------------
DELETE FROM sys_role_menu
WHERE menu_id IN (
    SELECT menu_id
    FROM sys_menu
    WHERE (path LIKE '/project%' AND path NOT LIKE '%grid-design%')
       OR path LIKE '/oa/oa/project%'
       OR path LIKE '/portal/portal/project-%'
       OR (component LIKE '%project_project%' AND component NOT LIKE '%grid-design%')
       OR component LIKE '%oa/oa/project%'
       OR perms LIKE 'oa:project:%'
);

-- -----------------------------------------------------------------------------
-- 2. 菜单与按钮权限点
-- -----------------------------------------------------------------------------
DELETE FROM sys_menu
WHERE (path LIKE '/project%' AND path NOT LIKE '%grid-design%')
   OR path LIKE '/oa/oa/project%'
   OR path LIKE '/portal/portal/project-%'
   OR (component LIKE '%project_project%' AND component NOT LIKE '%grid-design%')
   OR component LIKE '%oa/oa/project%'
   OR perms LIKE 'oa:project:%';

-- -----------------------------------------------------------------------------
-- 3. 旧项目表（子表先删，避免外键依赖）
-- -----------------------------------------------------------------------------
DROP TABLE IF EXISTS fe_oa_project_comment_like;
DROP TABLE IF EXISTS fe_oa_project_comment;
DROP TABLE IF EXISTS fe_oa_project_like;
DROP TABLE IF EXISTS fe_oa_project_report_child;
DROP TABLE IF EXISTS fe_oa_project_report;
DROP TABLE IF EXISTS fe_oa_project_stage_child;
DROP TABLE IF EXISTS fe_oa_project_stage;
DROP TABLE IF EXISTS fe_oa_project_panel;
DROP TABLE IF EXISTS fe_oa_project_task;
DROP TABLE IF EXISTS fe_oa_project_member;
DROP TABLE IF EXISTS fe_oa_project_milestone;
DROP TABLE IF EXISTS fe_oa_project;

-- 更早的 project-ext 模块遗留表（若存在一并清理）
DROP TABLE IF EXISTS oa_project_milestone;
DROP TABLE IF EXISTS oa_project;

-- -----------------------------------------------------------------------------
-- 4. 可选：OKR 关联项目的历史 id 置空
--    project_id 现存值来自旧 fe_oa_project，删除旧表后即为悬空引用。
--    如需保留展示可跳过；如需彻底清空历史关联，去掉下面两行注释后执行。
-- -----------------------------------------------------------------------------
-- UPDATE fe_okr_objective SET project_id = NULL
-- WHERE project_id IS NOT NULL AND project_id NOT IN (SELECT id FROM pm_project);

COMMIT;
