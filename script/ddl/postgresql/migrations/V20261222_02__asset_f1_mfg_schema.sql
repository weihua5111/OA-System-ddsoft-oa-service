-- ============================================================================
-- 设备资产管理系统 F1 · 制造赛道业务表（V20261222_02）
-- 为什么沿用 M1/M2/F0 列约定：雪花 ID / 显式 del_flag / 显式 revision / tenant_id /
-- 四审计列 / 无外键 / 部分索引带 WHERE del_flag='0' / 金额 numeric / 枚举 varchar。
-- Flyway 自管事务，脚本内不写 BEGIN/COMMIT；DDL 全部 IF NOT EXISTS 保证幂等。
-- ============================================================================

-- OEE 记录；四项效率值由引擎计算落库，保留 4 位
CREATE TABLE IF NOT EXISTS fe_asset_oee_record (
  id bigint NOT NULL,
  asset_id bigint,
  stat_date date,
  plan_minutes int,
  run_minutes int,
  ideal_cycle_sec numeric(18,4),
  output_qty int,
  defect_qty int,
  availability numeric(18,4),
  performance numeric(18,4),
  quality numeric(18,4),
  oee numeric(18,4),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_oee_record IS 'OEE 记录；四项效率值由引擎计算落库，保留 4 位';
COMMENT ON COLUMN fe_asset_oee_record.asset_id IS '资产ID';
COMMENT ON COLUMN fe_asset_oee_record.stat_date IS '统计日期';
COMMENT ON COLUMN fe_asset_oee_record.plan_minutes IS '计划分钟';
COMMENT ON COLUMN fe_asset_oee_record.run_minutes IS '运行分钟';
COMMENT ON COLUMN fe_asset_oee_record.ideal_cycle_sec IS '理想节拍秒';
COMMENT ON COLUMN fe_asset_oee_record.output_qty IS '产出数量';
COMMENT ON COLUMN fe_asset_oee_record.defect_qty IS '不良数量';
COMMENT ON COLUMN fe_asset_oee_record.availability IS '时间利用率';
COMMENT ON COLUMN fe_asset_oee_record.performance IS '性能效率';
COMMENT ON COLUMN fe_asset_oee_record.quality IS '质量合格率';
COMMENT ON COLUMN fe_asset_oee_record.oee IS 'OEE 综合效率';
CREATE UNIQUE INDEX IF NOT EXISTS uk_mfg_oee_1 ON fe_asset_oee_record (tenant_id, asset_id, stat_date) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_mfg_oee_1 ON fe_asset_oee_record (tenant_id, stat_date) WHERE del_flag = '0';

-- 工单工时指标；可靠性汇总的原始数据，Append-only 语义
CREATE TABLE IF NOT EXISTS fe_asset_wo_metric (
  id bigint NOT NULL,
  wo_id varchar(64),
  asset_id bigint,
  response_min int,
  repair_min int,
  downtime_min int,
  hang_min int,
  parts_changed int,
  start_time timestamp,
  finish_time timestamp,
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_wo_metric IS '工单工时指标；可靠性汇总的原始数据，Append-only 语义';
COMMENT ON COLUMN fe_asset_wo_metric.wo_id IS '工单ID';
COMMENT ON COLUMN fe_asset_wo_metric.asset_id IS '资产ID';
COMMENT ON COLUMN fe_asset_wo_metric.response_min IS '响应分钟';
COMMENT ON COLUMN fe_asset_wo_metric.repair_min IS '维修分钟';
COMMENT ON COLUMN fe_asset_wo_metric.downtime_min IS '停机分钟';
COMMENT ON COLUMN fe_asset_wo_metric.hang_min IS '挂起分钟';
COMMENT ON COLUMN fe_asset_wo_metric.parts_changed IS '更换备件数';
COMMENT ON COLUMN fe_asset_wo_metric.start_time IS '开始时间';
COMMENT ON COLUMN fe_asset_wo_metric.finish_time IS '完成时间';
CREATE INDEX IF NOT EXISTS idx_mfg_wo_metric_1 ON fe_asset_wo_metric (tenant_id, asset_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_mfg_wo_metric_2 ON fe_asset_wo_metric (tenant_id, start_time) WHERE del_flag = '0';

-- 点检定修计划；关联 F0-4 点检项 ID 集合，执行生成定修工单
CREATE TABLE IF NOT EXISTS fe_asset_pm_plan (
  id bigint NOT NULL,
  plan_no varchar(64) NOT NULL,
  asset_id bigint,
  plan_name varchar(128),
  cycle_days int,
  next_due_date date,
  inspect_item_ids text,
  status varchar(16) DEFAULT 'ACTIVE',
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_pm_plan IS '点检定修计划；关联 F0-4 点检项 ID 集合，执行生成定修工单';
COMMENT ON COLUMN fe_asset_pm_plan.plan_no IS '计划编号';
COMMENT ON COLUMN fe_asset_pm_plan.asset_id IS '资产ID';
COMMENT ON COLUMN fe_asset_pm_plan.plan_name IS '计划名称';
COMMENT ON COLUMN fe_asset_pm_plan.cycle_days IS '周期天数';
COMMENT ON COLUMN fe_asset_pm_plan.next_due_date IS '下次到期日';
COMMENT ON COLUMN fe_asset_pm_plan.inspect_item_ids IS '点检项ID集合JSON';
COMMENT ON COLUMN fe_asset_pm_plan.status IS '状态 ACTIVE/INACTIVE';
CREATE UNIQUE INDEX IF NOT EXISTS uk_mfg_pm_1 ON fe_asset_pm_plan (tenant_id, plan_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_mfg_pm_1 ON fe_asset_pm_plan (tenant_id, status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_mfg_pm_2 ON fe_asset_pm_plan (tenant_id, next_due_date) WHERE del_flag = '0';

-- 预算；占用金额单独累计，追加明细时校验不超总额
CREATE TABLE IF NOT EXISTS fe_asset_budget (
  id bigint NOT NULL,
  budget_code varchar(64) NOT NULL,
  budget_name varchar(128),
  fiscal_year int,
  total_amount numeric(18,2) DEFAULT 0,
  used_amount numeric(18,2) DEFAULT 0,
  status varchar(16) DEFAULT 'ACTIVE',
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_budget IS '预算；占用金额单独累计，追加明细时校验不超总额';
COMMENT ON COLUMN fe_asset_budget.budget_code IS '预算编码';
COMMENT ON COLUMN fe_asset_budget.budget_name IS '预算名称';
COMMENT ON COLUMN fe_asset_budget.fiscal_year IS '财年';
COMMENT ON COLUMN fe_asset_budget.total_amount IS '预算总额';
COMMENT ON COLUMN fe_asset_budget.used_amount IS '已占用金额';
COMMENT ON COLUMN fe_asset_budget.status IS '状态 ACTIVE/CLOSED';
CREATE UNIQUE INDEX IF NOT EXISTS uk_mfg_budget_1 ON fe_asset_budget (tenant_id, budget_code) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_mfg_budget_1 ON fe_asset_budget (tenant_id, fiscal_year) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_mfg_budget_2 ON fe_asset_budget (tenant_id, status) WHERE del_flag = '0';

-- 预算明细；append-only 语义，删除走逻辑删并回退占用
CREATE TABLE IF NOT EXISTS fe_asset_budget_item (
  id bigint NOT NULL,
  budget_id bigint,
  biz_type varchar(32),
  biz_id varchar(64),
  biz_name varchar(128),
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
COMMENT ON TABLE fe_asset_budget_item IS '预算明细；append-only 语义，删除走逻辑删并回退占用';
COMMENT ON COLUMN fe_asset_budget_item.budget_id IS '预算ID';
COMMENT ON COLUMN fe_asset_budget_item.biz_type IS '业务类型 PROJECT/MATERIAL/CONTRACT';
COMMENT ON COLUMN fe_asset_budget_item.biz_id IS '业务单据ID';
COMMENT ON COLUMN fe_asset_budget_item.biz_name IS '业务名称';
COMMENT ON COLUMN fe_asset_budget_item.amount IS '占用金额';
COMMENT ON COLUMN fe_asset_budget_item.remark IS '备注';
CREATE INDEX IF NOT EXISTS idx_mfg_budget_item_1 ON fe_asset_budget_item (tenant_id, budget_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_mfg_budget_item_2 ON fe_asset_budget_item (tenant_id, biz_type) WHERE del_flag = '0';
