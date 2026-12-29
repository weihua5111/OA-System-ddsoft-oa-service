-- ============================================================================
-- Agent Runtime（/workai/assistant/runs）持久化补齐（V20261231_02）
-- 约定：全部为 additive & nullable（或带默认值）改动，兼容既有对话/审批数据；
--       复用 fe_ai_run / fe_ai_run_step / fe_ai_approval 单一账本，新增事件表 fe_ai_run_event。
-- ============================================================================

-- 1) 运行事件日志（SSE 断线重放 / Last-Event-ID 持久化）
CREATE TABLE IF NOT EXISTS fe_ai_run_event (
  id bigint NOT NULL,
  run_id bigint NOT NULL,
  seq int NOT NULL,
  event_type varchar(40) NOT NULL,
  payload_json text,
  tenant_id varchar(32) NOT NULL,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id)
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_ai_run_event_run_seq ON fe_ai_run_event (run_id, seq);
CREATE INDEX IF NOT EXISTS idx_ai_run_event_tenant_run_seq ON fe_ai_run_event (tenant_id, run_id, seq);

-- 2) fe_ai_run 补齐 Agent Runtime 列
ALTER TABLE fe_ai_run ADD COLUMN IF NOT EXISTS run_code varchar(64);
ALTER TABLE fe_ai_run ADD COLUMN IF NOT EXISTS agent_code varchar(64);
ALTER TABLE fe_ai_run ADD COLUMN IF NOT EXISTS run_mode varchar(16);
ALTER TABLE fe_ai_run ADD COLUMN IF NOT EXISTS client varchar(64);
ALTER TABLE fe_ai_run ADD COLUMN IF NOT EXISTS client_request_id varchar(128);
ALTER TABLE fe_ai_run ADD COLUMN IF NOT EXISTS context_json text;
ALTER TABLE fe_ai_run ADD COLUMN IF NOT EXISTS plan_json text;
ALTER TABLE fe_ai_run ADD COLUMN IF NOT EXISTS pending_proposal_json text;
ALTER TABLE fe_ai_run ADD COLUMN IF NOT EXISTS meta_json text;
ALTER TABLE fe_ai_run ADD COLUMN IF NOT EXISTS summary text;
ALTER TABLE fe_ai_run ADD COLUMN IF NOT EXISTS error_code varchar(64);
ALTER TABLE fe_ai_run ADD COLUMN IF NOT EXISTS error_retryable char(1) NOT NULL DEFAULT '0';
ALTER TABLE fe_ai_run ADD COLUMN IF NOT EXISTS next_seq int NOT NULL DEFAULT 0;

CREATE UNIQUE INDEX IF NOT EXISTS uk_ai_run_code ON fe_ai_run (tenant_id, run_code) WHERE run_code IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uk_ai_run_client_request
  ON fe_ai_run (tenant_id, user_id, client_request_id) WHERE client_request_id IS NOT NULL;

-- 3) fe_ai_approval 补齐 Agent Runtime 确认/审批列（复用单一审批台账）
ALTER TABLE fe_ai_approval ADD COLUMN IF NOT EXISTS run_code varchar(64);
ALTER TABLE fe_ai_approval ADD COLUMN IF NOT EXISTS step_id varchar(32);
ALTER TABLE fe_ai_approval ADD COLUMN IF NOT EXISTS proposal_id varchar(64);
ALTER TABLE fe_ai_approval ADD COLUMN IF NOT EXISTS idempotency_key varchar(160);
ALTER TABLE fe_ai_approval ADD COLUMN IF NOT EXISTS risk varchar(8);
ALTER TABLE fe_ai_approval ADD COLUMN IF NOT EXISTS required_approvals int NOT NULL DEFAULT 1;
ALTER TABLE fe_ai_approval ADD COLUMN IF NOT EXISTS review_round int NOT NULL DEFAULT 0;
ALTER TABLE fe_ai_approval ADD COLUMN IF NOT EXISTS approver_ids varchar(255);
ALTER TABLE fe_ai_approval ADD COLUMN IF NOT EXISTS confirmed_by bigint;
ALTER TABLE fe_ai_approval ADD COLUMN IF NOT EXISTS confirmed_at timestamp;
ALTER TABLE fe_ai_approval ADD COLUMN IF NOT EXISTS result_action_trace_id varchar(128);

CREATE INDEX IF NOT EXISTS idx_ai_approval_run_code ON fe_ai_approval (tenant_id, run_code);
