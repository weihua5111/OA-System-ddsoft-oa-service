-- ============================================================
-- 关联表单（MoreForm）表
-- 对应旧oa-jees...系统 formdesign FormDataMoreForm 表
--
-- 用途：记录流程实例与业务表单的关联关系
-- 说明：
--   - 实际业务表单数据存储在各业务系统的动态表中（不在流程库中）
--   - 本表仅记录"哪个流程实例关联了哪个表单"
--   - 支持 profile.moreForms 显示关联表单 tab 列表
--   - 支持 FormDetail 组件查询和保存关联信息
--
-- 数据库：PostgreSQL
-- 建表时间：2026-07-22
-- ============================================================

-- 如果表已存在则删除（仅用于开发环境初始化，正式环境请手动处理）
DROP TABLE IF EXISTS fe_wf_more_form;

-- 创建关联表单表
CREATE TABLE fe_wf_more_form (
    -- 主键（雪花算法ID）
    id BIGINT NOT NULL PRIMARY KEY,

    -- 流程实例ID（主业务键，用于关联当前运行的流程实例）
    inst_id VARCHAR(64) DEFAULT NULL,

    -- 流程定义ID（模型标识）
    proc_id VARCHAR(64) DEFAULT NULL,

    -- 步骤定义Key（Flowable taskDefinitionKey）
    step_id VARCHAR(64) DEFAULT NULL,

    -- 业务表单ID（来自表单设计器的 formId）
    form_id BIGINT DEFAULT NULL,

    -- 业务表单版本号
    form_version INT DEFAULT 1,

    -- 业务表单名称（用于 Tab 显示）
    form_name VARCHAR(255) DEFAULT NULL,

    -- 创建人ID
    create_user_id BIGINT DEFAULT NULL,

    -- 创建人姓名
    create_user_name VARCHAR(64) DEFAULT NULL,

    -- 创建时间
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    -- 更新时间
    update_time TIMESTAMP DEFAULT NULL,

    -- 删除标志: 0-正常, 1-已删除
    del_flag SMALLINT DEFAULT 0
);

-- 添加索引
CREATE INDEX idx_fe_wf_more_form_proc_step ON fe_wf_more_form (proc_id, step_id);
CREATE INDEX idx_fe_wf_more_form_form_id ON fe_wf_more_form (form_id);
CREATE INDEX idx_fe_wf_more_form_inst_id ON fe_wf_more_form (inst_id);
-- [LOW Issue#11] 复合索引：inst_id + create_time DESC，优化 ORDER BY 查询性能
CREATE INDEX idx_fe_wf_more_form_inst_time ON fe_wf_more_form (inst_id, create_time DESC);

-- 添加注释
COMMENT ON TABLE fe_wf_more_form IS '关联表单表-记录流程实例与业务表单的关联关系';
COMMENT ON COLUMN fe_wf_more_form.id IS '主键ID';
COMMENT ON COLUMN fe_wf_more_form.inst_id IS '流程实例ID';
COMMENT ON COLUMN fe_wf_more_form.proc_id IS '流程定义ID';
COMMENT ON COLUMN fe_wf_more_form.step_id IS '步骤定义Key';
COMMENT ON COLUMN fe_wf_more_form.form_id IS '业务表单ID';
COMMENT ON COLUMN fe_wf_more_form.form_version IS '业务表单版本号';
COMMENT ON COLUMN fe_wf_more_form.form_name IS '业务表单名称';
COMMENT ON COLUMN fe_wf_more_form.create_user_id IS '创建人ID';
COMMENT ON COLUMN fe_wf_more_form.create_user_name IS '创建人姓名';
COMMENT ON COLUMN fe_wf_more_form.create_time IS '创建时间';
COMMENT ON COLUMN fe_wf_more_form.update_time IS '更新时间';
COMMENT ON COLUMN fe_wf_more_form.del_flag IS '删除标志: 0-正常, 1-已删除';
