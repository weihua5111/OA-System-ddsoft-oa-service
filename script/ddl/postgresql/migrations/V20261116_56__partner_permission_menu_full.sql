-- ============================================================================
-- V20261116_56 伙伴关系管理 · 权限点菜单补齐（05 卷收尾批，20261116-chenweihua）
--
-- 依据文档：D:\dev\oa-web\docs\partner-backend-contract\ v1.1 §5.12 验收要点 5「菜单 SQL 覆盖全部权限点」。
-- 机械比对控制器 @SaCheckPermission 与既有迁移 perms，补齐 03/04/05 卷遗漏的纯权限点（menu_type=F）。
-- 约定同 V20261115_11 / V20261116_27：parent_id=1、不新增侧边栏（前端 customRoutes 声明）、
--   幂等 WHERE NOT EXISTS by perms、menu_id 12000 号段续排、超级管理员 role_id=1 同步绑定。
-- ============================================================================

BEGIN;

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12223, '伙伴分析-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:analytics:list', '#', 1, NOW(), '伙伴分析权限点（05 卷收尾补齐）', 718, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:analytics:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12224, '伙伴审计-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:audit:list', '#', 1, NOW(), '伙伴审计权限点（05 卷收尾补齐）', 719, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:audit:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12225, '伙伴审计-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:audit:add', '#', 1, NOW(), '伙伴审计权限点（05 卷收尾补齐）', 720, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:audit:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12226, '伙伴审计-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:audit:edit', '#', 1, NOW(), '伙伴审计权限点（05 卷收尾补齐）', 721, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:audit:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12227, '伙伴认证-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:certification:list', '#', 1, NOW(), '伙伴认证权限点（05 卷收尾补齐）', 722, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:certification:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12228, '伙伴认证-详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:certification:query', '#', 1, NOW(), '伙伴认证权限点（05 卷收尾补齐）', 723, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:certification:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12229, '伙伴认证-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:certification:add', '#', 1, NOW(), '伙伴认证权限点（05 卷收尾补齐）', 724, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:certification:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12230, '伙伴认证-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:certification:edit', '#', 1, NOW(), '伙伴认证权限点（05 卷收尾补齐）', 725, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:certification:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12231, '伙伴认证-删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:certification:remove', '#', 1, NOW(), '伙伴认证权限点（05 卷收尾补齐）', 726, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:certification:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12232, '变更申请-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:change:list', '#', 1, NOW(), '变更申请权限点（05 卷收尾补齐）', 727, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:change:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12233, '变更申请-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:change:add', '#', 1, NOW(), '变更申请权限点（05 卷收尾补齐）', 728, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:change:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12234, '变更申请-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:change:edit', '#', 1, NOW(), '变更申请权限点（05 卷收尾补齐）', 729, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:change:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12235, '变更流水-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:changelog:add', '#', 1, NOW(), '变更流水权限点（05 卷收尾补齐）', 730, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:changelog:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12236, '佣金核算-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:commission:list', '#', 1, NOW(), '佣金核算权限点（05 卷收尾补齐）', 731, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:commission:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12237, '佣金核算-详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:commission:query', '#', 1, NOW(), '佣金核算权限点（05 卷收尾补齐）', 732, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:commission:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12238, '佣金核算-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:commission:add', '#', 1, NOW(), '佣金核算权限点（05 卷收尾补齐）', 733, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:commission:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12239, '佣金核算-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:commission:edit', '#', 1, NOW(), '佣金核算权限点（05 卷收尾补齐）', 734, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:commission:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12240, '佣金核算-删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:commission:remove', '#', 1, NOW(), '佣金核算权限点（05 卷收尾补齐）', 735, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:commission:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12241, '合同关联-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:contractRel:list', '#', 1, NOW(), '合同关联权限点（05 卷收尾补齐）', 736, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:contractRel:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12242, '合同关联-详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:contractRel:query', '#', 1, NOW(), '合同关联权限点（05 卷收尾补齐）', 737, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:contractRel:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12243, '合同关联-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:contractRel:add', '#', 1, NOW(), '合同关联权限点（05 卷收尾补齐）', 738, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:contractRel:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12244, '合同关联-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:contractRel:edit', '#', 1, NOW(), '合同关联权限点（05 卷收尾补齐）', 739, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:contractRel:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12245, '合同关联-删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:contractRel:remove', '#', 1, NOW(), '合同关联权限点（05 卷收尾补齐）', 740, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:contractRel:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12246, '商机报备-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:deal-reg:list', '#', 1, NOW(), '商机报备权限点（05 卷收尾补齐）', 741, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:deal-reg:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12247, '商机报备-详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:deal-reg:query', '#', 1, NOW(), '商机报备权限点（05 卷收尾补齐）', 742, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:deal-reg:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12248, '商机报备-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:deal-reg:add', '#', 1, NOW(), '商机报备权限点（05 卷收尾补齐）', 743, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:deal-reg:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12249, '商机报备-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:deal-reg:edit', '#', 1, NOW(), '商机报备权限点（05 卷收尾补齐）', 744, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:deal-reg:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12250, '商机报备-删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:deal-reg:remove', '#', 1, NOW(), '商机报备权限点（05 卷收尾补齐）', 745, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:deal-reg:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12251, '交付单-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:delivery:list', '#', 1, NOW(), '交付单权限点（05 卷收尾补齐）', 746, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:delivery:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12252, '交付单-详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:delivery:query', '#', 1, NOW(), '交付单权限点（05 卷收尾补齐）', 747, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:delivery:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12253, '交付单-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:delivery:add', '#', 1, NOW(), '交付单权限点（05 卷收尾补齐）', 748, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:delivery:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12254, '交付单-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:delivery:edit', '#', 1, NOW(), '交付单权限点（05 卷收尾补齐）', 749, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:delivery:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12255, '交付单-删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:delivery:remove', '#', 1, NOW(), '交付单权限点（05 卷收尾补齐）', 750, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:delivery:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12256, '退出管理-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:exit:list', '#', 1, NOW(), '退出管理权限点（05 卷收尾补齐）', 751, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:exit:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12257, '退出管理-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:exit:add', '#', 1, NOW(), '退出管理权限点（05 卷收尾补齐）', 752, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:exit:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12258, '退出管理-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:exit:edit', '#', 1, NOW(), '退出管理权限点（05 卷收尾补齐）', 753, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:exit:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12259, '财务健康-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:finance:list', '#', 1, NOW(), '财务健康权限点（05 卷收尾补齐）', 754, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:finance:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12260, '履约单-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:fulfillment:list', '#', 1, NOW(), '履约单权限点（05 卷收尾补齐）', 755, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:fulfillment:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12261, '履约单-详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:fulfillment:query', '#', 1, NOW(), '履约单权限点（05 卷收尾补齐）', 756, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:fulfillment:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12262, '履约单-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:fulfillment:add', '#', 1, NOW(), '履约单权限点（05 卷收尾补齐）', 757, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:fulfillment:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12263, '履约单-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:fulfillment:edit', '#', 1, NOW(), '履约单权限点（05 卷收尾补齐）', 758, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:fulfillment:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12264, '履约单-删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:fulfillment:remove', '#', 1, NOW(), '履约单权限点（05 卷收尾补齐）', 759, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:fulfillment:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12265, '门户身份-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:identity:list', '#', 1, NOW(), '门户身份权限点（05 卷收尾补齐）', 760, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:identity:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12266, '门户身份-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:identity:add', '#', 1, NOW(), '门户身份权限点（05 卷收尾补齐）', 761, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:identity:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12267, '门户身份-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:identity:edit', '#', 1, NOW(), '门户身份权限点（05 卷收尾补齐）', 762, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:identity:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12268, '系统集成-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:integration:list', '#', 1, NOW(), '系统集成权限点（05 卷收尾补齐）', 763, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:integration:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12269, '系统集成-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:integration:edit', '#', 1, NOW(), '系统集成权限点（05 卷收尾补齐）', 764, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:integration:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12270, '发票-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:invoice:list', '#', 1, NOW(), '发票权限点（05 卷收尾补齐）', 765, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:invoice:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12271, '发票-详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:invoice:query', '#', 1, NOW(), '发票权限点（05 卷收尾补齐）', 766, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:invoice:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12272, '发票-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:invoice:add', '#', 1, NOW(), '发票权限点（05 卷收尾补齐）', 767, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:invoice:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12273, '发票-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:invoice:edit', '#', 1, NOW(), '发票权限点（05 卷收尾补齐）', 768, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:invoice:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12274, '发票-删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:invoice:remove', '#', 1, NOW(), '发票权限点（05 卷收尾补齐）', 769, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:invoice:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12275, '联合商机-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:joint-opp:list', '#', 1, NOW(), '联合商机权限点（05 卷收尾补齐）', 770, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:joint-opp:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12276, '联合商机-详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:joint-opp:query', '#', 1, NOW(), '联合商机权限点（05 卷收尾补齐）', 771, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:joint-opp:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12277, '联合商机-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:joint-opp:add', '#', 1, NOW(), '联合商机权限点（05 卷收尾补齐）', 772, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:joint-opp:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12278, '联合商机-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:joint-opp:edit', '#', 1, NOW(), '联合商机权限点（05 卷收尾补齐）', 773, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:joint-opp:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12279, '联合商机-删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:joint-opp:remove', '#', 1, NOW(), '联合商机权限点（05 卷收尾补齐）', 774, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:joint-opp:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12280, '消息通知-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:notify:list', '#', 1, NOW(), '消息通知权限点（05 卷收尾补齐）', 775, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:notify:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12281, '消息通知-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:notify:edit', '#', 1, NOW(), '消息通知权限点（05 卷收尾补齐）', 776, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:notify:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12282, '专项商机-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:opportunity:list', '#', 1, NOW(), '专项商机权限点（05 卷收尾补齐）', 777, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:opportunity:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12283, '专项商机-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:opportunity:add', '#', 1, NOW(), '专项商机权限点（05 卷收尾补齐）', 778, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:opportunity:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12284, '专项商机-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:opportunity:edit', '#', 1, NOW(), '专项商机权限点（05 卷收尾补齐）', 779, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:opportunity:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12285, '付款单-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:payment:list', '#', 1, NOW(), '付款单权限点（05 卷收尾补齐）', 780, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:payment:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12286, '付款单-详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:payment:query', '#', 1, NOW(), '付款单权限点（05 卷收尾补齐）', 781, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:payment:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12287, '付款单-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:payment:add', '#', 1, NOW(), '付款单权限点（05 卷收尾补齐）', 782, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:payment:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12288, '付款单-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:payment:edit', '#', 1, NOW(), '付款单权限点（05 卷收尾补齐）', 783, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:payment:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12289, '伙伴绩效-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:performance:list', '#', 1, NOW(), '伙伴绩效权限点（05 卷收尾补齐）', 784, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:performance:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12290, '伙伴绩效-详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:performance:query', '#', 1, NOW(), '伙伴绩效权限点（05 卷收尾补齐）', 785, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:performance:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12291, '伙伴绩效-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:performance:add', '#', 1, NOW(), '伙伴绩效权限点（05 卷收尾补齐）', 786, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:performance:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12292, '伙伴绩效-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:performance:edit', '#', 1, NOW(), '伙伴绩效权限点（05 卷收尾补齐）', 787, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:performance:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12293, '伙伴绩效-删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:performance:remove', '#', 1, NOW(), '伙伴绩效权限点（05 卷收尾补齐）', 788, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:performance:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12294, '伙伴门户-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:portal:list', '#', 1, NOW(), '伙伴门户权限点（05 卷收尾补齐）', 789, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:portal:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12295, '伙伴门户-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:portal:add', '#', 1, NOW(), '伙伴门户权限点（05 卷收尾补齐）', 790, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:portal:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12296, '伙伴门户-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:portal:edit', '#', 1, NOW(), '伙伴门户权限点（05 卷收尾补齐）', 791, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:portal:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12297, '价格协议-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:priceAgreement:list', '#', 1, NOW(), '价格协议权限点（05 卷收尾补齐）', 792, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:priceAgreement:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12298, '价格协议-详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:priceAgreement:query', '#', 1, NOW(), '价格协议权限点（05 卷收尾补齐）', 793, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:priceAgreement:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12299, '价格协议-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:priceAgreement:add', '#', 1, NOW(), '价格协议权限点（05 卷收尾补齐）', 794, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:priceAgreement:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12300, '价格协议-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:priceAgreement:edit', '#', 1, NOW(), '价格协议权限点（05 卷收尾补齐）', 795, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:priceAgreement:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12301, '价格协议-删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:priceAgreement:remove', '#', 1, NOW(), '价格协议权限点（05 卷收尾补齐）', 796, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:priceAgreement:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12302, '采购订单-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:purchaseOrder:list', '#', 1, NOW(), '采购订单权限点（05 卷收尾补齐）', 797, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:purchaseOrder:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12303, '采购订单-详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:purchaseOrder:query', '#', 1, NOW(), '采购订单权限点（05 卷收尾补齐）', 798, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:purchaseOrder:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12304, '采购订单-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:purchaseOrder:add', '#', 1, NOW(), '采购订单权限点（05 卷收尾补齐）', 799, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:purchaseOrder:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12305, '采购订单-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:purchaseOrder:edit', '#', 1, NOW(), '采购订单权限点（05 卷收尾补齐）', 800, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:purchaseOrder:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12306, '采购订单-删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:purchaseOrder:remove', '#', 1, NOW(), '采购订单权限点（05 卷收尾补齐）', 801, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:purchaseOrder:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12307, '质检单-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:qualityCheck:list', '#', 1, NOW(), '质检单权限点（05 卷收尾补齐）', 802, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:qualityCheck:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12308, '质检单-详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:qualityCheck:query', '#', 1, NOW(), '质检单权限点（05 卷收尾补齐）', 803, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:qualityCheck:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12309, '质检单-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:qualityCheck:add', '#', 1, NOW(), '质检单权限点（05 卷收尾补齐）', 804, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:qualityCheck:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12310, '质检单-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:qualityCheck:edit', '#', 1, NOW(), '质检单权限点（05 卷收尾补齐）', 805, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:qualityCheck:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12311, '质检单-删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:qualityCheck:remove', '#', 1, NOW(), '质检单权限点（05 卷收尾补齐）', 806, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:qualityCheck:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12312, '对账单-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:reconciliation:list', '#', 1, NOW(), '对账单权限点（05 卷收尾补齐）', 807, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:reconciliation:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12313, '对账单-详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:reconciliation:query', '#', 1, NOW(), '对账单权限点（05 卷收尾补齐）', 808, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:reconciliation:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12314, '对账单-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:reconciliation:add', '#', 1, NOW(), '对账单权限点（05 卷收尾补齐）', 809, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:reconciliation:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12315, '对账单-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:reconciliation:edit', '#', 1, NOW(), '对账单权限点（05 卷收尾补齐）', 810, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:reconciliation:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12316, '对账单-删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:reconciliation:remove', '#', 1, NOW(), '对账单权限点（05 卷收尾补齐）', 811, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:reconciliation:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12317, '请购单-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:requisition:list', '#', 1, NOW(), '请购单权限点（05 卷收尾补齐）', 812, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:requisition:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12318, '请购单-详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:requisition:query', '#', 1, NOW(), '请购单权限点（05 卷收尾补齐）', 813, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:requisition:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12319, '请购单-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:requisition:add', '#', 1, NOW(), '请购单权限点（05 卷收尾补齐）', 814, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:requisition:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12320, '请购单-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:requisition:edit', '#', 1, NOW(), '请购单权限点（05 卷收尾补齐）', 815, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:requisition:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12321, '请购单-删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:requisition:remove', '#', 1, NOW(), '请购单权限点（05 卷收尾补齐）', 816, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:requisition:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12322, '退货单-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:returnOrder:list', '#', 1, NOW(), '退货单权限点（05 卷收尾补齐）', 817, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:returnOrder:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12323, '退货单-详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:returnOrder:query', '#', 1, NOW(), '退货单权限点（05 卷收尾补齐）', 818, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:returnOrder:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12324, '退货单-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:returnOrder:add', '#', 1, NOW(), '退货单权限点（05 卷收尾补齐）', 819, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:returnOrder:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12325, '退货单-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:returnOrder:edit', '#', 1, NOW(), '退货单权限点（05 卷收尾补齐）', 820, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:returnOrder:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12326, '退货单-删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:returnOrder:remove', '#', 1, NOW(), '退货单权限点（05 卷收尾补齐）', 821, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:returnOrder:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12327, '询价单-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:rfq:list', '#', 1, NOW(), '询价单权限点（05 卷收尾补齐）', 822, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:rfq:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12328, '询价单-详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:rfq:query', '#', 1, NOW(), '询价单权限点（05 卷收尾补齐）', 823, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:rfq:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12329, '询价单-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:rfq:add', '#', 1, NOW(), '询价单权限点（05 卷收尾补齐）', 824, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:rfq:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12330, '询价单-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:rfq:edit', '#', 1, NOW(), '询价单权限点（05 卷收尾补齐）', 825, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:rfq:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12331, '询价单-删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:rfq:remove', '#', 1, NOW(), '询价单权限点（05 卷收尾补齐）', 826, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:rfq:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12332, '样品管理-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:sample:list', '#', 1, NOW(), '样品管理权限点（05 卷收尾补齐）', 827, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:sample:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12333, '样品管理-详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:sample:query', '#', 1, NOW(), '样品管理权限点（05 卷收尾补齐）', 828, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:sample:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12334, '样品管理-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:sample:add', '#', 1, NOW(), '样品管理权限点（05 卷收尾补齐）', 829, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:sample:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12335, '样品管理-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:sample:edit', '#', 1, NOW(), '样品管理权限点（05 卷收尾补齐）', 830, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:sample:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12336, '结算单-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:settlement:list', '#', 1, NOW(), '结算单权限点（05 卷收尾补齐）', 831, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:settlement:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12337, '结算单-详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:settlement:query', '#', 1, NOW(), '结算单权限点（05 卷收尾补齐）', 832, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:settlement:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12338, '结算单-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:settlement:add', '#', 1, NOW(), '结算单权限点（05 卷收尾补齐）', 833, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:settlement:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12339, '结算单-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:settlement:edit', '#', 1, NOW(), '结算单权限点（05 卷收尾补齐）', 834, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:settlement:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12340, '结算单-删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:settlement:remove', '#', 1, NOW(), '结算单权限点（05 卷收尾补齐）', 835, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:settlement:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12341, '寻源-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:sourcing:list', '#', 1, NOW(), '寻源权限点（05 卷收尾补齐）', 836, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:sourcing:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12342, '寻源-详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:sourcing:query', '#', 1, NOW(), '寻源权限点（05 卷收尾补齐）', 837, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:sourcing:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12343, '寻源-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:sourcing:add', '#', 1, NOW(), '寻源权限点（05 卷收尾补齐）', 838, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:sourcing:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12344, '寻源-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:sourcing:edit', '#', 1, NOW(), '寻源权限点（05 卷收尾补齐）', 839, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:sourcing:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12345, '寻源-删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:sourcing:remove', '#', 1, NOW(), '寻源权限点（05 卷收尾补齐）', 840, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:sourcing:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12346, '服务工单-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:ticket:list', '#', 1, NOW(), '服务工单权限点（05 卷收尾补齐）', 841, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:ticket:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12347, '服务工单-详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:ticket:query', '#', 1, NOW(), '服务工单权限点（05 卷收尾补齐）', 842, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:ticket:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12348, '服务工单-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:ticket:add', '#', 1, NOW(), '服务工单权限点（05 卷收尾补齐）', 843, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:ticket:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12349, '服务工单-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:ticket:edit', '#', 1, NOW(), '服务工单权限点（05 卷收尾补齐）', 844, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:ticket:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12350, '服务工单-删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:ticket:remove', '#', 1, NOW(), '服务工单权限点（05 卷收尾补齐）', 845, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:ticket:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12351, '培训管理-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:training:list', '#', 1, NOW(), '培训管理权限点（05 卷收尾补齐）', 846, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:training:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12352, '培训管理-详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:training:query', '#', 1, NOW(), '培训管理权限点（05 卷收尾补齐）', 847, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:training:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12353, '培训管理-新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:training:add', '#', 1, NOW(), '培训管理权限点（05 卷收尾补齐）', 848, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:training:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12354, '培训管理-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:training:edit', '#', 1, NOW(), '培训管理权限点（05 卷收尾补齐）', 849, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:training:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12355, '培训管理-删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:training:remove', '#', 1, NOW(), '培训管理权限点（05 卷收尾补齐）', 850, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:training:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12356, '审批流程-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:workflow:list', '#', 1, NOW(), '审批流程权限点（05 卷收尾补齐）', 851, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:workflow:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12357, '审批流程-修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:workflow:edit', '#', 1, NOW(), '审批流程权限点（05 卷收尾补齐）', 852, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:workflow:edit');

-- 超级管理员 role_id=1 绑定本批权限点
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id FROM sys_menu m WHERE m.menu_id BETWEEN 12223 AND 12357
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

COMMIT;
