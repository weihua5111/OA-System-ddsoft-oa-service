-- AI 自动化多实例调度租约与重试幂等键
-- lease_owner/lease_until：多实例原子抢占到期任务，租约到期后可被其他实例接管
-- run_key：单次计划执行（含重试链）的稳定幂等键，成功后清空，供 HTTP/MCP 等写操作传递 Idempotency-Key
ALTER TABLE fe_ai_automation ADD COLUMN IF NOT EXISTS lease_owner varchar(128);
ALTER TABLE fe_ai_automation ADD COLUMN IF NOT EXISTS lease_until timestamp;
ALTER TABLE fe_ai_automation ADD COLUMN IF NOT EXISTS run_key varchar(128);

CREATE INDEX IF NOT EXISTS idx_ai_automation_lease
    ON fe_ai_automation (status, next_run_time, lease_until)
    WHERE del_flag = '0';