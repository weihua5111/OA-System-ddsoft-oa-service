-- ============================================================================
-- 设备资产管理系统 F0 · 菜单权限点（V20261221_02）
-- menu_id 12644 起接 M2 的 12623~12643；按 perms 幂等，不新增侧边栏。
-- 为什么每个写操作单独编码：Controller 的 @SaCheckPermission 与这里一一对应，
-- 尤其「过账/验收/回写/推送」这类高风险动作不混进普通编辑权限。
-- Flyway 自管事务，脚本内不写 BEGIN/COMMIT。
-- ============================================================================

-- 开放集成
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12644, '资产-F0-开放集成-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:openApi:list', '#', 1, NOW(), 'F0 开放集成：asset:openApi:list', 1044, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:openApi:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12645, '资产-F0-开放集成-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:openApi:add', '#', 1, NOW(), 'F0 开放集成：asset:openApi:add', 1045, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:openApi:add');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12646, '资产-F0-开放集成-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:openApi:edit', '#', 1, NOW(), 'F0 开放集成：asset:openApi:edit', 1046, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:openApi:edit');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12647, '资产-F0-开放集成-删除', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:openApi:remove', '#', 1, NOW(), 'F0 开放集成：asset:openApi:remove', 1047, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:openApi:remove');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12648, '资产-F0-开放集成-推送', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:openApi:push', '#', 1, NOW(), 'F0 开放集成：asset:openApi:push', 1048, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:openApi:push');
-- 折旧计提
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12649, '资产-F0-折旧计提-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:depreciation:list', '#', 1, NOW(), 'F0 折旧计提：asset:depreciation:list', 1049, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:depreciation:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12650, '资产-F0-折旧计提-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:depreciation:add', '#', 1, NOW(), 'F0 折旧计提：asset:depreciation:add', 1050, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:depreciation:add');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12651, '资产-F0-折旧计提-过账', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:depreciation:post', '#', 1, NOW(), 'F0 折旧计提：asset:depreciation:post', 1051, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:depreciation:post');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12652, '资产-F0-折旧计提-凭证', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:depreciation:voucher', '#', 1, NOW(), 'F0 折旧计提：asset:depreciation:voucher', 1052, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:depreciation:voucher');
-- 员工自助
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12653, '资产-F0-员工自助-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:self:list', '#', 1, NOW(), 'F0 员工自助：asset:self:list', 1053, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:self:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12654, '资产-F0-员工自助-确认', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:self:confirm', '#', 1, NOW(), 'F0 员工自助：asset:self:confirm', 1054, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:self:confirm');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12673, '资产-F0-员工自助-分发', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:self:distribute', '#', 1, NOW(), 'F0 员工自助：asset:self:distribute', 1073, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:self:distribute');
-- 点检核验
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12655, '资产-F0-点检核验-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:inspection:list', '#', 1, NOW(), 'F0 点检核验：asset:inspection:list', 1055, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:inspection:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12656, '资产-F0-点检核验-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:inspection:add', '#', 1, NOW(), 'F0 点检核验：asset:inspection:add', 1056, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:inspection:add');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12657, '资产-F0-点检核验-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:inspection:edit', '#', 1, NOW(), 'F0 点检核验：asset:inspection:edit', 1057, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:inspection:edit');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12658, '资产-F0-点检核验-执行', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:inspection:execute', '#', 1, NOW(), 'F0 点检核验：asset:inspection:execute', 1058, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:inspection:execute');
-- 专项台账
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12659, '资产-F0-专项台账-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:compliance:list', '#', 1, NOW(), 'F0 专项台账：asset:compliance:list', 1059, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:compliance:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12660, '资产-F0-专项台账-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:compliance:add', '#', 1, NOW(), 'F0 专项台账：asset:compliance:add', 1060, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:compliance:add');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12661, '资产-F0-专项台账-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:compliance:edit', '#', 1, NOW(), 'F0 专项台账：asset:compliance:edit', 1061, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:compliance:edit');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12662, '资产-F0-专项台账-检定', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:compliance:verify', '#', 1, NOW(), 'F0 专项台账：asset:compliance:verify', 1062, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:compliance:verify');
-- 购置验收
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12663, '资产-F0-购置验收-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:purchase:list', '#', 1, NOW(), 'F0 购置验收：asset:purchase:list', 1063, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:purchase:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12664, '资产-F0-购置验收-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:purchase:add', '#', 1, NOW(), 'F0 购置验收：asset:purchase:add', 1064, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:purchase:add');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12665, '资产-F0-购置验收-验收', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:purchase:accept', '#', 1, NOW(), 'F0 购置验收：asset:purchase:accept', 1065, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:purchase:accept');
-- 故障知识库
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12666, '资产-F0-故障知识库-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:knowledge:list', '#', 1, NOW(), 'F0 故障知识库：asset:knowledge:list', 1066, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:knowledge:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12667, '资产-F0-故障知识库-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:knowledge:add', '#', 1, NOW(), 'F0 故障知识库：asset:knowledge:add', 1067, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:knowledge:add');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12668, '资产-F0-故障知识库-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:knowledge:edit', '#', 1, NOW(), 'F0 故障知识库：asset:knowledge:edit', 1068, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:knowledge:edit');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12669, '资产-F0-故障知识库-引用', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:knowledge:reference', '#', 1, NOW(), 'F0 故障知识库：asset:knowledge:reference', 1069, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:knowledge:reference');
-- 盘点反写
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12670, '资产-F0-盘点反写-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:inventory:list', '#', 1, NOW(), 'F0 盘点反写：asset:inventory:list', 1070, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:inventory:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12671, '资产-F0-盘点反写-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:inventory:add', '#', 1, NOW(), 'F0 盘点反写：asset:inventory:add', 1071, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:inventory:add');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12672, '资产-F0-盘点反写-回写', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:inventory:writeback', '#', 1, NOW(), 'F0 盘点反写：asset:inventory:writeback', 1072, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:inventory:writeback');
-- 超管绑定：只补缺不重复插入
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, menu_id FROM sys_menu
WHERE perms LIKE 'asset:%'
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                  WHERE rm.role_id = 1 AND rm.menu_id = sys_menu.menu_id);
