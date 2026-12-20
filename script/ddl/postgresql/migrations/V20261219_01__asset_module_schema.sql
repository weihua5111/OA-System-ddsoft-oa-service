-- ============================================================================
-- 设备资产管理系统 M1 · 建表迁移（V20261219_01）
-- 20261219-chenweihua：Flyway 自管事务，脚本内不写 BEGIN/COMMIT；全部 DDL 幂等。
--
-- 依据：M1-规格契约.md §6 + 需求规格书 08 册 §8.1/8.2/8.3 + 01 册
-- 目标库：PostgreSQL 18.6（127.0.0.1:5432 / postgres）；表前缀 fe_asset_
--
-- 【为什么这样设计】
-- 1. 通用列统一：id bigint 雪花 / del_flag char(1) 显式逻辑删除（不用 @TableLogic）
--    / revision int 显式乐观锁 / tenant_id varchar(32) 租户隔离 / 四审计列。
-- 2. 无外键（R-DM-011）：关联完整性由应用层保证，避免锁竞争与迁移困难。
-- 3. 部分索引带 WHERE del_flag='0'（R-DM-012）：列表查询必带 del_flag 与 tenant，
--    索引与查询条件对齐；唯一键用唯一部分索引。
-- 4. 扩展属性用 text 存 JSON（R-DM-007）：避免 jsonb 与 BaseMapper 自动映射失败；
--    金额 numeric、比率 numeric(6,4)，禁 float/double（R-DM-006）。
-- 5. 枚举用 varchar（R-DM-009）：改枚举不需 DDL；PG enum 不采用。
-- 6. 全部 IF NOT EXISTS + COMMENT ON（R-DM-010）：可重复执行，迁移幂等。
-- 7. 脚本内不写 BEGIN/COMMIT：Flyway 自管事务（ADR-0014 决策 7）。
--
-- 【幂等约定】
-- CREATE TABLE / CREATE INDEX / CREATE EXTENSION 均带 IF NOT EXISTS。
-- 本文件是"设计稿"，后端应拆为：
--   V20261219_01__asset_module_schema.sql（本文件全部 DDL）
--   V20261219_02__asset_menu_permissions.sql（文件末尾菜单权限 INSERT）
-- 版本占用实测：库最新 20261217.01；目录最新 20261218_03（meeting）；20261219 空闲。
-- ============================================================================

-- 模糊查询需 pg_trgm GIN 索引（资产名称）
-- 20261219-chenweihua：本库 pg_trgm 为半安装态（set_limit/gin_trgm_ops 等以裸对象存在，
-- 但 pg_extension 未登记），裸 CREATE EXTENSION IF NOT EXISTS 只看登记不看对象，必然报
-- "function set_limit already exists" 并让整份迁移回滚（实测启动失败）。
-- 照 V20261128_03__pm_production_hardening.sql 的既有口径：按操作符类存在性判定，
-- 全新库正常安装，已带裸对象的库跳过。
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_opclass WHERE opcname = 'gin_trgm_ops') THEN
        CREATE EXTENSION pg_trgm;
    END IF;
END $$;


-- ============================================================================
-- 1. fe_asset_category 资产分类树
-- ============================================================================
CREATE TABLE IF NOT EXISTS fe_asset_category (
  id bigint NOT NULL,
  category_code varchar(32) NOT NULL,
  category_name varchar(64) NOT NULL,
  parent_id bigint NOT NULL DEFAULT 0,
  level int NOT NULL DEFAULT 1,
  is_leaf char(1) NOT NULL DEFAULT '1',
  gb_code varchar(16),
  account_code varchar(32),
  default_depreciation_method varchar(16),
  default_useful_life int,
  default_salvage_rate numeric(6,4),
  code_prefix varchar(16),
  label_template_id bigint,
  is_fixed_asset char(1) NOT NULL DEFAULT '1',
  is_it_asset char(1) NOT NULL DEFAULT '0',
  sort_order int NOT NULL DEFAULT 0,
  status char(1) NOT NULL DEFAULT '0',
  remark varchar(500),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_category IS '资产分类树；仅末级(is_leaf=1)可建卡片';
COMMENT ON COLUMN fe_asset_category.id IS '雪花ID';
COMMENT ON COLUMN fe_asset_category.category_code IS '分类编码，全局唯一，一经创建不可改';
COMMENT ON COLUMN fe_asset_category.category_name IS '分类名称';
COMMENT ON COLUMN fe_asset_category.parent_id IS '父节点ID，根节点为0；不可跨父移动(R-MD-011)';
COMMENT ON COLUMN fe_asset_category.level IS '层级，从1起，系统计算';
COMMENT ON COLUMN fe_asset_category.is_leaf IS '是否末级：0否 1是；仅末级可建卡';
COMMENT ON COLUMN fe_asset_category.gb_code IS 'GB/T 14885-2022 国标分类码，非真源，一对多';
COMMENT ON COLUMN fe_asset_category.account_code IS '会计科目码，财务维护，本系统只存';
COMMENT ON COLUMN fe_asset_category.default_depreciation_method IS '默认折旧方法（建卡快照，变更不影响存量）';
COMMENT ON COLUMN fe_asset_category.default_useful_life IS '默认使用年限（月）';
COMMENT ON COLUMN fe_asset_category.default_salvage_rate IS '默认残值率 numeric(6,4)';
COMMENT ON COLUMN fe_asset_category.code_prefix IS '编码前缀，可覆盖全局规则';
COMMENT ON COLUMN fe_asset_category.label_template_id IS '默认标签模板ID';
COMMENT ON COLUMN fe_asset_category.is_fixed_asset IS '是否固定资产 0否 1是';
COMMENT ON COLUMN fe_asset_category.is_it_asset IS '是否IT资产 0否 1是';
COMMENT ON COLUMN fe_asset_category.sort_order IS '排序';
COMMENT ON COLUMN fe_asset_category.status IS '状态：0正常 1停用';
COMMENT ON COLUMN fe_asset_category.remark IS '备注';
COMMENT ON COLUMN fe_asset_category.tenant_id IS '租户ID';
COMMENT ON COLUMN fe_asset_category.del_flag IS '逻辑删除：0存在 1删除';
COMMENT ON COLUMN fe_asset_category.revision IS '乐观锁版本';
COMMENT ON COLUMN fe_asset_category.create_by IS '创建人';
COMMENT ON COLUMN fe_asset_category.create_time IS '创建时间';
COMMENT ON COLUMN fe_asset_category.update_by IS '更新人';
COMMENT ON COLUMN fe_asset_category.update_time IS '更新时间';
CREATE UNIQUE INDEX IF NOT EXISTS uk_asset_category_code ON fe_asset_category (tenant_id, category_code) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_category_parent ON fe_asset_category (tenant_id, parent_id) WHERE del_flag = '0';


-- ============================================================================
-- 2. fe_asset_category_attr 分类属性模板
-- ============================================================================
CREATE TABLE IF NOT EXISTS fe_asset_category_attr (
  id bigint NOT NULL,
  category_id bigint NOT NULL,
  attr_key varchar(64) NOT NULL,
  attr_name varchar(64) NOT NULL,
  attr_type varchar(16) NOT NULL,
  options text,
  is_required char(1) NOT NULL DEFAULT '0',
  default_value varchar(255),
  validation_rule varchar(255),
  unit varchar(32),
  is_searchable char(1) NOT NULL DEFAULT '0',
  is_unique char(1) NOT NULL DEFAULT '0',
  sort_order int NOT NULL DEFAULT 0,
  status char(1) NOT NULL DEFAULT '0',
  remark varchar(500),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_category_attr IS '分类属性模板；仅末级分类可配置，向下不继承(R-MD-020)';
COMMENT ON COLUMN fe_asset_category_attr.category_id IS '所属分类ID（末级）';
COMMENT ON COLUMN fe_asset_category_attr.attr_key IS '属性键，英文小写下划线，分类内唯一；有值后不可改';
COMMENT ON COLUMN fe_asset_category_attr.attr_name IS '显示名';
COMMENT ON COLUMN fe_asset_category_attr.attr_type IS 'text/number/date/select/multi_select/boolean/textarea';
COMMENT ON COLUMN fe_asset_category_attr.options IS 'select/multi_select 选项 JSON 数组，text 存储';
COMMENT ON COLUMN fe_asset_category_attr.is_required IS '是否必填 0否 1是';
COMMENT ON COLUMN fe_asset_category_attr.default_value IS '默认值';
COMMENT ON COLUMN fe_asset_category_attr.validation_rule IS '校验规则：max_length/regex/min/max/precision';
COMMENT ON COLUMN fe_asset_category_attr.unit IS '单位（GB、km 等）';
COMMENT ON COLUMN fe_asset_category_attr.is_searchable IS '是否列表查询条件；为1需建索引';
COMMENT ON COLUMN fe_asset_category_attr.is_unique IS '分类内唯一（如序列号）；空值不参与';
COMMENT ON COLUMN fe_asset_category_attr.sort_order IS '排序';
COMMENT ON COLUMN fe_asset_category_attr.status IS '状态：0正常 1停用';
COMMENT ON COLUMN fe_asset_category_attr.remark IS '备注';
COMMENT ON COLUMN fe_asset_category_attr.tenant_id IS '租户ID';
COMMENT ON COLUMN fe_asset_category_attr.del_flag IS '逻辑删除';
COMMENT ON COLUMN fe_asset_category_attr.revision IS '乐观锁版本';
COMMENT ON COLUMN fe_asset_category_attr.create_by IS '创建人';
COMMENT ON COLUMN fe_asset_category_attr.create_time IS '创建时间';
COMMENT ON COLUMN fe_asset_category_attr.update_by IS '更新人';
COMMENT ON COLUMN fe_asset_category_attr.update_time IS '更新时间';
CREATE UNIQUE INDEX IF NOT EXISTS uk_asset_attr_key ON fe_asset_category_attr (tenant_id, category_id, attr_key) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_attr_category ON fe_asset_category_attr (tenant_id, category_id) WHERE del_flag = '0';


-- ============================================================================
-- 3. fe_asset_code_rule 编码规则（全局单例）
-- ============================================================================
CREATE TABLE IF NOT EXISTS fe_asset_code_rule (
  id bigint NOT NULL,
  rule_code varchar(32) NOT NULL,
  rule_name varchar(64),
  segments text NOT NULL,
  status char(1) NOT NULL DEFAULT '0',
  remark varchar(500),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_code_rule IS '编码规则（段序列 JSON），全局单例；变更不影响已生成编码(R-MD-036)';
COMMENT ON COLUMN fe_asset_code_rule.id IS '雪花ID';
COMMENT ON COLUMN fe_asset_code_rule.rule_code IS '规则编码';
COMMENT ON COLUMN fe_asset_code_rule.rule_name IS '规则名称';
COMMENT ON COLUMN fe_asset_code_rule.segments IS '段序列 JSON text：[{type,value,width,resetScope,start}]';
COMMENT ON COLUMN fe_asset_code_rule.status IS '状态：0启用 1停用';
COMMENT ON COLUMN fe_asset_code_rule.remark IS '备注';
COMMENT ON COLUMN fe_asset_code_rule.tenant_id IS '租户ID';
COMMENT ON COLUMN fe_asset_code_rule.del_flag IS '逻辑删除';
COMMENT ON COLUMN fe_asset_code_rule.revision IS '乐观锁版本';
COMMENT ON COLUMN fe_asset_code_rule.create_by IS '创建人';
COMMENT ON COLUMN fe_asset_code_rule.create_time IS '创建时间';
COMMENT ON COLUMN fe_asset_code_rule.update_by IS '更新人';
COMMENT ON COLUMN fe_asset_code_rule.update_time IS '更新时间';
CREATE UNIQUE INDEX IF NOT EXISTS uk_asset_code_rule_code ON fe_asset_code_rule (tenant_id, rule_code) WHERE del_flag = '0';


-- ============================================================================
-- 4. fe_asset_code_seq 编码号段（并发预占）
-- ============================================================================
CREATE TABLE IF NOT EXISTS fe_asset_code_seq (
  id bigint NOT NULL,
  scope_key varchar(128) NOT NULL,
  rule_id bigint NOT NULL,
  category_id bigint,
  ym char(6),
  current bigint NOT NULL DEFAULT 0,
  max_value bigint NOT NULL,
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_code_seq IS '编码号段；原子自增预占保证并发不重号(R-MD-031)，禁止先查后插';
COMMENT ON COLUMN fe_asset_code_seq.id IS '雪花ID';
COMMENT ON COLUMN fe_asset_code_seq.scope_key IS '复位维度键，如 ruleId|categoryCode|orgCode|yyyyMM，唯一';
COMMENT ON COLUMN fe_asset_code_seq.rule_id IS '规则ID';
COMMENT ON COLUMN fe_asset_code_seq.category_id IS '分类ID（复位维度=category 时有值）';
COMMENT ON COLUMN fe_asset_code_seq.ym IS '期间 YYYYMM（复位维度=category_year 时有值）';
COMMENT ON COLUMN fe_asset_code_seq.current IS '当前已分配到的流水号；原子 +1 预占';
COMMENT ON COLUMN fe_asset_code_seq.max_value IS '上限 10^width-1，耗尽报错';
COMMENT ON COLUMN fe_asset_code_seq.tenant_id IS '租户ID';
COMMENT ON COLUMN fe_asset_code_seq.del_flag IS '逻辑删除';
COMMENT ON COLUMN fe_asset_code_seq.revision IS '乐观锁版本';
COMMENT ON COLUMN fe_asset_code_seq.create_by IS '创建人';
COMMENT ON COLUMN fe_asset_code_seq.create_time IS '创建时间';
COMMENT ON COLUMN fe_asset_code_seq.update_by IS '更新人';
COMMENT ON COLUMN fe_asset_code_seq.update_time IS '更新时间';
CREATE UNIQUE INDEX IF NOT EXISTS uk_asset_code_seq_scope ON fe_asset_code_seq (tenant_id, scope_key) WHERE del_flag = '0';


-- ============================================================================
-- 5. fe_asset_location 位置树
-- ============================================================================
CREATE TABLE IF NOT EXISTS fe_asset_location (
  id bigint NOT NULL,
  location_code varchar(32) NOT NULL,
  location_name varchar(128) NOT NULL,
  parent_id bigint NOT NULL DEFAULT 0,
  level int NOT NULL DEFAULT 1,
  is_leaf char(1) NOT NULL DEFAULT '1',
  location_type varchar(16) NOT NULL DEFAULT 'room',
  location_path varchar(512),
  address varchar(500),
  manager_user_id bigint,
  capacity int,
  is_virtual char(1) NOT NULL DEFAULT '0',
  sort_order int NOT NULL DEFAULT 0,
  status char(1) NOT NULL DEFAULT '0',
  remark varchar(500),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_location IS '位置树；资产挂末级位置，有资产时禁止停用(R-MD-041)';
COMMENT ON COLUMN fe_asset_location.id IS '雪花ID';
COMMENT ON COLUMN fe_asset_location.location_code IS '位置编码，全局唯一，不可改';
COMMENT ON COLUMN fe_asset_location.location_name IS '位置名称';
COMMENT ON COLUMN fe_asset_location.parent_id IS '父节点ID，根为0';
COMMENT ON COLUMN fe_asset_location.level IS '层级，从1起';
COMMENT ON COLUMN fe_asset_location.is_leaf IS '是否末级 0否 1是；资产挂末级';
COMMENT ON COLUMN fe_asset_location.location_type IS 'park/building/floor/room/bin/virtual';
COMMENT ON COLUMN fe_asset_location.location_path IS '冗余路径，应用层维护，真源是 location_id(R-MD-043)';
COMMENT ON COLUMN fe_asset_location.address IS '详细地址';
COMMENT ON COLUMN fe_asset_location.manager_user_id IS '位置负责人';
COMMENT ON COLUMN fe_asset_location.capacity IS '容量上限（库位用，可空）';
COMMENT ON COLUMN fe_asset_location.is_virtual IS '虚拟位置标记 0否 1是；不参与实地盘点';
COMMENT ON COLUMN fe_asset_location.sort_order IS '排序';
COMMENT ON COLUMN fe_asset_location.status IS '状态：0正常 1停用';
COMMENT ON COLUMN fe_asset_location.remark IS '备注';
COMMENT ON COLUMN fe_asset_location.tenant_id IS '租户ID';
COMMENT ON COLUMN fe_asset_location.del_flag IS '逻辑删除';
COMMENT ON COLUMN fe_asset_location.revision IS '乐观锁版本';
COMMENT ON COLUMN fe_asset_location.create_by IS '创建人';
COMMENT ON COLUMN fe_asset_location.create_time IS '创建时间';
COMMENT ON COLUMN fe_asset_location.update_by IS '更新人';
COMMENT ON COLUMN fe_asset_location.update_time IS '更新时间';
CREATE UNIQUE INDEX IF NOT EXISTS uk_asset_location_code ON fe_asset_location (tenant_id, location_code) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_location_parent ON fe_asset_location (tenant_id, parent_id) WHERE del_flag = '0';


-- ============================================================================
-- 6. fe_asset_supplier 供应商
-- ============================================================================
CREATE TABLE IF NOT EXISTS fe_asset_supplier (
  id bigint NOT NULL,
  supplier_code varchar(32) NOT NULL,
  supplier_name varchar(128) NOT NULL,
  credit_code varchar(32),
  supplier_type varchar(16),
  contact_name varchar(64),
  contact_phone varchar(32),
  contact_email varchar(128),
  is_maint_provider char(1) NOT NULL DEFAULT '0',
  service_level varchar(16),
  bank_account varchar(128),
  status char(1) NOT NULL DEFAULT '0',
  remark varchar(500),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_supplier IS '供应商；停用后不可新引用，历史关联保留(R-MD-050)';
COMMENT ON COLUMN fe_asset_supplier.id IS '雪花ID';
COMMENT ON COLUMN fe_asset_supplier.supplier_code IS '供应商编码，唯一不可改';
COMMENT ON COLUMN fe_asset_supplier.supplier_name IS '供应商名称';
COMMENT ON COLUMN fe_asset_supplier.credit_code IS '统一社会信用代码，不允许重复(忽略空值)';
COMMENT ON COLUMN fe_asset_supplier.supplier_type IS 'manufacturer/dealer/service/lessor';
COMMENT ON COLUMN fe_asset_supplier.contact_name IS '联系人（敏感，按角色脱敏）';
COMMENT ON COLUMN fe_asset_supplier.contact_phone IS '联系电话（敏感）';
COMMENT ON COLUMN fe_asset_supplier.contact_email IS '联系邮箱（敏感）';
COMMENT ON COLUMN fe_asset_supplier.is_maint_provider IS '是否维保服务商 0否 1是';
COMMENT ON COLUMN fe_asset_supplier.service_level IS '服务等级（SLA 匹配）';
COMMENT ON COLUMN fe_asset_supplier.bank_account IS '银行账户（高敏感，默认不返回）';
COMMENT ON COLUMN fe_asset_supplier.status IS '状态：0正常 1停用';
COMMENT ON COLUMN fe_asset_supplier.remark IS '备注';
COMMENT ON COLUMN fe_asset_supplier.tenant_id IS '租户ID';
COMMENT ON COLUMN fe_asset_supplier.del_flag IS '逻辑删除';
COMMENT ON COLUMN fe_asset_supplier.revision IS '乐观锁版本';
COMMENT ON COLUMN fe_asset_supplier.create_by IS '创建人';
COMMENT ON COLUMN fe_asset_supplier.create_time IS '创建时间';
COMMENT ON COLUMN fe_asset_supplier.update_by IS '更新人';
COMMENT ON COLUMN fe_asset_supplier.update_time IS '更新时间';
CREATE UNIQUE INDEX IF NOT EXISTS uk_asset_supplier_code ON fe_asset_supplier (tenant_id, supplier_code) WHERE del_flag = '0';
CREATE UNIQUE INDEX IF NOT EXISTS uk_asset_supplier_credit ON fe_asset_supplier (tenant_id, credit_code) WHERE credit_code IS NOT NULL AND del_flag = '0';


-- ============================================================================
-- 7. fe_asset_brand 品牌
-- ============================================================================
CREATE TABLE IF NOT EXISTS fe_asset_brand (
  id bigint NOT NULL,
  brand_code varchar(32) NOT NULL,
  brand_name varchar(128) NOT NULL,
  status char(1) NOT NULL DEFAULT '0',
  remark varchar(500),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_brand IS '品牌，全局唯一';
COMMENT ON COLUMN fe_asset_brand.id IS '雪花ID';
COMMENT ON COLUMN fe_asset_brand.brand_code IS '品牌编码，唯一不可改';
COMMENT ON COLUMN fe_asset_brand.brand_name IS '品牌名称';
COMMENT ON COLUMN fe_asset_brand.status IS '状态：0正常 1停用';
COMMENT ON COLUMN fe_asset_brand.remark IS '备注';
COMMENT ON COLUMN fe_asset_brand.tenant_id IS '租户ID';
COMMENT ON COLUMN fe_asset_brand.del_flag IS '逻辑删除';
COMMENT ON COLUMN fe_asset_brand.revision IS '乐观锁版本';
COMMENT ON COLUMN fe_asset_brand.create_by IS '创建人';
COMMENT ON COLUMN fe_asset_brand.create_time IS '创建时间';
COMMENT ON COLUMN fe_asset_brand.update_by IS '更新人';
COMMENT ON COLUMN fe_asset_brand.update_time IS '更新时间';
CREATE UNIQUE INDEX IF NOT EXISTS uk_asset_brand_code ON fe_asset_brand (tenant_id, brand_code) WHERE del_flag = '0';


-- ============================================================================
-- 8. fe_asset_model 型号
-- ============================================================================
CREATE TABLE IF NOT EXISTS fe_asset_model (
  id bigint NOT NULL,
  brand_id bigint NOT NULL,
  model_code varchar(64) NOT NULL,
  model_name varchar(128) NOT NULL,
  status char(1) NOT NULL DEFAULT '0',
  remark varchar(500),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_model IS '型号，品牌内唯一';
COMMENT ON COLUMN fe_asset_model.id IS '雪花ID';
COMMENT ON COLUMN fe_asset_model.brand_id IS '品牌ID';
COMMENT ON COLUMN fe_asset_model.model_code IS '型号编码，品牌内唯一';
COMMENT ON COLUMN fe_asset_model.model_name IS '型号名称';
COMMENT ON COLUMN fe_asset_model.status IS '状态：0正常 1停用';
COMMENT ON COLUMN fe_asset_model.remark IS '备注';
COMMENT ON COLUMN fe_asset_model.tenant_id IS '租户ID';
COMMENT ON COLUMN fe_asset_model.del_flag IS '逻辑删除';
COMMENT ON COLUMN fe_asset_model.revision IS '乐观锁版本';
COMMENT ON COLUMN fe_asset_model.create_by IS '创建人';
COMMENT ON COLUMN fe_asset_model.create_time IS '创建时间';
COMMENT ON COLUMN fe_asset_model.update_by IS '更新人';
COMMENT ON COLUMN fe_asset_model.update_time IS '更新时间';
CREATE UNIQUE INDEX IF NOT EXISTS uk_asset_model_brand_code ON fe_asset_model (tenant_id, brand_id, model_code) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_model_brand ON fe_asset_model (tenant_id, brand_id) WHERE del_flag = '0';


-- ============================================================================
-- 9. fe_asset_info 资产卡片主表（台账核心）
-- ============================================================================
CREATE TABLE IF NOT EXISTS fe_asset_info (
  id bigint NOT NULL,
  asset_no varchar(64) NOT NULL,
  asset_name varchar(128) NOT NULL,
  category_id bigint NOT NULL,
  category_path varchar(255),
  external_system varchar(32),
  external_no varchar(64),
  serial_no varchar(64),
  rfid_no varchar(64),
  barcode varchar(64),
  brand_id bigint,
  brand_name varchar(128),
  model varchar(128),
  unit varchar(32),
  quantity int NOT NULL DEFAULT 1,
  ext_json text,
  is_fixed_asset char(1) NOT NULL DEFAULT '1',
  is_it_asset char(1) NOT NULL DEFAULT '0',
  dept_id bigint NOT NULL,
  owner_user_id bigint NOT NULL,
  user_id bigint,
  keeper_user_id bigint,
  cost_center varchar(64),
  location_id bigint NOT NULL,
  location_path varchar(512),
  status varchar(16) NOT NULL DEFAULT 'IDLE',
  use_status varchar(16) NOT NULL DEFAULT 'IDLE',
  is_idle char(1) NOT NULL DEFAULT '0',
  idle_days int,
  is_under_warranty char(1) NOT NULL DEFAULT '0',
  currency char(3) NOT NULL DEFAULT 'CNY',
  original_value numeric(18,2),
  purchase_date date,
  enable_date date,
  useful_life int,
  salvage_rate numeric(6,4),
  salvage_value numeric(18,2),
  depreciation_method varchar(16),
  depreciation_start_period char(6),
  accumulated_depreciation numeric(18,2) NOT NULL DEFAULT 0,
  impairment numeric(18,2) NOT NULL DEFAULT 0,
  net_value numeric(18,2),
  is_depreciated_full char(1) NOT NULL DEFAULT '0',
  value_confirmed char(1) NOT NULL DEFAULT '0',
  book_id bigint,
  supplier_id bigint,
  purchase_contract_no varchar(64),
  purchase_order_no varchar(64),
  invoice_no varchar(64),
  accept_bill_no varchar(64),
  warranty_start date,
  warranty_end date,
  warranty_terms varchar(500),
  criticality varchar(8) NOT NULL DEFAULT 'C',
  maint_cycle int,
  maint_contract_id bigint,
  last_maint_date date,
  next_maint_date date,
  repair_count int NOT NULL DEFAULT 0,
  repair_cost numeric(18,2) NOT NULL DEFAULT 0,
  downtime_hours numeric(18,2) NOT NULL DEFAULT 0,
  last_inspect_date date,
  meter_value numeric(18,4),
  meter_unit varchar(16),
  main_image_file_id bigint,
  remark varchar(500),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_info IS '资产卡片主表；一物一卡，编码永久不可改，卡片不可物理删除(R-MD-060/062)';
COMMENT ON COLUMN fe_asset_info.id IS '雪花ID';
COMMENT ON COLUMN fe_asset_info.asset_no IS '资产编码，全局唯一，永久不可改(R-MD-030)';
COMMENT ON COLUMN fe_asset_info.asset_name IS '资产名称';
COMMENT ON COLUMN fe_asset_info.category_id IS '末级分类ID；关键字段，变更走单据';
COMMENT ON COLUMN fe_asset_info.category_path IS '冗余分类路径，应用层维护，非真源';
COMMENT ON COLUMN fe_asset_info.external_system IS '外部系统标识（如 ERP）';
COMMENT ON COLUMN fe_asset_info.external_no IS '外部系统编号，同一外部系统内唯一，非主编码';
COMMENT ON COLUMN fe_asset_info.serial_no IS '序列号（分类内可唯一）';
COMMENT ON COLUMN fe_asset_info.rfid_no IS 'RFID 标签号，全局唯一（部分索引）';
COMMENT ON COLUMN fe_asset_info.barcode IS '条码/二维码承载值，系统生成';
COMMENT ON COLUMN fe_asset_info.brand_id IS '品牌ID（主数据引用）';
COMMENT ON COLUMN fe_asset_info.brand_name IS '品牌名称冗余，迁移自由文本保留';
COMMENT ON COLUMN fe_asset_info.model IS '型号名称';
COMMENT ON COLUMN fe_asset_info.unit IS '单位';
COMMENT ON COLUMN fe_asset_info.quantity IS '数量，>1 表示同质多件；数量型不计提折旧(R-MD-061)';
COMMENT ON COLUMN fe_asset_info.ext_json IS '扩展属性 JSON text，key 必须等于 attr_key(R-MD-024)';
COMMENT ON COLUMN fe_asset_info.is_fixed_asset IS '是否固定资产 0否 1是；关键字段';
COMMENT ON COLUMN fe_asset_info.is_it_asset IS '是否IT资产 0否 1是';
COMMENT ON COLUMN fe_asset_info.dept_id IS '所属组织ID；关键字段，走单据';
COMMENT ON COLUMN fe_asset_info.owner_user_id IS '责任人ID；关键字段';
COMMENT ON COLUMN fe_asset_info.user_id IS '使用人ID；关键字段';
COMMENT ON COLUMN fe_asset_info.keeper_user_id IS '保管人ID；关键字段';
COMMENT ON COLUMN fe_asset_info.cost_center IS '成本中心；关键字段';
COMMENT ON COLUMN fe_asset_info.location_id IS '末级位置ID；关键字段';
COMMENT ON COLUMN fe_asset_info.location_path IS '冗余位置路径，非真源(R-MD-043)';
COMMENT ON COLUMN fe_asset_info.status IS '资产状态 varchar 枚举（INUSE/IDLE/REPAIR/SCRAPPED/DISPOSED）；关键字段';
COMMENT ON COLUMN fe_asset_info.use_status IS '使用状态 varchar；关键字段';
COMMENT ON COLUMN fe_asset_info.is_idle IS '派生冗余：是否闲置，应用层维护';
COMMENT ON COLUMN fe_asset_info.idle_days IS '闲置天数（派生）';
COMMENT ON COLUMN fe_asset_info.is_under_warranty IS '派生冗余：是否在保';
COMMENT ON COLUMN fe_asset_info.currency IS '币种，默认 CNY';
COMMENT ON COLUMN fe_asset_info.original_value IS '原值 numeric(18,2)；S3 敏感，关键字段，无权限后端不返回';
COMMENT ON COLUMN fe_asset_info.purchase_date IS '购置日期';
COMMENT ON COLUMN fe_asset_info.enable_date IS '启用日期';
COMMENT ON COLUMN fe_asset_info.useful_life IS '使用年限（月）；关键字段';
COMMENT ON COLUMN fe_asset_info.salvage_rate IS '残值率 numeric(6,4)；关键字段';
COMMENT ON COLUMN fe_asset_info.salvage_value IS '残值 numeric(18,2)';
COMMENT ON COLUMN fe_asset_info.depreciation_method IS '折旧方法；关键字段';
COMMENT ON COLUMN fe_asset_info.depreciation_start_period IS '折旧起算期间 YYYYMM';
COMMENT ON COLUMN fe_asset_info.accumulated_depreciation IS '累计折旧；S3，系统维护';
COMMENT ON COLUMN fe_asset_info.impairment IS '减值准备累计；S3，关键字段';
COMMENT ON COLUMN fe_asset_info.net_value IS '净值；S3，系统维护';
COMMENT ON COLUMN fe_asset_info.is_depreciated_full IS '是否提足 0否 1是（派生）';
COMMENT ON COLUMN fe_asset_info.value_confirmed IS '价值是否确认 0暂估 1确认；暂估不参与折旧(M3)';
COMMENT ON COLUMN fe_asset_info.book_id IS '账套ID（多账套预留D10）；关键字段';
COMMENT ON COLUMN fe_asset_info.supplier_id IS '供应商ID';
COMMENT ON COLUMN fe_asset_info.purchase_contract_no IS '采购合同号';
COMMENT ON COLUMN fe_asset_info.purchase_order_no IS '采购订单号';
COMMENT ON COLUMN fe_asset_info.invoice_no IS '发票号';
COMMENT ON COLUMN fe_asset_info.accept_bill_no IS '验收单号';
COMMENT ON COLUMN fe_asset_info.warranty_start IS '质保起日';
COMMENT ON COLUMN fe_asset_info.warranty_end IS '质保止日';
COMMENT ON COLUMN fe_asset_info.warranty_terms IS '质保条款摘要（非关键，可编辑）';
COMMENT ON COLUMN fe_asset_info.criticality IS '关键度 A/B/C；关键字段';
COMMENT ON COLUMN fe_asset_info.maint_cycle IS '维保周期（天）';
COMMENT ON COLUMN fe_asset_info.maint_contract_id IS '维保合同ID';
COMMENT ON COLUMN fe_asset_info.last_maint_date IS '上次维保日期（系统维护）';
COMMENT ON COLUMN fe_asset_info.next_maint_date IS '下次维保日期（系统维护）';
COMMENT ON COLUMN fe_asset_info.repair_count IS '累计维修次数（系统维护）';
COMMENT ON COLUMN fe_asset_info.repair_cost IS '累计维修费用（系统维护）';
COMMENT ON COLUMN fe_asset_info.downtime_hours IS '累计停机时长（系统维护）';
COMMENT ON COLUMN fe_asset_info.last_inspect_date IS '上次巡检日期（系统维护）';
COMMENT ON COLUMN fe_asset_info.meter_value IS '计量读数 numeric(18,4)';
COMMENT ON COLUMN fe_asset_info.meter_unit IS '读数单位';
COMMENT ON COLUMN fe_asset_info.main_image_file_id IS '主图文件ID（列表缩略图）';
COMMENT ON COLUMN fe_asset_info.remark IS '备注';
COMMENT ON COLUMN fe_asset_info.tenant_id IS '租户ID；列表查询必带';
COMMENT ON COLUMN fe_asset_info.del_flag IS '逻辑删除 0存在 1删除；列表查询必带 del_flag=0';
COMMENT ON COLUMN fe_asset_info.revision IS '乐观锁版本；更新必带';
COMMENT ON COLUMN fe_asset_info.create_by IS '创建人';
COMMENT ON COLUMN fe_asset_info.create_time IS '创建时间';
COMMENT ON COLUMN fe_asset_info.update_by IS '更新人';
COMMENT ON COLUMN fe_asset_info.update_time IS '更新时间';

-- 唯一约束：编码覆盖全表（含 del_flag='1'），报废/处置编码永久不可复用(R-MD-034)
CREATE UNIQUE INDEX IF NOT EXISTS uk_asset_no ON fe_asset_info (asset_no);
CREATE UNIQUE INDEX IF NOT EXISTS uk_asset_ext ON fe_asset_info (tenant_id, external_system, external_no) WHERE external_no IS NOT NULL AND del_flag = '0';
CREATE UNIQUE INDEX IF NOT EXISTS uk_asset_rfid ON fe_asset_info (tenant_id, rfid_no) WHERE rfid_no IS NOT NULL AND del_flag = '0';
-- 列表部分索引（查询必带 del_flag=0 与 tenant_id）
CREATE INDEX IF NOT EXISTS idx_asset_category ON fe_asset_info (tenant_id, category_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_dept ON fe_asset_info (tenant_id, dept_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_location ON fe_asset_info (tenant_id, location_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_status ON fe_asset_info (tenant_id, status, use_status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_owner ON fe_asset_info (tenant_id, owner_user_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_user ON fe_asset_info (tenant_id, user_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_tenant ON fe_asset_info (tenant_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_asset_next_maint ON fe_asset_info (tenant_id, next_maint_date) WHERE del_flag = '0' AND next_maint_date IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_asset_idle ON fe_asset_info (tenant_id, is_idle, idle_days) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_serial ON fe_asset_info (tenant_id, category_id, serial_no) WHERE serial_no IS NOT NULL AND del_flag = '0';
-- 20261219-chenweihua：与上面扩展安装同因——裸建 gin_trgm_ops 索引在没有该操作符类的库上会失败，
-- 照 V20261127_11__wiki_knowledge_base.sql 的既有口径按操作符类可用性判定；不可用时退化为 ILIKE。
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_opclass WHERE opcname = 'gin_trgm_ops') THEN
        CREATE INDEX IF NOT EXISTS idx_asset_name_trgm ON fe_asset_info USING gin (asset_name gin_trgm_ops);
    ELSE
        RAISE NOTICE 'gin_trgm_ops 不可用，跳过 idx_asset_name_trgm（资产名称模糊检索退化为 ILIKE）';
    END IF;
END $$;


-- ============================================================================
-- 10. fe_asset_attachment 资产附件
-- ============================================================================
CREATE TABLE IF NOT EXISTS fe_asset_attachment (
  id bigint NOT NULL,
  asset_id bigint NOT NULL,
  file_id bigint NOT NULL,
  file_name varchar(255),
  file_type varchar(64),
  file_size bigint,
  attach_type varchar(32),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_attachment IS '资产附件；走平台文件服务';
COMMENT ON COLUMN fe_asset_attachment.id IS '雪花ID';
COMMENT ON COLUMN fe_asset_attachment.asset_id IS '资产ID';
COMMENT ON COLUMN fe_asset_attachment.file_id IS '平台文件服务ID';
COMMENT ON COLUMN fe_asset_attachment.file_name IS '文件名';
COMMENT ON COLUMN fe_asset_attachment.file_type IS '文件类型';
COMMENT ON COLUMN fe_asset_attachment.file_size IS '文件大小（字节）';
COMMENT ON COLUMN fe_asset_attachment.attach_type IS '附件类型';
COMMENT ON COLUMN fe_asset_attachment.tenant_id IS '租户ID';
COMMENT ON COLUMN fe_asset_attachment.del_flag IS '逻辑删除';
COMMENT ON COLUMN fe_asset_attachment.revision IS '乐观锁版本';
COMMENT ON COLUMN fe_asset_attachment.create_by IS '创建人';
COMMENT ON COLUMN fe_asset_attachment.create_time IS '创建时间';
COMMENT ON COLUMN fe_asset_attachment.update_by IS '更新人';
COMMENT ON COLUMN fe_asset_attachment.update_time IS '更新时间';
CREATE INDEX IF NOT EXISTS idx_asset_attach_asset ON fe_asset_attachment (tenant_id, asset_id) WHERE del_flag = '0';


-- ============================================================================
-- 11. fe_asset_label 标签与重打记录
-- ============================================================================
CREATE TABLE IF NOT EXISTS fe_asset_label (
  id bigint NOT NULL,
  asset_id bigint NOT NULL,
  label_no varchar(64) NOT NULL,
  label_type varchar(16) NOT NULL DEFAULT 'QRCODE',
  is_primary char(1) NOT NULL DEFAULT '0',
  status varchar(16) NOT NULL DEFAULT 'ACTIVE',
  reason varchar(32),
  qr_payload varchar(512),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_label IS '标签与重打记录；重打新增行+旧行作废，留痕(R-MD-084)';
COMMENT ON COLUMN fe_asset_label.id IS '雪花ID';
COMMENT ON COLUMN fe_asset_label.asset_id IS '资产ID';
COMMENT ON COLUMN fe_asset_label.label_no IS '标签号，系统内唯一';
COMMENT ON COLUMN fe_asset_label.label_type IS 'QRCODE/BARCODE/RFID';
COMMENT ON COLUMN fe_asset_label.is_primary IS '是否主标签 0否 1是；一张卡片仅一有效主标签';
COMMENT ON COLUMN fe_asset_label.status IS 'ACTIVE/INVALID；重打后旧标签 INVALID';
COMMENT ON COLUMN fe_asset_label.reason IS '重打原因 DAMAGE/LOST/INFO_CHANGED/FIRST_PRINT';
COMMENT ON COLUMN fe_asset_label.qr_payload IS '二维码载荷，只含短链 {baseUrl}/a/{assetNo}';
COMMENT ON COLUMN fe_asset_label.tenant_id IS '租户ID';
COMMENT ON COLUMN fe_asset_label.del_flag IS '逻辑删除';
COMMENT ON COLUMN fe_asset_label.revision IS '乐观锁版本';
COMMENT ON COLUMN fe_asset_label.create_by IS '创建人';
COMMENT ON COLUMN fe_asset_label.create_time IS '创建时间';
COMMENT ON COLUMN fe_asset_label.update_by IS '更新人';
COMMENT ON COLUMN fe_asset_label.update_time IS '更新时间';
CREATE UNIQUE INDEX IF NOT EXISTS uk_asset_label_no ON fe_asset_label (tenant_id, label_no) WHERE del_flag = '0';
CREATE UNIQUE INDEX IF NOT EXISTS uk_asset_label_primary ON fe_asset_label (tenant_id, asset_id) WHERE is_primary = '1' AND status = 'ACTIVE' AND del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_label_asset ON fe_asset_label (tenant_id, asset_id) WHERE del_flag = '0';


-- ============================================================================
-- 12. fe_asset_group 资产组
-- ============================================================================
CREATE TABLE IF NOT EXISTS fe_asset_group (
  id bigint NOT NULL,
  group_no varchar(64) NOT NULL,
  group_name varchar(128) NOT NULL,
  group_type varchar(32),
  status char(1) NOT NULL DEFAULT '0',
  remark varchar(500),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_group IS '资产组（视图概念，不改变资产归属）；解散不影响资产(R-MD-069)';
COMMENT ON COLUMN fe_asset_group.id IS '雪花ID';
COMMENT ON COLUMN fe_asset_group.group_no IS '资产组编号';
COMMENT ON COLUMN fe_asset_group.group_name IS '资产组名称';
COMMENT ON COLUMN fe_asset_group.group_type IS '采购批次/用途/项目';
COMMENT ON COLUMN fe_asset_group.status IS '状态：0正常 1解散';
COMMENT ON COLUMN fe_asset_group.remark IS '备注';
COMMENT ON COLUMN fe_asset_group.tenant_id IS '租户ID';
COMMENT ON COLUMN fe_asset_group.del_flag IS '逻辑删除';
COMMENT ON COLUMN fe_asset_group.revision IS '乐观锁版本';
COMMENT ON COLUMN fe_asset_group.create_by IS '创建人';
COMMENT ON COLUMN fe_asset_group.create_time IS '创建时间';
COMMENT ON COLUMN fe_asset_group.update_by IS '更新人';
COMMENT ON COLUMN fe_asset_group.update_time IS '更新时间';
CREATE UNIQUE INDEX IF NOT EXISTS uk_asset_group_no ON fe_asset_group (tenant_id, group_no) WHERE del_flag = '0';


-- ============================================================================
-- 13. fe_asset_group_item 资产组成员
-- ============================================================================
CREATE TABLE IF NOT EXISTS fe_asset_group_item (
  id bigint NOT NULL,
  group_id bigint NOT NULL,
  asset_id bigint NOT NULL,
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_group_item IS '资产组成员；同一资产在同一组内不重复';
COMMENT ON COLUMN fe_asset_group_item.id IS '雪花ID';
COMMENT ON COLUMN fe_asset_group_item.group_id IS '资产组ID';
COMMENT ON COLUMN fe_asset_group_item.asset_id IS '资产ID';
COMMENT ON COLUMN fe_asset_group_item.tenant_id IS '租户ID';
COMMENT ON COLUMN fe_asset_group_item.del_flag IS '逻辑删除';
COMMENT ON COLUMN fe_asset_group_item.revision IS '乐观锁版本';
COMMENT ON COLUMN fe_asset_group_item.create_by IS '创建人';
COMMENT ON COLUMN fe_asset_group_item.create_time IS '创建时间';
COMMENT ON COLUMN fe_asset_group_item.update_by IS '更新人';
COMMENT ON COLUMN fe_asset_group_item.update_time IS '更新时间';
CREATE UNIQUE INDEX IF NOT EXISTS uk_asset_group_item ON fe_asset_group_item (tenant_id, group_id, asset_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_group_item_asset ON fe_asset_group_item (tenant_id, asset_id) WHERE del_flag = '0';


-- ============================================================================
-- 14. fe_asset_event 事件流水（Append-only）
-- ============================================================================
CREATE TABLE IF NOT EXISTS fe_asset_event (
  id bigint NOT NULL,
  asset_id bigint NOT NULL,
  asset_no varchar(64),
  event_type varchar(32) NOT NULL,
  from_value varchar(128),
  to_value varchar(128),
  bill_id bigint,
  bill_no varchar(64),
  event_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  dept_id bigint,
  location_id bigint,
  operator bigint,
  operator_name varchar(64),
  remark varchar(500),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_event IS '事件流水 Append-only：应用层无 UPDATE/DELETE 接口(R-DM-030)；建议对应用账号回收该表 UPDATE/DELETE 权限';
COMMENT ON COLUMN fe_asset_event.id IS '雪花ID';
COMMENT ON COLUMN fe_asset_event.asset_id IS '资产ID';
COMMENT ON COLUMN fe_asset_event.asset_no IS '资产编码快照';
COMMENT ON COLUMN fe_asset_event.event_type IS '事件类型（ASSET_CREATED/STATUS_CHANGED/EDITED/LABEL_...）';
COMMENT ON COLUMN fe_asset_event.from_value IS '变更前值摘要';
COMMENT ON COLUMN fe_asset_event.to_value IS '变更后值摘要';
COMMENT ON COLUMN fe_asset_event.bill_id IS '关联单据ID（M2+，M1 可空）';
COMMENT ON COLUMN fe_asset_event.bill_no IS '关联单据号快照';
COMMENT ON COLUMN fe_asset_event.event_time IS '事件时间';
COMMENT ON COLUMN fe_asset_event.dept_id IS '组织ID快照（历史回溯）';
COMMENT ON COLUMN fe_asset_event.location_id IS '位置ID快照（历史回溯）';
COMMENT ON COLUMN fe_asset_event.operator IS '操作人ID';
COMMENT ON COLUMN fe_asset_event.operator_name IS '操作人名称快照';
COMMENT ON COLUMN fe_asset_event.remark IS '备注';
COMMENT ON COLUMN fe_asset_event.tenant_id IS '租户ID';
COMMENT ON COLUMN fe_asset_event.del_flag IS '保留列（Append-only，恒为0）';
COMMENT ON COLUMN fe_asset_event.create_by IS '创建人';
COMMENT ON COLUMN fe_asset_event.create_time IS '创建时间';
CREATE INDEX IF NOT EXISTS idx_asset_event_asset ON fe_asset_event (tenant_id, asset_id, event_time DESC);
CREATE INDEX IF NOT EXISTS idx_asset_event_type ON fe_asset_event (tenant_id, event_type, event_time);
CREATE INDEX IF NOT EXISTS idx_asset_event_bill ON fe_asset_event (tenant_id, bill_id) WHERE bill_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_asset_event_dept ON fe_asset_event (tenant_id, dept_id, event_time);
CREATE INDEX IF NOT EXISTS idx_asset_event_loc ON fe_asset_event (tenant_id, location_id, event_time);
CREATE INDEX IF NOT EXISTS idx_asset_event_time ON fe_asset_event (tenant_id, event_time);


-- ============================================================================
-- 15. fe_asset_audit_log 字段级操作审计
-- ============================================================================
CREATE TABLE IF NOT EXISTS fe_asset_audit_log (
  id bigint NOT NULL,
  table_name varchar(64) NOT NULL,
  record_id bigint NOT NULL,
  action varchar(32) NOT NULL,
  changes text,
  operator bigint,
  operator_name varchar(64),
  operation_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_audit_log IS '字段级操作审计；changes 存 [{field,before,after}] JSON text；敏感字段只记是否变更不记原值';
COMMENT ON COLUMN fe_asset_audit_log.id IS '雪花ID';
COMMENT ON COLUMN fe_asset_audit_log.table_name IS '业务表名';
COMMENT ON COLUMN fe_asset_audit_log.record_id IS '记录ID';
COMMENT ON COLUMN fe_asset_audit_log.action IS '动作：INSERT/UPDATE/DELETE/STATUS';
COMMENT ON COLUMN fe_asset_audit_log.changes IS '字段差异 JSON text：[{field,before,after}]';
COMMENT ON COLUMN fe_asset_audit_log.operator IS '操作人ID';
COMMENT ON COLUMN fe_asset_audit_log.operator_name IS '操作人名称快照';
COMMENT ON COLUMN fe_asset_audit_log.operation_time IS '操作时间';
COMMENT ON COLUMN fe_asset_audit_log.tenant_id IS '租户ID';
COMMENT ON COLUMN fe_asset_audit_log.del_flag IS '保留列，恒为0';
COMMENT ON COLUMN fe_asset_audit_log.create_by IS '创建人';
COMMENT ON COLUMN fe_asset_audit_log.create_time IS '创建时间';
CREATE INDEX IF NOT EXISTS idx_asset_audit_record ON fe_asset_audit_log (tenant_id, table_name, record_id);
CREATE INDEX IF NOT EXISTS idx_asset_audit_time ON fe_asset_audit_log (tenant_id, operation_time);


-- ============================================================================
-- 附录：菜单权限 SQL（拆到 V20261219_02__asset_menu_permissions.sql）
-- ============================================================================
-- 依据：Spec §5 权限码列（23 个唯一码）+ 09 册 R-PM-001（每码一条 F 节点）
-- menu_id 取 12600~12622：实测库内小 ID 最大 12512，13000~13999 空闲，12600 段无占用。
-- 全部 menu_type='F'、parent_id=1（纯权限点，不新增侧边栏，路由由前端 customRoutes 声明）。
-- icon='#'（F 节点无图标；若将来加目录/菜单节点，用 mdi:*，禁 emoji）。
-- 幂等：WHERE NOT EXISTS by perms；超管 role_id=1 绑定。
-- 事务由 Flyway 管理，脚本内不写 BEGIN/COMMIT。
-- ----------------------------------------------------------------------------
-- INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
--                       menu_type, visible, status, perms, icon, create_by, create_time,
--                       remark, sort, del_flag, is_show)
-- SELECT 12600, '资产-分类-列表', 1, '', NULL, '1', '0', 'F', '0', '0',
--        'asset:category:list', '#', 1, NOW(), '资产分类树/属性模板查看', 1000, '0', 1
-- WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'asset:category:list');
-- ...（其余 22 码同构，menu_id 12601~12622，sort 1001~1022）...
--
-- 23 个权限码（与 M1-openapi.yaml securitySchemes 一致）：
--   asset:category:list / add / edit / remove
--   asset:codeRule:list / edit
--   asset:location:list / add / edit / remove
--   asset:supplier:list / add / edit
--   asset:brand:list / add
--   asset:model:list / add
--   asset:info:list / edit / export
--   asset:group:list / add / edit
--
-- 超管绑定（放在所有 INSERT 之后）：
-- INSERT INTO sys_role_menu (role_id, menu_id)
-- SELECT 1, menu_id FROM sys_menu WHERE perms LIKE 'asset:%'
--   AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id=1 AND rm.menu_id=sys_menu.menu_id);
-- ----------------------------------------------------------------------------
