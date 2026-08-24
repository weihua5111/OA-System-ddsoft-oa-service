-- ================================================================
-- 流程退回功能数据库 DDL (PostgreSQL)
-- 创建日期: 2026-04-20
-- 说明: 退回记录表 fe_wf_inst_back
-- ================================================================

-- 1. 创建流程退回记录表
CREATE TABLE IF NOT EXISTS fe_wf_inst_back (
    id BIGSERIAL PRIMARY KEY,
    inst_id VARCHAR(64) NOT NULL COMMENT '实例ID',
    from_step_id VARCHAR(64) NOT NULL COMMENT '退回来源步骤ID',
    from_step_name VARCHAR(100) NOT NULL COMMENT '退回来源步骤名称',
    from_user_id VARCHAR(64) NOT NULL COMMENT '退回人ID',
    from_user_name VARCHAR(100) COMMENT '退回人姓名',
    to_step_id VARCHAR(64) NOT NULL COMMENT '退回目标步骤ID',
    to_step_name VARCHAR(100) NOT NULL COMMENT '退回目标步骤名称',
    to_user_id VARCHAR(64) NOT NULL COMMENT '退回目标用户ID',
    to_user_name VARCHAR(100) COMMENT '退回目标用户姓名',
    back_time TIMESTAMP NOT NULL COMMENT '退回时间',
    to_task_id VARCHAR(64) COMMENT '退回后创建的任务ID',
    back_type INTEGER DEFAULT 0 COMMENT '退回类型: 1-退回发起人, 2-退回上一步, 3-退回指定步骤',
    opinion TEXT COMMENT '退回意见',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
);

-- 2. 创建索引
CREATE INDEX IF NOT EXISTS idx_fe_wf_inst_back_inst_id ON fe_wf_inst_back(inst_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_inst_back_to_user_id ON fe_wf_inst_back(to_user_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_inst_back_back_time ON fe_wf_inst_back(back_time);

-- 3. 添加注释
COMMENT ON TABLE fe_wf_inst_back IS '流程实例退回记录表';
COMMENT ON COLUMN fe_wf_inst_back.inst_id IS '流程实例ID';
COMMENT ON COLUMN fe_wf_inst_back.from_step_id IS '退回来源步骤定义Key';
COMMENT ON COLUMN fe_wf_inst_back.from_step_name IS '退回来源步骤名称';
COMMENT ON COLUMN fe_wf_inst_back.from_user_id IS '退回操作人ID';
COMMENT ON COLUMN fe_wf_inst_back.from_user_name IS '退回操作人姓名';
COMMENT ON COLUMN fe_wf_inst_back.to_step_id IS '退回目标步骤定义Key';
COMMENT ON COLUMN fe_wf_inst_back.to_step_name IS '退回目标步骤名称';
COMMENT ON COLUMN fe_wf_inst_back.to_user_id IS '退回目标用户ID';
COMMENT ON COLUMN fe_wf_inst_back.to_user_name IS '退回目标用户姓名';
COMMENT ON COLUMN fe_wf_inst_back.back_time IS '退回时间';
COMMENT ON COLUMN fe_wf_inst_back.to_task_id IS '退回后新创建的任务ID';
COMMENT ON COLUMN fe_wf_inst_back.back_type IS '退回类型: 1-退回发起人, 2-退回上一步, 3-退回指定步骤';
COMMENT ON COLUMN fe_wf_inst_back.opinion IS '退回意见/驳回原因';

-- ================================================================
-- 流程退回记录表 (兼容j系统 oa_instinfo_back)
-- ================================================================
-- 旧表名: oa_instinfo_back
-- 新表名: fe_wf_inst_back
-- 字段对应关系:
--   id -> id
--   instid -> inst_id
--   from_step_id -> from_step_id
--   from_step_name -> from_step_name
--   from_user_id -> from_user_id
--   to_step_id -> to_step_id
--   to_step_name -> to_step_name
--   to_user_id -> to_user_id
--   back_time -> back_time
--   to_task_id -> to_task_id
-- ================================================================

-- ================================================================
-- 历史任务表 (用于查询流程历史, 支持退回功能)
-- ================================================================
CREATE TABLE IF NOT EXISTS fe_wf_historic_task (
    id BIGSERIAL PRIMARY KEY,
    historic_task_id VARCHAR(64) NOT NULL UNIQUE COMMENT '历史任务ID',
    inst_id VARCHAR(64) NOT NULL COMMENT '流程实例ID',
    proc_def_id VARCHAR(64) COMMENT '流程定义ID',
    task_definition_key VARCHAR(64) COMMENT '任务定义Key',
    task_name VARCHAR(200) COMMENT '任务名称',
    assignee VARCHAR(64) COMMENT '办理人ID',
    start_time TIMESTAMP COMMENT '开始时间',
    end_time TIMESTAMP COMMENT '结束时间',
    delete_reason VARCHAR(500) COMMENT '删除原因',
    proc_key VARCHAR(100) COMMENT '流程定义Key',
    step_id VARCHAR(64) COMMENT '步骤ID',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
);

CREATE INDEX IF NOT EXISTS idx_fe_wf_historic_task_inst_id ON fe_wf_historic_task(inst_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_historic_task_assignee ON fe_wf_historic_task(assignee);
CREATE INDEX IF NOT EXISTS idx_fe_wf_historic_task_task_def_key ON fe_wf_historic_task(task_definition_key);

COMMENT ON TABLE fe_wf_historic_task IS '历史任务表';
COMMENT ON COLUMN fe_wf_historic_task.historic_task_id IS 'Flowable历史任务ID';
COMMENT ON COLUMN fe_wf_historic_task.inst_id IS '流程实例ID';
COMMENT ON COLUMN fe_wf_historic_task.task_definition_key IS '任务定义Key(节点ID)';
