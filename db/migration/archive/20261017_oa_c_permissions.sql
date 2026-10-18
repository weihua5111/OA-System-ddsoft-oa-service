-- ============================================================================
-- 20261017-chenweihua：/fe/oa-c 协同办公模块权限码种子（oa:*，17 个控制器 292 个端点）
--
-- 背景：
--   2026-10-16 安全审计（docs/20261016-后端全面安全审计报告.md P0-03③）确认：
--   /fe/oa-c/** 下 17 个控制器 292 个端点均无 @SaCheckPermission 注解，
--   且 sys_menu 中无任何 oa:* 权限登记（实测口径同 OKR 迁移：perms 计数为 0）。
--   本轮已同步为全部端点补上注解，本文件按 20261010_okr_permissions.sql 同款约定登记权限点。
--
-- 约定（与 20261010_okr_permissions.sql 一致）：
--   幂等（WHERE NOT EXISTS 按 perms 判重）、事务包裹；
--   全部 menu_type='F'（纯权限点，不新增侧边栏菜单、不改现有界面）；
--   menu_id 从 9720 起续排（db/migration 现有最大 menu_id=9719）；
--   超级管理员 role_id=1 同步绑定；
--   🔴 业务角色授权见文件末尾 TODO：仅绑 role_id=1 会导致普通 OA 用户 403，
--      需按线上实际角色（sys_role）补 sys_role_menu 授权后再上线。
-- ============================================================================

BEGIN;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9720, 'contract add', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:contract:add', '#', 1, NOW(), 'OaContractController.java /create', 20, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:contract:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9721, 'contract edit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:contract:edit', '#', 1, NOW(), 'OaContractController.java /update/{id}', 21, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:contract:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9722, 'contract list', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:contract:list', '#', 1, NOW(), 'OaContractController.java /list', 22, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:contract:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9723, 'contract query', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:contract:query', '#', 1, NOW(), 'OaContractController.java /detail/{id}', 23, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:contract:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9724, 'contract remove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:contract:remove', '#', 1, NOW(), 'OaContractController.java /delete/{id}', 24, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:contract:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9725, 'contract submit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:contract:submit', '#', 1, NOW(), 'OaContractController.java /submit/{id}', 25, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:contract:submit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9726, 'contractEvaluate add', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:contractEvaluate:add', '#', 1, NOW(), 'ContractEvaluateController.java ', 26, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:contractEvaluate:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9727, 'contractEvaluate attachmentAdd', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:contractEvaluate:attachmentAdd', '#', 1, NOW(), 'ContractEvaluateController.java /attachment/{evaluateId}', 27, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:contractEvaluate:attachmentAdd');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9728, 'contractEvaluate attachmentQuery', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:contractEvaluate:attachmentQuery', '#', 1, NOW(), 'ContractEvaluateController.java /attachment/{id}', 28, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:contractEvaluate:attachmentQuery');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9729, 'contractEvaluate attachmentRemove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:contractEvaluate:attachmentRemove', '#', 1, NOW(), 'ContractEvaluateController.java /attachment/{id}', 29, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:contractEvaluate:attachmentRemove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9730, 'contractEvaluate edit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:contractEvaluate:edit', '#', 1, NOW(), 'ContractEvaluateController.java /{id}', 30, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:contractEvaluate:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9731, 'contractEvaluate list', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:contractEvaluate:list', '#', 1, NOW(), 'ContractEvaluateController.java /list', 31, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:contractEvaluate:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9732, 'contractEvaluate query', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:contractEvaluate:query', '#', 1, NOW(), 'ContractEvaluateController.java /{id}', 32, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:contractEvaluate:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9733, 'contractEvaluate remove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:contractEvaluate:remove', '#', 1, NOW(), 'ContractEvaluateController.java /{id}', 33, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:contractEvaluate:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9734, 'contractEvaluate reply', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:contractEvaluate:reply', '#', 1, NOW(), 'ContractEvaluateController.java /{id}/reply', 34, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:contractEvaluate:reply');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9735, 'formTemplate add', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:formTemplate:add', '#', 1, NOW(), 'OaFormTemplateController.java /create', 35, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:formTemplate:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9736, 'formTemplate categoryAdd', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:formTemplate:categoryAdd', '#', 1, NOW(), 'OaFormTemplateController.java /category/create', 36, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:formTemplate:categoryAdd');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9737, 'formTemplate categoryEdit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:formTemplate:categoryEdit', '#', 1, NOW(), 'OaFormTemplateController.java /category/update/{id}', 37, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:formTemplate:categoryEdit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9738, 'formTemplate categoryList', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:formTemplate:categoryList', '#', 1, NOW(), 'OaFormTemplateController.java /category/list', 38, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:formTemplate:categoryList');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9739, 'formTemplate categoryRemove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:formTemplate:categoryRemove', '#', 1, NOW(), 'OaFormTemplateController.java /category/delete/{id}', 39, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:formTemplate:categoryRemove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9740, 'formTemplate edit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:formTemplate:edit', '#', 1, NOW(), 'OaFormTemplateController.java /update/{id}', 40, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:formTemplate:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9741, 'formTemplate list', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:formTemplate:list', '#', 1, NOW(), 'OaFormTemplateController.java /public/list', 41, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:formTemplate:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9742, 'formTemplate publish', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:formTemplate:publish', '#', 1, NOW(), 'OaFormTemplateController.java /publish/{id}', 42, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:formTemplate:publish');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9743, 'formTemplate query', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:formTemplate:query', '#', 1, NOW(), 'OaFormTemplateController.java /detail/{id}', 43, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:formTemplate:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9744, 'formTemplate remove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:formTemplate:remove', '#', 1, NOW(), 'OaFormTemplateController.java /delete/{id}', 44, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:formTemplate:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9745, 'formTemplate use', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:formTemplate:use', '#', 1, NOW(), 'OaFormTemplateController.java /use/{id}', 45, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:formTemplate:use');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9746, 'meeting add', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:add', '#', 1, NOW(), 'OaMeetingController.java /create', 46, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9747, 'meeting agendaAdd', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:agendaAdd', '#', 1, NOW(), 'OaMeetingController.java /agenda/add', 47, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:agendaAdd');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9748, 'meeting agendaEdit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:agendaEdit', '#', 1, NOW(), 'OaMeetingController.java /agenda/update', 48, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:agendaEdit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9749, 'meeting agendaList', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:agendaList', '#', 1, NOW(), 'OaMeetingController.java /agenda/list/{meetingId}', 49, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:agendaList');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9750, 'meeting agendaRemove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:agendaRemove', '#', 1, NOW(), 'OaMeetingController.java /agenda/delete/{id}', 50, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:agendaRemove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9751, 'meeting callDept', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:callDept', '#', 1, NOW(), 'OaMeetingController.java /call/dept', 51, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:callDept');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9752, 'meeting callUser', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:callUser', '#', 1, NOW(), 'OaMeetingController.java /call/user', 52, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:callUser');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9753, 'meeting cancel', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:cancel', '#', 1, NOW(), 'OaMeetingController.java /cancel/{id}', 53, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:cancel');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9754, 'meeting deptList', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:deptList', '#', 1, NOW(), 'OaMeetingController.java /dept/list/{meetingId}', 54, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:deptList');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9755, 'meeting edit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:edit', '#', 1, NOW(), 'OaMeetingController.java /update/{id}', 55, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9756, 'meeting export', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:export', '#', 1, NOW(), 'OaMeetingController.java /export', 56, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:export');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9757, 'meeting exportDept', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:exportDept', '#', 1, NOW(), 'OaMeetingController.java /export/dept', 57, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:exportDept');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9758, 'meeting exportPerson', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:exportPerson', '#', 1, NOW(), 'OaMeetingController.java /export/person', 58, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:exportPerson');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9759, 'meeting import', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:import', '#', 1, NOW(), 'OaMeetingController.java /import/template', 59, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:import');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9760, 'meeting list', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:list', '#', 1, NOW(), 'OaMeetingController.java /list', 60, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9761, 'meeting logQuery', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:logQuery', '#', 1, NOW(), 'OaMeetingController.java /log/{tableId}', 61, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:logQuery');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9762, 'meeting matterAdd', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:matterAdd', '#', 1, NOW(), 'OaMeetingController.java /matter/add', 62, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:matterAdd');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9763, 'meeting matterEdit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:matterEdit', '#', 1, NOW(), 'OaMeetingController.java /matter/update', 63, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:matterEdit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9764, 'meeting matterList', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:matterList', '#', 1, NOW(), 'OaMeetingController.java /matter/list/{agendaId}', 64, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:matterList');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9765, 'meeting matterRemove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:matterRemove', '#', 1, NOW(), 'OaMeetingController.java /matter/delete/{id}', 65, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:matterRemove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9766, 'meeting minutesAdd', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:minutesAdd', '#', 1, NOW(), 'OaMeetingController.java /minutes/create', 66, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:minutesAdd');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9767, 'meeting minutesQuery', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:minutesQuery', '#', 1, NOW(), 'OaMeetingController.java /minutes/{meetingId}', 67, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:minutesQuery');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9768, 'meeting personList', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:personList', '#', 1, NOW(), 'OaMeetingController.java /person/list/{meetingId}', 68, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:personList');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9769, 'meeting qrcode', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:qrcode', '#', 1, NOW(), 'OaMeetingController.java /qrcode/{meetingId}', 69, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:qrcode');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9770, 'meeting query', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:query', '#', 1, NOW(), 'OaMeetingController.java /detail/{id}', 70, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9771, 'meeting remove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:remove', '#', 1, NOW(), 'OaMeetingController.java /delete/{id}', 71, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9772, 'meeting roomAdd', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:roomAdd', '#', 1, NOW(), 'OaMeetingController.java /room/create', 72, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:roomAdd');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9773, 'meeting roomEdit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:roomEdit', '#', 1, NOW(), 'OaMeetingController.java /room/update/{id}', 73, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:roomEdit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9774, 'meeting roomFree', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:roomFree', '#', 1, NOW(), 'OaMeetingController.java /room/free', 74, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:roomFree');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9775, 'meeting roomList', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:roomList', '#', 1, NOW(), 'OaMeetingController.java /room/list', 75, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:roomList');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9776, 'meeting roomQuery', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:roomQuery', '#', 1, NOW(), 'OaMeetingController.java /room/detail/{id}', 76, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:roomQuery');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9777, 'meeting roomRemove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:roomRemove', '#', 1, NOW(), 'OaMeetingController.java /room/delete/{id}', 77, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:roomRemove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9778, 'meeting share', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:share', '#', 1, NOW(), 'OaMeetingController.java /share', 78, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:share');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9779, 'meeting signin', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:signin', '#', 1, NOW(), 'OaMeetingController.java /signin/{id}', 79, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:signin');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9780, 'meeting signinWechat', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:signinWechat', '#', 1, NOW(), 'OaMeetingController.java /signin/wechat', 80, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:signinWechat');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9781, 'meeting signup', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:signup', '#', 1, NOW(), 'OaMeetingController.java /signup/single', 81, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:signup');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9782, 'meeting vote', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:vote', '#', 1, NOW(), 'OaMeetingController.java /vote/{id}', 82, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:vote');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9783, 'meeting voteAdd', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:voteAdd', '#', 1, NOW(), 'OaMeetingController.java /vote/add', 83, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:voteAdd');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9784, 'meeting voteRemove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meeting:voteRemove', '#', 1, NOW(), 'OaMeetingController.java /vote/delete/{id}', 84, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meeting:voteRemove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9785, 'meetingExt minutesAdd', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meetingExt:minutesAdd', '#', 1, NOW(), 'OaMeetingExtendController.java /minutes/create', 85, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meetingExt:minutesAdd');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9786, 'meetingExt minutesEdit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meetingExt:minutesEdit', '#', 1, NOW(), 'OaMeetingExtendController.java /minutes/update/{id}', 86, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meetingExt:minutesEdit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9787, 'meetingExt minutesList', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meetingExt:minutesList', '#', 1, NOW(), 'OaMeetingExtendController.java /minutes/list', 87, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meetingExt:minutesList');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9788, 'meetingExt minutesPublish', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meetingExt:minutesPublish', '#', 1, NOW(), 'OaMeetingExtendController.java /minutes/publish/{id}', 88, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meetingExt:minutesPublish');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9789, 'meetingExt minutesQuery', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meetingExt:minutesQuery', '#', 1, NOW(), 'OaMeetingExtendController.java /minutes/detail/{id}', 89, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meetingExt:minutesQuery');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9790, 'meetingExt minutesRemove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meetingExt:minutesRemove', '#', 1, NOW(), 'OaMeetingExtendController.java /minutes/delete/{id}', 90, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meetingExt:minutesRemove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9791, 'meetingExt notify', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meetingExt:notify', '#', 1, NOW(), 'OaMeetingExtendController.java /notify', 91, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meetingExt:notify');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9792, 'meetingExt signin', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meetingExt:signin', '#', 1, NOW(), 'OaMeetingExtendController.java /signin', 92, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meetingExt:signin');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9793, 'meetingExt signinList', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:meetingExt:signinList', '#', 1, NOW(), 'OaMeetingExtendController.java /signin/list/{meetingId}', 93, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:meetingExt:signinList');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9794, 'platform add', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:platform:add', '#', 1, NOW(), 'OaPlatformController.java /create', 94, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:platform:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9795, 'platform detailAdd', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:platform:detailAdd', '#', 1, NOW(), 'OaPlatformController.java /detail/create', 95, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:platform:detailAdd');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9796, 'platform detailEdit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:platform:detailEdit', '#', 1, NOW(), 'OaPlatformController.java /detail/update/{id}', 96, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:platform:detailEdit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9797, 'platform detailRemove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:platform:detailRemove', '#', 1, NOW(), 'OaPlatformController.java /detail/delete/{id}', 97, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:platform:detailRemove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9798, 'platform downtime', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:platform:downtime', '#', 1, NOW(), 'OaPlatformController.java /downtime/{id}', 98, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:platform:downtime');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9799, 'platform edit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:platform:edit', '#', 1, NOW(), 'OaPlatformController.java /update/{id}', 99, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:platform:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9800, 'platform list', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:platform:list', '#', 1, NOW(), 'OaPlatformController.java /list', 100, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:platform:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9801, 'platform online', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:platform:online', '#', 1, NOW(), 'OaPlatformController.java /online/{id}', 101, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:platform:online');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9802, 'platform query', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:platform:query', '#', 1, NOW(), 'OaPlatformController.java /detail/{id}', 102, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:platform:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9803, 'platform remove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:platform:remove', '#', 1, NOW(), 'OaPlatformController.java /delete/{id}', 103, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:platform:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9804, 'platform status', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:platform:status', '#', 1, NOW(), 'OaPlatformController.java /status/{id}', 104, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:platform:status');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9805, 'platform use', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:platform:use', '#', 1, NOW(), 'OaPlatformController.java /use/{id}', 105, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:platform:use');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9806, 'platform view', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:platform:view', '#', 1, NOW(), 'OaPlatformController.java /view/{id}', 106, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:platform:view');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9807, 'product add', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:product:add', '#', 1, NOW(), 'CommunityOaProductController.java /create', 107, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:product:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9808, 'product categoryAdd', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:product:categoryAdd', '#', 1, NOW(), 'CommunityOaProductController.java /category/create', 108, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:product:categoryAdd');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9809, 'product categoryEdit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:product:categoryEdit', '#', 1, NOW(), 'CommunityOaProductController.java /category/update/{id}', 109, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:product:categoryEdit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9810, 'product categoryList', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:product:categoryList', '#', 1, NOW(), 'CommunityOaProductController.java /category/list', 110, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:product:categoryList');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9811, 'product categoryRemove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:product:categoryRemove', '#', 1, NOW(), 'CommunityOaProductController.java /category/delete/{id}', 111, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:product:categoryRemove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9812, 'product edit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:product:edit', '#', 1, NOW(), 'CommunityOaProductController.java /update/{id}', 112, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:product:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9813, 'product list', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:product:list', '#', 1, NOW(), 'CommunityOaProductController.java /list', 113, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:product:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9814, 'product orderAdd', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:product:orderAdd', '#', 1, NOW(), 'CommunityOaProductController.java /order/create', 114, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:product:orderAdd');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9815, 'product orderList', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:product:orderList', '#', 1, NOW(), 'CommunityOaProductController.java /order/list', 115, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:product:orderList');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9816, 'product orderStatus', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:product:orderStatus', '#', 1, NOW(), 'CommunityOaProductController.java /order/status/{id}', 116, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:product:orderStatus');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9817, 'product priceAdd', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:product:priceAdd', '#', 1, NOW(), 'CommunityOaProductController.java /price/save', 117, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:product:priceAdd');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9818, 'product priceList', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:product:priceList', '#', 1, NOW(), 'CommunityOaProductController.java /price/list', 118, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:product:priceList');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9819, 'product priceRemove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:product:priceRemove', '#', 1, NOW(), 'CommunityOaProductController.java /price/delete/{id}', 119, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:product:priceRemove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9820, 'product query', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:product:query', '#', 1, NOW(), 'CommunityOaProductController.java /detail/{id}', 120, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:product:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9821, 'product remove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:product:remove', '#', 1, NOW(), 'CommunityOaProductController.java /delete/{id}', 121, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:product:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9822, 'project add', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:project:add', '#', 1, NOW(), 'ProjectController.java /create', 122, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:project:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9823, 'project commentAdd', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:project:commentAdd', '#', 1, NOW(), 'ProjectController.java /comment/add/{projectId}', 123, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:project:commentAdd');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9824, 'project commentList', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:project:commentList', '#', 1, NOW(), 'ProjectController.java /comment/list/{projectId}', 124, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:project:commentList');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9825, 'project edit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:project:edit', '#', 1, NOW(), 'ProjectController.java /update/{id}', 125, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:project:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9826, 'project like', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:project:like', '#', 1, NOW(), 'ProjectController.java /like/{projectId}', 126, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:project:like');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9827, 'project list', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:project:list', '#', 1, NOW(), 'ProjectController.java /list', 127, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:project:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9828, 'project lock', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:project:lock', '#', 1, NOW(), 'ProjectController.java /lock/{id}', 128, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:project:lock');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9829, 'project memberAdd', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:project:memberAdd', '#', 1, NOW(), 'ProjectController.java /member/add/{projectId}', 129, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:project:memberAdd');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9830, 'project memberList', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:project:memberList', '#', 1, NOW(), 'ProjectController.java /member/list/{projectId}', 130, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:project:memberList');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9831, 'project memberRemove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:project:memberRemove', '#', 1, NOW(), 'ProjectController.java /member/remove/{id}', 131, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:project:memberRemove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9832, 'project query', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:project:query', '#', 1, NOW(), 'ProjectController.java /detail/{id}', 132, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:project:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9833, 'project remove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:project:remove', '#', 1, NOW(), 'ProjectController.java /delete/{id}', 133, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:project:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9834, 'project stageAdd', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:project:stageAdd', '#', 1, NOW(), 'ProjectController.java /stage/create/{projectId}', 134, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:project:stageAdd');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9835, 'project stageList', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:project:stageList', '#', 1, NOW(), 'ProjectController.java /stage/list/{projectId}', 135, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:project:stageList');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9836, 'project status', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:project:status', '#', 1, NOW(), 'ProjectController.java /status/{id}', 136, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:project:status');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9837, 'project unlike', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:project:unlike', '#', 1, NOW(), 'ProjectController.java /like/{projectId}', 137, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:project:unlike');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9838, 'projectExt list', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:projectExt:list', '#', 1, NOW(), 'OaProjectController.java /list', 138, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:projectExt:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9839, 'projectExt milestoneAdd', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:projectExt:milestoneAdd', '#', 1, NOW(), 'OaProjectController.java /milestone/create', 139, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:projectExt:milestoneAdd');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9840, 'projectExt milestoneComplete', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:projectExt:milestoneComplete', '#', 1, NOW(), 'OaProjectController.java /milestone/complete/{id}', 140, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:projectExt:milestoneComplete');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9841, 'projectExt milestoneEdit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:projectExt:milestoneEdit', '#', 1, NOW(), 'OaProjectController.java /milestone/update/{id}', 141, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:projectExt:milestoneEdit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9842, 'projectExt milestoneList', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:projectExt:milestoneList', '#', 1, NOW(), 'OaProjectController.java /milestone/list/{projectId}', 142, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:projectExt:milestoneList');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9843, 'projectExt milestoneRemove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:projectExt:milestoneRemove', '#', 1, NOW(), 'OaProjectController.java /milestone/delete/{id}', 143, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:projectExt:milestoneRemove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9844, 'projectExt query', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:projectExt:query', '#', 1, NOW(), 'OaProjectController.java /detail/{id}', 144, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:projectExt:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9845, 'projectExt reportQuery', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:projectExt:reportQuery', '#', 1, NOW(), 'OaProjectController.java /report', 145, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:projectExt:reportQuery');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9846, 'projectExt stageList', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:projectExt:stageList', '#', 1, NOW(), 'OaProjectController.java /stage/list/{projectId}', 146, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:projectExt:stageList');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9847, 'service add', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:service:add', '#', 1, NOW(), 'OaServiceController.java /create', 147, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:service:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9848, 'service categoryAdd', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:service:categoryAdd', '#', 1, NOW(), 'OaServiceController.java /category/create', 148, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:service:categoryAdd');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9849, 'service categoryEdit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:service:categoryEdit', '#', 1, NOW(), 'OaServiceController.java /category/update/{id}', 149, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:service:categoryEdit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9850, 'service categoryList', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:service:categoryList', '#', 1, NOW(), 'OaServiceController.java /category/list', 150, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:service:categoryList');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9851, 'service categoryQuery', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:service:categoryQuery', '#', 1, NOW(), 'OaServiceController.java /category/tree', 151, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:service:categoryQuery');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9852, 'service categoryRemove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:service:categoryRemove', '#', 1, NOW(), 'OaServiceController.java /category/delete/{id}', 152, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:service:categoryRemove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9853, 'service categoryStatus', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:service:categoryStatus', '#', 1, NOW(), 'OaServiceController.java /category/status/{id}', 153, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:service:categoryStatus');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9854, 'service detailAdd', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:service:detailAdd', '#', 1, NOW(), 'OaServiceController.java /detail/create', 154, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:service:detailAdd');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9855, 'service detailEdit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:service:detailEdit', '#', 1, NOW(), 'OaServiceController.java /detail/update/{id}', 155, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:service:detailEdit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9856, 'service detailRemove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:service:detailRemove', '#', 1, NOW(), 'OaServiceController.java /detail/delete/{id}', 156, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:service:detailRemove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9857, 'service edit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:service:edit', '#', 1, NOW(), 'OaServiceController.java /update/{id}', 157, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:service:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9858, 'service list', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:service:list', '#', 1, NOW(), 'OaServiceController.java /list', 158, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:service:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9859, 'service query', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:service:query', '#', 1, NOW(), 'OaServiceController.java /detail/{id}', 159, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:service:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9860, 'service remove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:service:remove', '#', 1, NOW(), 'OaServiceController.java /delete/{id}', 160, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:service:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9861, 'service status', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:service:status', '#', 1, NOW(), 'OaServiceController.java /status/{id}', 161, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:service:status');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9862, 'service view', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:service:view', '#', 1, NOW(), 'OaServiceController.java /view/{id}', 162, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:service:view');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9863, 'specialColumn add', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:specialColumn:add', '#', 1, NOW(), 'OaSpecialColumnController.java ', 163, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:specialColumn:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9864, 'specialColumn edit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:specialColumn:edit', '#', 1, NOW(), 'OaSpecialColumnController.java ', 164, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:specialColumn:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9865, 'specialColumn list', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:specialColumn:list', '#', 1, NOW(), 'OaSpecialColumnController.java /list', 165, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:specialColumn:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9866, 'specialColumn query', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:specialColumn:query', '#', 1, NOW(), 'OaSpecialColumnController.java /{id}', 166, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:specialColumn:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9867, 'specialColumn remove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:specialColumn:remove', '#', 1, NOW(), 'OaSpecialColumnController.java /{id}', 167, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:specialColumn:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9868, 'specialService add', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:specialService:add', '#', 1, NOW(), 'OaServiceSpecialController.java ', 168, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:specialService:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9869, 'specialService edit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:specialService:edit', '#', 1, NOW(), 'OaServiceSpecialController.java ', 169, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:specialService:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9870, 'specialService list', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:specialService:list', '#', 1, NOW(), 'OaServiceSpecialController.java /list', 170, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:specialService:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9871, 'specialService query', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:specialService:query', '#', 1, NOW(), 'OaServiceSpecialController.java /{id}', 171, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:specialService:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9872, 'specialService remove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:specialService:remove', '#', 1, NOW(), 'OaServiceSpecialController.java /{id}', 172, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:specialService:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9873, 'specialWork add', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:specialWork:add', '#', 1, NOW(), 'OaWorkSpecialController.java ', 173, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:specialWork:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9874, 'specialWork edit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:specialWork:edit', '#', 1, NOW(), 'OaWorkSpecialController.java ', 174, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:specialWork:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9875, 'specialWork list', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:specialWork:list', '#', 1, NOW(), 'OaWorkSpecialController.java /list', 175, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:specialWork:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9876, 'specialWork query', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:specialWork:query', '#', 1, NOW(), 'OaWorkSpecialController.java /{id}', 176, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:specialWork:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9877, 'specialWork remove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:specialWork:remove', '#', 1, NOW(), 'OaWorkSpecialController.java /{id}', 177, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:specialWork:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9878, 'task add', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:add', '#', 1, NOW(), 'OaTaskController.java /create', 178, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9879, 'task assign', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:assign', '#', 1, NOW(), 'OaTaskController.java /mini/assign', 179, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:assign');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9880, 'task cancelFav', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:cancelFav', '#', 1, NOW(), 'OaTaskController.java /mini/cancelFav/{orderId}', 180, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:cancelFav');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9881, 'task cancelFinish', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:cancelFinish', '#', 1, NOW(), 'OaTaskController.java /mini/cancelFinish/{id}', 181, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:cancelFinish');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9882, 'task cancelSubscribe', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:cancelSubscribe', '#', 1, NOW(), 'OaTaskController.java /mini/cancelSubscribe/{orderId}', 182, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:cancelSubscribe');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9883, 'task childAdd', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:childAdd', '#', 1, NOW(), 'OaTaskController.java /mini/child/{id}/{parentId}', 183, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:childAdd');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9884, 'task childRemove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:childRemove', '#', 1, NOW(), 'OaTaskController.java /mini/child/{id}', 184, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:childRemove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9885, 'task edit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:edit', '#', 1, NOW(), 'OaTaskController.java /update/{id}', 185, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9886, 'task fav', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:fav', '#', 1, NOW(), 'OaTaskController.java /mini/fav/{orderId}', 186, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:fav');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9887, 'task finish', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:finish', '#', 1, NOW(), 'OaTaskController.java /mini/finish/{orderId}', 187, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:finish');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9888, 'task list', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:list', '#', 1, NOW(), 'OaTaskController.java /list', 188, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9889, 'task logList', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:logList', '#', 1, NOW(), 'OaTaskController.java /mini/log/list', 189, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:logList');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9890, 'task memberRemove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:memberRemove', '#', 1, NOW(), 'OaTaskController.java /mini/member', 190, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:memberRemove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9891, 'task pause', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:pause', '#', 1, NOW(), 'OaTaskController.java /mini/pause/{orderId}', 191, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:pause');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9892, 'task predecessor', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:predecessor', '#', 1, NOW(), 'OaTaskController.java /mini/predecessor/{orderId}/{relatedId}', 192, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:predecessor');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9893, 'task query', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:query', '#', 1, NOW(), 'OaTaskController.java /detail/{id}', 193, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9894, 'task relationRemove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:relationRemove', '#', 1, NOW(), 'OaTaskController.java /mini/relation', 194, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:relationRemove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9895, 'task remove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:remove', '#', 1, NOW(), 'OaTaskController.java /delete/{id}', 195, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9896, 'task resume', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:resume', '#', 1, NOW(), 'OaTaskController.java /mini/resume/{orderId}', 196, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:resume');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9897, 'task start', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:start', '#', 1, NOW(), 'OaTaskController.java /mini/start/{orderId}', 197, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:start');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9898, 'task statusQuery', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:statusQuery', '#', 1, NOW(), 'OaTaskController.java /status/dict', 198, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:statusQuery');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9899, 'task subscribe', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:subscribe', '#', 1, NOW(), 'OaTaskController.java /mini/subscribe/{orderId}', 199, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:subscribe');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9900, 'task successor', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:successor', '#', 1, NOW(), 'OaTaskController.java /mini/successor/{orderId}/{relatedId}', 200, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:successor');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9901, 'task urge', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:urge', '#', 1, NOW(), 'OaTaskController.java /mini/urge', 201, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:urge');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9902, 'task week', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:task:week', '#', 1, NOW(), 'OaTaskController.java /mini/week', 202, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:task:week');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9903, 'taskFull attachmentAdd', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:attachmentAdd', '#', 1, NOW(), 'OaTaskFullController.java /attachment/upload', 203, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:attachmentAdd');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9904, 'taskFull attachmentList', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:attachmentList', '#', 1, NOW(), 'OaTaskFullController.java /attachment/list/{taskId}', 204, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:attachmentList');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9905, 'taskFull attachmentRemove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:attachmentRemove', '#', 1, NOW(), 'OaTaskFullController.java /attachment/delete/{taskId}/{id}', 205, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:attachmentRemove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9906, 'taskFull checklistAdd', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:checklistAdd', '#', 1, NOW(), 'OaTaskFullController.java /checklist/add', 206, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:checklistAdd');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9907, 'taskFull checklistEdit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:checklistEdit', '#', 1, NOW(), 'OaTaskFullController.java /checklist/update/{id}', 207, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:checklistEdit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9908, 'taskFull checklistList', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:checklistList', '#', 1, NOW(), 'OaTaskFullController.java /checklist/list/{taskId}', 208, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:checklistList');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9909, 'taskFull checklistQuery', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:checklistQuery', '#', 1, NOW(), 'OaTaskFullController.java /checklist/progress/{taskId}', 209, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:checklistQuery');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9910, 'taskFull checklistRemove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:checklistRemove', '#', 1, NOW(), 'OaTaskFullController.java /checklist/delete/{id}', 210, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:checklistRemove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9911, 'taskFull checklistReorder', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:checklistReorder', '#', 1, NOW(), 'OaTaskFullController.java /checklist/reorder', 211, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:checklistReorder');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9912, 'taskFull checklistToggle', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:checklistToggle', '#', 1, NOW(), 'OaTaskFullController.java /checklist/toggle/{id}', 212, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:checklistToggle');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9913, 'taskFull commentAdd', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:commentAdd', '#', 1, NOW(), 'OaTaskFullController.java /comment/create', 213, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:commentAdd');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9914, 'taskFull commentEdit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:commentEdit', '#', 1, NOW(), 'OaTaskFullController.java /comment/update/{id}', 214, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:commentEdit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9915, 'taskFull commentLike', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:commentLike', '#', 1, NOW(), 'OaTaskFullController.java /comment/like/{id}', 215, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:commentLike');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9916, 'taskFull commentList', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:commentList', '#', 1, NOW(), 'OaTaskFullController.java /comment/list/{taskId}', 216, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:commentList');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9917, 'taskFull commentQuery', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:commentQuery', '#', 1, NOW(), 'OaTaskFullController.java /comment/page/{taskId}', 217, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:commentQuery');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9918, 'taskFull commentRemove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:commentRemove', '#', 1, NOW(), 'OaTaskFullController.java /comment/delete/{id}', 218, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:commentRemove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9919, 'taskFull commentReply', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:commentReply', '#', 1, NOW(), 'OaTaskFullController.java /comment/reply', 219, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:commentReply');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9920, 'taskFull commentUnlike', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:commentUnlike', '#', 1, NOW(), 'OaTaskFullController.java /comment/unlike/{id}', 220, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:commentUnlike');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9921, 'taskFull finishAudit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:finishAudit', '#', 1, NOW(), 'OaTaskFullController.java /finish/audit/{id}', 221, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:finishAudit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9922, 'taskFull finishList', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:finishList', '#', 1, NOW(), 'OaTaskFullController.java /finish/list/{taskId}', 222, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:finishList');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9923, 'taskFull finishSubmit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:finishSubmit', '#', 1, NOW(), 'OaTaskFullController.java /finish/submit', 223, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:finishSubmit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9924, 'taskFull reportAdd', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:reportAdd', '#', 1, NOW(), 'OaTaskFullController.java /report/create', 224, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:reportAdd');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9925, 'taskFull reportEdit', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:reportEdit', '#', 1, NOW(), 'OaTaskFullController.java /report/update/{id}', 225, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:reportEdit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9926, 'taskFull reportLike', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:reportLike', '#', 1, NOW(), 'OaTaskFullController.java /report/like/{id}', 226, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:reportLike');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9927, 'taskFull reportList', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:reportList', '#', 1, NOW(), 'OaTaskFullController.java /report/list/{taskId}', 227, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:reportList');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9928, 'taskFull reportQuery', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:reportQuery', '#', 1, NOW(), 'OaTaskFullController.java /report/page/{taskId}', 228, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:reportQuery');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9929, 'taskFull reportRemove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskFull:reportRemove', '#', 1, NOW(), 'OaTaskFullController.java /report/delete/{id}', 229, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskFull:reportRemove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9930, 'taskMini assign', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskMini:assign', '#', 1, NOW(), 'OaTaskMiniController.java /assign', 230, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskMini:assign');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9931, 'taskMini cancelFav', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskMini:cancelFav', '#', 1, NOW(), 'OaTaskMiniController.java /cancel/fav', 231, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskMini:cancelFav');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9932, 'taskMini cancelFinish', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskMini:cancelFinish', '#', 1, NOW(), 'OaTaskMiniController.java /cancelFinish', 232, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskMini:cancelFinish');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9933, 'taskMini cancelSubscribe', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskMini:cancelSubscribe', '#', 1, NOW(), 'OaTaskMiniController.java /cancel/subscribe', 233, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskMini:cancelSubscribe');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9934, 'taskMini childAdd', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskMini:childAdd', '#', 1, NOW(), 'OaTaskMiniController.java /set/child', 234, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskMini:childAdd');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9935, 'taskMini fav', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskMini:fav', '#', 1, NOW(), 'OaTaskMiniController.java /fav', 235, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskMini:fav');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9936, 'taskMini favList', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskMini:favList', '#', 1, NOW(), 'OaTaskMiniController.java /favorite/list', 236, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskMini:favList');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9937, 'taskMini finish', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskMini:finish', '#', 1, NOW(), 'OaTaskMiniController.java /finish', 237, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskMini:finish');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9938, 'taskMini list', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskMini:list', '#', 1, NOW(), 'OaTaskMiniController.java /list', 238, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskMini:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9939, 'taskMini logList', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskMini:logList', '#', 1, NOW(), 'OaTaskMiniController.java /log/list', 239, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskMini:logList');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9940, 'taskMini memberRemove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskMini:memberRemove', '#', 1, NOW(), 'OaTaskMiniController.java /member/remove', 240, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskMini:memberRemove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9941, 'taskMini parentRemove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskMini:parentRemove', '#', 1, NOW(), 'OaTaskMiniController.java /parent/remove', 241, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskMini:parentRemove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9942, 'taskMini pause', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskMini:pause', '#', 1, NOW(), 'OaTaskMiniController.java /pause', 242, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskMini:pause');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9943, 'taskMini predecessor', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskMini:predecessor', '#', 1, NOW(), 'OaTaskMiniController.java /set/predecessor', 243, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskMini:predecessor');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9944, 'taskMini query', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskMini:query', '#', 1, NOW(), 'OaTaskMiniController.java /detail/{id}', 244, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskMini:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9945, 'taskMini relationRemove', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskMini:relationRemove', '#', 1, NOW(), 'OaTaskMiniController.java /relation/remove', 245, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskMini:relationRemove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9946, 'taskMini resume', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskMini:resume', '#', 1, NOW(), 'OaTaskMiniController.java /resume', 246, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskMini:resume');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9947, 'taskMini start', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskMini:start', '#', 1, NOW(), 'OaTaskMiniController.java /start', 247, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskMini:start');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9948, 'taskMini subscribe', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskMini:subscribe', '#', 1, NOW(), 'OaTaskMiniController.java /subscribe', 248, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskMini:subscribe');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9949, 'taskMini successor', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskMini:successor', '#', 1, NOW(), 'OaTaskMiniController.java /set/successor', 249, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskMini:successor');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9950, 'taskMini urge', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskMini:urge', '#', 1, NOW(), 'OaTaskMiniController.java /urge', 250, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskMini:urge');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9951, 'taskMini view', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskMini:view', '#', 1, NOW(), 'OaTaskMiniController.java /calendar/view', 251, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskMini:view');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9952, 'taskMini week', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:taskMini:week', '#', 1, NOW(), 'OaTaskMiniController.java /week', 252, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:taskMini:week');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9953, 'topic list', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:topic:list', '#', 1, NOW(), 'OaTopicController.java /list', 253, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:topic:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9954, 'topic query', 1, '', NULL, '1', '0', 'F', '0', '0', 'oa:topic:query', '#', 1, NOW(), 'OaTopicController.java /detail/{id}', 254, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'oa:topic:query');

-- ----------------------------------------------------------------------------
-- 超级管理员 role_id=1 绑定（若已有则跳过）
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 9720 AND 9954
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

-- ----------------------------------------------------------------------------
-- 🔴 TODO（部署/运维必做）：业务角色授权
-- 上面的绑定只给了超级管理员。若线上 OA 用户使用的是其他角色，
-- 他们会在本批注解上线后全部 403。请按实际角色补授权，模板：
--
--   INSERT INTO sys_role_menu (role_id, menu_id)
--   SELECT <业务角色role_id>, m.menu_id
--   FROM sys_menu m
--   WHERE m.perms LIKE 'oa:%'
--     AND m.perms IN (...需要开放给该角色的权限码，可按域裁剪...)
--     AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
--                     WHERE rm.role_id = <业务角色role_id> AND rm.menu_id = m.menu_id);
--
-- 最小可用集（全员可用 OA 协作）示例：所有读权限 + 本人可写的 add/edit：
--   WHERE m.perms LIKE 'oa:%' AND (m.perms LIKE '%:list' OR m.perms LIKE '%:query'
--          OR m.perms LIKE '%:add' OR m.perms LIKE '%:edit');
-- 授权后务必用一个普通角色账号回归登录 -> 打开各 OA 页面验证。
COMMIT;
