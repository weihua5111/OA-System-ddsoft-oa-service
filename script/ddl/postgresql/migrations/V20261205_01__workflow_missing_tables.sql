-- ================================================================
-- 门户图集与表单预警缺失表补齐
-- 生成日期: 2026-12-05
-- 来源：PO（含继承链）+ Mapper 注解 SQL + 现有库同名列类型惯例
-- 范围：前端 oa-web 实际在调的功能所依赖、但库中不存在的表
-- ================================================================

-- fe_workflow_stamp（PO: flowengine-workflow-infrastructure\src\main\java\org\flowengine\workflow\infrastructure\workflow\persistence\WorkflowStampPO.java）
CREATE TABLE IF NOT EXISTS fe_workflow_stamp (
    id BIGINT PRIMARY KEY,
    user_id BIGINT,
    stamp_name VARCHAR(100),
    stamp_path VARCHAR(255),
    stamp_type VARCHAR(64),
    is_default SMALLINT,
    width INTEGER,
    height INTEGER,
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    del_flag CHAR(1)
);
COMMENT ON COLUMN fe_workflow_stamp.user_id IS '用户ID';
COMMENT ON COLUMN fe_workflow_stamp.stamp_name IS '印章名称';
COMMENT ON COLUMN fe_workflow_stamp.stamp_path IS '印章图片路径';
COMMENT ON COLUMN fe_workflow_stamp.stamp_type IS '印章类型: PERSONAL-个人, COMPANY-公司';
COMMENT ON COLUMN fe_workflow_stamp.is_default IS '是否默认: 0-否, 1-是';
COMMENT ON COLUMN fe_workflow_stamp.width IS '宽度';
COMMENT ON COLUMN fe_workflow_stamp.height IS '高度';
COMMENT ON COLUMN fe_workflow_stamp.create_time IS '创建时间';
COMMENT ON COLUMN fe_workflow_stamp.update_time IS '更新时间';
COMMENT ON COLUMN fe_workflow_stamp.del_flag IS '删除标志: 0-正常, 1-已删除';

-- fe_workflow_stamp_usage（PO: flowengine-workflow-infrastructure\src\main\java\org\flowengine\workflow\infrastructure\workflow\persistence\WorkflowStampUsagePO.java）
CREATE TABLE IF NOT EXISTS fe_workflow_stamp_usage (
    id BIGINT PRIMARY KEY,
    stamp_id BIGINT,
    inst_id VARCHAR(64),
    step_id VARCHAR(64),
    stamp_x INTEGER,
    stamp_y INTEGER,
    stamp_page INTEGER,
    user_id BIGINT,
    create_time TIMESTAMP,
    del_flag CHAR(1)
);
COMMENT ON COLUMN fe_workflow_stamp_usage.stamp_id IS '印章ID';
COMMENT ON COLUMN fe_workflow_stamp_usage.inst_id IS '流程实例ID';
COMMENT ON COLUMN fe_workflow_stamp_usage.step_id IS '步骤ID';
COMMENT ON COLUMN fe_workflow_stamp_usage.stamp_x IS 'X坐标';
COMMENT ON COLUMN fe_workflow_stamp_usage.stamp_y IS 'Y坐标';
COMMENT ON COLUMN fe_workflow_stamp_usage.stamp_page IS '页码';
COMMENT ON COLUMN fe_workflow_stamp_usage.user_id IS '使用人ID';
COMMENT ON COLUMN fe_workflow_stamp_usage.create_time IS '创建时间';
COMMENT ON COLUMN fe_workflow_stamp_usage.del_flag IS '删除标志: 0-正常, 1-已删除';

-- fe_workflow_bookmark（PO: flowengine-workflow-infrastructure\src\main\java\org\flowengine\workflow\infrastructure\workflow\persistence\WorkflowBookmarkPO.java）
CREATE TABLE IF NOT EXISTS fe_workflow_bookmark (
    id BIGINT PRIMARY KEY,
    inst_id VARCHAR(64),
    proc_id VARCHAR(64),
    user_id BIGINT,
    bookmark_name VARCHAR(255),
    bookmark_url VARCHAR(255),
    bookmark_type VARCHAR(255),
    description TEXT,
    del_flag CHAR(1),
    create_time TIMESTAMP,
    update_time TIMESTAMP
);
COMMENT ON COLUMN fe_workflow_bookmark.inst_id IS '流程实例ID';
COMMENT ON COLUMN fe_workflow_bookmark.proc_id IS '流程定义ID';
COMMENT ON COLUMN fe_workflow_bookmark.user_id IS '用户ID';
COMMENT ON COLUMN fe_workflow_bookmark.bookmark_name IS '书签名称';
COMMENT ON COLUMN fe_workflow_bookmark.bookmark_url IS '书签URL';
COMMENT ON COLUMN fe_workflow_bookmark.bookmark_type IS '书签类型: FLOW/PROCESS/FORM';
COMMENT ON COLUMN fe_workflow_bookmark.description IS '描述';
COMMENT ON COLUMN fe_workflow_bookmark.del_flag IS '删除标志: 0-正常, 1-已删除';
COMMENT ON COLUMN fe_workflow_bookmark.create_time IS '创建时间';
COMMENT ON COLUMN fe_workflow_bookmark.update_time IS '更新时间';

-- fe_workflow_badge（PO: flowengine-workflow-infrastructure\src\main\java\org\flowengine\workflow\infrastructure\workflow\persistence\WorkflowBadgePO.java）
CREATE TABLE IF NOT EXISTS fe_workflow_badge (
    id BIGINT PRIMARY KEY,
    proc_id VARCHAR(64),
    user_id BIGINT,
    todo_count INTEGER,
    done_count INTEGER,
    cc_count INTEGER,
    total_count INTEGER,
    update_time TIMESTAMP,
    del_flag CHAR(1)
);
COMMENT ON COLUMN fe_workflow_badge.proc_id IS '流程定义ID';
COMMENT ON COLUMN fe_workflow_badge.user_id IS '用户ID';
COMMENT ON COLUMN fe_workflow_badge.todo_count IS '待办数量';
COMMENT ON COLUMN fe_workflow_badge.done_count IS '已办数量';
COMMENT ON COLUMN fe_workflow_badge.cc_count IS '抄送数量';
COMMENT ON COLUMN fe_workflow_badge.total_count IS '总数量';
COMMENT ON COLUMN fe_workflow_badge.update_time IS '更新时间';

-- fe_workflow_quick_opinion（PO: flowengine-workflow-infrastructure\src\main\java\org\flowengine\workflow\infrastructure\workflow\persistence\WorkflowQuickOpinionPO.java）
CREATE TABLE IF NOT EXISTS fe_workflow_quick_opinion (
    id BIGINT PRIMARY KEY,
    user_id BIGINT,
    group_id VARCHAR(64),
    opinion_text VARCHAR(255),
    sort_order INTEGER,
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    del_flag CHAR(1)
);
COMMENT ON COLUMN fe_workflow_quick_opinion.user_id IS '用户ID';
COMMENT ON COLUMN fe_workflow_quick_opinion.group_id IS '分组ID';
COMMENT ON COLUMN fe_workflow_quick_opinion.opinion_text IS '意见文本';
COMMENT ON COLUMN fe_workflow_quick_opinion.sort_order IS '排序';
COMMENT ON COLUMN fe_workflow_quick_opinion.create_time IS '创建时间';
COMMENT ON COLUMN fe_workflow_quick_opinion.update_time IS '更新时间';

-- fe_workflow_quick_opinion_group（PO: flowengine-workflow-infrastructure\src\main\java\org\flowengine\workflow\infrastructure\workflow\persistence\WorkflowQuickOpinionGroupPO.java）
CREATE TABLE IF NOT EXISTS fe_workflow_quick_opinion_group (
    id BIGINT PRIMARY KEY,
    user_id BIGINT,
    group_name VARCHAR(64),
    sort_order INTEGER,
    create_time TIMESTAMP,
    del_flag CHAR(1)
);
COMMENT ON COLUMN fe_workflow_quick_opinion_group.user_id IS '用户ID';
COMMENT ON COLUMN fe_workflow_quick_opinion_group.group_name IS '分组名称';
COMMENT ON COLUMN fe_workflow_quick_opinion_group.sort_order IS '排序';
COMMENT ON COLUMN fe_workflow_quick_opinion_group.create_time IS '创建时间';

-- fe_workflow_opinion_score（PO: flowengine-workflow-infrastructure\src\main\java\org\flowengine\workflow\infrastructure\workflow\persistence\OpinionScorePO.java）
CREATE TABLE IF NOT EXISTS fe_workflow_opinion_score (
    id BIGINT PRIMARY KEY,
    opinion_id VARCHAR(64),
    user_id BIGINT,
    user_name VARCHAR(100),
    score NUMERIC(20,4),
    score_type VARCHAR(255),
    create_time TIMESTAMP,
    del_flag CHAR(1)
);
COMMENT ON COLUMN fe_workflow_opinion_score.opinion_id IS '意见ID';
COMMENT ON COLUMN fe_workflow_opinion_score.user_id IS '评分用户ID';
COMMENT ON COLUMN fe_workflow_opinion_score.user_name IS '评分用户名称';
COMMENT ON COLUMN fe_workflow_opinion_score.score IS '评分星级(1-5)';
COMMENT ON COLUMN fe_workflow_opinion_score.score_type IS '评分类型: STAR-星级, LIKE-点赞';
COMMENT ON COLUMN fe_workflow_opinion_score.create_time IS '评分时间';
COMMENT ON COLUMN fe_workflow_opinion_score.del_flag IS '删除标志: 0-正常, 1-已删除';

-- fe_workflow_related_data（PO: flowengine-workflow-infrastructure\src\main\java\org\flowengine\workflow\infrastructure\workflow\persistence\WorkflowRelatedDataPO.java）
CREATE TABLE IF NOT EXISTS fe_workflow_related_data (
    id BIGINT PRIMARY KEY,
    inst_id VARCHAR(64),
    step_id VARCHAR(64),
    data_type VARCHAR(50),
    data_key VARCHAR(255),
    data_value TEXT,
    create_user BIGINT,
    create_time TIMESTAMP,
    del_flag CHAR(1)
);
COMMENT ON COLUMN fe_workflow_related_data.inst_id IS '流程实例ID';
COMMENT ON COLUMN fe_workflow_related_data.step_id IS '步骤ID';
COMMENT ON COLUMN fe_workflow_related_data.data_type IS '数据类型: FLOW/BOOKMARK/ATTACHMENT/OTHER';
COMMENT ON COLUMN fe_workflow_related_data.data_key IS '数据键';
COMMENT ON COLUMN fe_workflow_related_data.data_value IS '数据值(JSON)';
COMMENT ON COLUMN fe_workflow_related_data.create_user IS '创建人';
COMMENT ON COLUMN fe_workflow_related_data.create_time IS '创建时间';

-- fe_wf_step_operation_config（PO: flowengine-workflow-infrastructure\src\main\java\org\flowengine\workflow\infrastructure\workflow\persistence\step\StepOperationConfigPO.java）
CREATE TABLE IF NOT EXISTS fe_wf_step_operation_config (
    config_id BIGINT PRIMARY KEY,
    step_id VARCHAR(64),
    definition_id VARCHAR(64),
    proc_id VARCHAR(64),
    operation_type VARCHAR(32),
    operation_code VARCHAR(255),
    operation_name VARCHAR(256),
    is_enabled CHAR(1),
    permission_type VARCHAR(20),
    permission_value VARCHAR(255),
    config_params TEXT,
    sort_order INTEGER,
    create_by VARCHAR(64),
    create_time TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP,
    del_flag CHAR(1),
    remark VARCHAR(500)
);
COMMENT ON COLUMN fe_wf_step_operation_config.config_id IS '主键ID - 雪花算法生成';
COMMENT ON COLUMN fe_wf_step_operation_config.step_id IS '步骤ID';
COMMENT ON COLUMN fe_wf_step_operation_config.definition_id IS '流程定义ID';
COMMENT ON COLUMN fe_wf_step_operation_config.proc_id IS '流程实例ID';
COMMENT ON COLUMN fe_wf_step_operation_config.operation_type IS '操作类型: COMPLETE-完成, REJECT-驳回, REJECT_TO_STEP-驳回到步骤
WITHDRAW-撤回, DELEGATE-委托, TRANSFER-转交, ADD_SIGN-加签,
REMOVE_SIGN-减签, FORWARD-转发, CC-抄送, URGENT-催办, PRINT-打印等';
COMMENT ON COLUMN fe_wf_step_operation_config.operation_code IS '操作编码';
COMMENT ON COLUMN fe_wf_step_operation_config.operation_name IS '操作名称';
COMMENT ON COLUMN fe_wf_step_operation_config.is_enabled IS '是否启用: 0-禁用, 1-启用';
COMMENT ON COLUMN fe_wf_step_operation_config.permission_type IS '权限类型: ALL-所有人, SPECIFIC-指定人, ROLE-角色, DEPARTMENT-部门';
COMMENT ON COLUMN fe_wf_step_operation_config.permission_value IS '权限值（根据permissionType存储用户ID/角色ID/部门ID等）';
COMMENT ON COLUMN fe_wf_step_operation_config.config_params IS '配置参数(JSON格式存储额外配置)';
COMMENT ON COLUMN fe_wf_step_operation_config.sort_order IS '排序号';
COMMENT ON COLUMN fe_wf_step_operation_config.create_by IS '创建人';
COMMENT ON COLUMN fe_wf_step_operation_config.create_time IS '创建时间';
COMMENT ON COLUMN fe_wf_step_operation_config.update_by IS '更新人';
COMMENT ON COLUMN fe_wf_step_operation_config.update_time IS '更新时间';
COMMENT ON COLUMN fe_wf_step_operation_config.del_flag IS '删除标志: 0-未删除, 1-已删除';
COMMENT ON COLUMN fe_wf_step_operation_config.remark IS '备注';

-- fe_wf_stepsetting_ueditor（PO: flowengine-workflow-infrastructure\src\main\java\org\flowengine\workflow\infrastructure\workflow\persistence\StepsettingUeditorPO.java）
CREATE TABLE IF NOT EXISTS fe_wf_stepsetting_ueditor (
    id BIGINT PRIMARY KEY,
    proc_id VARCHAR(64),
    step_id VARCHAR(64),
    form_editor_id VARCHAR(255),
    editor_type VARCHAR(64),
    required INTEGER,
    sort INTEGER,
    create_time TIMESTAMP,
    del_flag CHAR(1)
);
COMMENT ON COLUMN fe_wf_stepsetting_ueditor.proc_id IS '流程ID';
COMMENT ON COLUMN fe_wf_stepsetting_ueditor.step_id IS '步骤ID';
COMMENT ON COLUMN fe_wf_stepsetting_ueditor.form_editor_id IS '表单编辑器ID';
COMMENT ON COLUMN fe_wf_stepsetting_ueditor.editor_type IS '编辑器类型';
COMMENT ON COLUMN fe_wf_stepsetting_ueditor.required IS '是否必填: 0-否, 1-是';
COMMENT ON COLUMN fe_wf_stepsetting_ueditor.sort IS '排序';
COMMENT ON COLUMN fe_wf_stepsetting_ueditor.create_time IS '创建时间';
COMMENT ON COLUMN fe_wf_stepsetting_ueditor.del_flag IS '删除标志: 0-正常, 1-已删除';

-- fe_workflow_work_name_expression（PO: flowengine-workflow-infrastructure\src\main\java\org\flowengine\workflow\infrastructure\workflow\persistence\WorkflowWorkNameExpressionPO.java）
CREATE TABLE IF NOT EXISTS fe_workflow_work_name_expression (
    id BIGINT PRIMARY KEY,
    proc_id VARCHAR(64),
    expression_text VARCHAR(255),
    expression_name VARCHAR(255),
    is_default SMALLINT,
    create_user BIGINT,
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    del_flag CHAR(1)
);
COMMENT ON COLUMN fe_workflow_work_name_expression.proc_id IS '流程定义ID';
COMMENT ON COLUMN fe_workflow_work_name_expression.expression_text IS '表达式文本';
COMMENT ON COLUMN fe_workflow_work_name_expression.expression_name IS '表达式名称';
COMMENT ON COLUMN fe_workflow_work_name_expression.is_default IS '是否默认';
COMMENT ON COLUMN fe_workflow_work_name_expression.create_user IS '创建人';
COMMENT ON COLUMN fe_workflow_work_name_expression.create_time IS '创建时间';
COMMENT ON COLUMN fe_workflow_work_name_expression.update_time IS '更新时间';

-- fe_workflow_step_definition（PO: flowengine-workflow-infrastructure\src\main\java\org\flowengine\workflow\infrastructure\workflow\persistence\WorkflowStepDefinitionPO.java）
CREATE TABLE IF NOT EXISTS fe_workflow_step_definition (
    id BIGINT PRIMARY KEY,
    proc_id VARCHAR(64),
    step_key VARCHAR(64),
    step_name VARCHAR(128),
    step_type VARCHAR(32),
    step_order INTEGER,
    assignee_type VARCHAR(16),
    assignee_value TEXT,
    form_id VARCHAR(64),
    time_limit INTEGER,
    time_limit_action VARCHAR(255),
    allow_back BOOLEAN,
    allow_transfer BOOLEAN,
    allow_cc BOOLEAN,
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    del_flag CHAR(1)
);
COMMENT ON COLUMN fe_workflow_step_definition.proc_id IS '流程定义ID';
COMMENT ON COLUMN fe_workflow_step_definition.step_key IS '步骤Key';
COMMENT ON COLUMN fe_workflow_step_definition.step_name IS '步骤名称';
COMMENT ON COLUMN fe_workflow_step_definition.step_type IS '步骤类型: NORMAL-普通, SIGN-会签, COUNTERSIGN-加签';
COMMENT ON COLUMN fe_workflow_step_definition.step_order IS '步骤顺序';
COMMENT ON COLUMN fe_workflow_step_definition.assignee_type IS '办理人类型: USER-用户, ROLE-角色, DEPT-部门';
COMMENT ON COLUMN fe_workflow_step_definition.assignee_value IS '办理人值(JSON数组)';
COMMENT ON COLUMN fe_workflow_step_definition.form_id IS '表单ID';
COMMENT ON COLUMN fe_workflow_step_definition.time_limit IS '时限(小时)';
COMMENT ON COLUMN fe_workflow_step_definition.time_limit_action IS '超时动作';
COMMENT ON COLUMN fe_workflow_step_definition.allow_back IS '允许退回';
COMMENT ON COLUMN fe_workflow_step_definition.allow_transfer IS '允许转派';
COMMENT ON COLUMN fe_workflow_step_definition.allow_cc IS '允许抄送';
COMMENT ON COLUMN fe_workflow_step_definition.create_time IS '创建时间';
COMMENT ON COLUMN fe_workflow_step_definition.update_time IS '更新时间';
