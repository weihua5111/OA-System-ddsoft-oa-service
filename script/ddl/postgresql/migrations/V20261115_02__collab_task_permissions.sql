-- ============================================================================
-- 20261115-chenweihua：协同任务（collab_task）权限码种子补齐（优化清单 P0-03）
--
-- 背景：
--   /oa/task/** 的 28 个 Controller 共引用 61 个 task:* 权限码，sys_menu 此前仅
--   18 个种子（V20261020 前后手工登记，menu_id 9680-9697）且只绑超管 role_id=1，
--   导致非超管账号整组功能 403。本迁移补齐缺失的 50 个权限点（menu_id 11000-11049，
--    dev 库实测 11000-11100 段空闲），并把既有 18 码一并纳入角色绑定。
--
-- 角色绑定矩阵（dev 库现有角色：1 超级管理员 / 3 test1 本部门及以下 / 4 test2 仅本人）：
--   role 1、3：全部 68 码（管理角色）；
--   role 4：MEMBER 协作集 30 码（任务/评论/附件/工时填报/汇报/检查项/认领/关联/通知已读），
--           不含验收审批、审计、基线、成本、风险扫描、批量排程、分享、企微、工时审批等管理位。
--   新增业务角色时按同矩阵复制绑定；服务端数据范围另由 OaTaskServiceImpl.applyDataScope 强制。
--
-- 幂等：权限点按 perms 判重、绑定按 (role_id,menu_id) 判重，可重复执行。
-- ============================================================================

BEGIN;

-- ----------------------------------------------------------------------------
-- 1. 补齐 50 个权限点（menu_type='F' 纯权限点，不新增侧边栏菜单）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11000, '任务验收新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:acceptance:add', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 60, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:acceptance:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11001, '任务验收审批', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:acceptance:edit', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 61, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:acceptance:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11002, '任务提交审计', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:audit:add', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 62, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:audit:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11003, '任务基线保存', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:baseline:add', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 63, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:baseline:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11004, '任务基线删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:baseline:remove', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 64, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:baseline:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11005, '任务基线切换', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:baseline:switch', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 65, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:baseline:switch');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11006, '任务检查项新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:check-item:add', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 66, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:check-item:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11007, '任务检查项修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:check-item:edit', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 67, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:check-item:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11008, '任务检查项删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:check-item:remove', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 68, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:check-item:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11009, '任务认领池发布', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:claim:add', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 69, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:claim:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11010, '任务认领池管理', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:claim:edit', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 70, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:claim:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11011, '任务认领', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:claim:take', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 71, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:claim:take');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11012, '任务评论修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:comment:edit', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 72, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:comment:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11013, '任务评论点赞', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:comment:like', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 73, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:comment:like');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11014, '任务成本登记', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:cost:add', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 74, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:cost:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11015, '任务成本删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:cost:remove', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 75, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:cost:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11016, '任务文件版本新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:file-version:add', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 76, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:file-version:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11017, '任务文件版本删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:file-version:remove', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 77, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:file-version:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11018, '任务通知发送', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:notify:add', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 78, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:notify:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11019, '任务通知规则与已读', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:notify:edit', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 79, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:notify:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11020, '任务重复规则新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:recurrence:add', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 80, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:recurrence:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11021, '任务重复规则修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:recurrence:edit', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 81, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:recurrence:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11022, '任务重复规则删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:recurrence:remove', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 82, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:recurrence:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11023, '任务回收站恢复', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:recycle:edit', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 83, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:recycle:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11024, '任务回收站彻底删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:recycle:remove', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 84, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:recycle:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11025, '任务关联新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:relation:add', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 85, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:relation:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11026, '任务关联删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:relation:remove', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 86, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:relation:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11027, '任务订阅报表新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:report-def:add', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 87, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:report-def:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11028, '任务订阅报表生成', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:report-def:generate', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 88, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:report-def:generate');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11029, '任务订阅报表删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:report-def:remove', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 89, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:report-def:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11030, '任务汇报新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:report:add', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 90, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:report:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11031, '任务汇报转检查项', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:report:convert', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 91, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:report:convert');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11032, '任务汇报修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:report:edit', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 92, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:report:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11033, '任务汇报点赞', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:report:like', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 93, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:report:like');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11034, '任务汇报删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:report:remove', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 94, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:report:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11035, '任务汇报批阅', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:report:review', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 95, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:report:review');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11036, '任务风险处理', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:risk:resolve', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 96, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:risk:resolve');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11037, '任务风险扫描', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:risk:scan', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 97, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:risk:scan');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11038, '任务风险督办', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:risk:urge', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 98, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:risk:urge');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11039, '任务批量排程', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:schedule:edit', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 99, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:schedule:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11040, '任务阶段新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:segment:add', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 100, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:segment:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11041, '任务阶段修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:segment:edit', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 101, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:segment:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11042, '任务阶段删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:segment:remove', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 102, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:segment:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11043, '任务分享创建', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:share:add', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 103, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:share:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11044, '任务分享日志', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:share:log', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 104, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:share:log');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11045, '任务分享撤销', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:share:remove', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 105, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:share:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11046, '任务分享验证', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:share:verify', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 106, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:share:verify');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11047, '任务企微推送', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:wecom:send', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 107, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:wecom:send');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11048, '任务工时审批', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:worklog:approve', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 108, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:worklog:approve');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11049, '任务工时驳回', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:worklog:reject', '#', 1, NOW(),
       'collab_task 权限补齐 P0-03', 109, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:worklog:reject');

-- ----------------------------------------------------------------------------
-- 2. 管理角色绑定（role 1 超级管理员 / role 3 本部门及以下）：全部 68 码
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_menu m
CROSS JOIN (VALUES (1), (3)) AS r(role_id)
WHERE m.perms IN (
        'task:task:add',
        'task:task:edit',
        'task:task:remove',
        'task:task:assign',
        'task:task:finish',
        'task:task:favorite',
        'task:comment:list',
        'task:comment:add',
        'task:comment:remove',
        'task:attachment:list',
        'task:attachment:add',
        'task:attachment:remove',
        'task:worklog:list',
        'task:worklog:add',
        'task:report:list',
        'task:report:export',
        'task:relation:list',
        'task:relation:edit',
        'task:acceptance:add',
        'task:acceptance:edit',
        'task:audit:add',
        'task:baseline:add',
        'task:baseline:remove',
        'task:baseline:switch',
        'task:check-item:add',
        'task:check-item:edit',
        'task:check-item:remove',
        'task:claim:add',
        'task:claim:edit',
        'task:claim:take',
        'task:comment:edit',
        'task:comment:like',
        'task:cost:add',
        'task:cost:remove',
        'task:file-version:add',
        'task:file-version:remove',
        'task:notify:add',
        'task:notify:edit',
        'task:recurrence:add',
        'task:recurrence:edit',
        'task:recurrence:remove',
        'task:recycle:edit',
        'task:recycle:remove',
        'task:relation:add',
        'task:relation:remove',
        'task:report-def:add',
        'task:report-def:generate',
        'task:report-def:remove',
        'task:report:add',
        'task:report:convert',
        'task:report:edit',
        'task:report:like',
        'task:report:remove',
        'task:report:review',
        'task:risk:resolve',
        'task:risk:scan',
        'task:risk:urge',
        'task:schedule:edit',
        'task:segment:add',
        'task:segment:edit',
        'task:segment:remove',
        'task:share:add',
        'task:share:log',
        'task:share:remove',
        'task:share:verify',
        'task:wecom:send',
        'task:worklog:approve',
        'task:worklog:reject'
    )
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = r.role_id AND x.menu_id = m.menu_id);

-- ----------------------------------------------------------------------------
-- 3. MEMBER 角色绑定（role 4 仅本人）：协作集 30 码
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 4, m.menu_id
FROM sys_menu m
WHERE m.perms IN (
        'task:task:add',
        'task:task:edit',
        'task:task:remove',
        'task:task:assign',
        'task:task:finish',
        'task:task:favorite',
        'task:comment:list',
        'task:comment:add',
        'task:comment:remove',
        'task:attachment:list',
        'task:attachment:add',
        'task:attachment:remove',
        'task:worklog:list',
        'task:worklog:add',
        'task:report:list',
        'task:relation:list',
        'task:comment:edit',
        'task:comment:like',
        'task:check-item:add',
        'task:check-item:edit',
        'task:check-item:remove',
        'task:claim:take',
        'task:relation:add',
        'task:relation:remove',
        'task:report:add',
        'task:report:convert',
        'task:report:edit',
        'task:report:like',
        'task:report:remove',
        'task:notify:edit'
    )
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 4 AND x.menu_id = m.menu_id);

COMMIT;
