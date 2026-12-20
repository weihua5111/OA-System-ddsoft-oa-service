-- ============================================================================
-- 设备资产管理系统 M2 · 真实落库建表迁移（V20261220_01）
-- M2 规格契约 §2.1~2.9：9 张业务表，不修改 M1 的 15 张表与 fe_rsv_asset。
-- 为什么沿用 M1 的列约定：雪花 ID / 显式 del_flag / 显式 revision / tenant_id /
-- 四审计列 / 无外键 / 部分索引带 WHERE del_flag='0' / 金额 numeric / 枚举 varchar。
-- Flyway 自管事务，脚本内不写 BEGIN/COMMIT；DDL 全部 IF NOT EXISTS 保证幂等。
-- ============================================================================

-- ============================================================================
-- 1. fe_asset_bill 单据主表
-- ============================================================================
CREATE TABLE IF NOT EXISTS fe_asset_bill (
  id bigint NOT NULL,
  bill_no varchar(64) NOT NULL,
  bill_type varchar(32) NOT NULL,
  title varchar(128) NOT NULL,
  applicant_id bigint,
  applicant_name varchar(64),
  dept_id bigint,
  dept_name varchar(128),
  reason varchar(500),
  apply_time timestamp,
  expected_date date,
  approve_status varchar(16) DEFAULT 'DRAFT',
  approve_time timestamp,
  approver_id bigint,
  effect_status varchar(16) DEFAULT 'NONE',
  effect_time timestamp,
  flow_instance_id varchar(64),
  amount numeric(18,2),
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
COMMENT ON TABLE fe_asset_bill IS '资产单据主表；审批状态与生效状态是两个独立维度，状态机在应用层校验';
COMMENT ON COLUMN fe_asset_bill.bill_no IS '单据编号，租户内唯一';
COMMENT ON COLUMN fe_asset_bill.bill_type IS '单据类型（TRANSFER/REPAIR/SCRAP/CHECK 等）';
COMMENT ON COLUMN fe_asset_bill.title IS '单据标题';
COMMENT ON COLUMN fe_asset_bill.approve_status IS '审批状态：DRAFT/APPROVING/APPROVED/EFFECTIVE/REVERSED/CANCELLED';
COMMENT ON COLUMN fe_asset_bill.effect_status IS '生效状态：NONE/EFFECTED/REVERSED，与审批状态分开记录';
COMMENT ON COLUMN fe_asset_bill.amount IS '金额合计 numeric(18,2)，禁止 float/double';
COMMENT ON COLUMN fe_asset_bill.tenant_id IS '租户ID，所有查询必带';
COMMENT ON COLUMN fe_asset_bill.del_flag IS '逻辑删除：0存在 1删除';
COMMENT ON COLUMN fe_asset_bill.revision IS '乐观锁版本，更新必带';
CREATE UNIQUE INDEX IF NOT EXISTS uk_asset_bill_no ON fe_asset_bill (tenant_id, bill_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_bill_type_time ON fe_asset_bill (tenant_id, bill_type, apply_time DESC) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_bill_approve ON fe_asset_bill (tenant_id, approve_status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_bill_dept ON fe_asset_bill (tenant_id, dept_id) WHERE del_flag = '0';

-- ============================================================================
-- 2. fe_asset_bill_item 单据明细表
-- ============================================================================
CREATE TABLE IF NOT EXISTS fe_asset_bill_item (
  id bigint NOT NULL,
  bill_id bigint NOT NULL,
  bill_no varchar(64),
  asset_id bigint,
  asset_no varchar(64),
  asset_name varchar(128),
  quantity int DEFAULT 1,
  unit varchar(32),
  unit_price numeric(18,2),
  before_value varchar(128),
  after_value varchar(128),
  item_status varchar(16) DEFAULT 'PENDING',
  fail_reason varchar(255),
  sort_order int DEFAULT 0,
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_bill_item IS '资产单据明细；生效/冲销时逐行回写资产并写事件流水';
COMMENT ON COLUMN fe_asset_bill_item.bill_id IS '所属单据ID，无外键由应用层保证';
COMMENT ON COLUMN fe_asset_bill_item.before_value IS '变动前值摘要（状态/位置等）';
COMMENT ON COLUMN fe_asset_bill_item.after_value IS '变动后值摘要；生效时作为资产新状态';
COMMENT ON COLUMN fe_asset_bill_item.item_status IS '明细状态：PENDING/DONE/REVERSED/FAILED';
COMMENT ON COLUMN fe_asset_bill_item.unit_price IS '单价 numeric(18,2)';
CREATE INDEX IF NOT EXISTS idx_asset_bill_item_bill ON fe_asset_bill_item (tenant_id, bill_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_bill_item_asset ON fe_asset_bill_item (tenant_id, asset_id) WHERE del_flag = '0';

-- ============================================================================
-- 3. fe_asset_maint_plan 维保计划表
-- ============================================================================
CREATE TABLE IF NOT EXISTS fe_asset_maint_plan (
  id bigint NOT NULL,
  plan_no varchar(64) NOT NULL,
  name varchar(128) NOT NULL,
  trigger_type varchar(16) NOT NULL,
  interval_value int,
  interval_unit varchar(16),
  basis varchar(32),
  scope_text varchar(500),
  asset_ids text,
  lead_days int DEFAULT 0,
  assignee_id bigint,
  assignee_name varchar(64),
  sop_code varchar(64),
  sop_version varchar(16),
  next_due date,
  last_done date,
  status varchar(16) DEFAULT 'ACTIVE',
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
COMMENT ON TABLE fe_asset_maint_plan IS '维保计划；触发类型与基准依据分开存，避免把法规塞进数字字段';
COMMENT ON COLUMN fe_asset_maint_plan.trigger_type IS '触发类型：CALENDAR/METER/CONDITION/COMBO';
COMMENT ON COLUMN fe_asset_maint_plan.interval_value IS '间隔数值（30 天 / 2000 小时），与 basis 分开';
COMMENT ON COLUMN fe_asset_maint_plan.interval_unit IS '间隔单位：DAY/MONTH/HOUR 等';
COMMENT ON COLUMN fe_asset_maint_plan.basis IS '依据：MANUAL/REGULATION/ANALYSIS/HISTORY';
COMMENT ON COLUMN fe_asset_maint_plan.asset_ids IS '资产范围 ID 的 JSON 数组 text';
COMMENT ON COLUMN fe_asset_maint_plan.status IS '状态：ACTIVE/INACTIVE';
CREATE UNIQUE INDEX IF NOT EXISTS uk_asset_maint_plan_no ON fe_asset_maint_plan (tenant_id, plan_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_maint_plan_due ON fe_asset_maint_plan (tenant_id, status, next_due) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_maint_plan_trigger ON fe_asset_maint_plan (tenant_id, trigger_type) WHERE del_flag = '0';

-- ============================================================================
-- 4. fe_asset_stock_in 采购入库单主表
-- ============================================================================
CREATE TABLE IF NOT EXISTS fe_asset_stock_in (
  id bigint NOT NULL,
  stock_in_no varchar(64) NOT NULL,
  supplier_id bigint,
  supplier_name varchar(128),
  purchase_order_no varchar(64),
  warehouse varchar(64),
  location varchar(128),
  total_qty int,
  total_amount numeric(18,2),
  status varchar(16) DEFAULT 'DRAFT',
  post_time timestamp,
  operator_id bigint,
  operator_name varchar(64),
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
COMMENT ON TABLE fe_asset_stock_in IS '采购入库单；过账是库存增加的唯一入口，重复过账在应用层拒绝';
COMMENT ON COLUMN fe_asset_stock_in.status IS '状态：DRAFT/POSTED';
COMMENT ON COLUMN fe_asset_stock_in.total_amount IS '金额合计 numeric(18,2)';
CREATE UNIQUE INDEX IF NOT EXISTS uk_asset_stock_in_no ON fe_asset_stock_in (tenant_id, stock_in_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_stock_in_post ON fe_asset_stock_in (tenant_id, status, post_time DESC) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_stock_in_supplier ON fe_asset_stock_in (tenant_id, supplier_id) WHERE del_flag = '0';

-- ============================================================================
-- 5. fe_asset_stock_in_item 采购入库明细表
-- ============================================================================
CREATE TABLE IF NOT EXISTS fe_asset_stock_in_item (
  id bigint NOT NULL,
  stock_in_id bigint NOT NULL,
  stock_in_no varchar(64),
  part_code varchar(64),
  part_name varchar(128),
  spec varchar(128),
  unit varchar(32),
  quantity int NOT NULL,
  unit_price numeric(18,2),
  amount numeric(18,2),
  batch_no varchar(64),
  location varchar(128),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_stock_in_item IS '采购入库明细；过账时按行增加备件库存并写流水';
COMMENT ON COLUMN fe_asset_stock_in_item.quantity IS '入库数量，必须为正数';
COMMENT ON COLUMN fe_asset_stock_in_item.amount IS '行金额 numeric(18,2)，数量乘单价';
CREATE INDEX IF NOT EXISTS idx_asset_stock_in_item_main ON fe_asset_stock_in_item (tenant_id, stock_in_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_stock_in_item_part ON fe_asset_stock_in_item (tenant_id, part_code) WHERE del_flag = '0';

-- ============================================================================
-- 6. fe_asset_spare_part 备件主数据表
-- ============================================================================
CREATE TABLE IF NOT EXISTS fe_asset_spare_part (
  id bigint NOT NULL,
  part_code varchar(64) NOT NULL,
  part_name varchar(128) NOT NULL,
  spec varchar(128),
  unit varchar(32),
  category varchar(32),
  abc varchar(8),
  is_critical char(1) DEFAULT '0',
  price numeric(18,2),
  lead_time_days int,
  on_hand int DEFAULT 0,
  reserved int DEFAULT 0,
  safety_stock int,
  reorder_point int,
  location varchar(128),
  last_txn_date date,
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_spare_part IS '备件主数据；库存只能在入库过账时增加，禁止直接改 on_hand';
COMMENT ON COLUMN fe_asset_spare_part.on_hand IS '现有库存，仅由库存流水驱动';
COMMENT ON COLUMN fe_asset_spare_part.reserved IS '已预留数量';
COMMENT ON COLUMN fe_asset_spare_part.abc IS 'ABC 分类 A/B/C';
CREATE UNIQUE INDEX IF NOT EXISTS uk_asset_spare_part_code ON fe_asset_spare_part (tenant_id, part_code) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_spare_part_category ON fe_asset_spare_part (tenant_id, category) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_spare_part_abc ON fe_asset_spare_part (tenant_id, abc) WHERE del_flag = '0';

-- ============================================================================
-- 7. fe_asset_spare_txn 库存流水表（Append-only）
-- ============================================================================
CREATE TABLE IF NOT EXISTS fe_asset_spare_txn (
  id bigint NOT NULL,
  part_code varchar(64),
  part_name varchar(128),
  txn_type varchar(32),
  quantity int NOT NULL,
  location varchar(128),
  batch_no varchar(64),
  ref_no varchar(64),
  operator_id bigint,
  operator_name varchar(64),
  txn_time timestamp,
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_spare_txn IS '库存流水 Append-only：无 revision 列，应用层不提供 UPDATE/DELETE';
COMMENT ON COLUMN fe_asset_spare_txn.txn_type IS 'PURCHASE_IN/WO_ISSUE/RETURN/TRANSFER/ADJUST/SCRAP_OUT';
COMMENT ON COLUMN fe_asset_spare_txn.quantity IS '正入负出；采购入库过账必须为正数';
COMMENT ON COLUMN fe_asset_spare_txn.ref_no IS '关联单号（入库单号等）';
CREATE INDEX IF NOT EXISTS idx_asset_spare_txn_part ON fe_asset_spare_txn (tenant_id, part_code, txn_time DESC) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_spare_txn_type ON fe_asset_spare_txn (tenant_id, txn_type) WHERE del_flag = '0';

-- ============================================================================
-- 8. fe_asset_bom 资产组件清单主表（版本化）
-- ============================================================================
CREATE TABLE IF NOT EXISTS fe_asset_bom (
  id bigint NOT NULL,
  asset_id bigint NOT NULL,
  asset_no varchar(64),
  revision_no int NOT NULL DEFAULT 1,
  status varchar(16) DEFAULT 'DRAFT',
  change_reason varchar(255),
  effective_date date,
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_bom IS '资产组件清单版本；同一资产仅一个 PUBLISHED，发布时旧版本自动 OBSOLETE';
COMMENT ON COLUMN fe_asset_bom.revision_no IS '业务版本号，同资产内递增；与乐观锁 revision 无关';
COMMENT ON COLUMN fe_asset_bom.status IS '状态：DRAFT/PUBLISHED/OBSOLETE';
CREATE UNIQUE INDEX IF NOT EXISTS uk_asset_bom_revision ON fe_asset_bom (tenant_id, asset_id, revision_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_bom_asset ON fe_asset_bom (tenant_id, asset_id, status) WHERE del_flag = '0';

-- ============================================================================
-- 9. fe_asset_bom_item BOM 明细表
-- ============================================================================
CREATE TABLE IF NOT EXISTS fe_asset_bom_item (
  id bigint NOT NULL,
  bom_id bigint NOT NULL,
  asset_id bigint NOT NULL,
  level int DEFAULT 0,
  part_no varchar(64),
  part_name varchar(128),
  qty_per_parent int DEFAULT 1,
  unit varchar(32),
  make_buy varchar(16),
  is_critical char(1) DEFAULT '0',
  criticality varchar(8),
  supplier varchar(128),
  lead_time_days int,
  substitute varchar(128),
  remark varchar(255),
  sort_order int DEFAULT 0,
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_bom_item IS 'BOM 明细；层级与用量按父件解释，关键件标记不影响库存流水';
COMMENT ON COLUMN fe_asset_bom_item.bom_id IS '所属 BOM 版本ID';
COMMENT ON COLUMN fe_asset_bom_item.level IS '层级，从 0 起';
COMMENT ON COLUMN fe_asset_bom_item.make_buy IS '自制/外购：MAKE/BUY';
CREATE INDEX IF NOT EXISTS idx_asset_bom_item_bom ON fe_asset_bom_item (tenant_id, bom_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_asset_bom_item_asset ON fe_asset_bom_item (tenant_id, asset_id) WHERE del_flag = '0';
