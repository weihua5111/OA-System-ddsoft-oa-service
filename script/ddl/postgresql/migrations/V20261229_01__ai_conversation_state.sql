-- 会话跨轮变量持久化（对话变量 + 条件/并行 reducers）
CREATE TABLE IF NOT EXISTS fe_ai_conversation_state (
  conversation_id bigint NOT NULL,
  tenant_id varchar(32) NOT NULL,
  variables_json text NOT NULL DEFAULT '{}',
  revision int NOT NULL DEFAULT 1,
  update_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (conversation_id)
);
CREATE INDEX IF NOT EXISTS idx_ai_conv_state_tenant ON fe_ai_conversation_state (tenant_id);
