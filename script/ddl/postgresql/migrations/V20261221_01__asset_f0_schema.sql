-- ============================================================================
-- 设备资产管理系统 F0 · 新增业务表（V20261221_01）
-- 为什么沿用 M1/M2 的列约定：雪花 ID / 显式 del_flag / 显式 revision / tenant_id /
-- 四审计列 / 无外键 / 部分索引带 WHERE del_flag='0' / 金额 numeric / 枚举 varchar。
-- Append-only 日志表不带 revision 列。Flyway 自管事务，脚本内不写 BEGIN/COMMIT；
-- DDL 全部 IF NOT EXISTS 保证幂等。
-- ============================================================================

-- 开放 API 凭据；密钥只存哈希，明文仅创建时返回一次
CREATE TABLE IF NOT EXISTS fe_asset_api_key (
  id bigint NOT NULL,
  access_key varchar(64) NOT NULL,
  secret_hash varchar(128),
  key_name varchar(128),
  status varchar(16) DEFAULT 'ACTIVE',
  scopes text,
  last_used_at timestamp,
  expire_at timestamp,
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
COMMENT ON TABLE fe_asset_api_key IS '开放 API 凭据；密钥只存哈希，明文仅创建时返回一次';
COMMENT ON COLUMN fe_asset_api_key.access_key IS '访问键（公开标识）';
COMMENT ON COLUMN fe_asset_api_key.secret_hash IS '密钥哈希（ sha256），不存明文';
COMMENT ON COLUMN fe_asset_api_key.key_name IS '凭据名称';
COMMENT ON COLUMN fe_asset_api_key.status IS '状态 ACTIVE/DISABLED';
COMMENT ON COLUMN fe_asset_api_key.scopes IS '授权范围 JSON 数组';
COMMENT ON COLUMN fe_asset_api_key.last_used_at IS '最近调用时间';
COMMENT ON COLUMN fe_asset_api_key.expire_at IS '过期时间，空为不过期';
COMMENT ON COLUMN fe_asset_api_key.remark IS '备注';
CREATE UNIQUE INDEX IF NOT EXISTS uk_api_key_1 ON fe_asset_api_key (tenant_id, access_key) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_api_key_1 ON fe_asset_api_key (tenant_id, status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_api_key_2 ON fe_asset_api_key (tenant_id, expire_at) WHERE del_flag = '0';

-- Webhook 订阅；事件类型逗号分隔，回调失败累计便于运维排查
CREATE TABLE IF NOT EXISTS fe_asset_webhook_subscription (
  id bigint NOT NULL,
  sub_name varchar(128),
  event_types varchar(500),
  endpoint_url varchar(500),
  secret varchar(128),
  status varchar(16) DEFAULT 'ACTIVE',
  last_push_at timestamp,
  fail_count int DEFAULT 0,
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
COMMENT ON TABLE fe_asset_webhook_subscription IS 'Webhook 订阅；事件类型逗号分隔，回调失败累计便于运维排查';
COMMENT ON COLUMN fe_asset_webhook_subscription.sub_name IS '订阅名称';
COMMENT ON COLUMN fe_asset_webhook_subscription.event_types IS '订阅事件类型，逗号分隔';
COMMENT ON COLUMN fe_asset_webhook_subscription.endpoint_url IS '回调地址';
COMMENT ON COLUMN fe_asset_webhook_subscription.secret IS '回调签名密钥';
COMMENT ON COLUMN fe_asset_webhook_subscription.status IS '状态 ACTIVE/DISABLED';
COMMENT ON COLUMN fe_asset_webhook_subscription.last_push_at IS '最近推送时间';
COMMENT ON COLUMN fe_asset_webhook_subscription.fail_count IS '连续失败次数';
COMMENT ON COLUMN fe_asset_webhook_subscription.remark IS '备注';
CREATE INDEX IF NOT EXISTS idx_webhook_subscription_1 ON fe_asset_webhook_subscription (tenant_id, status) WHERE del_flag = '0';

-- 开放 API 调用日志 Append-only；无 revision，应用层不提供 UPDATE/DELETE
CREATE TABLE IF NOT EXISTS fe_asset_api_call_log (
  id bigint NOT NULL,
  access_key varchar(64),
  api_path varchar(255),
  http_method varchar(16),
  request_ip varchar(64),
  request_params text,
  response_code int,
  cost_ms bigint,
  success_flag char(1) DEFAULT '1',
  error_msg varchar(500),
  call_time timestamp,
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_api_call_log IS '开放 API 调用日志 Append-only；无 revision，应用层不提供 UPDATE/DELETE';
COMMENT ON COLUMN fe_asset_api_call_log.access_key IS '调用方访问键';
COMMENT ON COLUMN fe_asset_api_call_log.api_path IS '请求路径';
COMMENT ON COLUMN fe_asset_api_call_log.http_method IS 'HTTP 方法';
COMMENT ON COLUMN fe_asset_api_call_log.request_ip IS '来源 IP';
COMMENT ON COLUMN fe_asset_api_call_log.request_params IS '请求参数摘要（脱敏后）';
COMMENT ON COLUMN fe_asset_api_call_log.response_code IS '响应状态码';
COMMENT ON COLUMN fe_asset_api_call_log.cost_ms IS '耗时毫秒';
COMMENT ON COLUMN fe_asset_api_call_log.success_flag IS '是否成功 1/0';
COMMENT ON COLUMN fe_asset_api_call_log.error_msg IS '错误信息';
COMMENT ON COLUMN fe_asset_api_call_log.call_time IS '调用时间';
CREATE INDEX IF NOT EXISTS idx_api_call_log_1 ON fe_asset_api_call_log (tenant_id, access_key) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_api_call_log_2 ON fe_asset_api_call_log (tenant_id, call_time) WHERE del_flag = '0';

-- 外部系统集成配置；认证信息以 JSON 存放，查询脱敏
CREATE TABLE IF NOT EXISTS fe_asset_integration_config (
  id bigint NOT NULL,
  config_code varchar(64) NOT NULL,
  config_name varchar(128),
  integration_type varchar(32),
  endpoint_url varchar(500),
  auth_config text,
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
COMMENT ON TABLE fe_asset_integration_config IS '外部系统集成配置；认证信息以 JSON 存放，查询脱敏';
COMMENT ON COLUMN fe_asset_integration_config.config_code IS '配置编码';
COMMENT ON COLUMN fe_asset_integration_config.config_name IS '配置名称';
COMMENT ON COLUMN fe_asset_integration_config.integration_type IS '集成类型 KINGDEE/YONYOU/OA/CUSTOM';
COMMENT ON COLUMN fe_asset_integration_config.endpoint_url IS '对接地址';
COMMENT ON COLUMN fe_asset_integration_config.auth_config IS '认证配置 JSON（敏感字段脱敏）';
COMMENT ON COLUMN fe_asset_integration_config.status IS '状态 ACTIVE/DISABLED';
COMMENT ON COLUMN fe_asset_integration_config.remark IS '备注';
CREATE UNIQUE INDEX IF NOT EXISTS uk_integration_config_1 ON fe_asset_integration_config (tenant_id, config_code) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_integration_config_1 ON fe_asset_integration_config (tenant_id, integration_type) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_integration_config_2 ON fe_asset_integration_config (tenant_id, status) WHERE del_flag = '0';

-- 折旧会计期间；状态独立记录，结账后禁止再计提
CREATE TABLE IF NOT EXISTS fe_asset_depreciation_period (
  id bigint NOT NULL,
  period char(6) NOT NULL,
  period_start date,
  period_end date,
  status varchar(16) DEFAULT 'NOT_STARTED',
  asset_count int DEFAULT 0,
  total_amount numeric(18,2) DEFAULT 0,
  voucher_no varchar(64),
  close_time timestamp,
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
COMMENT ON TABLE fe_asset_depreciation_period IS '折旧会计期间；状态独立记录，结账后禁止再计提';
COMMENT ON COLUMN fe_asset_depreciation_period.period IS '会计期间 YYYYMM';
COMMENT ON COLUMN fe_asset_depreciation_period.period_start IS '期间起日';
COMMENT ON COLUMN fe_asset_depreciation_period.period_end IS '期间止日';
COMMENT ON COLUMN fe_asset_depreciation_period.status IS '状态 NOT_STARTED/RUNNING/CLOSED';
COMMENT ON COLUMN fe_asset_depreciation_period.asset_count IS '计提资产数';
COMMENT ON COLUMN fe_asset_depreciation_period.total_amount IS '计提金额合计';
COMMENT ON COLUMN fe_asset_depreciation_period.voucher_no IS '凭证号';
COMMENT ON COLUMN fe_asset_depreciation_period.close_time IS '结账时间';
COMMENT ON COLUMN fe_asset_depreciation_period.remark IS '备注';
CREATE UNIQUE INDEX IF NOT EXISTS uk_depreciation_period_1 ON fe_asset_depreciation_period (tenant_id, period) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_depreciation_period_1 ON fe_asset_depreciation_period (tenant_id, status) WHERE del_flag = '0';

-- 折旧计提明细；一次期间一行一资产，POSTED 后不可重复计提
CREATE TABLE IF NOT EXISTS fe_asset_depreciation (
  id bigint NOT NULL,
  period char(6) NOT NULL,
  asset_id bigint,
  asset_no varchar(64),
  asset_name varchar(128),
  method varchar(16),
  original_value numeric(18,2),
  useful_life int,
  used_months int,
  period_amount numeric(18,2),
  accumulated_before numeric(18,2),
  accumulated_after numeric(18,2),
  net_value numeric(18,2),
  tail_adjust numeric(18,2) DEFAULT 0,
  voucher_no varchar(64),
  post_status varchar(16) DEFAULT 'PREVIEW',
  calc_note varchar(255),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_depreciation IS '折旧计提明细；一次期间一行一资产，POSTED 后不可重复计提';
COMMENT ON COLUMN fe_asset_depreciation.period IS '会计期间 YYYYMM';
COMMENT ON COLUMN fe_asset_depreciation.asset_id IS '资产ID';
COMMENT ON COLUMN fe_asset_depreciation.asset_no IS '资产编号';
COMMENT ON COLUMN fe_asset_depreciation.asset_name IS '资产名称';
COMMENT ON COLUMN fe_asset_depreciation.method IS '算法 STRAIGHT_LINE/DOUBLE_DECLINING/UNITS_OF_PRODUCTION';
COMMENT ON COLUMN fe_asset_depreciation.original_value IS '原值';
COMMENT ON COLUMN fe_asset_depreciation.useful_life IS '预计使用月数';
COMMENT ON COLUMN fe_asset_depreciation.used_months IS '已计提月数';
COMMENT ON COLUMN fe_asset_depreciation.period_amount IS '本期折旧额';
COMMENT ON COLUMN fe_asset_depreciation.accumulated_before IS '期初累计折旧';
COMMENT ON COLUMN fe_asset_depreciation.accumulated_after IS '期末累计折旧';
COMMENT ON COLUMN fe_asset_depreciation.net_value IS '期末净值';
COMMENT ON COLUMN fe_asset_depreciation.tail_adjust IS '尾差调整额';
COMMENT ON COLUMN fe_asset_depreciation.voucher_no IS '凭证号';
COMMENT ON COLUMN fe_asset_depreciation.post_status IS '过账状态 PREVIEW/POSTED';
COMMENT ON COLUMN fe_asset_depreciation.calc_note IS '计算说明';
CREATE UNIQUE INDEX IF NOT EXISTS uk_depreciation_1 ON fe_asset_depreciation (tenant_id, period, asset_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_depreciation_1 ON fe_asset_depreciation (tenant_id, period) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_depreciation_2 ON fe_asset_depreciation (tenant_id, post_status) WHERE del_flag = '0';

-- 员工自助盘点任务分发；一人一任务，确认后回写任务状态
CREATE TABLE IF NOT EXISTS fe_asset_self_service_task (
  id bigint NOT NULL,
  task_no varchar(64) NOT NULL,
  task_type varchar(32),
  title varchar(128),
  asset_ids text,
  assignee_id bigint,
  assignee_name varchar(64),
  status varchar(16) DEFAULT 'PENDING',
  due_date date,
  confirm_time timestamp,
  source_bill_no varchar(64),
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
COMMENT ON TABLE fe_asset_self_service_task IS '员工自助盘点任务分发；一人一任务，确认后回写任务状态';
COMMENT ON COLUMN fe_asset_self_service_task.task_no IS '任务编号';
COMMENT ON COLUMN fe_asset_self_service_task.task_type IS '任务类型 INVENTORY_CONFIRM/CLAIM/RETURN';
COMMENT ON COLUMN fe_asset_self_service_task.title IS '任务标题';
COMMENT ON COLUMN fe_asset_self_service_task.asset_ids IS '资产ID JSON 数组';
COMMENT ON COLUMN fe_asset_self_service_task.assignee_id IS '责任人ID';
COMMENT ON COLUMN fe_asset_self_service_task.assignee_name IS '责任人姓名';
COMMENT ON COLUMN fe_asset_self_service_task.status IS '状态 PENDING/CONFIRMED/CANCELLED';
COMMENT ON COLUMN fe_asset_self_service_task.due_date IS '截止日期';
COMMENT ON COLUMN fe_asset_self_service_task.confirm_time IS '确认时间';
COMMENT ON COLUMN fe_asset_self_service_task.source_bill_no IS '来源单号';
COMMENT ON COLUMN fe_asset_self_service_task.remark IS '备注';
CREATE UNIQUE INDEX IF NOT EXISTS uk_self_service_task_1 ON fe_asset_self_service_task (tenant_id, task_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_self_service_task_1 ON fe_asset_self_service_task (tenant_id, assignee_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_self_service_task_2 ON fe_asset_self_service_task (tenant_id, status) WHERE del_flag = '0';

-- 点检计划；版本化 SOP 编码与周期分离，周期值配单位解释
CREATE TABLE IF NOT EXISTS fe_asset_inspection_plan (
  id bigint NOT NULL,
  plan_no varchar(64) NOT NULL,
  name varchar(128),
  asset_ids text,
  cycle_value int,
  cycle_unit varchar(16),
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
COMMENT ON TABLE fe_asset_inspection_plan IS '点检计划；版本化 SOP 编码与周期分离，周期值配单位解释';
COMMENT ON COLUMN fe_asset_inspection_plan.plan_no IS '计划编号';
COMMENT ON COLUMN fe_asset_inspection_plan.name IS '计划名称';
COMMENT ON COLUMN fe_asset_inspection_plan.asset_ids IS '资产范围 JSON 数组';
COMMENT ON COLUMN fe_asset_inspection_plan.cycle_value IS '周期数值';
COMMENT ON COLUMN fe_asset_inspection_plan.cycle_unit IS '周期单位 DAY/WEEK/MONTH';
COMMENT ON COLUMN fe_asset_inspection_plan.assignee_id IS '负责人ID';
COMMENT ON COLUMN fe_asset_inspection_plan.assignee_name IS '负责人姓名';
COMMENT ON COLUMN fe_asset_inspection_plan.sop_code IS 'SOP 编码';
COMMENT ON COLUMN fe_asset_inspection_plan.sop_version IS 'SOP 版本';
COMMENT ON COLUMN fe_asset_inspection_plan.next_due IS '下次到期';
COMMENT ON COLUMN fe_asset_inspection_plan.last_done IS '上次执行';
COMMENT ON COLUMN fe_asset_inspection_plan.status IS '状态 ACTIVE/INACTIVE';
COMMENT ON COLUMN fe_asset_inspection_plan.remark IS '备注';
CREATE UNIQUE INDEX IF NOT EXISTS uk_inspection_plan_1 ON fe_asset_inspection_plan (tenant_id, plan_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_inspection_plan_1 ON fe_asset_inspection_plan (tenant_id, status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_inspection_plan_2 ON fe_asset_inspection_plan (tenant_id, next_due) WHERE del_flag = '0';

-- 点检项定义；挂在计划下，上下限以字符串存避免数值口径丢失
CREATE TABLE IF NOT EXISTS fe_asset_inspection_item (
  id bigint NOT NULL,
  plan_id bigint,
  item_name varchar(128),
  standard_value varchar(255),
  lower_limit varchar(64),
  upper_limit varchar(64),
  unit varchar(32),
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
COMMENT ON TABLE fe_asset_inspection_item IS '点检项定义；挂在计划下，上下限以字符串存避免数值口径丢失';
COMMENT ON COLUMN fe_asset_inspection_item.plan_id IS '所属计划ID';
COMMENT ON COLUMN fe_asset_inspection_item.item_name IS '点检项名称';
COMMENT ON COLUMN fe_asset_inspection_item.standard_value IS '标准值/判断口径';
COMMENT ON COLUMN fe_asset_inspection_item.lower_limit IS '下限';
COMMENT ON COLUMN fe_asset_inspection_item.upper_limit IS '上限';
COMMENT ON COLUMN fe_asset_inspection_item.unit IS '单位';
COMMENT ON COLUMN fe_asset_inspection_item.sort_order IS '排序';
CREATE INDEX IF NOT EXISTS idx_inspection_item_1 ON fe_asset_inspection_item (tenant_id, plan_id) WHERE del_flag = '0';

-- 点检任务；由计划生成，异常状态驱动转工单
CREATE TABLE IF NOT EXISTS fe_asset_inspection_task (
  id bigint NOT NULL,
  task_no varchar(64) NOT NULL,
  plan_id bigint,
  plan_name varchar(128),
  asset_id bigint,
  asset_no varchar(64),
  asset_name varchar(128),
  assignee_id bigint,
  assignee_name varchar(64),
  due_date date,
  status varchar(16) DEFAULT 'PENDING',
  location varchar(128),
  work_order_no varchar(64),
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
COMMENT ON TABLE fe_asset_inspection_task IS '点检任务；由计划生成，异常状态驱动转工单';
COMMENT ON COLUMN fe_asset_inspection_task.task_no IS '任务编号';
COMMENT ON COLUMN fe_asset_inspection_task.plan_id IS '所属计划ID';
COMMENT ON COLUMN fe_asset_inspection_task.plan_name IS '计划名称';
COMMENT ON COLUMN fe_asset_inspection_task.asset_id IS '资产ID';
COMMENT ON COLUMN fe_asset_inspection_task.asset_no IS '资产编号';
COMMENT ON COLUMN fe_asset_inspection_task.asset_name IS '资产名称';
COMMENT ON COLUMN fe_asset_inspection_task.assignee_id IS '执行人ID';
COMMENT ON COLUMN fe_asset_inspection_task.assignee_name IS '执行人姓名';
COMMENT ON COLUMN fe_asset_inspection_task.due_date IS '任务到期';
COMMENT ON COLUMN fe_asset_inspection_task.status IS '状态 PENDING/DOING/DONE/ABNORMAL';
COMMENT ON COLUMN fe_asset_inspection_task.location IS '位置';
COMMENT ON COLUMN fe_asset_inspection_task.work_order_no IS '关联工单号';
COMMENT ON COLUMN fe_asset_inspection_task.remark IS '备注';
CREATE UNIQUE INDEX IF NOT EXISTS uk_inspection_task_1 ON fe_asset_inspection_task (tenant_id, task_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_inspection_task_1 ON fe_asset_inspection_task (tenant_id, plan_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_inspection_task_2 ON fe_asset_inspection_task (tenant_id, assignee_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_inspection_task_3 ON fe_asset_inspection_task (tenant_id, status) WHERE del_flag = '0';

-- 点检执行记录；定位与照片留痕，异常结果可追溯
CREATE TABLE IF NOT EXISTS fe_asset_inspection_record (
  id bigint NOT NULL,
  task_id bigint,
  task_no varchar(64),
  asset_id bigint,
  operator_id bigint,
  operator_name varchar(64),
  record_time timestamp,
  latitude varchar(32),
  longitude varchar(32),
  photo_file_ids text,
  readings text,
  result varchar(16),
  abnormal_desc varchar(500),
  work_order_no varchar(64),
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
COMMENT ON TABLE fe_asset_inspection_record IS '点检执行记录；定位与照片留痕，异常结果可追溯';
COMMENT ON COLUMN fe_asset_inspection_record.task_id IS '任务ID';
COMMENT ON COLUMN fe_asset_inspection_record.task_no IS '任务编号';
COMMENT ON COLUMN fe_asset_inspection_record.asset_id IS '资产ID';
COMMENT ON COLUMN fe_asset_inspection_record.operator_id IS '执行人ID';
COMMENT ON COLUMN fe_asset_inspection_record.operator_name IS '执行人姓名';
COMMENT ON COLUMN fe_asset_inspection_record.record_time IS '执行时间';
COMMENT ON COLUMN fe_asset_inspection_record.latitude IS '纬度';
COMMENT ON COLUMN fe_asset_inspection_record.longitude IS '经度';
COMMENT ON COLUMN fe_asset_inspection_record.photo_file_ids IS '照片文件ID JSON 数组';
COMMENT ON COLUMN fe_asset_inspection_record.readings IS '逐项读数 JSON';
COMMENT ON COLUMN fe_asset_inspection_record.result IS '结果 NORMAL/ABNORMAL';
COMMENT ON COLUMN fe_asset_inspection_record.abnormal_desc IS '异常描述';
COMMENT ON COLUMN fe_asset_inspection_record.work_order_no IS '转出工单号';
COMMENT ON COLUMN fe_asset_inspection_record.remark IS '备注';
CREATE INDEX IF NOT EXISTS idx_inspection_record_1 ON fe_asset_inspection_record (tenant_id, task_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_inspection_record_2 ON fe_asset_inspection_record (tenant_id, result) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_inspection_record_3 ON fe_asset_inspection_record (tenant_id, record_time) WHERE del_flag = '0';

-- 专项台账；type 区分计量/特种/安全附件，专属合规字段独立存放
CREATE TABLE IF NOT EXISTS fe_asset_compliance_device (
  id bigint NOT NULL,
  device_no varchar(64) NOT NULL,
  asset_id bigint,
  asset_no varchar(64),
  device_name varchar(128),
  device_type varchar(16),
  spec varchar(128),
  cycle_month int,
  last_verify_date date,
  next_verify_date date,
  cert_no varchar(64),
  verify_org varchar(128),
  custodian_id bigint,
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
COMMENT ON TABLE fe_asset_compliance_device IS '专项台账；type 区分计量/特种/安全附件，专属合规字段独立存放';
COMMENT ON COLUMN fe_asset_compliance_device.device_no IS '台账编号';
COMMENT ON COLUMN fe_asset_compliance_device.asset_id IS '关联资产ID';
COMMENT ON COLUMN fe_asset_compliance_device.asset_no IS '关联资产编号';
COMMENT ON COLUMN fe_asset_compliance_device.device_name IS '设备名称';
COMMENT ON COLUMN fe_asset_compliance_device.device_type IS '类型 METER/SPECIAL/SAFETY';
COMMENT ON COLUMN fe_asset_compliance_device.spec IS '规格型号';
COMMENT ON COLUMN fe_asset_compliance_device.cycle_month IS '检定周期（月）';
COMMENT ON COLUMN fe_asset_compliance_device.last_verify_date IS '上次检定日期';
COMMENT ON COLUMN fe_asset_compliance_device.next_verify_date IS '下次到期日期';
COMMENT ON COLUMN fe_asset_compliance_device.cert_no IS '证书编号';
COMMENT ON COLUMN fe_asset_compliance_device.verify_org IS '检定机构';
COMMENT ON COLUMN fe_asset_compliance_device.custodian_id IS '保管人ID';
COMMENT ON COLUMN fe_asset_compliance_device.status IS '状态 ACTIVE/DISABLED';
COMMENT ON COLUMN fe_asset_compliance_device.remark IS '备注';
CREATE UNIQUE INDEX IF NOT EXISTS uk_compliance_device_1 ON fe_asset_compliance_device (tenant_id, device_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_compliance_device_1 ON fe_asset_compliance_device (tenant_id, device_type) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_compliance_device_2 ON fe_asset_compliance_device (tenant_id, next_verify_date) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_compliance_device_3 ON fe_asset_compliance_device (tenant_id, status) WHERE del_flag = '0';

-- 检定记录与证书；一设备多条历史，按检定日期追溯
CREATE TABLE IF NOT EXISTS fe_asset_inspection_certificate (
  id bigint NOT NULL,
  device_id bigint,
  device_no varchar(64),
  cert_no varchar(64),
  cert_type varchar(32),
  cert_file_id bigint,
  issue_date date,
  expire_date date,
  verify_org varchar(128),
  verify_result varchar(16),
  operator_id bigint,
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
COMMENT ON TABLE fe_asset_inspection_certificate IS '检定记录与证书；一设备多条历史，按检定日期追溯';
COMMENT ON COLUMN fe_asset_inspection_certificate.device_id IS '台账设备ID';
COMMENT ON COLUMN fe_asset_inspection_certificate.device_no IS '台账编号';
COMMENT ON COLUMN fe_asset_inspection_certificate.cert_no IS '证书编号';
COMMENT ON COLUMN fe_asset_inspection_certificate.cert_type IS '证书类型';
COMMENT ON COLUMN fe_asset_inspection_certificate.cert_file_id IS '证书附件ID';
COMMENT ON COLUMN fe_asset_inspection_certificate.issue_date IS '签发日期';
COMMENT ON COLUMN fe_asset_inspection_certificate.expire_date IS '有效期至';
COMMENT ON COLUMN fe_asset_inspection_certificate.verify_org IS '检定机构';
COMMENT ON COLUMN fe_asset_inspection_certificate.verify_result IS '检定结果 PASS/FAIL';
COMMENT ON COLUMN fe_asset_inspection_certificate.operator_id IS '登记人ID';
COMMENT ON COLUMN fe_asset_inspection_certificate.remark IS '备注';
CREATE INDEX IF NOT EXISTS idx_inspection_certificate_1 ON fe_asset_inspection_certificate (tenant_id, device_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_inspection_certificate_2 ON fe_asset_inspection_certificate (tenant_id, cert_no) WHERE del_flag = '0';

-- 采购订单；验收状态独立，重复验收在应用层拒绝
CREATE TABLE IF NOT EXISTS fe_asset_purchase_order (
  id bigint NOT NULL,
  order_no varchar(64) NOT NULL,
  supplier_id bigint,
  supplier_name varchar(128),
  contract_no varchar(64),
  total_amount numeric(18,2) DEFAULT 0,
  order_date date,
  expected_date date,
  status varchar(16) DEFAULT 'DRAFT',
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
COMMENT ON TABLE fe_asset_purchase_order IS '采购订单；验收状态独立，重复验收在应用层拒绝';
COMMENT ON COLUMN fe_asset_purchase_order.order_no IS '订单编号';
COMMENT ON COLUMN fe_asset_purchase_order.supplier_id IS '供应商ID';
COMMENT ON COLUMN fe_asset_purchase_order.supplier_name IS '供应商名称';
COMMENT ON COLUMN fe_asset_purchase_order.contract_no IS '合同编号';
COMMENT ON COLUMN fe_asset_purchase_order.total_amount IS '订单金额';
COMMENT ON COLUMN fe_asset_purchase_order.order_date IS '下单日期';
COMMENT ON COLUMN fe_asset_purchase_order.expected_date IS '预计到货';
COMMENT ON COLUMN fe_asset_purchase_order.status IS '状态 DRAFT/PARTIAL/ACCEPTED/CANCELLED';
COMMENT ON COLUMN fe_asset_purchase_order.remark IS '备注';
CREATE UNIQUE INDEX IF NOT EXISTS uk_purchase_order_1 ON fe_asset_purchase_order (tenant_id, order_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_purchase_order_1 ON fe_asset_purchase_order (tenant_id, status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_purchase_order_2 ON fe_asset_purchase_order (tenant_id, supplier_id) WHERE del_flag = '0';

-- 采购订单明细；验收数量累计不得超过订购数量
CREATE TABLE IF NOT EXISTS fe_asset_purchase_order_item (
  id bigint NOT NULL,
  order_id bigint,
  order_no varchar(64),
  asset_name varchar(128),
  category_id bigint,
  spec varchar(128),
  model varchar(128),
  quantity int,
  received_qty int DEFAULT 0,
  unit varchar(32),
  unit_price numeric(18,2),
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
COMMENT ON TABLE fe_asset_purchase_order_item IS '采购订单明细；验收数量累计不得超过订购数量';
COMMENT ON COLUMN fe_asset_purchase_order_item.order_id IS '订单ID';
COMMENT ON COLUMN fe_asset_purchase_order_item.order_no IS '订单编号';
COMMENT ON COLUMN fe_asset_purchase_order_item.asset_name IS '资产名称';
COMMENT ON COLUMN fe_asset_purchase_order_item.category_id IS '资产分类ID';
COMMENT ON COLUMN fe_asset_purchase_order_item.spec IS '规格';
COMMENT ON COLUMN fe_asset_purchase_order_item.model IS '型号';
COMMENT ON COLUMN fe_asset_purchase_order_item.quantity IS '订购数量';
COMMENT ON COLUMN fe_asset_purchase_order_item.received_qty IS '已验收数量';
COMMENT ON COLUMN fe_asset_purchase_order_item.unit IS '单位';
COMMENT ON COLUMN fe_asset_purchase_order_item.unit_price IS '单价';
COMMENT ON COLUMN fe_asset_purchase_order_item.amount IS '金额';
COMMENT ON COLUMN fe_asset_purchase_order_item.remark IS '备注';
CREATE INDEX IF NOT EXISTS idx_purchase_order_item_1 ON fe_asset_purchase_order_item (tenant_id, order_id) WHERE del_flag = '0';

-- 验收单；一次验收可建多张卡片，生成的资产ID列表随单留痕
CREATE TABLE IF NOT EXISTS fe_asset_acceptance (
  id bigint NOT NULL,
  acceptance_no varchar(64) NOT NULL,
  order_id bigint,
  order_no varchar(64),
  accept_date timestamp,
  acceptor_id bigint,
  acceptor_name varchar(64),
  item_count int DEFAULT 0,
  created_asset_ids text,
  status varchar(16) DEFAULT 'DONE',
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
COMMENT ON TABLE fe_asset_acceptance IS '验收单；一次验收可建多张卡片，生成的资产ID列表随单留痕';
COMMENT ON COLUMN fe_asset_acceptance.acceptance_no IS '验收单号';
COMMENT ON COLUMN fe_asset_acceptance.order_id IS '订单ID';
COMMENT ON COLUMN fe_asset_acceptance.order_no IS '订单编号';
COMMENT ON COLUMN fe_asset_acceptance.accept_date IS '验收时间';
COMMENT ON COLUMN fe_asset_acceptance.acceptor_id IS '验收人ID';
COMMENT ON COLUMN fe_asset_acceptance.acceptor_name IS '验收人姓名';
COMMENT ON COLUMN fe_asset_acceptance.item_count IS '验收条目数';
COMMENT ON COLUMN fe_asset_acceptance.created_asset_ids IS '生成资产ID JSON 数组';
COMMENT ON COLUMN fe_asset_acceptance.status IS '状态 DONE/REVERSED';
COMMENT ON COLUMN fe_asset_acceptance.remark IS '备注';
CREATE UNIQUE INDEX IF NOT EXISTS uk_acceptance_1 ON fe_asset_acceptance (tenant_id, acceptance_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_acceptance_1 ON fe_asset_acceptance (tenant_id, order_id) WHERE del_flag = '0';

-- 故障知识条目；引用计数与评分共同决定推荐排序
CREATE TABLE IF NOT EXISTS fe_asset_knowledge_base (
  id bigint NOT NULL,
  code varchar(64) NOT NULL,
  title varchar(128),
  fault_code varchar(64),
  fault_desc varchar(500),
  category varchar(64),
  cause varchar(500),
  solution text,
  spare_parts varchar(255),
  labor_minutes int,
  score numeric(18,2) DEFAULT 0,
  ref_count int DEFAULT 0,
  status varchar(16) DEFAULT 'ACTIVE',
  source_wo_no varchar(64),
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
COMMENT ON TABLE fe_asset_knowledge_base IS '故障知识条目；引用计数与评分共同决定推荐排序';
COMMENT ON COLUMN fe_asset_knowledge_base.code IS '知识编码';
COMMENT ON COLUMN fe_asset_knowledge_base.title IS '标题';
COMMENT ON COLUMN fe_asset_knowledge_base.fault_code IS '故障码';
COMMENT ON COLUMN fe_asset_knowledge_base.fault_desc IS '故障现象';
COMMENT ON COLUMN fe_asset_knowledge_base.category IS '分类';
COMMENT ON COLUMN fe_asset_knowledge_base.cause IS '原因分析';
COMMENT ON COLUMN fe_asset_knowledge_base.solution IS '处理措施';
COMMENT ON COLUMN fe_asset_knowledge_base.spare_parts IS '涉及备件';
COMMENT ON COLUMN fe_asset_knowledge_base.labor_minutes IS '标准工时（分钟）';
COMMENT ON COLUMN fe_asset_knowledge_base.score IS '评分';
COMMENT ON COLUMN fe_asset_knowledge_base.ref_count IS '引用次数';
COMMENT ON COLUMN fe_asset_knowledge_base.status IS '状态 ACTIVE/INACTIVE';
COMMENT ON COLUMN fe_asset_knowledge_base.source_wo_no IS '来源工单号';
COMMENT ON COLUMN fe_asset_knowledge_base.remark IS '备注';
CREATE UNIQUE INDEX IF NOT EXISTS uk_knowledge_base_1 ON fe_asset_knowledge_base (tenant_id, code) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_knowledge_base_1 ON fe_asset_knowledge_base (tenant_id, fault_code) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_knowledge_base_2 ON fe_asset_knowledge_base (tenant_id, status) WHERE del_flag = '0';

-- 知识引用记录 Append-only；每次推荐被采纳记一条，驱动引用计数
CREATE TABLE IF NOT EXISTS fe_asset_knowledge_usage (
  id bigint NOT NULL,
  knowledge_id bigint,
  knowledge_code varchar(64),
  wo_no varchar(64),
  fault_code varchar(64),
  used_by bigint,
  helpful_flag char(1) DEFAULT '1',
  remark varchar(500),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_knowledge_usage IS '知识引用记录 Append-only；每次推荐被采纳记一条，驱动引用计数';
COMMENT ON COLUMN fe_asset_knowledge_usage.knowledge_id IS '知识ID';
COMMENT ON COLUMN fe_asset_knowledge_usage.knowledge_code IS '知识编码';
COMMENT ON COLUMN fe_asset_knowledge_usage.wo_no IS '引用工单号';
COMMENT ON COLUMN fe_asset_knowledge_usage.fault_code IS '故障码';
COMMENT ON COLUMN fe_asset_knowledge_usage.used_by IS '引用人ID';
COMMENT ON COLUMN fe_asset_knowledge_usage.helpful_flag IS '是否有用 1/0';
COMMENT ON COLUMN fe_asset_knowledge_usage.remark IS '备注';
CREATE INDEX IF NOT EXISTS idx_knowledge_usage_1 ON fe_asset_knowledge_usage (tenant_id, knowledge_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_knowledge_usage_2 ON fe_asset_knowledge_usage (tenant_id, wo_no) WHERE del_flag = '0';

-- 盘点子任务；一计划拆多任务，独立负责人与范围
CREATE TABLE IF NOT EXISTS fe_asset_inventory_task (
  id bigint NOT NULL,
  task_no varchar(64) NOT NULL,
  plan_no varchar(64),
  plan_name varchar(128),
  owner_id bigint,
  owner_name varchar(64),
  scope_text varchar(500),
  asset_ids text,
  method varchar(16),
  status varchar(16) DEFAULT 'PENDING',
  due_date date,
  check_count int DEFAULT 0,
  diff_count int DEFAULT 0,
  location_abnormal_count int DEFAULT 0,
  remark varchar(500),
  diff_detail text,
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_asset_inventory_task IS '盘点子任务；一计划拆多任务，独立负责人与范围';
COMMENT ON COLUMN fe_asset_inventory_task.task_no IS '任务编号';
COMMENT ON COLUMN fe_asset_inventory_task.plan_no IS '盘点计划编号';
COMMENT ON COLUMN fe_asset_inventory_task.plan_name IS '盘点计划名称';
COMMENT ON COLUMN fe_asset_inventory_task.owner_id IS '负责人ID';
COMMENT ON COLUMN fe_asset_inventory_task.owner_name IS '负责人姓名';
COMMENT ON COLUMN fe_asset_inventory_task.scope_text IS '范围描述';
COMMENT ON COLUMN fe_asset_inventory_task.asset_ids IS '资产范围 JSON 数组';
COMMENT ON COLUMN fe_asset_inventory_task.method IS '盘点方式 RFID/QR/MANUAL';
COMMENT ON COLUMN fe_asset_inventory_task.status IS '状态 PENDING/DOING/DONE';
COMMENT ON COLUMN fe_asset_inventory_task.due_date IS '任务到期';
COMMENT ON COLUMN fe_asset_inventory_task.check_count IS '已盘数量';
COMMENT ON COLUMN fe_asset_inventory_task.diff_count IS '差异数量';
COMMENT ON COLUMN fe_asset_inventory_task.location_abnormal_count IS '位置异常数量';
COMMENT ON COLUMN fe_asset_inventory_task.remark IS '备注';
COMMENT ON COLUMN fe_asset_inventory_task.diff_detail IS '差异确认明细 JSON 数组，随盘点任务留痕';
CREATE UNIQUE INDEX IF NOT EXISTS uk_inventory_task_1 ON fe_asset_inventory_task (tenant_id, task_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_inventory_task_1 ON fe_asset_inventory_task (tenant_id, plan_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_inventory_task_2 ON fe_asset_inventory_task (tenant_id, owner_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_inventory_task_3 ON fe_asset_inventory_task (tenant_id, status) WHERE del_flag = '0';

