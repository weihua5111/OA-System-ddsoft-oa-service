-- 流程超级智能化：审批后执行消费者账本（additive）
CREATE TABLE IF NOT EXISTS fe_wf_post_action (
  id bigserial PRIMARY KEY,
  tenant_id bigint NOT NULL,
  instance_id varchar(64) NOT NULL,
  task_id varchar(64),
  action_type varchar(32) NOT NULL,
  idempotency_key varchar(160) NOT NULL,
  status varchar(16) NOT NULL DEFAULT 'PENDING',
  retries integer NOT NULL DEFAULT 0,
  detail text,
  payload text,
  create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  update_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uk_wf_post_action_idem UNIQUE (tenant_id, idempotency_key)
);
CREATE INDEX IF NOT EXISTS idx_wf_post_action_tenant_instance ON fe_wf_post_action (tenant_id, instance_id);
