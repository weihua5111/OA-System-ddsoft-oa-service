-- =============================================================================
-- 伙伴关系管理系统 · 06 卷 · 采购门户域 F5 权限点菜单（20261117-chenweihua）
-- 契约：06-采购门户域.md §6.5（12 内部资源控制器 @SaCheckPermission）；00 卷通用菜单约定
-- 裁决：
--   1) 内部 12 资源控制器的 perms 落 sys_menu F 型权限点（parent_id=1），共 22 个；
--      驾驶舱/首页/门户 public/supplier/expert/workspace 走 @SaCheckLogin 或公开，无 perms。
--   2) 对外门户与工作台菜单为前端本地配置（契约 §6.6 workspaceMenus），后端不建 C 型页面菜单。
--   3) menu_id 续 05 卷 12357 ⇒ 12358–12379；sort 续 852 ⇒ 853–874。
--   4) 幂等：WHERE NOT EXISTS by perms；超级管理员 role_id=1 绑定本批。
-- =============================================================================
BEGIN;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12358, '采购-项目-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:procurement:project:list', '#', 1, NOW(), '采购门户域权限点（06 卷 §6.5）', 853, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:procurement:project:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12359, '采购-项目-编辑', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:procurement:project:edit', '#', 1, NOW(), '采购门户域权限点（06 卷 §6.5）', 854, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:procurement:project:edit');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12360, '采购-标段-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:procurement:lot:list', '#', 1, NOW(), '采购门户域权限点（06 卷 §6.5）', 855, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:procurement:lot:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12361, '采购-标段-编辑', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:procurement:lot:edit', '#', 1, NOW(), '采购门户域权限点（06 卷 §6.5）', 856, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:procurement:lot:edit');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12362, '采购-公告-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:procurement:notice:list', '#', 1, NOW(), '采购门户域权限点（06 卷 §6.5）', 857, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:procurement:notice:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12363, '采购-公告-编辑', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:procurement:notice:edit', '#', 1, NOW(), '采购门户域权限点（06 卷 §6.5）', 858, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:procurement:notice:edit');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12364, '采购-报名-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:procurement:registration:list', '#', 1, NOW(), '采购门户域权限点（06 卷 §6.5）', 859, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:procurement:registration:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12365, '采购-报名-编辑', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:procurement:registration:edit', '#', 1, NOW(), '采购门户域权限点（06 卷 §6.5）', 860, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:procurement:registration:edit');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12366, '采购-保证金-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:procurement:deposit:list', '#', 1, NOW(), '采购门户域权限点（06 卷 §6.5）', 861, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:procurement:deposit:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12367, '采购-保证金-编辑', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:procurement:deposit:edit', '#', 1, NOW(), '采购门户域权限点（06 卷 §6.5）', 862, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:procurement:deposit:edit');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12368, '采购-投标-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:procurement:bid:list', '#', 1, NOW(), '采购门户域权限点（06 卷 §6.5）', 863, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:procurement:bid:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12369, '采购-投标-编辑', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:procurement:bid:edit', '#', 1, NOW(), '采购门户域权限点（06 卷 §6.5）', 864, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:procurement:bid:edit');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12370, '采购-开标-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:procurement:opening:list', '#', 1, NOW(), '采购门户域权限点（06 卷 §6.5）', 865, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:procurement:opening:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12371, '采购-评标-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:procurement:evaluation:list', '#', 1, NOW(), '采购门户域权限点（06 卷 §6.5）', 866, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:procurement:evaluation:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12372, '采购-评标-编辑', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:procurement:evaluation:edit', '#', 1, NOW(), '采购门户域权限点（06 卷 §6.5）', 867, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:procurement:evaluation:edit');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12373, '采购-专家-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:procurement:expert:list', '#', 1, NOW(), '采购门户域权限点（06 卷 §6.5）', 868, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:procurement:expert:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12374, '采购-专家-编辑', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:procurement:expert:edit', '#', 1, NOW(), '采购门户域权限点（06 卷 §6.5）', 869, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:procurement:expert:edit');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12375, '采购-定标-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:procurement:award:list', '#', 1, NOW(), '采购门户域权限点（06 卷 §6.5）', 870, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:procurement:award:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12376, '采购-定标-编辑', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:procurement:award:edit', '#', 1, NOW(), '采购门户域权限点（06 卷 §6.5）', 871, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:procurement:award:edit');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12377, '采购-供应商-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:procurement:supplier:list', '#', 1, NOW(), '采购门户域权限点（06 卷 §6.5）', 872, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:procurement:supplier:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12378, '采购-供应商-编辑', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:procurement:supplier:edit', '#', 1, NOW(), '采购门户域权限点（06 卷 §6.5）', 873, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:procurement:supplier:edit');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12379, '采购-审计-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:procurement:audit:list', '#', 1, NOW(), '采购门户域权限点（06 卷 §6.5）', 874, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:procurement:audit:list');

-- 超级管理员 role_id=1 绑定本批权限点
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id FROM sys_menu m WHERE m.menu_id BETWEEN 12358 AND 12379
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

COMMIT;
