-- 20261127-chenweihua: 通用项目管理模块（PM）核心表结构
-- 全表带 tenant_id（TenantLineInnerInterceptor 对未豁免表自动注入租户条件）；
-- 逻辑删除显式 del_flag（不用 @TableLogic）；唯一索引一律部分索引 WHERE del_flag='0'，
-- 软删后允许同业务键重建；不加外键（应用层保证关联）。
BEGIN;

CREATE TABLE IF NOT EXISTS pm_program (
  id bigint NOT NULL PRIMARY KEY,
  program_code varchar(32) NOT NULL,
  name varchar(200) NOT NULL,
  parent_id bigint,
  owner_id bigint,
  owner_name varchar(64),
  description text,
  status varchar(20) DEFAULT 'planning',
  sort_no int DEFAULT 0,
  version int DEFAULT 0,
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_program IS '项目集';
CREATE UNIQUE INDEX IF NOT EXISTS uk_program_program_code ON pm_program (program_code) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_program_parent_id ON pm_program (parent_id) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_project_type (
  id bigint NOT NULL PRIMARY KEY,
  type_code varchar(32) NOT NULL,
  name varchar(100) NOT NULL,
  icon varchar(64),
  description varchar(500),
  config_json text,
  version int DEFAULT 1,
  status char(1) DEFAULT '0',
  is_builtin char(1) DEFAULT '0',
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_project_type IS '项目类型模板';
CREATE UNIQUE INDEX IF NOT EXISTS uk_project_type_type_code ON pm_project_type (type_code) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_project (
  id bigint NOT NULL PRIMARY KEY,
  project_code varchar(32) NOT NULL,
  project_key varchar(16) NOT NULL,
  name varchar(200) NOT NULL,
  program_id bigint,
  type_id bigint,
  type_code varchar(32),
  template_version int,
  config_json text,
  status varchar(20) DEFAULT 'draft',
  sponsor_id bigint,
  sponsor_name varchar(64),
  manager_id bigint,
  manager_name varchar(64),
  dept_id bigint,
  visibility varchar(10) DEFAULT 'private',
  priority varchar(4) DEFAULT 'P2',
  health varchar(10) DEFAULT 'green',
  health_manual char(1) DEFAULT '0',
  health_reason varchar(500),
  description text,
  objectives text,
  scope text,
  business_case text,
  planned_start date,
  planned_end date,
  actual_start date,
  actual_end date,
  forecast_end date,
  progress int DEFAULT 0,
  budget_total numeric(18,2) DEFAULT 0,
  current_stage_id bigint,
  task_seq int DEFAULT 0,
  review_note varchar(1000),
  version int DEFAULT 0,
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_project IS '项目/立项单';
CREATE UNIQUE INDEX IF NOT EXISTS uk_project_project_code ON pm_project (project_code) WHERE del_flag = '0';
CREATE UNIQUE INDEX IF NOT EXISTS uk_project_project_key ON pm_project (project_key) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_project_program_id_status ON pm_project (program_id,status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_project_manager_id ON pm_project (manager_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_project_type_code ON pm_project (type_code) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_member (
  id bigint NOT NULL PRIMARY KEY,
  project_id bigint NOT NULL,
  user_id bigint NOT NULL,
  user_name varchar(64),
  role_code varchar(32) DEFAULT 'member',
  allocation int DEFAULT 100,
  joined_at timestamp,
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_member IS '项目成员';
CREATE UNIQUE INDEX IF NOT EXISTS uk_member_project_id_user_id ON pm_member (project_id,user_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_member_user_id ON pm_member (user_id) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_stakeholder (
  id bigint NOT NULL PRIMARY KEY,
  project_id bigint NOT NULL,
  name varchar(64) NOT NULL,
  dept varchar(100),
  role varchar(64),
  influence int DEFAULT 3,
  interest int DEFAULT 3,
  strategy varchar(500),
  expectation varchar(500),
  user_id bigint,
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_stakeholder IS '干系人登记册';
CREATE INDEX IF NOT EXISTS idx_stakeholder_project_id ON pm_stakeholder (project_id) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_stage (
  id bigint NOT NULL PRIMARY KEY,
  project_id bigint NOT NULL,
  name varchar(100) NOT NULL,
  sort_no int DEFAULT 0,
  planned_start date,
  planned_end date,
  actual_start date,
  actual_end date,
  gate_checklist_json text,
  gate_result varchar(20),
  gate_by varchar(64),
  gate_at timestamp,
  status varchar(20) DEFAULT 'pending',
  version int DEFAULT 0,
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_stage IS '阶段与关口';
CREATE INDEX IF NOT EXISTS idx_stage_project_id_sort_no ON pm_stage (project_id,sort_no) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_milestone (
  id bigint NOT NULL PRIMARY KEY,
  project_id bigint NOT NULL,
  name varchar(200) NOT NULL,
  planned_date date,
  actual_date date,
  owner_id bigint,
  owner_name varchar(64),
  deliverable varchar(500),
  acceptor_id bigint,
  acceptor_name varchar(64),
  acceptance_status varchar(20) DEFAULT 'pending',
  task_id bigint,
  description varchar(1000),
  version int DEFAULT 0,
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_milestone IS '里程碑';
CREATE INDEX IF NOT EXISTS idx_milestone_project_id_planned_date ON pm_milestone (project_id,planned_date) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_task (
  id bigint NOT NULL PRIMARY KEY,
  project_id bigint NOT NULL,
  task_no int NOT NULL,
  task_code varchar(32),
  title varchar(300) NOT NULL,
  item_type varchar(32) DEFAULT 'task',
  parent_id bigint,
  path varchar(500),
  level int DEFAULT 1,
  sort_no int DEFAULT 0,
  rank varchar(64),
  status varchar(32) DEFAULT 'todo',
  status_category varchar(20) DEFAULT 'todo',
  priority varchar(4) DEFAULT 'P2',
  assignee_id bigint,
  assignee_name varchar(64),
  creator_id bigint,
  creator_name varchar(64),
  planned_start date,
  planned_end date,
  baseline_start date,
  baseline_end date,
  actual_start timestamp,
  actual_end timestamp,
  estimated_hours numeric(8,2) DEFAULT 0,
  remaining_hours numeric(8,2) DEFAULT 0,
  consumed_hours numeric(8,2) DEFAULT 0,
  story_points numeric(6,1) DEFAULT 0,
  duration_days int DEFAULT 1,
  progress int DEFAULT 0,
  is_milestone char(1) DEFAULT '0',
  iteration_id bigint,
  constraint_type varchar(20) DEFAULT 'asap',
  constraint_date date,
  total_float int,
  security_role varchar(32),
  extra_json text,
  tags varchar(500),
  change_freeze char(1) DEFAULT '0',
  external_id varchar(64),
  description text,
  version int DEFAULT 0,
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_task IS 'WBS任务';
CREATE UNIQUE INDEX IF NOT EXISTS uk_task_project_id_task_no ON pm_task (project_id,task_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_task_project_id_parent_id ON pm_task (project_id,parent_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_task_project_id_status ON pm_task (project_id,status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_task_assignee_id ON pm_task (assignee_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_task_iteration_id ON pm_task (iteration_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_task_project_id_rank ON pm_task (project_id,rank) WHERE del_flag = '0';
CREATE UNIQUE INDEX IF NOT EXISTS uk_task_project_id_external_id ON pm_task (project_id,external_id) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_task_user (
  id bigint NOT NULL PRIMARY KEY,
  task_id bigint NOT NULL,
  user_id bigint NOT NULL,
  user_name varchar(64),
  kind varchar(20) DEFAULT 'participant',
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_task_user IS '任务参与人/关注人';
CREATE UNIQUE INDEX IF NOT EXISTS uk_task_user_task_id_user_id_kind ON pm_task_user (task_id,user_id,kind) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_task_user_user_id ON pm_task_user (user_id) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_task_dep (
  id bigint NOT NULL PRIMARY KEY,
  project_id bigint NOT NULL,
  pred_id bigint NOT NULL,
  succ_id bigint NOT NULL,
  dep_type varchar(4) DEFAULT 'FS',
  lag_days int DEFAULT 0,
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_task_dep IS '任务依赖';
CREATE UNIQUE INDEX IF NOT EXISTS uk_task_dep_pred_id_succ_id ON pm_task_dep (pred_id,succ_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_task_dep_succ_id ON pm_task_dep (succ_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_task_dep_project_id ON pm_task_dep (project_id) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_iteration (
  id bigint NOT NULL PRIMARY KEY,
  project_id bigint NOT NULL,
  name varchar(100) NOT NULL,
  goal varchar(500),
  start_date date,
  end_date date,
  capacity_points numeric(8,1) DEFAULT 0,
  capacity_hours numeric(8,2) DEFAULT 0,
  status varchar(20) DEFAULT 'planning',
  version int DEFAULT 0,
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_iteration IS '迭代';
CREATE INDEX IF NOT EXISTS idx_iteration_project_id_status ON pm_iteration (project_id,status) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_baseline (
  id bigint NOT NULL PRIMARY KEY,
  project_id bigint NOT NULL,
  version_no int NOT NULL,
  name varchar(100),
  change_id bigint,
  frozen_id bigint,
  frozen_name varchar(64),
  frozen_at timestamp,
  remark varchar(500),
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_baseline IS '基线头';
CREATE UNIQUE INDEX IF NOT EXISTS uk_baseline_project_id_version_no ON pm_baseline (project_id,version_no) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_baseline_item (
  id bigint NOT NULL PRIMARY KEY,
  baseline_id bigint NOT NULL,
  project_id bigint NOT NULL,
  object_type varchar(20) DEFAULT 'task',
  object_id bigint NOT NULL,
  planned_start date,
  planned_end date,
  duration_days int,
  estimated_hours numeric(8,2),
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_baseline_item IS '基线明细';
CREATE INDEX IF NOT EXISTS idx_baseline_item_baseline_id ON pm_baseline_item (baseline_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_baseline_item_project_id_object_id ON pm_baseline_item (project_id,object_id) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_worklog (
  id bigint NOT NULL PRIMARY KEY,
  project_id bigint NOT NULL,
  task_id bigint NOT NULL,
  user_id bigint NOT NULL,
  user_name varchar(64),
  work_date date NOT NULL,
  hours numeric(8,2) NOT NULL,
  work_type varchar(20) DEFAULT 'dev',
  remark varchar(500),
  status varchar(20) DEFAULT 'draft',
  approver_id bigint,
  approver_name varchar(64),
  approved_at timestamp,
  reject_reason varchar(500),
  red_flush_of bigint,
  version int DEFAULT 0,
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_worklog IS '工时';
CREATE INDEX IF NOT EXISTS idx_worklog_project_id_work_date ON pm_worklog (project_id,work_date) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_worklog_user_id_work_date ON pm_worklog (user_id,work_date) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_worklog_task_id ON pm_worklog (task_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_worklog_status ON pm_worklog (status) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_rate (
  id bigint NOT NULL PRIMARY KEY,
  user_id bigint,
  user_name varchar(64),
  role_code varchar(32),
  rate numeric(12,2) NOT NULL,
  effective_from date,
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_rate IS '费率价目表';
CREATE INDEX IF NOT EXISTS idx_rate_user_id ON pm_rate (user_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_rate_role_code ON pm_rate (role_code) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_risk (
  id bigint NOT NULL PRIMARY KEY,
  project_id bigint NOT NULL,
  risk_code varchar(32),
  description text NOT NULL,
  category varchar(32),
  probability int DEFAULT 3,
  impact int DEFAULT 3,
  score int DEFAULT 9,
  level varchar(10) DEFAULT 'yellow',
  strategy varchar(20) DEFAULT 'mitigate',
  owner_id bigint,
  owner_name varchar(64),
  trigger_condition varchar(500),
  response_task_id bigint,
  status varchar(20) DEFAULT 'open',
  issue_id bigint,
  version int DEFAULT 0,
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_risk IS '风险登记册';
CREATE INDEX IF NOT EXISTS idx_risk_project_id_status ON pm_risk (project_id,status) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_issue (
  id bigint NOT NULL PRIMARY KEY,
  project_id bigint NOT NULL,
  issue_code varchar(32),
  title varchar(300) NOT NULL,
  description text,
  issue_type varchar(20) DEFAULT 'general',
  priority varchar(4) DEFAULT 'P2',
  reporter_id bigint,
  reporter_name varchar(64),
  owner_id bigint,
  owner_name varchar(64),
  target_date date,
  escalation_path varchar(200),
  status varchar(20) DEFAULT 'open',
  risk_id bigint,
  version int DEFAULT 0,
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_issue IS '问题日志';
CREATE INDEX IF NOT EXISTS idx_issue_project_id_status ON pm_issue (project_id,status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_issue_owner_id_target_date ON pm_issue (owner_id,target_date) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_change (
  id bigint NOT NULL PRIMARY KEY,
  project_id bigint NOT NULL,
  change_code varchar(32),
  title varchar(300) NOT NULL,
  source varchar(100),
  description text,
  reason text,
  impact_scope varchar(1000),
  impact_days int,
  impact_cost numeric(18,2),
  impact_resource varchar(500),
  impact_risk varchar(500),
  status varchar(20) DEFAULT 'pending',
  decided_id bigint,
  decided_name varchar(64),
  decided_at timestamp,
  decision_note varchar(1000),
  implement_task_id bigint,
  baseline_id bigint,
  version int DEFAULT 0,
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_change IS '变更请求';
CREATE INDEX IF NOT EXISTS idx_change_project_id_status ON pm_change (project_id,status) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_budget_item (
  id bigint NOT NULL PRIMARY KEY,
  project_id bigint NOT NULL,
  subject varchar(20) DEFAULT 'labor',
  stage_id bigint,
  name varchar(200),
  planned_amount numeric(18,2) DEFAULT 0,
  committed_amount numeric(18,2) DEFAULT 0,
  remark varchar(500),
  version int DEFAULT 0,
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_budget_item IS '预算行';
CREATE INDEX IF NOT EXISTS idx_budget_item_project_id ON pm_budget_item (project_id) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_cost_record (
  id bigint NOT NULL PRIMARY KEY,
  project_id bigint NOT NULL,
  cost_date date NOT NULL,
  subject varchar(20) DEFAULT 'other',
  amount numeric(18,2) NOT NULL,
  voucher_oss_id bigint,
  remark varchar(500),
  source varchar(20) DEFAULT 'manual',
  source_id bigint,
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_cost_record IS '费用记录';
CREATE INDEX IF NOT EXISTS idx_cost_record_project_id_cost_date ON pm_cost_record (project_id,cost_date) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_cost_record_source_source_id ON pm_cost_record (source,source_id) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_doc_dir (
  id bigint NOT NULL PRIMARY KEY,
  project_id bigint NOT NULL,
  parent_id bigint,
  name varchar(100) NOT NULL,
  sort_no int DEFAULT 0,
  readonly_role varchar(32),
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_doc_dir IS '文档目录';
CREATE INDEX IF NOT EXISTS idx_doc_dir_project_id_parent_id ON pm_doc_dir (project_id,parent_id) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_document (
  id bigint NOT NULL PRIMARY KEY,
  project_id bigint NOT NULL,
  dir_id bigint,
  name varchar(200) NOT NULL,
  current_version int DEFAULT 1,
  oss_id bigint,
  file_name varchar(300),
  file_size bigint,
  doc_type varchar(20) DEFAULT 'general',
  task_id bigint,
  milestone_id bigint,
  acceptance_status varchar(20) DEFAULT 'pending',
  acceptor_id bigint,
  uploader_id bigint,
  uploader_name varchar(64),
  version int DEFAULT 0,
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_document IS '文档';
CREATE INDEX IF NOT EXISTS idx_document_project_id_dir_id ON pm_document (project_id,dir_id) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_doc_version (
  id bigint NOT NULL PRIMARY KEY,
  document_id bigint NOT NULL,
  version_no int NOT NULL,
  oss_id bigint,
  file_name varchar(300),
  file_size bigint,
  uploader_id bigint,
  uploader_name varchar(64),
  remark varchar(500),
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_doc_version IS '文档版本';
CREATE INDEX IF NOT EXISTS idx_doc_version_document_id_version_no ON pm_doc_version (document_id,version_no) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_comment (
  id bigint NOT NULL PRIMARY KEY,
  project_id bigint NOT NULL,
  target_type varchar(20) NOT NULL,
  target_id bigint NOT NULL,
  content text NOT NULL,
  mentions varchar(500),
  parent_id bigint,
  creator_id bigint,
  creator_name varchar(64),
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_comment IS '评论（多态）';
CREATE INDEX IF NOT EXISTS idx_comment_project_id_target_type_target_id ON pm_comment (project_id,target_type,target_id) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_attachment (
  id bigint NOT NULL PRIMARY KEY,
  project_id bigint NOT NULL,
  target_type varchar(20) NOT NULL,
  target_id bigint NOT NULL,
  oss_id bigint,
  file_name varchar(300),
  file_size bigint,
  uploader_id bigint,
  uploader_name varchar(64),
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_attachment IS '附件（多态）';
CREATE INDEX IF NOT EXISTS idx_attachment_project_id_target_type_target_id ON pm_attachment (project_id,target_type,target_id) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_activity (
  id bigint NOT NULL PRIMARY KEY,
  project_id bigint NOT NULL,
  target_type varchar(20) NOT NULL,
  target_id bigint NOT NULL,
  action varchar(50) NOT NULL,
  field_diffs text,
  operator_id bigint,
  operator_name varchar(64),
  tenant_id varchar(20) DEFAULT '000000',
  create_time timestamp DEFAULT CURRENT_TIMESTAMP
);
COMMENT ON TABLE pm_activity IS '活动审计（append-only）';
CREATE INDEX IF NOT EXISTS idx_activity_project_id_create_time ON pm_activity (project_id,create_time);
CREATE INDEX IF NOT EXISTS idx_activity_target_type_target_id ON pm_activity (target_type,target_id);

CREATE TABLE IF NOT EXISTS pm_notification (
  id bigint NOT NULL PRIMARY KEY,
  user_id bigint NOT NULL,
  project_id bigint,
  event_type varchar(32),
  title varchar(200),
  content varchar(1000),
  target_type varchar(20),
  target_id bigint,
  is_read char(1) DEFAULT '0',
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_notification IS 'PM通知中心';
CREATE INDEX IF NOT EXISTS idx_notification_user_id_is_read_create_time ON pm_notification (user_id,is_read,create_time) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_rule (
  id bigint NOT NULL PRIMARY KEY,
  project_id bigint NOT NULL,
  name varchar(100) NOT NULL,
  trigger_type varchar(32) NOT NULL,
  trigger_config_json text,
  condition_json text,
  actions_json text,
  enabled char(1) DEFAULT '1',
  version int DEFAULT 0,
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_rule IS '自动化规则';
CREATE INDEX IF NOT EXISTS idx_rule_project_id_enabled ON pm_rule (project_id,enabled) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_daily_snapshot (
  id bigint NOT NULL PRIMARY KEY,
  project_id bigint NOT NULL,
  snapshot_date date NOT NULL,
  iteration_id bigint DEFAULT 0,
  remaining_hours numeric(12,2) DEFAULT 0,
  total_hours numeric(12,2) DEFAULT 0,
  remaining_points numeric(10,1) DEFAULT 0,
  total_points numeric(10,1) DEFAULT 0,
  status_counts_json text,
  pv numeric(18,2),
  ev numeric(18,2),
  ac numeric(18,2),
  progress int DEFAULT 0,
  health varchar(10),
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP
);
COMMENT ON TABLE pm_daily_snapshot IS '每日快照';
CREATE UNIQUE INDEX IF NOT EXISTS uk_daily_snapshot_project_id_snapshot_date_iteration_id ON pm_daily_snapshot (project_id,snapshot_date,iteration_id);

CREATE TABLE IF NOT EXISTS pm_capacity (
  id bigint NOT NULL PRIMARY KEY,
  user_id bigint NOT NULL,
  user_name varchar(64),
  weekly_hours numeric(6,2) DEFAULT 40,
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_capacity IS '成员周容量';
CREATE UNIQUE INDEX IF NOT EXISTS uk_capacity_user_id ON pm_capacity (user_id) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_leave (
  id bigint NOT NULL PRIMARY KEY,
  user_id bigint NOT NULL,
  leave_date date NOT NULL,
  hours numeric(6,2) DEFAULT 8,
  reason varchar(200),
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_leave IS '请假';
CREATE UNIQUE INDEX IF NOT EXISTS uk_leave_user_id_leave_date ON pm_leave (user_id,leave_date) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_calendar (
  id bigint NOT NULL PRIMARY KEY,
  cal_date date NOT NULL,
  day_type varchar(10) DEFAULT 'workday',
  remark varchar(100),
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP
);
COMMENT ON TABLE pm_calendar IS '工作日历';
CREATE UNIQUE INDEX IF NOT EXISTS uk_calendar_cal_date ON pm_calendar (cal_date);

CREATE TABLE IF NOT EXISTS pm_view_config (
  id bigint NOT NULL PRIMARY KEY,
  project_id bigint NOT NULL,
  user_id bigint NOT NULL,
  view_type varchar(20) NOT NULL,
  name varchar(100),
  scope varchar(10) DEFAULT 'personal',
  config_json text,
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_view_config IS '保存视图/列配置';
CREATE INDEX IF NOT EXISTS idx_view_config_project_id_user_id_view_type ON pm_view_config (project_id,user_id,view_type) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_tag (
  id bigint NOT NULL PRIMARY KEY,
  project_id bigint NOT NULL,
  name varchar(50) NOT NULL,
  color varchar(20),
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP,
  update_by varchar(64),
  update_time timestamp,
  del_flag char(1) DEFAULT '0'
);
COMMENT ON TABLE pm_tag IS '标签';
CREATE UNIQUE INDEX IF NOT EXISTS uk_tag_project_id_name ON pm_tag (project_id,name) WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS pm_recycle (
  id bigint NOT NULL PRIMARY KEY,
  project_id bigint NOT NULL,
  target_type varchar(20) NOT NULL,
  target_id bigint NOT NULL,
  target_name varchar(300),
  cascade_json text,
  deleted_by bigint,
  deleted_name varchar(64),
  deleted_at timestamp NOT NULL,
  tenant_id varchar(20) DEFAULT '000000',
  create_by varchar(64),
  create_time timestamp DEFAULT CURRENT_TIMESTAMP
);
COMMENT ON TABLE pm_recycle IS '回收站删除批次';
CREATE INDEX IF NOT EXISTS idx_recycle_project_id_deleted_at ON pm_recycle (project_id,deleted_at);

-- PM 权限点播种（sys_menu F 型；不自动授角色，授权是运维决策）
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10800, 'PMprogramquery', 1, '', 'F', '0', '0', 'pm:program:query', 0, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:program:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10800);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10801, 'PMprogramadd', 1, '', 'F', '0', '0', 'pm:program:add', 1, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:program:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10801);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10802, 'PMprogramedit', 1, '', 'F', '0', '0', 'pm:program:edit', 2, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:program:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10802);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10803, 'PMprogramremove', 1, '', 'F', '0', '0', 'pm:program:remove', 3, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:program:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10803);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10804, 'PMtypequery', 1, '', 'F', '0', '0', 'pm:type:query', 4, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:type:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10804);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10805, 'PMtypeadd', 1, '', 'F', '0', '0', 'pm:type:add', 5, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:type:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10805);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10806, 'PMtypeedit', 1, '', 'F', '0', '0', 'pm:type:edit', 6, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:type:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10806);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10807, 'PMtyperemove', 1, '', 'F', '0', '0', 'pm:type:remove', 7, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:type:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10807);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10808, 'PMprojectquery', 1, '', 'F', '0', '0', 'pm:project:query', 8, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:project:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10808);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10809, 'PMprojectadd', 1, '', 'F', '0', '0', 'pm:project:add', 9, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:project:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10809);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10810, 'PMprojectedit', 1, '', 'F', '0', '0', 'pm:project:edit', 10, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:project:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10810);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10811, 'PMprojectreview', 1, '', 'F', '0', '0', 'pm:project:review', 11, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:project:review')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10811);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10812, 'PMprojectremove', 1, '', 'F', '0', '0', 'pm:project:remove', 12, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:project:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10812);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10813, 'PMprojectarchive', 1, '', 'F', '0', '0', 'pm:project:archive', 13, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:project:archive')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10813);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10814, 'PMmemberquery', 1, '', 'F', '0', '0', 'pm:member:query', 14, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:member:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10814);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10815, 'PMmemberadd', 1, '', 'F', '0', '0', 'pm:member:add', 15, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:member:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10815);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10816, 'PMmemberedit', 1, '', 'F', '0', '0', 'pm:member:edit', 16, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:member:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10816);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10817, 'PMmemberremove', 1, '', 'F', '0', '0', 'pm:member:remove', 17, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:member:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10817);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10818, 'PMstakeholderquery', 1, '', 'F', '0', '0', 'pm:stakeholder:query', 18, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:stakeholder:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10818);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10819, 'PMstakeholderadd', 1, '', 'F', '0', '0', 'pm:stakeholder:add', 19, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:stakeholder:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10819);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10820, 'PMstakeholderedit', 1, '', 'F', '0', '0', 'pm:stakeholder:edit', 20, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:stakeholder:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10820);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10821, 'PMstakeholderremove', 1, '', 'F', '0', '0', 'pm:stakeholder:remove', 21, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:stakeholder:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10821);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10822, 'PMstagequery', 1, '', 'F', '0', '0', 'pm:stage:query', 22, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:stage:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10822);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10823, 'PMstageedit', 1, '', 'F', '0', '0', 'pm:stage:edit', 23, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:stage:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10823);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10824, 'PMmilestonequery', 1, '', 'F', '0', '0', 'pm:milestone:query', 24, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:milestone:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10824);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10825, 'PMmilestoneadd', 1, '', 'F', '0', '0', 'pm:milestone:add', 25, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:milestone:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10825);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10826, 'PMmilestoneedit', 1, '', 'F', '0', '0', 'pm:milestone:edit', 26, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:milestone:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10826);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10827, 'PMmilestoneremove', 1, '', 'F', '0', '0', 'pm:milestone:remove', 27, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:milestone:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10827);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10828, 'PMtaskquery', 1, '', 'F', '0', '0', 'pm:task:query', 28, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:task:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10828);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10829, 'PMtaskadd', 1, '', 'F', '0', '0', 'pm:task:add', 29, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:task:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10829);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10830, 'PMtaskedit', 1, '', 'F', '0', '0', 'pm:task:edit', 30, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:task:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10830);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10831, 'PMtaskremove', 1, '', 'F', '0', '0', 'pm:task:remove', 31, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:task:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10831);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10832, 'PMtasktransition', 1, '', 'F', '0', '0', 'pm:task:transition', 32, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:task:transition')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10832);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10833, 'PMtaskschedule', 1, '', 'F', '0', '0', 'pm:task:schedule', 33, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:task:schedule')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10833);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10834, 'PMiterationquery', 1, '', 'F', '0', '0', 'pm:iteration:query', 34, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:iteration:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10834);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10835, 'PMiterationadd', 1, '', 'F', '0', '0', 'pm:iteration:add', 35, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:iteration:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10835);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10836, 'PMiterationedit', 1, '', 'F', '0', '0', 'pm:iteration:edit', 36, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:iteration:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10836);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10837, 'PMiterationremove', 1, '', 'F', '0', '0', 'pm:iteration:remove', 37, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:iteration:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10837);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10838, 'PMbaselinequery', 1, '', 'F', '0', '0', 'pm:baseline:query', 38, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:baseline:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10838);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10839, 'PMbaselinefreeze', 1, '', 'F', '0', '0', 'pm:baseline:freeze', 39, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:baseline:freeze')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10839);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10840, 'PMbaselinereset', 1, '', 'F', '0', '0', 'pm:baseline:reset', 40, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:baseline:reset')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10840);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10841, 'PMworklogquery', 1, '', 'F', '0', '0', 'pm:worklog:query', 41, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:worklog:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10841);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10842, 'PMworklogadd', 1, '', 'F', '0', '0', 'pm:worklog:add', 42, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:worklog:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10842);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10843, 'PMworklogedit', 1, '', 'F', '0', '0', 'pm:worklog:edit', 43, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:worklog:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10843);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10844, 'PMworklogremove', 1, '', 'F', '0', '0', 'pm:worklog:remove', 44, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:worklog:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10844);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10845, 'PMworklogapprove', 1, '', 'F', '0', '0', 'pm:worklog:approve', 45, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:worklog:approve')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10845);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10846, 'PMratequery', 1, '', 'F', '0', '0', 'pm:rate:query', 46, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:rate:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10846);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10847, 'PMrateadd', 1, '', 'F', '0', '0', 'pm:rate:add', 47, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:rate:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10847);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10848, 'PMrateedit', 1, '', 'F', '0', '0', 'pm:rate:edit', 48, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:rate:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10848);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10849, 'PMrateremove', 1, '', 'F', '0', '0', 'pm:rate:remove', 49, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:rate:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10849);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10850, 'PMriskquery', 1, '', 'F', '0', '0', 'pm:risk:query', 50, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:risk:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10850);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10851, 'PMriskadd', 1, '', 'F', '0', '0', 'pm:risk:add', 51, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:risk:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10851);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10852, 'PMriskedit', 1, '', 'F', '0', '0', 'pm:risk:edit', 52, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:risk:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10852);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10853, 'PMriskremove', 1, '', 'F', '0', '0', 'pm:risk:remove', 53, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:risk:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10853);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10854, 'PMissuequery', 1, '', 'F', '0', '0', 'pm:issue:query', 54, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:issue:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10854);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10855, 'PMissueadd', 1, '', 'F', '0', '0', 'pm:issue:add', 55, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:issue:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10855);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10856, 'PMissueedit', 1, '', 'F', '0', '0', 'pm:issue:edit', 56, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:issue:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10856);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10857, 'PMissueremove', 1, '', 'F', '0', '0', 'pm:issue:remove', 57, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:issue:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10857);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10858, 'PMchangequery', 1, '', 'F', '0', '0', 'pm:change:query', 58, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:change:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10858);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10859, 'PMchangeadd', 1, '', 'F', '0', '0', 'pm:change:add', 59, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:change:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10859);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10860, 'PMchangeedit', 1, '', 'F', '0', '0', 'pm:change:edit', 60, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:change:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10860);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10861, 'PMchangeremove', 1, '', 'F', '0', '0', 'pm:change:remove', 61, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:change:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10861);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10862, 'PMchangedecide', 1, '', 'F', '0', '0', 'pm:change:decide', 62, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:change:decide')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10862);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10863, 'PMbudgetquery', 1, '', 'F', '0', '0', 'pm:budget:query', 63, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:budget:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10863);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10864, 'PMbudgetadd', 1, '', 'F', '0', '0', 'pm:budget:add', 64, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:budget:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10864);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10865, 'PMbudgetedit', 1, '', 'F', '0', '0', 'pm:budget:edit', 65, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:budget:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10865);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10866, 'PMbudgetremove', 1, '', 'F', '0', '0', 'pm:budget:remove', 66, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:budget:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10866);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10867, 'PMdocquery', 1, '', 'F', '0', '0', 'pm:doc:query', 67, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:doc:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10867);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10868, 'PMdocadd', 1, '', 'F', '0', '0', 'pm:doc:add', 68, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:doc:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10868);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10869, 'PMdocedit', 1, '', 'F', '0', '0', 'pm:doc:edit', 69, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:doc:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10869);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10870, 'PMdocremove', 1, '', 'F', '0', '0', 'pm:doc:remove', 70, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:doc:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10870);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10871, 'PMcommentquery', 1, '', 'F', '0', '0', 'pm:comment:query', 71, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:comment:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10871);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10872, 'PMcommentadd', 1, '', 'F', '0', '0', 'pm:comment:add', 72, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:comment:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10872);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10873, 'PMcommentremove', 1, '', 'F', '0', '0', 'pm:comment:remove', 73, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:comment:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10873);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10874, 'PMattachmentquery', 1, '', 'F', '0', '0', 'pm:attachment:query', 74, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:attachment:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10874);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10875, 'PMattachmentadd', 1, '', 'F', '0', '0', 'pm:attachment:add', 75, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:attachment:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10875);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10876, 'PMattachmentremove', 1, '', 'F', '0', '0', 'pm:attachment:remove', 76, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:attachment:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10876);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10877, 'PMactivityquery', 1, '', 'F', '0', '0', 'pm:activity:query', 77, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:activity:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10877);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10878, 'PMrulequery', 1, '', 'F', '0', '0', 'pm:rule:query', 78, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:rule:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10878);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10879, 'PMruleadd', 1, '', 'F', '0', '0', 'pm:rule:add', 79, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:rule:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10879);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10880, 'PMruleedit', 1, '', 'F', '0', '0', 'pm:rule:edit', 80, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:rule:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10880);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10881, 'PMruleremove', 1, '', 'F', '0', '0', 'pm:rule:remove', 81, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:rule:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10881);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10882, 'PMreportquery', 1, '', 'F', '0', '0', 'pm:report:query', 82, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:report:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10882);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10883, 'PMresourcequery', 1, '', 'F', '0', '0', 'pm:resource:query', 83, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:resource:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10883);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10884, 'PMresourcecapacity', 1, '', 'F', '0', '0', 'pm:resource:capacity', 84, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:resource:capacity')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10884);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10885, 'PMresourcelevel', 1, '', 'F', '0', '0', 'pm:resource:level', 85, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:resource:level')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10885);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10886, 'PMioimport', 1, '', 'F', '0', '0', 'pm:io:import', 86, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:io:import')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10886);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10887, 'PMioexport', 1, '', 'F', '0', '0', 'pm:io:export', 87, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:io:export')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10887);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10888, 'PMrecyclequery', 1, '', 'F', '0', '0', 'pm:recycle:query', 88, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:recycle:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10888);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10889, 'PMrecyclerestore', 1, '', 'F', '0', '0', 'pm:recycle:restore', 89, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:recycle:restore')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10889);
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, menu_type, visible, status, perms, sort, remark, del_flag)
SELECT 10890, 'PMrecycleremove', 1, '', 'F', '0', '0', 'pm:recycle:remove', 90, '通用项目管理', '0'
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'pm:recycle:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 10890);

COMMIT;
