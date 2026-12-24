-- 20261228-chenweihua：配置模型前的功能对齐补齐
-- 1) 智能体输出敏感信息脱敏开关（默认开启）
ALTER TABLE fe_ai_agent ADD COLUMN IF NOT EXISTS output_safety char(1) NOT NULL DEFAULT '1';

-- 2) 技能评审备注（提交审核 / 通过 / 驳回）
ALTER TABLE fe_ai_skill ADD COLUMN IF NOT EXISTS review_note varchar(500) NOT NULL DEFAULT '';

-- 3) 评测批次与智能体版本，用于固定版本批量回归与版本对比
ALTER TABLE fe_ai_eval_run ADD COLUMN IF NOT EXISTS agent_version_id bigint;
ALTER TABLE fe_ai_eval_run ADD COLUMN IF NOT EXISTS batch_id varchar(40);
CREATE INDEX IF NOT EXISTS idx_ai_eval_run_batch ON fe_ai_eval_run (tenant_id, agent_id, batch_id);
CREATE INDEX IF NOT EXISTS idx_ai_eval_run_agent ON fe_ai_eval_run (tenant_id, agent_id, id DESC);

-- 4) 运行/审批高频查询索引（按用户、时间、状态）
CREATE INDEX IF NOT EXISTS idx_ai_run_tenant_user_time ON fe_ai_run (tenant_id, user_id, create_time DESC);
CREATE INDEX IF NOT EXISTS idx_ai_run_tenant_agent_time ON fe_ai_run (tenant_id, agent_id, create_time DESC);
CREATE INDEX IF NOT EXISTS idx_ai_approval_tenant_status ON fe_ai_approval (tenant_id, status, create_time DESC);