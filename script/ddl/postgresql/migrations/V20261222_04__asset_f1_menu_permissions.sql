-- ============================================================================
-- 设备资产管理系统 F1 · 菜单权限点（V20261222_04）
-- menu_id 12674~12716 接 F0 的 12644~12673；按 perms 幂等，不新增侧边栏。
-- 为什么每个写操作单独编码：Controller 的 @SaCheckPermission 与这里一一对应，
-- 尤其「U 位释放/拓扑编辑/定修执行/预算占用/SLA 升级」不混进普通编辑权限。
-- Flyway 自管事务，脚本内不写 BEGIN/COMMIT。
-- ============================================================================

-- IDC 机柜
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12674, '资产-F1-IDC 机柜-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:idc:rack:list', '#', 1, NOW(), 'F1 IDC 机柜：asset:idc:rack:list', 1074, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:idc:rack:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12675, '资产-F1-IDC 机柜-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:idc:rack:add', '#', 1, NOW(), 'F1 IDC 机柜：asset:idc:rack:add', 1075, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:idc:rack:add');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12676, '资产-F1-IDC 机柜-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:idc:rack:edit', '#', 1, NOW(), 'F1 IDC 机柜：asset:idc:rack:edit', 1076, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:idc:rack:edit');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12677, '资产-F1-IDC 机柜-删除', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:idc:rack:remove', '#', 1, NOW(), 'F1 IDC 机柜：asset:idc:rack:remove', 1077, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:idc:rack:remove');

-- IDC IPAM
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12678, '资产-F1-IDC IPAM-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:idc:ipam:list', '#', 1, NOW(), 'F1 IDC IPAM：asset:idc:ipam:list', 1078, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:idc:ipam:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12679, '资产-F1-IDC IPAM-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:idc:ipam:add', '#', 1, NOW(), 'F1 IDC IPAM：asset:idc:ipam:add', 1079, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:idc:ipam:add');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12680, '资产-F1-IDC IPAM-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:idc:ipam:edit', '#', 1, NOW(), 'F1 IDC IPAM：asset:idc:ipam:edit', 1080, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:idc:ipam:edit');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12681, '资产-F1-IDC IPAM-删除', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:idc:ipam:remove', '#', 1, NOW(), 'F1 IDC IPAM：asset:idc:ipam:remove', 1081, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:idc:ipam:remove');

-- IDC 端口
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12682, '资产-F1-IDC 端口-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:idc:port:list', '#', 1, NOW(), 'F1 IDC 端口：asset:idc:port:list', 1082, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:idc:port:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12683, '资产-F1-IDC 端口-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:idc:port:add', '#', 1, NOW(), 'F1 IDC 端口：asset:idc:port:add', 1083, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:idc:port:add');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12684, '资产-F1-IDC 端口-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:idc:port:edit', '#', 1, NOW(), 'F1 IDC 端口：asset:idc:port:edit', 1084, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:idc:port:edit');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12685, '资产-F1-IDC 端口-删除', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:idc:port:remove', '#', 1, NOW(), 'F1 IDC 端口：asset:idc:port:remove', 1085, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:idc:port:remove');

-- IDC 线缆
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12686, '资产-F1-IDC 线缆-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:idc:cable:list', '#', 1, NOW(), 'F1 IDC 线缆：asset:idc:cable:list', 1086, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:idc:cable:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12687, '资产-F1-IDC 线缆-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:idc:cable:add', '#', 1, NOW(), 'F1 IDC 线缆：asset:idc:cable:add', 1087, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:idc:cable:add');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12688, '资产-F1-IDC 线缆-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:idc:cable:edit', '#', 1, NOW(), 'F1 IDC 线缆：asset:idc:cable:edit', 1088, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:idc:cable:edit');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12689, '资产-F1-IDC 线缆-删除', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:idc:cable:remove', '#', 1, NOW(), 'F1 IDC 线缆：asset:idc:cable:remove', 1089, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:idc:cable:remove');

-- IDC 拓扑
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12690, '资产-F1-IDC 拓扑-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:idc:topo:list', '#', 1, NOW(), 'F1 IDC 拓扑：asset:idc:topo:list', 1090, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:idc:topo:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12691, '资产-F1-IDC 拓扑-编辑', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:idc:topo:edit', '#', 1, NOW(), 'F1 IDC 拓扑：asset:idc:topo:edit', 1091, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:idc:topo:edit');

-- 制造 OEE
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12692, '资产-F1-制造 OEE-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:mfg:oee:list', '#', 1, NOW(), 'F1 制造 OEE：asset:mfg:oee:list', 1092, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:mfg:oee:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12693, '资产-F1-制造 OEE-录入', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:mfg:oee:add', '#', 1, NOW(), 'F1 制造 OEE：asset:mfg:oee:add', 1093, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:mfg:oee:add');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12694, '资产-F1-制造 OEE-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:mfg:oee:edit', '#', 1, NOW(), 'F1 制造 OEE：asset:mfg:oee:edit', 1094, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:mfg:oee:edit');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12695, '资产-F1-制造 OEE-删除', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:mfg:oee:remove', '#', 1, NOW(), 'F1 制造 OEE：asset:mfg:oee:remove', 1095, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:mfg:oee:remove');

-- 制造工时指标
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12696, '资产-F1-制造工时指标-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:mfg:metric:list', '#', 1, NOW(), 'F1 制造工时指标：asset:mfg:metric:list', 1096, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:mfg:metric:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12697, '资产-F1-制造工时指标-录入', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:mfg:metric:add', '#', 1, NOW(), 'F1 制造工时指标：asset:mfg:metric:add', 1097, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:mfg:metric:add');

-- 制造点检定修
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12698, '资产-F1-制造点检定修-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:mfg:pm:list', '#', 1, NOW(), 'F1 制造点检定修：asset:mfg:pm:list', 1098, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:mfg:pm:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12699, '资产-F1-制造点检定修-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:mfg:pm:add', '#', 1, NOW(), 'F1 制造点检定修：asset:mfg:pm:add', 1099, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:mfg:pm:add');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12700, '资产-F1-制造点检定修-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:mfg:pm:edit', '#', 1, NOW(), 'F1 制造点检定修：asset:mfg:pm:edit', 1100, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:mfg:pm:edit');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12701, '资产-F1-制造点检定修-执行', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:mfg:pm:execute', '#', 1, NOW(), 'F1 制造点检定修：asset:mfg:pm:execute', 1101, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:mfg:pm:execute');

-- 制造预算
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12702, '资产-F1-制造预算-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:mfg:budget:list', '#', 1, NOW(), 'F1 制造预算：asset:mfg:budget:list', 1102, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:mfg:budget:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12703, '资产-F1-制造预算-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:mfg:budget:add', '#', 1, NOW(), 'F1 制造预算：asset:mfg:budget:add', 1103, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:mfg:budget:add');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12704, '资产-F1-制造预算-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:mfg:budget:edit', '#', 1, NOW(), 'F1 制造预算：asset:mfg:budget:edit', 1104, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:mfg:budget:edit');

-- ITSM SLA 策略
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12705, '资产-F1-ITSM SLA 策略-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:itsm:sla:list', '#', 1, NOW(), 'F1 ITSM SLA 策略：asset:itsm:sla:list', 1105, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:itsm:sla:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12706, '资产-F1-ITSM SLA 策略-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:itsm:sla:add', '#', 1, NOW(), 'F1 ITSM SLA 策略：asset:itsm:sla:add', 1106, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:itsm:sla:add');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12707, '资产-F1-ITSM SLA 策略-修改', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:itsm:sla:edit', '#', 1, NOW(), 'F1 ITSM SLA 策略：asset:itsm:sla:edit', 1107, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:itsm:sla:edit');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12708, '资产-F1-ITSM SLA 策略-删除', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:itsm:sla:remove', '#', 1, NOW(), 'F1 ITSM SLA 策略：asset:itsm:sla:remove', 1108, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:itsm:sla:remove');

-- ITSM SLA 计时
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12709, '资产-F1-ITSM SLA 计时-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:itsm:record:list', '#', 1, NOW(), 'F1 ITSM SLA 计时：asset:itsm:record:list', 1109, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:itsm:record:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12710, '资产-F1-ITSM SLA 计时-启动', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:itsm:record:add', '#', 1, NOW(), 'F1 ITSM SLA 计时：asset:itsm:record:add', 1110, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:itsm:record:add');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12711, '资产-F1-ITSM SLA 计时-升级', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:itsm:record:escalate', '#', 1, NOW(), 'F1 ITSM SLA 计时：asset:itsm:record:escalate', 1111, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:itsm:record:escalate');

-- ITSM CMDB
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12712, '资产-F1-ITSM CMDB-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:itsm:cmdb:list', '#', 1, NOW(), 'F1 ITSM CMDB：asset:itsm:cmdb:list', 1112, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:itsm:cmdb:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12713, '资产-F1-ITSM CMDB-新增', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:itsm:cmdb:add', '#', 1, NOW(), 'F1 ITSM CMDB：asset:itsm:cmdb:add', 1113, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:itsm:cmdb:add');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12714, '资产-F1-ITSM CMDB-删除', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:itsm:cmdb:remove', '#', 1, NOW(), 'F1 ITSM CMDB：asset:itsm:cmdb:remove', 1114, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:itsm:cmdb:remove');

-- ITSM 变更登记
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12715, '资产-F1-ITSM 变更登记-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:itsm:change:list', '#', 1, NOW(), 'F1 ITSM 变更登记：asset:itsm:change:list', 1115, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:itsm:change:list');
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 12716, '资产-F1-ITSM 变更登记-登记', 1, '', NULL, '1', '0', 'F', '0', '0',
       'asset:itsm:change:add', '#', 1, NOW(), 'F1 ITSM 变更登记：asset:itsm:change:add', 1116, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:itsm:change:add');

-- 超管绑定：只补缺不重复插入
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, menu_id FROM sys_menu
WHERE perms LIKE 'asset:%'
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm
                  WHERE rm.role_id = 1 AND rm.menu_id = sys_menu.menu_id);
