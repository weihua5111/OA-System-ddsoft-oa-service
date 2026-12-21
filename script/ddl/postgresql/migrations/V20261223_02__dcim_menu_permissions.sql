-- ============================================================================
-- DCIM 设备管理系统菜单权限点（V20261223_02）
-- menu_id 12717 起接 F1 的 12716；按 perms 幂等，不新增侧边栏。
-- 为什么写动作单独编码：Controller 的 @SaCheckPermission 与这里一一对应，
-- 尤其状态流转/告警确认派单关闭/变更提交/带外执行/复核不混进普通编辑权限。
-- Flyway 自管事务，脚本内不写 BEGIN/COMMIT。
-- ============================================================================

-- 资产-DCIM-告警闭环-新增
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12717, '资产-DCIM-告警闭环-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:alert:add', '#', 1, NOW(), 'DCIM 告警闭环：asset:dcim:alert:add', 1100, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:alert:add');

-- 资产-DCIM-告警闭环-派单
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12718, '资产-DCIM-告警闭环-派单', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:alert:assign', '#', 1, NOW(), 'DCIM 告警闭环：asset:dcim:alert:assign', 1101, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:alert:assign');

-- 资产-DCIM-告警闭环-关闭
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12719, '资产-DCIM-告警闭环-关闭', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:alert:close', '#', 1, NOW(), 'DCIM 告警闭环：asset:dcim:alert:close', 1102, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:alert:close');

-- 资产-DCIM-告警闭环-确认
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12720, '资产-DCIM-告警闭环-确认', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:alert:confirm', '#', 1, NOW(), 'DCIM 告警闭环：asset:dcim:alert:confirm', 1103, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:alert:confirm');

-- 资产-DCIM-告警闭环-列表
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12721, '资产-DCIM-告警闭环-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:alert:list', '#', 1, NOW(), 'DCIM 告警闭环：asset:dcim:alert:list', 1104, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:alert:list');

-- 资产-DCIM-变更单-新增
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12722, '资产-DCIM-变更单-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:change:add', '#', 1, NOW(), 'DCIM 变更单：asset:dcim:change:add', 1105, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:change:add');

-- 资产-DCIM-变更单-修改
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12723, '资产-DCIM-变更单-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:change:edit', '#', 1, NOW(), 'DCIM 变更单：asset:dcim:change:edit', 1106, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:change:edit');

-- 资产-DCIM-变更单-列表
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12724, '资产-DCIM-变更单-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:change:list', '#', 1, NOW(), 'DCIM 变更单：asset:dcim:change:list', 1107, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:change:list');

-- 资产-DCIM-变更单-删除
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12725, '资产-DCIM-变更单-删除', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:change:remove', '#', 1, NOW(), 'DCIM 变更单：asset:dcim:change:remove', 1108, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:change:remove');

-- 资产-DCIM-变更单-提交审批
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12726, '资产-DCIM-变更单-提交审批', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:change:submit', '#', 1, NOW(), 'DCIM 变更单：asset:dcim:change:submit', 1109, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:change:submit');

-- 资产-DCIM-设备台账-新增
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12727, '资产-DCIM-设备台账-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:device:add', '#', 1, NOW(), 'DCIM 设备台账：asset:dcim:device:add', 1110, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:device:add');

-- 资产-DCIM-设备台账-修改
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12728, '资产-DCIM-设备台账-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:device:edit', '#', 1, NOW(), 'DCIM 设备台账：asset:dcim:device:edit', 1111, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:device:edit');

-- 资产-DCIM-设备台账-列表
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12729, '资产-DCIM-设备台账-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:device:list', '#', 1, NOW(), 'DCIM 设备台账：asset:dcim:device:list', 1112, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:device:list');

-- 资产-DCIM-设备台账-删除
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12730, '资产-DCIM-设备台账-删除', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:device:remove', '#', 1, NOW(), 'DCIM 设备台账：asset:dcim:device:remove', 1113, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:device:remove');

-- 资产-DCIM-设备台账-状态流转
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12731, '资产-DCIM-设备台账-状态流转', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:device:transition', '#', 1, NOW(), 'DCIM 设备台账：asset:dcim:device:transition', 1114, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:device:transition');

-- 资产-DCIM-自动发现-新增
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12732, '资产-DCIM-自动发现-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:discovery:add', '#', 1, NOW(), 'DCIM 自动发现：asset:dcim:discovery:add', 1115, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:discovery:add');

-- 资产-DCIM-自动发现-确认
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12733, '资产-DCIM-自动发现-确认', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:discovery:confirm', '#', 1, NOW(), 'DCIM 自动发现：asset:dcim:discovery:confirm', 1116, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:discovery:confirm');

-- 资产-DCIM-自动发现-列表
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12734, '资产-DCIM-自动发现-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:discovery:list', '#', 1, NOW(), 'DCIM 自动发现：asset:dcim:discovery:list', 1117, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:discovery:list');

-- 资产-DCIM-双人复核-新增
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12735, '资产-DCIM-双人复核-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:dual:add', '#', 1, NOW(), 'DCIM 双人复核：asset:dcim:dual:add', 1118, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:dual:add');

-- 资产-DCIM-双人复核-列表
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12736, '资产-DCIM-双人复核-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:dual:list', '#', 1, NOW(), 'DCIM 双人复核：asset:dcim:dual:list', 1119, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:dual:list');

-- 资产-DCIM-双人复核-复核
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12737, '资产-DCIM-双人复核-复核', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:dual:review', '#', 1, NOW(), 'DCIM 双人复核：asset:dcim:dual:review', 1120, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:dual:review');

-- 资产-DCIM-值班排班-新增
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12738, '资产-DCIM-值班排班-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:duty:add', '#', 1, NOW(), 'DCIM 值班排班：asset:dcim:duty:add', 1121, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:duty:add');

-- 资产-DCIM-值班排班-修改
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12739, '资产-DCIM-值班排班-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:duty:edit', '#', 1, NOW(), 'DCIM 值班排班：asset:dcim:duty:edit', 1122, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:duty:edit');

-- 资产-DCIM-值班排班-列表
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12740, '资产-DCIM-值班排班-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:duty:list', '#', 1, NOW(), 'DCIM 值班排班：asset:dcim:duty:list', 1123, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:duty:list');

-- 资产-DCIM-值班排班-删除
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12741, '资产-DCIM-值班排班-删除', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:duty:remove', '#', 1, NOW(), 'DCIM 值班排班：asset:dcim:duty:remove', 1124, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:duty:remove');

-- 资产-DCIM-能效-新增
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12742, '资产-DCIM-能效-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:energy:add', '#', 1, NOW(), 'DCIM 能效：asset:dcim:energy:add', 1125, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:energy:add');

-- 资产-DCIM-能效-列表
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12743, '资产-DCIM-能效-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:energy:list', '#', 1, NOW(), 'DCIM 能效：asset:dcim:energy:list', 1126, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:energy:list');

-- 资产-DCIM-生命周期-列表
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12744, '资产-DCIM-生命周期-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:lifecycle:list', '#', 1, NOW(), 'DCIM 生命周期：asset:dcim:lifecycle:list', 1127, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:lifecycle:list');

-- 资产-DCIM-维保合同-新增
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12745, '资产-DCIM-维保合同-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:maint:add', '#', 1, NOW(), 'DCIM 维保合同：asset:dcim:maint:add', 1128, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:maint:add');

-- 资产-DCIM-维保合同-修改
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12746, '资产-DCIM-维保合同-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:maint:edit', '#', 1, NOW(), 'DCIM 维保合同：asset:dcim:maint:edit', 1129, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:maint:edit');

-- 资产-DCIM-维保合同-列表
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12747, '资产-DCIM-维保合同-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:maint:list', '#', 1, NOW(), 'DCIM 维保合同：asset:dcim:maint:list', 1130, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:maint:list');

-- 资产-DCIM-维保合同-删除
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12748, '资产-DCIM-维保合同-删除', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:maint:remove', '#', 1, NOW(), 'DCIM 维保合同：asset:dcim:maint:remove', 1131, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:maint:remove');

-- 资产-DCIM-动环监测-新增
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12749, '资产-DCIM-动环监测-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:monitor:add', '#', 1, NOW(), 'DCIM 动环监测：asset:dcim:monitor:add', 1132, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:monitor:add');

-- 资产-DCIM-动环监测-修改
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12750, '资产-DCIM-动环监测-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:monitor:edit', '#', 1, NOW(), 'DCIM 动环监测：asset:dcim:monitor:edit', 1133, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:monitor:edit');

-- 资产-DCIM-动环监测-列表
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12751, '资产-DCIM-动环监测-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:monitor:list', '#', 1, NOW(), 'DCIM 动环监测：asset:dcim:monitor:list', 1134, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:monitor:list');

-- 资产-DCIM-动环监测-删除
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12752, '资产-DCIM-动环监测-删除', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:monitor:remove', '#', 1, NOW(), 'DCIM 动环监测：asset:dcim:monitor:remove', 1135, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:monitor:remove');

-- 资产-DCIM-带外任务-新增
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12753, '资产-DCIM-带外任务-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:oob:add', '#', 1, NOW(), 'DCIM 带外任务：asset:dcim:oob:add', 1136, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:oob:add');

-- 资产-DCIM-带外任务-执行
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12754, '资产-DCIM-带外任务-执行', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:oob:execute', '#', 1, NOW(), 'DCIM 带外任务：asset:dcim:oob:execute', 1137, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:oob:execute');

-- 资产-DCIM-带外任务-列表
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12755, '资产-DCIM-带外任务-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:oob:list', '#', 1, NOW(), 'DCIM 带外任务：asset:dcim:oob:list', 1138, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:oob:list');

-- 资产-DCIM-数据权限-新增
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12756, '资产-DCIM-数据权限-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:permission:add', '#', 1, NOW(), 'DCIM 数据权限：asset:dcim:permission:add', 1139, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:permission:add');

-- 资产-DCIM-数据权限-修改
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12757, '资产-DCIM-数据权限-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:permission:edit', '#', 1, NOW(), 'DCIM 数据权限：asset:dcim:permission:edit', 1140, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:permission:edit');

-- 资产-DCIM-数据权限-列表
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12758, '资产-DCIM-数据权限-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:permission:list', '#', 1, NOW(), 'DCIM 数据权限：asset:dcim:permission:list', 1141, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:permission:list');

-- 资产-DCIM-数据权限-删除
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12759, '资产-DCIM-数据权限-删除', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:permission:remove', '#', 1, NOW(), 'DCIM 数据权限：asset:dcim:permission:remove', 1142, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:permission:remove');

-- 资产-DCIM-报表大屏-列表
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12760, '资产-DCIM-报表大屏-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:report:list', '#', 1, NOW(), 'DCIM 报表大屏：asset:dcim:report:list', 1143, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:report:list');

-- 资产-DCIM-空间与机柜容量-新增
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12761, '资产-DCIM-空间与机柜容量-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:space:add', '#', 1, NOW(), 'DCIM 空间与机柜容量：asset:dcim:space:add', 1144, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:space:add');

-- 资产-DCIM-空间与机柜容量-列表
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12762, '资产-DCIM-空间与机柜容量-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:space:list', '#', 1, NOW(), 'DCIM 空间与机柜容量：asset:dcim:space:list', 1145, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:space:list');

-- 资产-DCIM-空间与机柜容量-删除
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12763, '资产-DCIM-空间与机柜容量-删除', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:space:remove', '#', 1, NOW(), 'DCIM 空间与机柜容量：asset:dcim:space:remove', 1146, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:space:remove');

-- 资产-DCIM-访客预约-进出登记
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12764, '资产-DCIM-访客预约-进出登记', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:visitor:access', '#', 1, NOW(), 'DCIM 访客预约：asset:dcim:visitor:access', 1147, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:visitor:access');

-- 资产-DCIM-访客预约-新增
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12765, '资产-DCIM-访客预约-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:visitor:add', '#', 1, NOW(), 'DCIM 访客预约：asset:dcim:visitor:add', 1148, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:visitor:add');

-- 资产-DCIM-访客预约-审批
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12766, '资产-DCIM-访客预约-审批', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:visitor:approve', '#', 1, NOW(), 'DCIM 访客预约：asset:dcim:visitor:approve', 1149, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:visitor:approve');

-- 资产-DCIM-访客预约-列表
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12767, '资产-DCIM-访客预约-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:dcim:visitor:list', '#', 1, NOW(), 'DCIM 访客预约：asset:dcim:visitor:list', 1150, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:dcim:visitor:list');

-- 超管绑定：只补缺不重复插入
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, menu_id FROM sys_menu
WHERE perms LIKE 'asset:dcim:%'
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                  WHERE rm.role_id = 1 AND rm.menu_id = sys_menu.menu_id);
