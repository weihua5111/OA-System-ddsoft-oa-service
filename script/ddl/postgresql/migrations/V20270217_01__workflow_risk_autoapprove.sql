-- 流程超级智能化：风险动态路由策略 + 低风险直通记录（additive，不改存量表）
CREATE TABLE IF NOT EXISTS fe_wf_auto_approve_policy (
  id bigserial PRIMARY KEY,
  tenant_id bigint NOT NULL DEFAULT 0,
  form_key varchar(64) NOT NULL DEFAULT '*',
  enabled boolean NOT NULL DEFAULT true,
  amount_threshold numeric(18,2) NOT NULL DEFAULT 3000,
  sampling_rate numeric(5,4) NOT NULL DEFAULT 0.10,
  rollback_window_hours integer NOT NULL DEFAULT 24,
  policy_version varchar(32) NOT NULL DEFAULT 'smart-route-v1',
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uk_wf_auto_approve_policy UNIQUE (tenant_id, form_key)
);
CREATE TABLE IF NOT EXISTS fe_wf_auto_approve_record (
  id bigserial PRIMARY KEY,
  record_id varchar(64) NOT NULL,
  tenant_id bigint NOT NULL,
  task_id varchar(64) NOT NULL,
  instance_id varchar(64),
  form_key varchar(64),
  applicant_id varchar(64),
  amount numeric(18,2),
  risk_level varchar(16),
  risk_score numeric(6,2),
  decision varchar(24) NOT NULL,
  policy_version varchar(32),
  sampled boolean NOT NULL DEFAULT false,
  block_reasons text,
  status varchar(24) NOT NULL DEFAULT 'AUTO_APPROVED',
  reason varchar(500),
  created_by varchar(64),
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uk_wf_auto_approve_task UNIQUE (tenant_id, task_id)
);
CREATE INDEX IF NOT EXISTS idx_wf_auto_approve_record_tenant_status ON fe_wf_auto_approve_record (tenant_id, status);
