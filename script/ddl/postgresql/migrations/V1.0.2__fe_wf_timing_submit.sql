-- ================================================================
-- FlowEngine 定时提交表 DDL (PostgreSQL)
-- 创建日期: 2026-05-04
-- 说明: 定时提交记录表 flow_timing_submit
-- ================================================================

-- 1. 创建定时提交记录表
CREATE TABLE IF NOT EXISTS flow_timing_submit (
    id VARCHAR(64) PRIMARY KEY,
    inst_id VARCHAR(64),
    task_id VARCHAR(64),
    step_id VARCHAR(64),
    proc_id VARCHAR(64),
    user_id VARCHAR(64),
    login_name VARCHAR(100),
    opinion TEXT,
    result VARCHAR(20),
    submit_time TIMESTAMP WITH TIME ZONE,
    status VARCHAR(20) DEFAULT 'pending',
    execute_time TIMESTAMP WITH TIME ZONE,
    fail_reason TEXT,
    retry_count INTEGER DEFAULT 0,
    create_time TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP WITH TIME ZONE,
    tenant_id VARCHAR(64),
    del_flag INTEGER DEFAULT 0
);

-- 2. 创建索引
CREATE INDEX IF NOT EXISTS idx_timing_submit_status ON flow_timing_submit(status);
CREATE INDEX IF NOT EXISTS idx_timing_submit_user ON flow_timing_submit(user_id);
CREATE INDEX IF NOT EXISTS idx_timing_submit_task ON flow_timing_submit(task_id);
CREATE INDEX IF NOT EXISTS idx_timing_submit_inst ON flow_timing_submit(inst_id);
CREATE INDEX IF NOT EXISTS idx_timing_submit_del ON flow_timing_submit(del_flag);

-- 3. 添加注释
COMMENT ON TABLE flow_timing_submit IS '定时提交记录表';
COMMENT ON COLUMN flow_timing_submit.id IS '主键ID';
COMMENT ON COLUMN flow_timing_submit.inst_id IS '流程实例ID';
COMMENT ON COLUMN flow_timing_submit.task_id IS '任务ID';
COMMENT ON COLUMN flow_timing_submit.step_id IS '步骤ID';
COMMENT ON COLUMN flow_timing_submit.proc_id IS '流程定义ID';
COMMENT ON COLUMN flow_timing_submit.user_id IS '提交人用户ID';
COMMENT ON COLUMN flow_timing_submit.login_name IS '提交人登录名';
COMMENT ON COLUMN flow_timing_submit.opinion IS '审批意见';
COMMENT ON COLUMN flow_timing_submit.result IS '提交结果: pass=通过, reject=驳回';
COMMENT ON COLUMN flow_timing_submit.submit_time IS '定时提交时间';
COMMENT ON COLUMN flow_timing_submit.status IS '状态: pending=待执行, executing=执行中, completed=已完成, cancelled=已取消, failed=失败';
COMMENT ON COLUMN flow_timing_submit.execute_time IS '执行时间';
COMMENT ON COLUMN flow_timing_submit.fail_reason IS '失败原因';
COMMENT ON COLUMN flow_timing_submit.retry_count IS '重试次数';
COMMENT ON COLUMN flow_timing_submit.create_time IS '创建时间';
COMMENT ON COLUMN flow_timing_submit.update_time IS '更新时间';
COMMENT ON COLUMN flow_timing_submit.tenant_id IS '租户ID';
COMMENT ON COLUMN flow_timing_submit.del_flag IS '删除标志: 0=未删除, 1=已删除';
