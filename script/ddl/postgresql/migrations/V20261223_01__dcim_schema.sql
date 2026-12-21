-- ============================================================================
-- DCIM 设备管理系统业务表（V20261223_01）
-- 为什么沿用 M1/M2/F0/F1 列约定：雪花 ID / 显式 del_flag / 显式 revision / tenant_id /
-- 四审计列 / 无外键 / 部分索引带 WHERE del_flag='0' / 金额 numeric / 枚举 varchar。
-- Append-only 留痕表不设 revision，结构上不给改写留字段；Flyway 自管事务，不写 BEGIN/COMMIT；
-- DDL 全部 IF NOT EXISTS 保证幂等。
-- ============================================================================

-- DCIM 设备品类字典；预置品类供各页统一取用，避免前端硬编码分类；不重建既有资产分类树
CREATE TABLE IF NOT EXISTS fe_dcim_category (
  id bigint NOT NULL,
  category_code varchar(256),
  category_name varchar(256),
  u_default int,
  power_default_kw numeric(18,4),
  remark varchar(256),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_dcim_category IS 'DCIM 设备品类字典；预置品类供各页统一取用，避免前端硬编码分类；不重建既有资产分类树';
CREATE UNIQUE INDEX IF NOT EXISTS uk_dcim_category ON fe_dcim_category (tenant_id, category_code) WHERE del_flag = '0';

-- DCIM 四级空间节点；机房/楼层/区域/机柜四级空间挂接，机柜挂末级，U 位仍归机柜
CREATE TABLE IF NOT EXISTS fe_dcim_space_node (
  id bigint NOT NULL,
  node_name varchar(256),
  node_type varchar(256),
  parent_id bigint,
  rack_id bigint,
  remark varchar(256),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_dcim_space_node IS 'DCIM 四级空间节点；机房/楼层/区域/机柜四级空间挂接，机柜挂末级，U 位仍归机柜';
CREATE INDEX IF NOT EXISTS idx_dcim_space_node_status ON fe_dcim_space_node (tenant_id, node_type) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_dcim_space_node_ref ON fe_dcim_space_node (tenant_id, parent_id) WHERE del_flag = '0';

-- DCIM 设备扩展；只存 IDC 专有属性并按 asset_id 关联既有资产卡片，避免重复建台账
CREATE TABLE IF NOT EXISTS fe_dcim_device_ext (
  id bigint NOT NULL,
  asset_id bigint,
  code varchar(256),
  name varchar(256),
  category varchar(256),
  category_code varchar(256),
  brand varchar(256),
  model varchar(256),
  status varchar(32) DEFAULT '待上架',
  owner varchar(256),
  location varchar(256),
  rack_id bigint,
  u_start int,
  u_count int,
  power_kw numeric(18,4),
  weight_kg numeric(18,4),
  warranty_end date,
  contract_no varchar(256),
  supplier varchar(256),
  purchase_date date,
  label_no varchar(256),
  criticality varchar(256),
  maint_contract_id bigint,
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_dcim_device_ext IS 'DCIM 设备扩展；只存 IDC 专有属性并按 asset_id 关联既有资产卡片，避免重复建台账';
CREATE UNIQUE INDEX IF NOT EXISTS uk_dcim_device_ext ON fe_dcim_device_ext (tenant_id, code) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_dcim_device_ext_status ON fe_dcim_device_ext (tenant_id, status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_dcim_device_ext_ref ON fe_dcim_device_ext (tenant_id, asset_id) WHERE del_flag = '0';

-- DCIM 生命周期状态留痕；Append-only 流水不设 revision：状态每次变更只追加，禁止改写历史
CREATE TABLE IF NOT EXISTS fe_dcim_lifecycle_event (
  id bigint NOT NULL,
  device_id bigint,
  from_status varchar(256),
  to_status varchar(256),
  operator varchar(256),
  reason varchar(256),
  event_time timestamp,
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_dcim_lifecycle_event IS 'DCIM 生命周期状态留痕；Append-only 流水不设 revision：状态每次变更只追加，禁止改写历史';
CREATE INDEX IF NOT EXISTS idx_dcim_lifecycle_event_status ON fe_dcim_lifecycle_event (tenant_id, to_status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_dcim_lifecycle_event_ref ON fe_dcim_lifecycle_event (tenant_id, device_id) WHERE del_flag = '0';

-- DCIM 维保合同；维保合同复用供应商信息，设备清单以 JSON 存 ID 集合，删除设备不级联
CREATE TABLE IF NOT EXISTS fe_dcim_maint_contract (
  id bigint NOT NULL,
  contract_no varchar(256),
  supplier varchar(256),
  start_date date,
  end_date date,
  device_ids varchar(256),
  amount numeric(18,4),
  reminder_days int,
  status varchar(32) DEFAULT '执行中',
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_dcim_maint_contract IS 'DCIM 维保合同；维保合同复用供应商信息，设备清单以 JSON 存 ID 集合，删除设备不级联';
CREATE UNIQUE INDEX IF NOT EXISTS uk_dcim_maint_contract ON fe_dcim_maint_contract (tenant_id, contract_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_dcim_maint_contract_status ON fe_dcim_maint_contract (tenant_id, status) WHERE del_flag = '0';

-- DCIM 机柜承重与功耗预算；预算与实占分离，正反面 U 位视图以 JSON 存；应用层按预算校验不超额
CREATE TABLE IF NOT EXISTS fe_dcim_rack_cap (
  id bigint NOT NULL,
  rack_code varchar(256),
  u_total int,
  u_used int,
  power_budget_kw numeric(18,4),
  power_used_kw numeric(18,4),
  weight_limit_kg numeric(18,4),
  weight_used_kg numeric(18,4),
  front_view varchar(256),
  rear_view varchar(256),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_dcim_rack_cap IS 'DCIM 机柜承重与功耗预算；预算与实占分离，正反面 U 位视图以 JSON 存；应用层按预算校验不超额';
CREATE UNIQUE INDEX IF NOT EXISTS uk_dcim_rack_cap ON fe_dcim_rack_cap (tenant_id, rack_code) WHERE del_flag = '0';

-- DCIM 动环监测点；阈值与数据来源标注同表；采集器接入前固定标注，避免演示值被当成实时采集值
CREATE TABLE IF NOT EXISTS fe_dcim_monitor_point (
  id bigint NOT NULL,
  point_name varchar(256),
  type varchar(256),
  device_id bigint,
  integration_source varchar(32) DEFAULT '待接入采集器',
  threshold varchar(256),
  status varchar(32) DEFAULT '正常',
  value varchar(256),
  is_demo boolean DEFAULT true,
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_dcim_monitor_point IS 'DCIM 动环监测点；阈值与数据来源标注同表；采集器接入前固定标注，避免演示值被当成实时采集值';
CREATE INDEX IF NOT EXISTS idx_dcim_monitor_point_status ON fe_dcim_monitor_point (tenant_id, status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_dcim_monitor_point_ref ON fe_dcim_monitor_point (tenant_id, device_id) WHERE del_flag = '0';

-- DCIM 告警闭环；去重键抑制重复告警，确认/派单/关闭分步留字段，闭环状态每一步可追溯
CREATE TABLE IF NOT EXISTS fe_dcim_alert_event (
  id bigint NOT NULL,
  alert_no varchar(256),
  point_id bigint,
  level varchar(256),
  message varchar(256),
  trigger_time timestamp,
  status varchar(32) DEFAULT '触发',
  assignee varchar(256),
  dedup_key varchar(256),
  suppressed boolean DEFAULT false,
  confirm_by varchar(256),
  confirm_time timestamp,
  close_remark varchar(256),
  close_time timestamp,
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_dcim_alert_event IS 'DCIM 告警闭环；去重键抑制重复告警，确认/派单/关闭分步留字段，闭环状态每一步可追溯';
CREATE UNIQUE INDEX IF NOT EXISTS uk_dcim_alert_event ON fe_dcim_alert_event (tenant_id, alert_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_dcim_alert_event_status ON fe_dcim_alert_event (tenant_id, status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_dcim_alert_event_ref ON fe_dcim_alert_event (tenant_id, point_id) WHERE del_flag = '0';

-- DCIM 能效指标；PUE 与碳排按标注口径计算；数值由录入或待接入采集器产生，界面据来源区分
CREATE TABLE IF NOT EXISTS fe_dcim_energy_metric (
  id bigint NOT NULL,
  stat_date date,
  rack_id bigint,
  load_rate numeric(18,4),
  pue numeric(18,4),
  carbon numeric(18,4),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_dcim_energy_metric IS 'DCIM 能效指标；PUE 与碳排按标注口径计算；数值由录入或待接入采集器产生，界面据来源区分';
CREATE INDEX IF NOT EXISTS idx_dcim_energy_metric_ref ON fe_dcim_energy_metric (tenant_id, rack_id) WHERE del_flag = '0';

-- DCIM 变更单；上架/下架/割接变更单带 BPMN 流程实例 ID，审批复用既有流程引擎不重造
CREATE TABLE IF NOT EXISTS fe_dcim_change_order (
  id bigint NOT NULL,
  change_no varchar(256),
  type varchar(256),
  device_id bigint,
  plan_time timestamp,
  status varchar(32) DEFAULT '草稿',
  bpmn_instance_id varchar(256),
  approver varchar(256),
  risk_level varchar(256),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_dcim_change_order IS 'DCIM 变更单；上架/下架/割接变更单带 BPMN 流程实例 ID，审批复用既有流程引擎不重造';
CREATE UNIQUE INDEX IF NOT EXISTS uk_dcim_change_order ON fe_dcim_change_order (tenant_id, change_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_dcim_change_order_status ON fe_dcim_change_order (tenant_id, status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_dcim_change_order_ref ON fe_dcim_change_order (tenant_id, device_id) WHERE del_flag = '0';

-- DCIM 带外命令台账；台账只登记操作意图与审计，网关接入前状态标注待接入，不伪装执行成功
CREATE TABLE IF NOT EXISTS fe_dcim_out_of_band_task (
  id bigint NOT NULL,
  task_no varchar(256),
  device_id bigint,
  command varchar(256),
  status varchar(32) DEFAULT '待执行',
  operator varchar(256),
  gateway_status varchar(32) DEFAULT '待接入网关',
  exec_result varchar(256),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_dcim_out_of_band_task IS 'DCIM 带外命令台账；台账只登记操作意图与审计，网关接入前状态标注待接入，不伪装执行成功';
CREATE UNIQUE INDEX IF NOT EXISTS uk_dcim_out_of_band_task ON fe_dcim_out_of_band_task (tenant_id, task_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_dcim_out_of_band_task_status ON fe_dcim_out_of_band_task (tenant_id, status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_dcim_out_of_band_task_ref ON fe_dcim_out_of_band_task (tenant_id, device_id) WHERE del_flag = '0';

-- DCIM 值班排班；班次与备份人独立成表，供日历视图与告警派单引用
CREATE TABLE IF NOT EXISTS fe_dcim_duty_roster (
  id bigint NOT NULL,
  duty_date date,
  shift varchar(256),
  operator varchar(256),
  backup_operator varchar(256),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_dcim_duty_roster IS 'DCIM 值班排班；班次与备份人独立成表，供日历视图与告警派单引用';
CREATE INDEX IF NOT EXISTS idx_dcim_duty_roster_status ON fe_dcim_duty_roster (tenant_id, shift) WHERE del_flag = '0';

-- DCIM 数据权限范围；按机房/客户隔离的范围以 JSON 存白名单，租户隔离仍由基础框架统一保证
CREATE TABLE IF NOT EXISTS fe_dcim_data_permission (
  id bigint NOT NULL,
  role varchar(256),
  scope varchar(256),
  allowed_locations varchar(256),
  allowed_tenants varchar(256),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_dcim_data_permission IS 'DCIM 数据权限范围；按机房/客户隔离的范围以 JSON 存白名单，租户隔离仍由基础框架统一保证';
CREATE INDEX IF NOT EXISTS idx_dcim_data_permission_status ON fe_dcim_data_permission (tenant_id, scope) WHERE del_flag = '0';

-- DCIM 双人复核；高危操作复核独立留痕，复核人与操作人分离，复用统一审计通道
CREATE TABLE IF NOT EXISTS fe_dcim_dual_control (
  id bigint NOT NULL,
  operation varchar(256),
  operator varchar(256),
  reviewer varchar(256),
  status varchar(32),
  risk_level varchar(256),
  review_remark varchar(256),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_dcim_dual_control IS 'DCIM 双人复核；高危操作复核独立留痕，复核人与操作人分离，复用统一审计通道';
CREATE INDEX IF NOT EXISTS idx_dcim_dual_control_status ON fe_dcim_dual_control (tenant_id, status) WHERE del_flag = '0';

-- DCIM 访客预约；预约审批与进出状态分列，门禁未接入前状态标注待接入
CREATE TABLE IF NOT EXISTS fe_dcim_visitor_booking (
  id bigint NOT NULL,
  visitor_no varchar(256),
  name varchar(256),
  company varchar(256),
  visit_time timestamp,
  escort varchar(256),
  approval_status varchar(32),
  access_status varchar(32),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_dcim_visitor_booking IS 'DCIM 访客预约；预约审批与进出状态分列，门禁未接入前状态标注待接入';
CREATE UNIQUE INDEX IF NOT EXISTS uk_dcim_visitor_booking ON fe_dcim_visitor_booking (tenant_id, visitor_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_dcim_visitor_booking_status ON fe_dcim_visitor_booking (tenant_id, approval_status) WHERE del_flag = '0';

-- DCIM 自动发现任务；采集任务只存配置与凭据引用，执行状态标注待接入采集器，不伪造扫描结果
CREATE TABLE IF NOT EXISTS fe_dcim_discovery_task (
  id bigint NOT NULL,
  task_no varchar(256),
  protocol varchar(256),
  target_range varchar(256),
  interval int,
  status varchar(32) DEFAULT '启用',
  last_scan timestamp,
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_dcim_discovery_task IS 'DCIM 自动发现任务；采集任务只存配置与凭据引用，执行状态标注待接入采集器，不伪造扫描结果';
CREATE UNIQUE INDEX IF NOT EXISTS uk_dcim_discovery_task ON fe_dcim_discovery_task (tenant_id, task_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_dcim_discovery_task_status ON fe_dcim_discovery_task (tenant_id, status) WHERE del_flag = '0';

-- DCIM 发现差异确认；发现结果与台账比对存差异，人工确认后才落库，避免自动写入污染资产数据
CREATE TABLE IF NOT EXISTS fe_dcim_discovery_diff (
  id bigint NOT NULL,
  task_id bigint,
  device_id bigint,
  diff_type varchar(256),
  detail varchar(256),
  confirmed boolean DEFAULT false,
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_dcim_discovery_diff IS 'DCIM 发现差异确认；发现结果与台账比对存差异，人工确认后才落库，避免自动写入污染资产数据';
CREATE INDEX IF NOT EXISTS idx_dcim_discovery_diff_status ON fe_dcim_discovery_diff (tenant_id, diff_type) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_dcim_discovery_diff_ref ON fe_dcim_discovery_diff (tenant_id, task_id) WHERE del_flag = '0';

-- DCIM 报表与大屏；报表只存汇总快照口径，明细复用各模块数据，不重复采集
CREATE TABLE IF NOT EXISTS fe_dcim_report (
  id bigint NOT NULL,
  report_type varchar(256),
  name varchar(256),
  generated_at timestamp,
  summary varchar(256),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_dcim_report IS 'DCIM 报表与大屏；报表只存汇总快照口径，明细复用各模块数据，不重复采集';
CREATE INDEX IF NOT EXISTS idx_dcim_report_status ON fe_dcim_report (tenant_id, report_type) WHERE del_flag = '0';

