-- 20261227-chenweihua AI 智能体平台补全：提示词版本、自动化重试与归档
ALTER TABLE fe_ai_prompt ADD COLUMN IF NOT EXISTS current_version int NOT NULL DEFAULT 0;

CREATE TABLE IF NOT EXISTS fe_ai_prompt_version (
    id bigint PRIMARY KEY,
    prompt_id bigint NOT NULL,
    version_no int NOT NULL,
    content text,
    variables text,
    tags varchar(255) NOT NULL DEFAULT '',
    change_note varchar(255) NOT NULL DEFAULT '',
    tenant_id varchar(32) NOT NULL DEFAULT '000000',
    create_by bigint,
    del_flag char(1) NOT NULL DEFAULT '0',
    create_time timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_ai_prompt_version_no ON fe_ai_prompt_version (tenant_id, prompt_id, version_no);
CREATE INDEX IF NOT EXISTS idx_ai_prompt_version_prompt ON fe_ai_prompt_version (tenant_id, prompt_id, create_time DESC);

ALTER TABLE fe_ai_automation ADD COLUMN IF NOT EXISTS max_retries int NOT NULL DEFAULT 3;
ALTER TABLE fe_ai_automation ADD COLUMN IF NOT EXISTS retry_count int NOT NULL DEFAULT 0;
ALTER TABLE fe_ai_automation ADD COLUMN IF NOT EXISTS archived char(1) NOT NULL DEFAULT '0';
ALTER TABLE fe_ai_automation ADD COLUMN IF NOT EXISTS next_retry_time timestamp;

CREATE INDEX IF NOT EXISTS idx_ai_automation_due ON fe_ai_automation (tenant_id, archived, status, next_run_time);
CREATE INDEX IF NOT EXISTS idx_ai_run_create_time ON fe_ai_run (tenant_id, create_time);