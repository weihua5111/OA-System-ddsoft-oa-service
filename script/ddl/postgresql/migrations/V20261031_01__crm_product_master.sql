-- =============================================================================
-- CMR 模块 · 迁移 13：产品主数据 / 产品分类表
-- 20261031-chenweihua
--
-- 背景（BP-13）：
--   原型《选择产品》的左侧是三级「产品分类」树，右侧产品表有「产品名称 / 产品编号 /
--   标准单价 / 产品规格 / 备注信息」5 列；而 CRM 域里没有任何产品主数据表 ——
--   fe_crm_order.products / fe_crm_opportunity.products 只是 jsonb 数组
--   （[{price, amount, quantity, productId, productName}]），
--   里面存的是下单当时的快照，既没有分类，也没有成本价。
--
--   缺了主数据会连累三处：
--   ① 《选择产品》页没有可分类、可检索的产品目录（页面上只能手工新增一行行产品）；
--   ② 报表《按分类汇总》（group-category）没有分类维度可分 —— 端点直接返回「报表不存在」；
--   ③ 统计《业务综合统计》里的「销售成本 / 销售利润」没有数据源 ——
--      订单快照里只有售价，没有成本价。
--
-- 处理方式：
--   1) 新建 fe_crm_product_category（产品分类树，三级）；
--   2) 新建 fe_crm_product（产品主数据：编号 / 名称 / 分类 / 标准单价 / 成本单价 / 规格）；
--   3) 种子数据按库里已有订单与商机里出现过的产品建
--      （P001 智能产线设备套件 / P002 服务器集群 / P003 检测设备），
--      并把标准单价对齐订单快照里的 price —— 不改任何已有行。
--
--   ⚠️ 成本单价是主数据（售价之外的采购成本），本次按种子数据给定；
--      它是「销售成本 / 销售利润」唯一的口径来源，改动会直接影响这两个指标。
--
-- 幂等：CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，
--        种子数据按主键 NOT EXISTS 插入，重复执行结果一致。
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1) 产品分类表
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_crm_product_category (
    id            bigint        NOT NULL,
    category_no   varchar(64)  NOT NULL,
    category_name varchar(128) NOT NULL,
    parent_id     bigint,
    category_level int          NOT NULL DEFAULT 1,
    sort_order    int          NOT NULL DEFAULT 0,
    remark        varchar(500),
    del_flag      varchar(1)   NOT NULL DEFAULT '0',
    tenant_id     varchar(20),
    version       int          NOT NULL DEFAULT 0,
    create_by     bigint,
    create_time   timestamp    NOT NULL DEFAULT now(),
    update_by     bigint,
    update_time   timestamp,
    CONSTRAINT pk_fe_crm_product_category PRIMARY KEY (id)
);

COMMENT ON TABLE fe_crm_product_category IS 'CRM 产品分类树（原型《选择产品》左侧三级分类）';
COMMENT ON COLUMN fe_crm_product_category.category_no IS '分类编号';
COMMENT ON COLUMN fe_crm_product_category.parent_id IS '上级分类 id；一级分类为空';
COMMENT ON COLUMN fe_crm_product_category.category_level IS '层级：1 一级 / 2 二级 / 3 三级';

-- 按父分类取子分类（树是自关联，展开一次只查一层）
CREATE INDEX IF NOT EXISTS idx_crm_product_category_parent ON fe_crm_product_category (parent_id);

-- -----------------------------------------------------------------------------
-- 2) 产品主数据表
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_crm_product (
    id            bigint        NOT NULL,
    product_no    varchar(64)  NOT NULL,
    product_name  varchar(128) NOT NULL,
    category_id   bigint,
    unit          varchar(32),
    standard_price numeric(18, 2) NOT NULL DEFAULT 0,
    cost_price    numeric(18, 2) NOT NULL DEFAULT 0,
    spec          varchar(255),
    status        varchar(16)  NOT NULL DEFAULT 'active',
    remark        varchar(500),
    del_flag      varchar(1)   NOT NULL DEFAULT '0',
    tenant_id     varchar(20),
    version       int          NOT NULL DEFAULT 0,
    create_by     bigint,
    create_time   timestamp    NOT NULL DEFAULT now(),
    update_by     bigint,
    update_time   timestamp,
    CONSTRAINT pk_fe_crm_product PRIMARY KEY (id)
);

COMMENT ON TABLE fe_crm_product IS 'CRM 产品主数据（原型《选择产品》的产品目录）';
COMMENT ON COLUMN fe_crm_product.product_no IS '产品编号';
COMMENT ON COLUMN fe_crm_product.category_id IS '所属分类 id（对应 fe_crm_product_category.id）';
COMMENT ON COLUMN fe_crm_product.standard_price IS '标准单价（销售价）';
COMMENT ON COLUMN fe_crm_product.cost_price IS '成本单价（采购成本）——「销售成本 / 销售利润」的唯一口径来源';
COMMENT ON COLUMN fe_crm_product.status IS '状态：active 启用 / inactive 停用';

-- 按分类取产品（选择产品页按分类筛、报表按分类分组）
CREATE INDEX IF NOT EXISTS idx_crm_product_category ON fe_crm_product (category_id);

-- 按编号取产品（报价行按 productNo 关联主数据）
CREATE INDEX IF NOT EXISTS idx_crm_product_no ON fe_crm_product (product_no);

-- -----------------------------------------------------------------------------
-- 3) 种子数据：分类树 + 产品
-- -----------------------------------------------------------------------------
-- 分类树（三级）：
--   智能制造装备
--     ├ 产线自动化 → 智能产线设备套件
--     └ 质量检测   → 检测设备
--   数字化服务
--     └ 算力与基础设施 → 服务器集群

INSERT INTO fe_crm_product_category (id, category_no, category_name, parent_id, category_level, sort_order, remark, del_flag, tenant_id)
VALUES (9022000000000001, 'C1', '智能制造装备', NULL, 1, 1, '一级分类', '0', '000000')
ON CONFLICT (id) DO NOTHING;

INSERT INTO fe_crm_product_category (id, category_no, category_name, parent_id, category_level, sort_order, remark, del_flag, tenant_id)
VALUES (9022000000000002, 'C1-1', '产线自动化', 9022000000000001, 2, 1, '二级分类', '0', '000000')
ON CONFLICT (id) DO NOTHING;

INSERT INTO fe_crm_product_category (id, category_no, category_name, parent_id, category_level, sort_order, remark, del_flag, tenant_id)
VALUES (9022000000000003, 'C1-1-1', '智能产线设备套件', 9022000000000002, 3, 1, '三级分类', '0', '000000')
ON CONFLICT (id) DO NOTHING;

INSERT INTO fe_crm_product_category (id, category_no, category_name, parent_id, category_level, sort_order, remark, del_flag, tenant_id)
VALUES (9022000000000004, 'C1-2', '质量检测', 9022000000000001, 2, 2, '二级分类', '0', '000000')
ON CONFLICT (id) DO NOTHING;

INSERT INTO fe_crm_product_category (id, category_no, category_name, parent_id, category_level, sort_order, remark, del_flag, tenant_id)
VALUES (9022000000000005, 'C1-2-1', '检测设备', 9022000000000004, 3, 1, '三级分类', '0', '000000')
ON CONFLICT (id) DO NOTHING;

INSERT INTO fe_crm_product_category (id, category_no, category_name, parent_id, category_level, sort_order, remark, del_flag, tenant_id)
VALUES (9022000000000006, 'C2', '数字化服务', NULL, 1, 2, '一级分类', '0', '000000')
ON CONFLICT (id) DO NOTHING;

INSERT INTO fe_crm_product_category (id, category_no, category_name, parent_id, category_level, sort_order, remark, del_flag, tenant_id)
VALUES (9022000000000007, 'C2-1', '算力与基础设施', 9022000000000006, 2, 1, '二级分类', '0', '000000')
ON CONFLICT (id) DO NOTHING;

INSERT INTO fe_crm_product_category (id, category_no, category_name, parent_id, category_level, sort_order, remark, del_flag, tenant_id)
VALUES (9022000000000008, 'C2-1-1', '服务器集群', 9022000000000007, 3, 1, '三级分类', '0', '000000')
ON CONFLICT (id) DO NOTHING;

-- 产品的标准单价对齐订单快照里的 price（不改动任何已有订单行）
INSERT INTO fe_crm_product (id, product_no, product_name, category_id, unit, standard_price, cost_price, spec, status, remark, del_flag, tenant_id)
VALUES (9021000000000001, 'P001', '智能产线设备套件', 9022000000000003, '套', 430000.00, 300000.00, '标准产线设备套件', 'active', '按订单快照价格对齐', '0', '000000')
ON CONFLICT (id) DO NOTHING;

INSERT INTO fe_crm_product (id, product_no, product_name, category_id, unit, standard_price, cost_price, spec, status, remark, del_flag, tenant_id)
VALUES (9021000000000002, 'P002', '服务器集群', 9022000000000008, '台', 160000.00, 110000.00, '机架式服务器', 'active', '按订单快照价格对齐', '0', '000000')
ON CONFLICT (id) DO NOTHING;

INSERT INTO fe_crm_product (id, product_no, product_name, category_id, unit, standard_price, cost_price, spec, status, remark, del_flag, tenant_id)
VALUES (9021000000000003, 'P003', '检测设备', 9022000000000005, '台', 300000.00, 200000.00, '在线检测设备', 'active', '按订单快照价格对齐', '0', '000000')
ON CONFLICT (id) DO NOTHING;

-- -----------------------------------------------------------------------------
-- 4) 新增权限码：产品目录 / 产品分类
-- -----------------------------------------------------------------------------
-- 20261031-chenweihua：产品主数据是报价与订单的共同底座，
-- 能看产品目录的人不一定有权改产品资料，所以列表与维护分成两个权限码。
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10207, '产品目录查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:product:list', '#', 1, NOW(), 'CRM 产品主数据 查询', 445, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:product:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10208, '产品资料维护', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:product:edit', '#', 1, NOW(), 'CRM 产品主数据 维护', 446, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:product:edit');

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.perms IN ('crm:product:list', 'crm:product:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);
