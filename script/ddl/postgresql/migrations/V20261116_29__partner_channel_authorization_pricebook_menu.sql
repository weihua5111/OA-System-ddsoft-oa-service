-- ============================================================================
-- V20261116_29 伙伴关系管理 · 03 卷渠道授权与价盘域：权限点 + 枚举字典
--
-- 依据文档：D:\dev\oa-web\docs\partner-backend-contract\ v1.1（唯一契约真源）
--   03 卷 §3.2（授权专项族）§3.3（渠道门店与报单）§3.4（价盘专项族）
--   §3.5（目标与授信统计）§3.6（枚举表）+ 附录 A.33~A.47 / A.100.4~A.100.6。
-- 配套 DDL：V20261116_28（18 新表 + 价盘政策种子 pol01~pol06）。
--
-- 约定（与 V20261115_11 / V20261116_27 同风格）：
--   幂等（WHERE NOT EXISTS 按 perms / dict_type / dict_type+dict_value 判重）；
--   不写 BEGIN/COMMIT（Flyway 自动包事务）；全部 menu_type='F'（纯权限点，
--   不新增侧边栏菜单——侧边栏由前端 customRoutes 声明）；
--   menu_id 12093 起续排（迁移 27 止于 12092）；sort 593 起续排（迁移 27 止于 592）；
--   超级管理员 role_id=1 同步绑定。
--
-- 权限点设计（sourcing 先例：每族 5 点 list/query/add/edit/remove，动作复用 CRUD 权限）：
--   * authorization：专项族承接全部 /partner/authorization/*（同名消解见迁移 28 头部）。
--     renewal→add、renewal/review→edit、suspend/resume/terminate→edit、
--     order→add、order/settle→edit、health→list、{id}/renewals→query。
--   * channel：store/sellout/pos 三 list→list、sellout→add、
--     ship/receive/return/expand/close/reopen→edit。
--   * pricebook：changes→query、新建/change→add、review/bind-policy/activate→edit、
--     consistency→list。
--   * target/achievement 与 credit/occupied→list。
--   * 9 桥接资源通用 CRUD 各 5 点；权限段 kebab-case 与路径段 camelCase 不必同形
--     （迁移 11 tier/review-plan、迁移 27 engagement-metric/qbr-review 同例）。
--
-- 字典（§3.6 枚举表 + 桥接资源固定状态枚举；dict_id 119 起续排，迁移 11 止于 118；
--   dict_code 1081 起续排，迁移 11 止于 1080）：
--   * auth_status 收四值含 expired（demo 真源，§3.6 漏列，迁移 28 已裁决）。
--   * store_status 专项用 active/closed/renovating（demo 真源；§3.6 的 normal 为漂移）；
--     桥接 store（A.47）是另一套 open/closed/renovating ⇒ 单独一组 partner_store_open_status。
--   * price_change_field 从契约收四值含 standardPrice（demo 类型只有后三值）。
--   * price_change_status 收四值含 implemented（服务不产出，契约未定义触发动作）。
--   * policy_status / credit_status / sell_order_status / violation_status 是附录 A
--     固定枚举但 §3.6 未列，一并补齐；stockReport.health 是数值、violation.type 是
--     自由文本（跨区窜货/低价倾销）⇒ 不建字典。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- partner:authorization:* —— 授权台账（menu_id 12093 起，专项族承接通用 CRUD）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12093, '伙伴授权查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:authorization:list', '#', 1, NOW(), '伙伴授权 查询（含 health 健康度）', 593, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:authorization:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12094, '伙伴授权详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:authorization:query', '#', 1, NOW(), '伙伴授权 详情（含续期记录）', 594, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:authorization:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12095, '伙伴授权新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:authorization:add', '#', 1, NOW(), '伙伴授权 新增（含续期申请/渠道下单动作复用）', 595, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:authorization:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12096, '伙伴授权修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:authorization:edit', '#', 1, NOW(), '伙伴授权 修改（含续期复核/暂停/恢复/终止/订单结清动作复用）', 596, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:authorization:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12097, '伙伴授权删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:authorization:remove', '#', 1, NOW(), '伙伴授权 删除', 597, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:authorization:remove');


-- ----------------------------------------------------------------------------
-- partner:channel:* —— 渠道门店与报单（menu_id 12098 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12098, '渠道门店查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:channel:list', '#', 1, NOW(), '渠道 门店/报单/POS 查询', 598, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:channel:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12099, '渠道门店详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:channel:query', '#', 1, NOW(), '渠道 详情', 599, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:channel:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12100, '渠道报单新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:channel:add', '#', 1, NOW(), '渠道 终端报单新增（含门店/POS 通用新增）', 600, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:channel:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12101, '渠道门店修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:channel:edit', '#', 1, NOW(), '渠道 修改（含发货/签收/退货/扩铺/闭店/重开动作复用）', 601, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:channel:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12102, '渠道门店删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:channel:remove', '#', 1, NOW(), '渠道 删除', 602, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:channel:remove');


-- ----------------------------------------------------------------------------
-- partner:pricebook:* —— 价盘（menu_id 12103 起）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12103, '价盘查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:pricebook:list', '#', 1, NOW(), '价盘 查询（含一致性结论）', 603, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:pricebook:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12104, '价盘详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:pricebook:query', '#', 1, NOW(), '价盘 详情（含变更记录）', 604, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:pricebook:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12105, '价盘新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:pricebook:add', '#', 1, NOW(), '价盘 新增（含价格变更申请动作复用）', 605, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:pricebook:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12106, '价盘修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:pricebook:edit', '#', 1, NOW(), '价盘 修改（含变更复核/绑定政策/启用动作复用）', 606, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:pricebook:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12107, '价盘删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:pricebook:remove', '#', 1, NOW(), '价盘 删除', 607, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:pricebook:remove');


-- ----------------------------------------------------------------------------
-- partner:channel-tree:* —— 渠道结构树（menu_id 12108 起，桥接 A.33）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12108, '渠道结构查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:channel-tree:list', '#', 1, NOW(), '渠道结构树 查询', 608, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:channel-tree:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12109, '渠道结构详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:channel-tree:query', '#', 1, NOW(), '渠道结构树 详情', 609, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:channel-tree:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12110, '渠道结构新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:channel-tree:add', '#', 1, NOW(), '渠道结构树 新增', 610, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:channel-tree:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12111, '渠道结构修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:channel-tree:edit', '#', 1, NOW(), '渠道结构树 修改', 611, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:channel-tree:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12112, '渠道结构删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:channel-tree:remove', '#', 1, NOW(), '渠道结构树 删除（级联逻辑删子孙）', 612, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:channel-tree:remove');


-- ----------------------------------------------------------------------------
-- partner:target:* —— 销售目标（menu_id 12113 起，桥接 A.34，含达成率统计）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12113, '销售目标查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:target:list', '#', 1, NOW(), '销售目标 查询（含达成率统计）', 613, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:target:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12114, '销售目标详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:target:query', '#', 1, NOW(), '销售目标 详情', 614, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:target:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12115, '销售目标新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:target:add', '#', 1, NOW(), '销售目标 新增', 615, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:target:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12116, '销售目标修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:target:edit', '#', 1, NOW(), '销售目标 修改', 616, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:target:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12117, '销售目标删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:target:remove', '#', 1, NOW(), '销售目标 删除', 617, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:target:remove');


-- ----------------------------------------------------------------------------
-- partner:credit:* —— 授信台账（menu_id 12118 起，桥接 A.35，含占用统计）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12118, '授信台账查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:credit:list', '#', 1, NOW(), '授信台账 查询（含已占用额度统计）', 618, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:credit:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12119, '授信台账详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:credit:query', '#', 1, NOW(), '授信台账 详情', 619, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:credit:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12120, '授信台账新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:credit:add', '#', 1, NOW(), '授信台账 新增', 620, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:credit:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12121, '授信台账修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:credit:edit', '#', 1, NOW(), '授信台账 修改', 621, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:credit:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12122, '授信台账删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:credit:remove', '#', 1, NOW(), '授信台账 删除', 622, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:credit:remove');


-- ----------------------------------------------------------------------------
-- partner:price-policy:* —— 产品价格政策（menu_id 12123 起，桥接 A.36，company 档）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12123, '产品价格政策查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:price-policy:list', '#', 1, NOW(), '产品价格政策 查询', 623, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:price-policy:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12124, '产品价格政策详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:price-policy:query', '#', 1, NOW(), '产品价格政策 详情', 624, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:price-policy:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12125, '产品价格政策新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:price-policy:add', '#', 1, NOW(), '产品价格政策 新增', 625, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:price-policy:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12126, '产品价格政策修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:price-policy:edit', '#', 1, NOW(), '产品价格政策 修改', 626, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:price-policy:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12127, '产品价格政策删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:price-policy:remove', '#', 1, NOW(), '产品价格政策 删除', 627, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:price-policy:remove');


-- ----------------------------------------------------------------------------
-- partner:sell-order:* —— 销售订单（menu_id 12128 起，桥接 A.39）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12128, '销售订单查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:sell-order:list', '#', 1, NOW(), '销售订单 查询', 628, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:sell-order:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12129, '销售订单详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:sell-order:query', '#', 1, NOW(), '销售订单 详情', 629, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:sell-order:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12130, '销售订单新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:sell-order:add', '#', 1, NOW(), '销售订单 新增', 630, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:sell-order:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12131, '销售订单修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:sell-order:edit', '#', 1, NOW(), '销售订单 修改', 631, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:sell-order:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12132, '销售订单删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:sell-order:remove', '#', 1, NOW(), '销售订单 删除', 632, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:sell-order:remove');


-- ----------------------------------------------------------------------------
-- partner:stock-report:* —— 库存报告（menu_id 12133 起，桥接 A.40）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12133, '库存报告查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:stock-report:list', '#', 1, NOW(), '库存报告 查询', 633, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:stock-report:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12134, '库存报告详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:stock-report:query', '#', 1, NOW(), '库存报告 详情', 634, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:stock-report:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12135, '库存报告新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:stock-report:add', '#', 1, NOW(), '库存报告 新增', 635, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:stock-report:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12136, '库存报告修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:stock-report:edit', '#', 1, NOW(), '库存报告 修改', 636, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:stock-report:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12137, '库存报告删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:stock-report:remove', '#', 1, NOW(), '库存报告 删除', 637, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:stock-report:remove');


-- ----------------------------------------------------------------------------
-- partner:sell-out:* —— 动销报告（menu_id 12138 起，桥接 A.46）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12138, '动销报告查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:sell-out:list', '#', 1, NOW(), '动销报告 查询', 638, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:sell-out:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12139, '动销报告详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:sell-out:query', '#', 1, NOW(), '动销报告 详情', 639, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:sell-out:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12140, '动销报告新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:sell-out:add', '#', 1, NOW(), '动销报告 新增', 640, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:sell-out:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12141, '动销报告修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:sell-out:edit', '#', 1, NOW(), '动销报告 修改', 641, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:sell-out:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12142, '动销报告删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:sell-out:remove', '#', 1, NOW(), '动销报告 删除', 642, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:sell-out:remove');


-- ----------------------------------------------------------------------------
-- partner:store:* —— 门店简化台账（menu_id 12143 起，桥接 A.47，与专项 terminal_store 两套形状）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12143, '门店台账查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:store:list', '#', 1, NOW(), '门店简化台账 查询', 643, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:store:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12144, '门店台账详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:store:query', '#', 1, NOW(), '门店简化台账 详情', 644, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:store:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12145, '门店台账新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:store:add', '#', 1, NOW(), '门店简化台账 新增', 645, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:store:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12146, '门店台账修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:store:edit', '#', 1, NOW(), '门店简化台账 修改', 646, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:store:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12147, '门店台账删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:store:remove', '#', 1, NOW(), '门店简化台账 删除', 647, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:store:remove');


-- ----------------------------------------------------------------------------
-- partner:violation:* —— 窜货/价格违规（menu_id 12148 起，桥接 A.41）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12148, '渠道违规查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:violation:list', '#', 1, NOW(), '窜货/价格违规 查询', 648, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:violation:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12149, '渠道违规详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:violation:query', '#', 1, NOW(), '窜货/价格违规 详情', 649, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:violation:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12150, '渠道违规新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:violation:add', '#', 1, NOW(), '窜货/价格违规 新增', 650, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:violation:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12151, '渠道违规修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:violation:edit', '#', 1, NOW(), '窜货/价格违规 修改', 651, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:violation:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12152, '渠道违规删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'partner:violation:remove', '#', 1, NOW(), '窜货/价格违规 删除', 652, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'partner:violation:remove');


-- ----------------------------------------------------------------------------
-- 超级管理员 role_id=1 绑定（若已有则跳过）
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 12093 AND 12152
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);


-- ----------------------------------------------------------------------------
-- 字典类型（dict_id 119~134，迁移 11 止于 118）
-- ----------------------------------------------------------------------------
INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 119, '000000', '伙伴授权等级', 'partner_auth_grade', 1, NOW(), '授权 grade（03 卷 §3.6，demo AuthGrade）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_auth_grade');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 120, '000000', '伙伴授权状态', 'partner_auth_status', 1, NOW(), '授权 status（demo 真源四值含 expired，§3.6 漏列已裁决）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_auth_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 121, '000000', '授权续期状态', 'partner_renewal_status', 1, NOW(), '续期申请 status（03 卷 §3.6）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_renewal_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 122, '000000', '终端门店类型', 'partner_store_type', 1, NOW(), '专项门店 type（03 卷 §3.6，demo StoreType）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_store_type');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 123, '000000', '终端门店状态', 'partner_store_status', 1, NOW(), '专项门店 status（demo 真源 active，§3.6 的 normal 为漂移已裁决）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_store_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 124, '000000', '门店简化台账状态', 'partner_store_open_status', 1, NOW(), '桥接 store（A.47）status，与专项门店两套取值互不混用'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_store_open_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 125, '000000', '终端报单状态', 'partner_sellout_status', 1, NOW(), '报单 status（03 卷 §3.6，demo SelloutStatus）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_sellout_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 126, '000000', '价盘状态', 'partner_price_status', 1, NOW(), '价盘 status（03 卷 §3.6）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_price_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 127, '000000', '价格变更字段', 'partner_price_change_field', 1, NOW(), '变更 field（从契约四值含 standardPrice，demo 类型只有后三值）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_price_change_field');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 128, '000000', '价格变更状态', 'partner_price_change_status', 1, NOW(), '变更 status（四值含 implemented，服务不产出，契约未定义触发动作）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_price_change_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 129, '000000', '价盘政策类型', 'partner_policy_type', 1, NOW(), '返利/激励政策 type（03 卷 §3.6，demo PolicyType）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_policy_type');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 130, '000000', '价盘政策计提基础', 'partner_policy_base', 1, NOW(), '返利/激励政策 base（03 卷 §3.6，demo PolicyBase）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_policy_base');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 131, '000000', '价盘政策状态', 'partner_policy_status', 1, NOW(), '返利/激励政策 status（A.100.6，§3.6 未列一并补齐）'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_policy_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 132, '000000', '授信台账状态', 'partner_credit_status', 1, NOW(), '桥接 credit（A.35）status，§3.6 未列一并补齐'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_credit_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 133, '000000', '销售订单状态', 'partner_sell_order_status', 1, NOW(), '桥接 sellOrder（A.39）status，§3.6 未列一并补齐'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_sell_order_status');

INSERT INTO sys_dict_type (dict_id, tenant_id, dict_name, dict_type, create_by, create_time, remark)
SELECT 134, '000000', '渠道违规处理状态', 'partner_violation_status', 1, NOW(), '桥接 violation（A.41）status，§3.6 未列一并补齐'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'partner_violation_status');


-- ----------------------------------------------------------------------------
-- 字典数据（dict_code 1081~1133，迁移 11 止于 1080；标签与 demo label 映射一致）
-- ----------------------------------------------------------------------------

-- partner_auth_grade（1081~1083）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1081, '000000', 1, '独家经销', 'exclusive', 'partner_auth_grade', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_auth_grade' AND dict_value = 'exclusive');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1082, '000000', 2, '区域经销', 'regional', 'partner_auth_grade', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_auth_grade' AND dict_value = 'regional');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1083, '000000', 3, '授权经销商', 'dealer', 'partner_auth_grade', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_auth_grade' AND dict_value = 'dealer');

-- partner_auth_status（1084~1087）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1084, '000000', 1, '生效中', 'active', 'partner_auth_status', '', 'success', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_auth_status' AND dict_value = 'active');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1085, '000000', 2, '已过期', 'expired', 'partner_auth_status', '', 'warning', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_auth_status' AND dict_value = 'expired');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1086, '000000', 3, '已暂停', 'suspended', 'partner_auth_status', '', 'danger', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_auth_status' AND dict_value = 'suspended');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1087, '000000', 4, '已终止', 'terminated', 'partner_auth_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_auth_status' AND dict_value = 'terminated');

-- partner_renewal_status（1088~1090）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1088, '000000', 1, '待审批', 'pending', 'partner_renewal_status', '', 'warning', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_renewal_status' AND dict_value = 'pending');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1089, '000000', 2, '已通过', 'approved', 'partner_renewal_status', '', 'success', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_renewal_status' AND dict_value = 'approved');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1090, '000000', 3, '已驳回', 'rejected', 'partner_renewal_status', '', 'danger', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_renewal_status' AND dict_value = 'rejected');

-- partner_store_type（1091~1094）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1091, '000000', 1, '旗舰店', 'flagship', 'partner_store_type', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_store_type' AND dict_value = 'flagship');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1092, '000000', 2, '专卖店', 'specialty', 'partner_store_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_store_type' AND dict_value = 'specialty');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1093, '000000', 3, '五金超市', 'hardware', 'partner_store_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_store_type' AND dict_value = 'hardware');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1094, '000000', 4, '便利店', 'convenience', 'partner_store_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_store_type' AND dict_value = 'convenience');

-- partner_store_status（1095~1097，专项终端门店）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1095, '000000', 1, '营业中', 'active', 'partner_store_status', '', 'success', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_store_status' AND dict_value = 'active');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1096, '000000', 2, '已闭店', 'closed', 'partner_store_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_store_status' AND dict_value = 'closed');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1097, '000000', 3, '装修中', 'renovating', 'partner_store_status', '', 'warning', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_store_status' AND dict_value = 'renovating');

-- partner_store_open_status（1098~1100，桥接 A.47 简化门店）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1098, '000000', 1, '营业中', 'open', 'partner_store_open_status', '', 'success', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_store_open_status' AND dict_value = 'open');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1099, '000000', 2, '已闭店', 'closed', 'partner_store_open_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_store_open_status' AND dict_value = 'closed');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1100, '000000', 3, '装修中', 'renovating', 'partner_store_open_status', '', 'warning', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_store_open_status' AND dict_value = 'renovating');

-- partner_sellout_status（1101~1104）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1101, '000000', 1, '待发货', 'pending', 'partner_sellout_status', '', 'warning', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_sellout_status' AND dict_value = 'pending');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1102, '000000', 2, '已发货', 'shipped', 'partner_sellout_status', '', 'info', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_sellout_status' AND dict_value = 'shipped');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1103, '000000', 3, '已签收', 'received', 'partner_sellout_status', '', 'success', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_sellout_status' AND dict_value = 'received');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1104, '000000', 4, '已退货', 'returned', 'partner_sellout_status', '', 'danger', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_sellout_status' AND dict_value = 'returned');

-- partner_price_status（1105~1107）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1105, '000000', 1, '草稿', 'draft', 'partner_price_status', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_price_status' AND dict_value = 'draft');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1106, '000000', 2, '生效中', 'active', 'partner_price_status', '', 'success', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_price_status' AND dict_value = 'active');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1107, '000000', 3, '已失效', 'expired', 'partner_price_status', '', 'warning', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_price_status' AND dict_value = 'expired');

-- partner_price_change_field（1108~1111）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1108, '000000', 1, '标准价', 'standardPrice', 'partner_price_change_field', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_price_change_field' AND dict_value = 'standardPrice');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1109, '000000', 2, '渠道价', 'channelPrice', 'partner_price_change_field', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_price_change_field' AND dict_value = 'channelPrice');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1110, '000000', 3, '授权价', 'authPrice', 'partner_price_change_field', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_price_change_field' AND dict_value = 'authPrice');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1111, '000000', 4, '促销价', 'promoPrice', 'partner_price_change_field', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_price_change_field' AND dict_value = 'promoPrice');

-- partner_price_change_status（1112~1115）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1112, '000000', 1, '待审批', 'pending', 'partner_price_change_status', '', 'warning', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_price_change_status' AND dict_value = 'pending');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1113, '000000', 2, '已通过', 'approved', 'partner_price_change_status', '', 'success', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_price_change_status' AND dict_value = 'approved');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1114, '000000', 3, '已驳回', 'rejected', 'partner_price_change_status', '', 'danger', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_price_change_status' AND dict_value = 'rejected');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1115, '000000', 4, '已回写', 'implemented', 'partner_price_change_status', '', 'info', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_price_change_status' AND dict_value = 'implemented');

-- partner_policy_type（1116~1118）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1116, '000000', 1, '返利', 'rebate', 'partner_policy_type', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_policy_type' AND dict_value = 'rebate');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1117, '000000', 2, 'SPIF 单笔激励', 'spif', 'partner_policy_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_policy_type' AND dict_value = 'spif');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1118, '000000', 3, 'Ship&Debit', 'ship_debit', 'partner_policy_type', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_policy_type' AND dict_value = 'ship_debit');

-- partner_policy_base（1119~1120）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1119, '000000', 1, '按进货（sell-in）', 'sell_in', 'partner_policy_base', '', 'default', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_policy_base' AND dict_value = 'sell_in');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1120, '000000', 2, '按动销（sell-out）', 'sell_out', 'partner_policy_base', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_policy_base' AND dict_value = 'sell_out');

-- partner_policy_status（1121~1123）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1121, '000000', 1, '生效中', 'active', 'partner_policy_status', '', 'success', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_policy_status' AND dict_value = 'active');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1122, '000000', 2, '草稿', 'draft', 'partner_policy_status', '', 'default', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_policy_status' AND dict_value = 'draft');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1123, '000000', 3, '已过期', 'expired', 'partner_policy_status', '', 'warning', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_policy_status' AND dict_value = 'expired');

-- partner_credit_status（1124~1126）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1124, '000000', 1, '正常', 'normal', 'partner_credit_status', '', 'success', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_credit_status' AND dict_value = 'normal');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1125, '000000', 2, '预警', 'warning', 'partner_credit_status', '', 'warning', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_credit_status' AND dict_value = 'warning');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1126, '000000', 3, '冻结', 'blocked', 'partner_credit_status', '', 'danger', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_credit_status' AND dict_value = 'blocked');

-- partner_sell_order_status（1127~1130）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1127, '000000', 1, '待确认', 'pending', 'partner_sell_order_status', '', 'warning', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_sell_order_status' AND dict_value = 'pending');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1128, '000000', 2, '已确认', 'confirmed', 'partner_sell_order_status', '', 'info', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_sell_order_status' AND dict_value = 'confirmed');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1129, '000000', 3, '已发货', 'shipped', 'partner_sell_order_status', '', 'info', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_sell_order_status' AND dict_value = 'shipped');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1130, '000000', 4, '已签收', 'received', 'partner_sell_order_status', '', 'success', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_sell_order_status' AND dict_value = 'received');

-- partner_violation_status（1131~1133）
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1131, '000000', 1, '稽查中', 'open', 'partner_violation_status', '', 'warning', 'Y', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_violation_status' AND dict_value = 'open');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1132, '000000', 2, '申诉中', 'appeal', 'partner_violation_status', '', 'info', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_violation_status' AND dict_value = 'appeal');
INSERT INTO sys_dict_data (dict_code, tenant_id, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, create_by, create_time)
SELECT 1133, '000000', 3, '已处罚', 'penalized', 'partner_violation_status', '', 'danger', 'N', 1, NOW()
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_data WHERE dict_type = 'partner_violation_status' AND dict_value = 'penalized');
