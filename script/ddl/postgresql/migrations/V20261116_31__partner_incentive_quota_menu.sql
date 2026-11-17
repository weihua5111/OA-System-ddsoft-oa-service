-- ============================================================================
-- V20261116_31 伙伴关系管理 · 04 卷激励返利与配额域：权限点 + 枚举字典
--
-- 依据文档：D:\dev\oa-web\docs\partner-backend-contract\ v1.1（唯一契约真源）
--   04 卷 §4.1（通用桥接资源）§4.2（统一激励台账专项族）§4.3（价格保护）
--   §4.4（POS 导入）§4.5（营销活动与报备）§4.6（提货配额 X2）§4.7（枚举表）
--   + 附录 A.37/A.38/A.42 / A.49~A.58 / A.100.22。
-- 配套 DDL：V20261116_30（14 新表，无业务种子）。
--
-- 约定（与 V20261115_11 / V20261116_27 / V20261116_29 同风格）：
--   幂等（WHERE NOT EXISTS 按 perms / dict_type / dict_type+dict_value 判重）；
--   不写 BEGIN/COMMIT（Flyway 自动包事务）；全部 menu_type='F'（纯权限点，
--   不新增侧边栏菜单——侧边栏由前端 customRoutes 声明）；
--   menu_id 12153 起续排（迁移 29 止于 12152）；sort 653 起续排（迁移 29 止于 652）；
--   超级管理员 role_id=1 同步绑定。
--
-- 权限点设计（sourcing/pricebook 先例：每族 5 点 list/query/add/edit/remove，动作复用 CRUD 权限）：
--   * 11 桥接资源通用 CRUD 各 5 点；priceProtection.settle→edit、posImport.import→edit、
--     marketingCampaign.settle→edit、offPortalDeal.accept/attribution→edit。
--   * incentive 专项族：simulate/cost→list、run→add、confirm/settle→edit；
--     query/remove 预留（政策/交易/计提的通用 CRUD 在各自桥接资源权限段）。
--   * quota 专项族：list/usage/metrics/issues→list、create→add、
--     occupy/release/adjust/freeze→edit；query/remove 预留（契约无详情/删除端点）。
--   * 权限段 kebab-case 与路径段 camelCase 不必同形（迁移 11/27/29 同例）。
--
-- 字典（§4.7 枚举表 16 组 + 桥接固定状态枚举 3 组；dict_id 135 起续排，迁移 29 止于 134；
--   dict_code 1134 起续排，迁移 29 止于 1133）：
--   * incentive_type 收五值含 price_protection（附录 A.49 真源；与价盘族
--     partner_policy_type 四值是两套资源形状，不混用，先例 store_status/store_open_status）。
--   * incentive_policy_status 收四值含 paused（价盘族 partner_policy_status 无 paused）。
--   * incentive_base 缺省 sell_out（＝契约 sell-through 动销，is_default=Y）。
--   * rebateSettlement.rate 是 0–1 比率不是枚举；rebatePolicy.type/tiers/period、
--     stockSnapshot.channelLevel 是自由文本 ⇒ 不建字典。
--   * quota_change_log.change_type（adjust/freeze/unfreeze）是内部留痕字段，不建字典。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- partner:rebate-policy:* —— 返利政策（menu_id 12153 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12153, '伙伴返利政策查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:rebate-policy:list', '#', 1, NOW(), '返利政策 查询', 653, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:rebate-policy:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12154, '伙伴返利政策详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:rebate-policy:query', '#', 1, NOW(), '返利政策 详情', 654, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:rebate-policy:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12155, '伙伴返利政策新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:rebate-policy:add', '#', 1, NOW(), '返利政策 新增', 655, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:rebate-policy:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12156, '伙伴返利政策修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:rebate-policy:edit', '#', 1, NOW(), '返利政策 修改', 656, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:rebate-policy:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12157, '伙伴返利政策删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:rebate-policy:remove', '#', 1, NOW(), '返利政策 删除', 657, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:rebate-policy:remove');


-- ----------------------------------------------------------------------------
-- partner:rebate-settlement:* —— 返利结算单（menu_id 12158 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12158, '伙伴返利结算查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:rebate-settlement:list', '#', 1, NOW(), '返利结算单 查询', 658, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:rebate-settlement:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12159, '伙伴返利结算详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:rebate-settlement:query', '#', 1, NOW(), '返利结算单 详情', 659, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:rebate-settlement:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12160, '伙伴返利结算新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:rebate-settlement:add', '#', 1, NOW(), '返利结算单 新增', 660, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:rebate-settlement:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12161, '伙伴返利结算修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:rebate-settlement:edit', '#', 1, NOW(), '返利结算单 修改', 661, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:rebate-settlement:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12162, '伙伴返利结算删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:rebate-settlement:remove', '#', 1, NOW(), '返利结算单 删除', 662, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:rebate-settlement:remove');


-- ----------------------------------------------------------------------------
-- partner:mdf:* —— MDF 市场基金申请（menu_id 12163 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12163, '伙伴MDF查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:mdf:list', '#', 1, NOW(), 'MDF 市场基金申请 查询', 663, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:mdf:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12164, '伙伴MDF详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:mdf:query', '#', 1, NOW(), 'MDF 市场基金申请 详情', 664, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:mdf:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12165, '伙伴MDF新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:mdf:add', '#', 1, NOW(), 'MDF 市场基金申请 新增', 665, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:mdf:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12166, '伙伴MDF修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:mdf:edit', '#', 1, NOW(), 'MDF 市场基金申请 修改', 666, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:mdf:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12167, '伙伴MDF删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:mdf:remove', '#', 1, NOW(), 'MDF 市场基金申请 删除', 667, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:mdf:remove');


-- ----------------------------------------------------------------------------
-- partner:incentive-policy:* —— 统一激励政策（menu_id 12168 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12168, '伙伴激励政策查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:incentive-policy:list', '#', 1, NOW(), '统一激励政策 查询', 668, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:incentive-policy:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12169, '伙伴激励政策详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:incentive-policy:query', '#', 1, NOW(), '统一激励政策 详情', 669, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:incentive-policy:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12170, '伙伴激励政策新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:incentive-policy:add', '#', 1, NOW(), '统一激励政策 新增', 670, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:incentive-policy:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12171, '伙伴激励政策修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:incentive-policy:edit', '#', 1, NOW(), '统一激励政策 修改（含启停）', 671, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:incentive-policy:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12172, '伙伴激励政策删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:incentive-policy:remove', '#', 1, NOW(), '统一激励政策 删除（软删，计提保留）', 672, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:incentive-policy:remove');


-- ----------------------------------------------------------------------------
-- partner:incentive-txn:* —— 统一激励交易台账（menu_id 12173 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12173, '伙伴激励交易查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:incentive-txn:list', '#', 1, NOW(), '统一激励交易台账 查询', 673, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:incentive-txn:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12174, '伙伴激励交易详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:incentive-txn:query', '#', 1, NOW(), '统一激励交易台账 详情', 674, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:incentive-txn:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12175, '伙伴激励交易新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:incentive-txn:add', '#', 1, NOW(), '统一激励交易台账 新增', 675, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:incentive-txn:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12176, '伙伴激励交易修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:incentive-txn:edit', '#', 1, NOW(), '统一激励交易台账 修改', 676, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:incentive-txn:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12177, '伙伴激励交易删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:incentive-txn:remove', '#', 1, NOW(), '统一激励交易台账 删除', 677, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:incentive-txn:remove');


-- ----------------------------------------------------------------------------
-- partner:incentive-accrual:* —— 统一计提台账（menu_id 12178 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12178, '伙伴计提台账查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:incentive-accrual:list', '#', 1, NOW(), '统一计提台账 查询', 678, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:incentive-accrual:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12179, '伙伴计提台账详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:incentive-accrual:query', '#', 1, NOW(), '统一计提台账 详情', 679, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:incentive-accrual:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12180, '伙伴计提台账新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:incentive-accrual:add', '#', 1, NOW(), '统一计提台账 新增', 680, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:incentive-accrual:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12181, '伙伴计提台账修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:incentive-accrual:edit', '#', 1, NOW(), '统一计提台账 修改', 681, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:incentive-accrual:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12182, '伙伴计提台账删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:incentive-accrual:remove', '#', 1, NOW(), '统一计提台账 删除', 682, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:incentive-accrual:remove');


-- ----------------------------------------------------------------------------
-- partner:incentive:* —— 统一激励台账专项族（menu_id 12183 起，动作复用 CRUD 权限）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12183, '伙伴激励试算查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:incentive:list', '#', 1, NOW(), '激励专项 试算/成本归集查询', 683, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:incentive:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12184, '伙伴激励专项详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:incentive:query', '#', 1, NOW(), '激励专项 详情（预留）', 684, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:incentive:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12185, '伙伴激励执行计提', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:incentive:add', '#', 1, NOW(), '激励专项 执行计提动作复用', 685, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:incentive:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12186, '伙伴激励确认兑现', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:incentive:edit', '#', 1, NOW(), '激励专项 伙伴确认/财务兑现动作复用', 686, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:incentive:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12187, '伙伴激励专项删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:incentive:remove', '#', 1, NOW(), '激励专项 删除（预留）', 687, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:incentive:remove');


-- ----------------------------------------------------------------------------
-- partner:price-protection:* —— 价格保护申请（menu_id 12188 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12188, '伙伴价格保护查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:price-protection:list', '#', 1, NOW(), '价格保护申请 查询', 688, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:price-protection:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12189, '伙伴价格保护详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:price-protection:query', '#', 1, NOW(), '价格保护申请 详情', 689, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:price-protection:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12190, '伙伴价格保护新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:price-protection:add', '#', 1, NOW(), '价格保护申请 新增（保护期+库存范围+数量>0 校验）', 690, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:price-protection:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12191, '伙伴价格保护修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:price-protection:edit', '#', 1, NOW(), '价格保护申请 修改（含审批/结算动作复用）', 691, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:price-protection:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12192, '伙伴价格保护删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:price-protection:remove', '#', 1, NOW(), '价格保护申请 删除', 692, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:price-protection:remove');


-- ----------------------------------------------------------------------------
-- partner:stock-snapshot:* —— 渠道库存快照（menu_id 12193 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12193, '伙伴库存快照查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:stock-snapshot:list', '#', 1, NOW(), '渠道库存快照 查询', 693, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:stock-snapshot:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12194, '伙伴库存快照详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:stock-snapshot:query', '#', 1, NOW(), '渠道库存快照 详情', 694, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:stock-snapshot:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12195, '伙伴库存快照新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:stock-snapshot:add', '#', 1, NOW(), '渠道库存快照 新增', 695, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:stock-snapshot:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12196, '伙伴库存快照修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:stock-snapshot:edit', '#', 1, NOW(), '渠道库存快照 修改', 696, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:stock-snapshot:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12197, '伙伴库存快照删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:stock-snapshot:remove', '#', 1, NOW(), '渠道库存快照 删除', 697, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:stock-snapshot:remove');


-- ----------------------------------------------------------------------------
-- partner:pos-import:* —— POS 动销导入批次（menu_id 12198 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12198, '伙伴POS导入查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:pos-import:list', '#', 1, NOW(), 'POS 动销导入批次 查询', 698, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:pos-import:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12199, '伙伴POS导入详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:pos-import:query', '#', 1, NOW(), 'POS 动销导入批次 详情', 699, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:pos-import:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12200, '伙伴POS导入新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:pos-import:add', '#', 1, NOW(), 'POS 动销导入批次 新增', 700, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:pos-import:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12201, '伙伴POS导入修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:pos-import:edit', '#', 1, NOW(), 'POS 动销导入批次 修改（含导入解析动作复用）', 701, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:pos-import:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12202, '伙伴POS导入删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:pos-import:remove', '#', 1, NOW(), 'POS 动销导入批次 删除', 702, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:pos-import:remove');


-- ----------------------------------------------------------------------------
-- partner:marketing-campaign:* —— 联合营销活动（menu_id 12203 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12203, '伙伴营销活动查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:marketing-campaign:list', '#', 1, NOW(), '联合营销活动 查询', 703, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:marketing-campaign:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12204, '伙伴营销活动详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:marketing-campaign:query', '#', 1, NOW(), '联合营销活动 详情', 704, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:marketing-campaign:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12205, '伙伴营销活动新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:marketing-campaign:add', '#', 1, NOW(), '联合营销活动 新增（已用/线索/转化率后端算）', 705, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:marketing-campaign:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12206, '伙伴营销活动修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:marketing-campaign:edit', '#', 1, NOW(), '联合营销活动 修改（含核销结算动作复用）', 706, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:marketing-campaign:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12207, '伙伴营销活动删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:marketing-campaign:remove', '#', 1, NOW(), '联合营销活动 删除', 707, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:marketing-campaign:remove');


-- ----------------------------------------------------------------------------
-- partner:off-portal-deal:* —— 免登录报备（menu_id 12208 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12208, '伙伴免登录报备查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:off-portal-deal:list', '#', 1, NOW(), '免登录报备 查询', 708, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:off-portal-deal:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12209, '伙伴免登录报备详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:off-portal-deal:query', '#', 1, NOW(), '免登录报备 详情', 709, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:off-portal-deal:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12210, '伙伴免登录报备新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:off-portal-deal:add', '#', 1, NOW(), '免登录报备 新增', 710, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:off-portal-deal:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12211, '伙伴免登录报备修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:off-portal-deal:edit', '#', 1, NOW(), '免登录报备 修改（含受理/归因动作复用）', 711, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:off-portal-deal:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12212, '伙伴免登录报备删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:off-portal-deal:remove', '#', 1, NOW(), '免登录报备 删除', 712, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:off-portal-deal:remove');


-- ----------------------------------------------------------------------------
-- partner:quota:* —— 提货配额 X2 专项族（menu_id 12213 起，动作复用 CRUD 权限）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12213, '伙伴提货配额查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:quota:list', '#', 1, NOW(), '提货配额 查询（含流水/统计/预警）', 713, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:quota:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12214, '伙伴提货配额详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:quota:query', '#', 1, NOW(), '提货配额 详情（预留）', 714, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:quota:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12215, '伙伴提货配额新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:quota:add', '#', 1, NOW(), '提货配额 新增（四维查重）', 715, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:quota:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12216, '伙伴提货配额修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:quota:edit', '#', 1, NOW(), '提货配额 修改（含占用/释放/调整上限/冻结动作复用）', 716, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:quota:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12217, '伙伴提货配额删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:quota:remove', '#', 1, NOW(), '提货配额 删除（预留）', 717, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:quota:remove');


-- ----------------------------------------------------------------------------
-- 超级管理员 role_id=1 绑定（若已有则跳过）
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 12153 AND 12217
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);


-- ----------------------------------------------------------------------------
-- 字典类型（dict_id 135~153，迁移 29 止于 134）
-- ----------------------------------------------------------------------------
INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 135, '000000', '统一激励政策类型', 'partner_incentive_type', 1, NOW(), '激励政策 type（04 卷 §4.7，附录 A.49 真源五值含 price_protection）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_incentive_type');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 136, '000000', '统一激励计提基准', 'partner_incentive_base', 1, NOW(), '激励政策 baseType（04 卷 §4.7，缺省 sell_out＝契约 sell-through）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_incentive_base');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 137, '000000', '统一激励计算方式', 'partner_incentive_calc', 1, NOW(), '激励政策 calcType（04 卷 §4.7，demo 四值）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_incentive_calc');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 138, '000000', '统一激励政策状态', 'partner_incentive_policy_status', 1, NOW(), '激励政策 status（04 卷 §4.7 四值含 paused，与价盘族三值两套形状）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_incentive_policy_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 139, '000000', '计提兑现状态', 'partner_accrual_payout_status', 1, NOW(), '计提台账 payoutStatus（04 卷 §4.7）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_accrual_payout_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 140, '000000', '兑现方式', 'partner_payout_type', 1, NOW(), '计提/价保 payoutType/settleType（04 卷 §4.7）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_payout_type');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 141, '000000', '价格保护状态', 'partner_protection_status', 1, NOW(), '价保 status（04 卷 §4.7）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_protection_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 142, '000000', '价保适用库存范围', 'partner_stock_scope', 1, NOW(), '价保 stockScope（04 卷 §4.7）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_stock_scope');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 143, '000000', 'POS导入状态', 'partner_pos_import_status', 1, NOW(), 'POS 导入 status（04 卷 §4.7）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_pos_import_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 144, '000000', '联合营销活动状态', 'partner_campaign_status', 1, NOW(), '营销活动 status（04 卷 §4.7）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_campaign_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 145, '000000', '联合营销活动类型', 'partner_campaign_type', 1, NOW(), '营销活动 type（04 卷 §4.7）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_campaign_type');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 146, '000000', '免登录报备状态', 'partner_deal_status', 1, NOW(), '报备 status（04 卷 §4.7）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_deal_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 147, '000000', '报备归因类型', 'partner_deal_attribution', 1, NOW(), '报备 attributionType（04 卷 §4.7）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_deal_attribution');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 148, '000000', '报备来源渠道', 'partner_deal_source', 1, NOW(), '报备 source（04 卷 §4.7）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_deal_source');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 149, '000000', '提货配额状态', 'partner_quota_status', 1, NOW(), '配额 status（04 卷 §4.7）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_quota_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 150, '000000', '配额流水类型', 'partner_quota_usage_type', 1, NOW(), '配额流水 type（04 卷 §4.7）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_quota_usage_type');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 151, '000000', '返利政策状态', 'partner_rebate_policy_status', 1, NOW(), '桥接 rebatePolicy（A.37）status，§4.7 未列一并补齐'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_rebate_policy_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 152, '000000', '返利结算状态', 'partner_rebate_settlement_status', 1, NOW(), '桥接 rebateSettlement（A.38）status，§4.7 未列一并补齐'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_rebate_settlement_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 153, '000000', 'MDF申请状态', 'partner_mdf_status', 1, NOW(), '桥接 mdf（A.42）status，§4.7 未列一并补齐'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_mdf_status');


-- ----------------------------------------------------------------------------
-- 字典数据（dict_code 1134~1194，迁移 29 止于 1133；标签与 demo label 映射一致）
-- ----------------------------------------------------------------------------

-- partner_incentive_type（1134~1138）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1134, '000000', 1, '返利', 'rebate', 'partner_incentive_type', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_incentive_type' AND dict_value = 'rebate');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1135, '000000', 2, 'MDF 市场基金', 'mdf', 'partner_incentive_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_incentive_type' AND dict_value = 'mdf');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1136, '000000', 3, 'SPIF 单笔激励', 'spif', 'partner_incentive_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_incentive_type' AND dict_value = 'spif');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1137, '000000', 4, 'Ship&Debit', 'ship_debit', 'partner_incentive_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_incentive_type' AND dict_value = 'ship_debit');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1138, '000000', 5, '价格保护', 'price_protection', 'partner_incentive_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_incentive_type' AND dict_value = 'price_protection');

-- partner_incentive_base（1139~1140，缺省 sell_out）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1139, '000000', 1, '按进货（sell-in）', 'sell_in', 'partner_incentive_base', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_incentive_base' AND dict_value = 'sell_in');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1140, '000000', 2, '按动销（sell-out）', 'sell_out', 'partner_incentive_base', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_incentive_base' AND dict_value = 'sell_out');

-- partner_incentive_calc（1141~1144）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1141, '000000', 1, '按金额', 'amount', 'partner_incentive_calc', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_incentive_calc' AND dict_value = 'amount');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1142, '000000', 2, '按数量', 'qty', 'partner_incentive_calc', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_incentive_calc' AND dict_value = 'qty');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1143, '000000', 3, '按阶梯', 'tier', 'partner_incentive_calc', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_incentive_calc' AND dict_value = 'tier');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1144, '000000', 4, '按达成率', 'achievement', 'partner_incentive_calc', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_incentive_calc' AND dict_value = 'achievement');

-- partner_incentive_policy_status（1145~1148，create 缺省 draft）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1145, '000000', 1, '生效中', 'active', 'partner_incentive_policy_status', '', 'success', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_incentive_policy_status' AND dict_value = 'active');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1146, '000000', 2, '草稿', 'draft', 'partner_incentive_policy_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_incentive_policy_status' AND dict_value = 'draft');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1147, '000000', 3, '已暂停', 'paused', 'partner_incentive_policy_status', '', 'warning', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_incentive_policy_status' AND dict_value = 'paused');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1148, '000000', 4, '已过期', 'expired', 'partner_incentive_policy_status', '', 'info', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_incentive_policy_status' AND dict_value = 'expired');

-- partner_accrual_payout_status（1149~1152）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1149, '000000', 1, '已计提', 'accrued', 'partner_accrual_payout_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_accrual_payout_status' AND dict_value = 'accrued');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1150, '000000', 2, '伙伴已确认', 'confirmed', 'partner_accrual_payout_status', '', 'info', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_accrual_payout_status' AND dict_value = 'confirmed');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1151, '000000', 3, '已付款', 'paid', 'partner_accrual_payout_status', '', 'success', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_accrual_payout_status' AND dict_value = 'paid');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1152, '000000', 4, '已抵扣', 'deducted', 'partner_accrual_payout_status', '', 'success', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_accrual_payout_status' AND dict_value = 'deducted');

-- partner_payout_type（1153~1154）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1153, '000000', 1, '抵扣', 'deduct', 'partner_payout_type', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_payout_type' AND dict_value = 'deduct');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1154, '000000', 2, '付现', 'cash', 'partner_payout_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_payout_type' AND dict_value = 'cash');

-- partner_protection_status（1155~1159，create 缺省 submitted）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1155, '000000', 1, '草稿', 'draft', 'partner_protection_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_protection_status' AND dict_value = 'draft');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1156, '000000', 2, '待审批', 'submitted', 'partner_protection_status', '', 'warning', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_protection_status' AND dict_value = 'submitted');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1157, '000000', 3, '已批准', 'approved', 'partner_protection_status', '', 'info', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_protection_status' AND dict_value = 'approved');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1158, '000000', 4, '已兑付', 'settled', 'partner_protection_status', '', 'success', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_protection_status' AND dict_value = 'settled');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1159, '000000', 5, '已驳回', 'rejected', 'partner_protection_status', '', 'danger', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_protection_status' AND dict_value = 'rejected');

-- partner_stock_scope（1160~1162）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1160, '000000', 1, '批次', 'batch', 'partner_stock_scope', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_stock_scope' AND dict_value = 'batch');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1161, '000000', 2, '单品', 'sku', 'partner_stock_scope', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_stock_scope' AND dict_value = 'sku');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1162, '000000', 3, '渠道', 'channel', 'partner_stock_scope', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_stock_scope' AND dict_value = 'channel');

-- partner_pos_import_status（1163~1165）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1163, '000000', 1, '待上传', 'pending', 'partner_pos_import_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_pos_import_status' AND dict_value = 'pending');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1164, '000000', 2, '已解析', 'parsed', 'partner_pos_import_status', '', 'success', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_pos_import_status' AND dict_value = 'parsed');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1165, '000000', 3, '格式不支持', 'failed', 'partner_pos_import_status', '', 'danger', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_pos_import_status' AND dict_value = 'failed');

-- partner_campaign_status（1166~1169）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1166, '000000', 1, '草稿', 'draft', 'partner_campaign_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_campaign_status' AND dict_value = 'draft');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1167, '000000', 2, '进行中', 'running', 'partner_campaign_status', '', 'info', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_campaign_status' AND dict_value = 'running');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1168, '000000', 3, '已核销', 'settled', 'partner_campaign_status', '', 'success', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_campaign_status' AND dict_value = 'settled');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1169, '000000', 4, '已结束', 'closed', 'partner_campaign_status', '', 'warning', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_campaign_status' AND dict_value = 'closed');

-- partner_campaign_type（1170~1171）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1170, '000000', 1, '联合营销', 'tcma', 'partner_campaign_type', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_campaign_type' AND dict_value = 'tcma');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1171, '000000', 2, 'MDF 合作', 'mdf_coop', 'partner_campaign_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_campaign_type' AND dict_value = 'mdf_coop');

-- partner_deal_status（1172~1174）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1172, '000000', 1, '待受理', 'submitted', 'partner_deal_status', '', 'warning', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_deal_status' AND dict_value = 'submitted');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1173, '000000', 2, '已受理', 'accepted', 'partner_deal_status', '', 'success', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_deal_status' AND dict_value = 'accepted');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1174, '000000', 3, '已驳回', 'rejected', 'partner_deal_status', '', 'danger', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_deal_status' AND dict_value = 'rejected');

-- partner_deal_attribution（1175~1176）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1175, '000000', 1, '伙伴带来', 'sourced', 'partner_deal_attribution', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_deal_attribution' AND dict_value = 'sourced');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1176, '000000', 2, '伙伴协助', 'influenced', 'partner_deal_attribution', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_deal_attribution' AND dict_value = 'influenced');

-- partner_deal_source（1177~1179）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1177, '000000', 1, '邮件', 'email', 'partner_deal_source', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_deal_source' AND dict_value = 'email');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1178, '000000', 2, '链接', 'link', 'partner_deal_source', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_deal_source' AND dict_value = 'link');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1179, '000000', 3, '即时通讯', 'im', 'partner_deal_source', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_deal_source' AND dict_value = 'im');

-- partner_quota_status（1180~1183）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1180, '000000', 1, '生效', 'active', 'partner_quota_status', '', 'success', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_quota_status' AND dict_value = 'active');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1181, '000000', 2, '冻结', 'frozen', 'partner_quota_status', '', 'danger', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_quota_status' AND dict_value = 'frozen');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1182, '000000', 3, '过期', 'expired', 'partner_quota_status', '', 'warning', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_quota_status' AND dict_value = 'expired');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1183, '000000', 4, '结束', 'closed', 'partner_quota_status', '', 'info', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_quota_status' AND dict_value = 'closed');

-- partner_quota_usage_type（1184~1185）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1184, '000000', 1, '占用', 'occupy', 'partner_quota_usage_type', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_quota_usage_type' AND dict_value = 'occupy');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1185, '000000', 2, '释放', 'release', 'partner_quota_usage_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_quota_usage_type' AND dict_value = 'release');

-- partner_rebate_policy_status（1186~1187）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1186, '000000', 1, '生效', 'active', 'partner_rebate_policy_status', '', 'success', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_rebate_policy_status' AND dict_value = 'active');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1187, '000000', 2, '草稿', 'draft', 'partner_rebate_policy_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_rebate_policy_status' AND dict_value = 'draft');

-- partner_rebate_settlement_status（1188~1190）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1188, '000000', 1, '待确认', 'calc', 'partner_rebate_settlement_status', '', 'warning', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_rebate_settlement_status' AND dict_value = 'calc');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1189, '000000', 2, '已确认', 'confirmed', 'partner_rebate_settlement_status', '', 'info', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_rebate_settlement_status' AND dict_value = 'confirmed');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1190, '000000', 3, '已付款', 'paid', 'partner_rebate_settlement_status', '', 'success', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_rebate_settlement_status' AND dict_value = 'paid');

-- partner_mdf_status（1191~1194）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1191, '000000', 1, '申请中', 'apply', 'partner_mdf_status', '', 'warning', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_mdf_status' AND dict_value = 'apply');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1192, '000000', 2, '已批准', 'approved', 'partner_mdf_status', '', 'info', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_mdf_status' AND dict_value = 'approved');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1193, '000000', 3, '已执行', 'executed', 'partner_mdf_status', '', 'info', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_mdf_status' AND dict_value = 'executed');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1194, '000000', 4, '已核销', 'reimbursed', 'partner_mdf_status', '', 'success', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_mdf_status' AND dict_value = 'reimbursed');
