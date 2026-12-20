-- ============================================================================
-- 设备资产管理系统 M1 · 菜单权限点（V20261219_02）
-- 20261219-chenweihua：23 个权限码对应 SysMenu F 节点；按 perms 幂等，
-- 不新增侧边栏目录，路由由前端 customRoutes 声明。 Flyway 自管事务。
-- menu_id 12600~12622 经库内与目录双重查重后占用。
-- ============================================================================

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12600, '资产-分类-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:category:list', '#', 1, NOW(), '资产分类树与属性模板查看', 1000, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:category:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12601, '资产-分类-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:category:add', '#', 1, NOW(), '资产分类新增', 1001, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:category:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12602, '资产-分类-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:category:edit', '#', 1, NOW(), '资产分类与属性模板修改', 1002, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:category:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12603, '资产-分类-删除', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:category:remove', '#', 1, NOW(), '资产分类删除', 1003, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:category:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12604, '资产-编码规则-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:codeRule:list', '#', 1, NOW(), '编码规则查看与预览', 1004, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:codeRule:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12605, '资产-编码规则-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:codeRule:edit', '#', 1, NOW(), '编码规则保存', 1005, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:codeRule:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12606, '资产-位置-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:location:list', '#', 1, NOW(), '位置树查看', 1006, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:location:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12607, '资产-位置-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:location:add', '#', 1, NOW(), '位置新增', 1007, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:location:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12608, '资产-位置-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:location:edit', '#', 1, NOW(), '位置修改与启停', 1008, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:location:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12609, '资产-位置-删除', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:location:remove', '#', 1, NOW(), '位置删除', 1009, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:location:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12610, '资产-供应商-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:supplier:list', '#', 1, NOW(), '供应商分页查看', 1010, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:supplier:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12611, '资产-供应商-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:supplier:add', '#', 1, NOW(), '供应商新增', 1011, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:supplier:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12612, '资产-供应商-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:supplier:edit', '#', 1, NOW(), '供应商修改与启停', 1012, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:supplier:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12613, '资产-品牌-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:brand:list', '#', 1, NOW(), '品牌列表查看', 1013, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:brand:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12614, '资产-品牌-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:brand:add', '#', 1, NOW(), '品牌新增', 1014, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:brand:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12615, '资产-型号-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:model:list', '#', 1, NOW(), '型号列表查看', 1015, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:model:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12616, '资产-型号-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:model:add', '#', 1, NOW(), '型号新增', 1016, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:model:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12617, '资产-台账-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:info:list', '#', 1, NOW(), '台账与详情/事件/附件/标签查看', 1017, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:info:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12618, '资产-台账-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:info:edit', '#', 1, NOW(), '台账非关键字段编辑/批量/附件/标签', 1018, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:info:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12619, '资产-台账-导出', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:info:export', '#', 1, NOW(), '台账异步导出', 1019, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:info:export');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12620, '资产-资产组-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:group:list', '#', 1, NOW(), '资产组分页查看', 1020, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:group:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12621, '资产-资产组-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:group:add', '#', 1, NOW(), '资产组新建', 1021, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:group:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12622, '资产-资产组-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:group:edit', '#', 1, NOW(), '资产组修改与解散', 1022, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:group:edit');

-- 超管绑定：只补缺不重复插入
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, menu_id FROM sys_menu
WHERE perms LIKE 'asset:%'
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                  WHERE rm.role_id = 1 AND rm.menu_id = sys_menu.menu_id);
