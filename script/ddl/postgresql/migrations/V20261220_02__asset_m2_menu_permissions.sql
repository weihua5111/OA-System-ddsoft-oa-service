-- ============================================================================
-- 设备资产管理系统 M2 · 菜单权限点（V20261220_02）
-- menu_id 12623~12643 接 M1 的 12600~12622；按 perms 幂等，不新增侧边栏。
-- 为什么每个写操作都单独编码：Controller 的 @SaCheckPermission 与这里一一对应，
-- 超管之外按码授权，避免把「生效/冲销」这种高风险动作混进普通编辑权限。
-- Flyway 自管事务，脚本内不写 BEGIN/COMMIT。
-- ============================================================================

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12623, '资产-单据-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:bill:list', '#', 1, NOW(), '资产单据分页与详情', 1023, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:bill:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12624, '资产-单据-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:bill:add', '#', 1, NOW(), '新建资产单据（含明细）', 1024, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:bill:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12625, '资产-单据-提交', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:bill:edit', '#', 1, NOW(), '单据提交审批与作废', 1025, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:bill:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12626, '资产-单据-审批', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:bill:approve', '#', 1, NOW(), '资产单据审批通过', 1026, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:bill:approve');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12627, '资产-单据-生效', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:bill:effect', '#', 1, NOW(), '资产单据生效（回写资产）', 1027, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:bill:effect');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12628, '资产-单据-冲销', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:bill:reverse', '#', 1, NOW(), '资产单据冲销（逆写资产）', 1028, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:bill:reverse');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12629, '资产-维保计划-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:maintPlan:list', '#', 1, NOW(), '维保计划分页', 1029, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:maintPlan:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12630, '资产-维保计划-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:maintPlan:add', '#', 1, NOW(), '新建维保计划', 1030, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:maintPlan:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12631, '资产-维保计划-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:maintPlan:edit', '#', 1, NOW(), '维保计划修改与启停', 1031, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:maintPlan:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12632, '资产-维保计划-触发', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:maintPlan:trigger', '#', 1, NOW(), '手动触发生成 PM 记录', 1032, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:maintPlan:trigger');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12633, '资产-入库-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:stockIn:list', '#', 1, NOW(), '采购入库单分页与详情', 1033, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:stockIn:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12634, '资产-入库-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:stockIn:add', '#', 1, NOW(), '新建采购入库单（含明细）', 1034, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:stockIn:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12635, '资产-入库-过账', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:stockIn:post', '#', 1, NOW(), '入库过账（库存增加唯一入口）', 1035, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:stockIn:post');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12636, '资产-备件-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:spare:list', '#', 1, NOW(), '备件分页与出入库流水', 1036, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:spare:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12637, '资产-备件-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:spare:add', '#', 1, NOW(), '新建备件主数据', 1037, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:spare:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12638, '资产-备件-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:spare:edit', '#', 1, NOW(), '备件主数据修改（不含库存）', 1038, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:spare:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12639, '资产-BOM-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:bom:list', '#', 1, NOW(), '资产组件清单版本列表与详情', 1039, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:bom:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12640, '资产-BOM-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:bom:add', '#', 1, NOW(), '新建 BOM 版本（含明细）', 1040, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:bom:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12641, '资产-BOM-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:bom:edit', '#', 1, NOW(), '编辑 BOM 草稿', 1041, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:bom:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12642, '资产-BOM-发布', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:bom:publish', '#', 1, NOW(), '发布 BOM 并作废旧版本', 1042, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:bom:publish');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12643, '资产-BOM-删除', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:bom:remove', '#', 1, NOW(), '删除 BOM 草稿（PUBLISHED 不可删）', 1043, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:bom:remove');

-- 超管绑定：只补缺不重复插入；M1 脚本已绑定旧码，这里补 M2 新码
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, menu_id FROM sys_menu
WHERE perms LIKE 'asset:%'
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                  WHERE rm.role_id = 1 AND rm.menu_id = sys_menu.menu_id);
