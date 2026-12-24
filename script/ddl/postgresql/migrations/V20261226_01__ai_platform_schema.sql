-- ============================================================================
-- AI 智能体平台 · 业务表（V20261226_01）
-- 约定：雪花 ID / tenant_id / del_flag / revision（可编辑配置表）/ 四审计列 / 无外键；
-- 日志与消息表 append-only 不带 revision；Flyway 自管事务，脚本内不写 BEGIN/COMMIT；
-- DDL 全部 IF NOT EXISTS 保证幂等。
-- ============================================================================

-- 1) 模型厂商账号（API Key 只存密文）
CREATE TABLE IF NOT EXISTS fe_ai_provider (
  id bigint NOT NULL,
  code varchar(64) NOT NULL,
  name varchar(128) NOT NULL,
  type varchar(32) NOT NULL DEFAULT 'OPENAI_COMPATIBLE',
  base_url varchar(500) NOT NULL DEFAULT '',
  api_key_cipher text,
  timeout_seconds int NOT NULL DEFAULT 120,
  max_output_tokens int NOT NULL DEFAULT 4096,
  status char(1) NOT NULL DEFAULT '0',
  sort int NOT NULL DEFAULT 0,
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
COMMENT ON TABLE fe_ai_provider IS 'AI 模型厂商账号；api_key_cipher 为 AES-GCM 密文，接口永不回显明文';
CREATE UNIQUE INDEX IF NOT EXISTS uk_ai_provider_code ON fe_ai_provider (tenant_id, code) WHERE del_flag = '0';

-- 2) 模型实例
CREATE TABLE IF NOT EXISTS fe_ai_model (
  id bigint NOT NULL,
  provider_id bigint NOT NULL,
  model_key varchar(128) NOT NULL,
  display_name varchar(128) NOT NULL DEFAULT '',
  model_type varchar(16) NOT NULL DEFAULT 'CHAT',
  context_length int,
  max_output int,
  input_price numeric(12,6) NOT NULL DEFAULT 0,
  output_price numeric(12,6) NOT NULL DEFAULT 0,
  is_default char(1) NOT NULL DEFAULT '0',
  status char(1) NOT NULL DEFAULT '0',
  sort int NOT NULL DEFAULT 0,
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
COMMENT ON TABLE fe_ai_model IS 'AI 模型实例（CHAT/EMBEDDING/RERANK/VISION），单价为每千 token 元';
CREATE UNIQUE INDEX IF NOT EXISTS uk_ai_model_key ON fe_ai_model (tenant_id, provider_id, model_key) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_ai_model_provider ON fe_ai_model (tenant_id, provider_id, status) WHERE del_flag = '0';

-- 3) 智能体（草稿态配置）
CREATE TABLE IF NOT EXISTS fe_ai_agent (
  id bigint NOT NULL,
  code varchar(64) NOT NULL DEFAULT '',
  name varchar(128) NOT NULL,
  avatar varchar(255) NOT NULL DEFAULT '',
  description varchar(500) NOT NULL DEFAULT '',
  category varchar(64) NOT NULL DEFAULT '通用',
  welcome varchar(1000) NOT NULL DEFAULT '',
  suggestions text,
  system_prompt text,
  model_id bigint,
  temperature numeric(4,2) NOT NULL DEFAULT 0.70,
  max_tokens int NOT NULL DEFAULT 2048,
  tool_codes text,
  knowledge_ids text,
  workflow_id bigint,
  skill_ids text,
  scope_type varchar(16) NOT NULL DEFAULT 'ALL',
  scope_ids text,
  status varchar(16) NOT NULL DEFAULT 'DRAFT',
  published_version_id bigint,
  published_version int NOT NULL DEFAULT 0,
  sort int NOT NULL DEFAULT 0,
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_ai_agent IS 'AI 智能体草稿配置；员工端只看到已发布版本快照';
CREATE UNIQUE INDEX IF NOT EXISTS uk_ai_agent_code ON fe_ai_agent (tenant_id, code) WHERE del_flag = '0' AND code <> '';

-- 4) 智能体发布版本（不可变快照）
CREATE TABLE IF NOT EXISTS fe_ai_agent_version (
  id bigint NOT NULL,
  agent_id bigint NOT NULL,
  version_no int NOT NULL,
  snapshot_json text NOT NULL,
  publish_note varchar(500),
  tenant_id varchar(32) NOT NULL,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id)
);
COMMENT ON TABLE fe_ai_agent_version IS '智能体发布快照；会话固定使用发布时的版本';
CREATE UNIQUE INDEX IF NOT EXISTS uk_ai_agent_version ON fe_ai_agent_version (tenant_id, agent_id, version_no);

-- 5) 业务能力运行配置（元数据来自 Java 能力 Bean，这里只存启停与审批策略）
CREATE TABLE IF NOT EXISTS fe_ai_capability (
  id bigint NOT NULL,
  code varchar(100) NOT NULL,
  enabled char(1) NOT NULL DEFAULT '1',
  approval_mode varchar(16) NOT NULL DEFAULT 'INHERIT',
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
CREATE UNIQUE INDEX IF NOT EXISTS uk_ai_capability_code ON fe_ai_capability (tenant_id, code) WHERE del_flag = '0';

-- 6) 工具调用权限（默认拒绝；DENY 优先；ALL/* 为通配）
CREATE TABLE IF NOT EXISTS fe_ai_acl_rule (
  id bigint NOT NULL,
  subject_type varchar(16) NOT NULL,
  subject_id varchar(64) NOT NULL DEFAULT '*',
  tool_code varchar(100) NOT NULL DEFAULT '*',
  effect varchar(8) NOT NULL DEFAULT 'ALLOW',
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
CREATE INDEX IF NOT EXISTS idx_ai_acl_tenant ON fe_ai_acl_rule (tenant_id, subject_type, subject_id) WHERE del_flag = '0';

-- 7) 会话
CREATE TABLE IF NOT EXISTS fe_ai_conversation (
  id bigint NOT NULL,
  user_id bigint NOT NULL,
  agent_id bigint,
  agent_version_id bigint,
  title varchar(200) NOT NULL DEFAULT '新对话',
  pinned char(1) NOT NULL DEFAULT '0',
  last_message_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_ai_conversation_user ON fe_ai_conversation (tenant_id, user_id, pinned, last_message_time DESC) WHERE del_flag = '0';

-- 8) 消息（append-only）
CREATE TABLE IF NOT EXISTS fe_ai_message (
  id bigint NOT NULL,
  conversation_id bigint NOT NULL,
  user_id bigint NOT NULL,
  role varchar(16) NOT NULL,
  content text,
  reasoning text,
  tool_calls text,
  approval_id bigint,
  run_id bigint,
  prompt_tokens int NOT NULL DEFAULT 0,
  completion_tokens int NOT NULL DEFAULT 0,
  feedback varchar(16),
  feedback_reason varchar(500),
  attachments text,
  tenant_id varchar(32) NOT NULL,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_ai_message_conv ON fe_ai_message (tenant_id, conversation_id, id);

-- 9) 运行记录（一次问答/调试/自动化/工作流执行）
CREATE TABLE IF NOT EXISTS fe_ai_run (
  id bigint NOT NULL,
  conversation_id bigint,
  message_id bigint,
  agent_id bigint,
  agent_version_id bigint,
  workflow_id bigint,
  automation_id bigint,
  user_id bigint,
  trigger_type varchar(16) NOT NULL DEFAULT 'CHAT',
  model_name varchar(128),
  status varchar(20) NOT NULL DEFAULT 'RUNNING',
  error_message varchar(1000),
  prompt_tokens int NOT NULL DEFAULT 0,
  completion_tokens int NOT NULL DEFAULT 0,
  total_tokens int NOT NULL DEFAULT 0,
  cost numeric(12,6) NOT NULL DEFAULT 0,
  duration_ms int NOT NULL DEFAULT 0,
  input_text text,
  output_text text,
  state_json text,
  tenant_id varchar(32) NOT NULL,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  finished_time timestamp,
  PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_ai_run_tenant_time ON fe_ai_run (tenant_id, create_time DESC);
CREATE INDEX IF NOT EXISTS idx_ai_run_user ON fe_ai_run (tenant_id, user_id, create_time DESC);
CREATE INDEX IF NOT EXISTS idx_ai_run_conv ON fe_ai_run (tenant_id, conversation_id);

-- 10) 运行步骤
CREATE TABLE IF NOT EXISTS fe_ai_run_step (
  id bigint NOT NULL,
  run_id bigint NOT NULL,
  seq int NOT NULL DEFAULT 0,
  step_type varchar(24) NOT NULL,
  name varchar(128),
  status varchar(16) NOT NULL DEFAULT 'SUCCESS',
  input_text text,
  output_text text,
  duration_ms int NOT NULL DEFAULT 0,
  error_message varchar(1000),
  tenant_id varchar(32) NOT NULL,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_ai_run_step_run ON fe_ai_run_step (run_id, seq);

-- 11) 写操作审批
CREATE TABLE IF NOT EXISTS fe_ai_approval (
  id bigint NOT NULL,
  run_id bigint,
  conversation_id bigint,
  message_id bigint,
  user_id bigint NOT NULL,
  dept_id bigint,
  agent_id bigint,
  tool_code varchar(100) NOT NULL,
  tool_name varchar(128) NOT NULL DEFAULT '',
  params_json text NOT NULL,
  params_digest varchar(64) NOT NULL DEFAULT '',
  summary varchar(1000) NOT NULL DEFAULT '',
  status varchar(16) NOT NULL DEFAULT 'PENDING',
  approver_id bigint,
  approve_time timestamp,
  reject_reason varchar(500),
  result_text text,
  error_message varchar(500),
  expire_time timestamp NOT NULL,
  resume_json text,
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_ai_approval_user ON fe_ai_approval (tenant_id, user_id, status, create_time DESC) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_ai_approval_pending ON fe_ai_approval (tenant_id, status, create_time DESC) WHERE del_flag = '0';

-- 12) 工具调用审计（append-only）
CREATE TABLE IF NOT EXISTS fe_ai_audit_log (
  id bigint NOT NULL,
  user_id bigint,
  agent_id bigint,
  run_id bigint,
  tool_code varchar(100) NOT NULL,
  params_digest varchar(64) NOT NULL DEFAULT '',
  result_digest varchar(64) NOT NULL DEFAULT '',
  success char(1) NOT NULL DEFAULT '1',
  duration_ms int NOT NULL DEFAULT 0,
  ip varchar(64),
  error_message varchar(500),
  tenant_id varchar(32) NOT NULL,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_ai_audit_tenant_time ON fe_ai_audit_log (tenant_id, create_time DESC);

-- 13) 知识库
CREATE TABLE IF NOT EXISTS fe_ai_knowledge (
  id bigint NOT NULL,
  name varchar(128) NOT NULL,
  description varchar(500) NOT NULL DEFAULT '',
  embedding_model_id bigint,
  chunk_size int NOT NULL DEFAULT 500,
  chunk_overlap int NOT NULL DEFAULT 50,
  top_k int NOT NULL DEFAULT 4,
  scope_type varchar(16) NOT NULL DEFAULT 'ALL',
  scope_ids text,
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);

-- 14) 知识文档
CREATE TABLE IF NOT EXISTS fe_ai_knowledge_doc (
  id bigint NOT NULL,
  kb_id bigint NOT NULL,
  name varchar(255) NOT NULL,
  source_type varchar(16) NOT NULL DEFAULT 'TEXT',
  source_ref varchar(1000),
  file_name varchar(255),
  content text,
  char_count int NOT NULL DEFAULT 0,
  chunk_count int NOT NULL DEFAULT 0,
  status varchar(16) NOT NULL DEFAULT 'READY',
  error_message varchar(500),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_ai_kdoc_kb ON fe_ai_knowledge_doc (tenant_id, kb_id, id) WHERE del_flag = '0';

-- 15) 知识分块（embedding 为 JSON 浮点数组，空表示走关键词检索）
CREATE TABLE IF NOT EXISTS fe_ai_knowledge_chunk (
  id bigint NOT NULL,
  kb_id bigint NOT NULL,
  doc_id bigint NOT NULL,
  seq int NOT NULL DEFAULT 0,
  content text NOT NULL,
  token_count int NOT NULL DEFAULT 0,
  embedding text,
  tenant_id varchar(32) NOT NULL,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_ai_kchunk_kb ON fe_ai_knowledge_chunk (tenant_id, kb_id, doc_id);

-- 16) 提示词库
CREATE TABLE IF NOT EXISTS fe_ai_prompt (
  id bigint NOT NULL,
  name varchar(128) NOT NULL,
  category varchar(64) NOT NULL DEFAULT '通用',
  description varchar(500) NOT NULL DEFAULT '',
  content text NOT NULL,
  variables text,
  tags varchar(255) NOT NULL DEFAULT '',
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);

-- 17) AI 工作流
CREATE TABLE IF NOT EXISTS fe_ai_workflow (
  id bigint NOT NULL,
  name varchar(128) NOT NULL,
  description varchar(500) NOT NULL DEFAULT '',
  model_id bigint,
  graph_json text NOT NULL DEFAULT '{}',
  status varchar(16) NOT NULL DEFAULT 'DRAFT',
  version int NOT NULL DEFAULT 0,
  published_version_id bigint,
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS fe_ai_workflow_version (
  id bigint NOT NULL,
  workflow_id bigint NOT NULL,
  version_no int NOT NULL,
  graph_json text NOT NULL,
  model_id bigint,
  publish_note varchar(500),
  tenant_id varchar(32) NOT NULL,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id)
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_ai_wf_version ON fe_ai_workflow_version (tenant_id, workflow_id, version_no);

-- 18) 自动化（CRON / ONCE / WEBHOOK）
CREATE TABLE IF NOT EXISTS fe_ai_automation (
  id bigint NOT NULL,
  name varchar(128) NOT NULL,
  trigger_type varchar(16) NOT NULL,
  cron_expr varchar(128),
  run_at timestamp,
  webhook_key varchar(64),
  target_type varchar(16) NOT NULL DEFAULT 'AGENT',
  target_id bigint NOT NULL,
  input_text text,
  run_as_user_id bigint NOT NULL,
  status char(1) NOT NULL DEFAULT '0',
  last_run_time timestamp,
  last_status varchar(16),
  last_error varchar(500),
  next_run_time timestamp,
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_ai_auto_webhook ON fe_ai_automation (webhook_key) WHERE del_flag = '0' AND webhook_key IS NOT NULL AND webhook_key <> '';
CREATE INDEX IF NOT EXISTS idx_ai_auto_due ON fe_ai_automation (status, next_run_time) WHERE del_flag = '0';

-- 19) 技能包（SKILL.md）
CREATE TABLE IF NOT EXISTS fe_ai_skill (
  id bigint NOT NULL,
  name varchar(128) NOT NULL,
  description varchar(1000) NOT NULL DEFAULT '',
  content text NOT NULL,
  version varchar(32) NOT NULL DEFAULT '1.0.0',
  status varchar(16) NOT NULL DEFAULT 'DRAFT',
  source_file varchar(255),
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);

-- 20) 个人记忆
CREATE TABLE IF NOT EXISTS fe_ai_memory (
  id bigint NOT NULL,
  user_id bigint NOT NULL,
  category varchar(32) NOT NULL DEFAULT 'PREF',
  content varchar(1000) NOT NULL,
  enabled char(1) NOT NULL DEFAULT '1',
  source varchar(32) NOT NULL DEFAULT 'MANUAL',
  last_used_time timestamp,
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_ai_memory_user ON fe_ai_memory (tenant_id, user_id, enabled) WHERE del_flag = '0';

-- 21) 评测用例与结果
CREATE TABLE IF NOT EXISTS fe_ai_eval_case (
  id bigint NOT NULL,
  name varchar(128) NOT NULL,
  agent_id bigint NOT NULL,
  input_text text NOT NULL,
  expected_text varchar(1000) NOT NULL DEFAULT '',
  match_mode varchar(16) NOT NULL DEFAULT 'CONTAINS',
  enabled char(1) NOT NULL DEFAULT '1',
  tenant_id varchar(32) NOT NULL,
  del_flag char(1) NOT NULL DEFAULT '0',
  revision int NOT NULL DEFAULT 0,
  create_by bigint,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_by bigint,
  update_time timestamp,
  PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS fe_ai_eval_run (
  id bigint NOT NULL,
  case_id bigint NOT NULL,
  agent_id bigint NOT NULL,
  run_id bigint,
  answer text,
  passed char(1) NOT NULL DEFAULT '0',
  score numeric(6,2) NOT NULL DEFAULT 0,
  duration_ms int NOT NULL DEFAULT 0,
  total_tokens int NOT NULL DEFAULT 0,
  error_message varchar(500),
  tenant_id varchar(32) NOT NULL,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id)
);
CREATE INDEX IF NOT EXISTS idx_ai_eval_run_case ON fe_ai_eval_run (tenant_id, case_id, create_time DESC);