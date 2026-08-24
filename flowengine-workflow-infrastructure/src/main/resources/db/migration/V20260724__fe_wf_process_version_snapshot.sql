-- ============================================================
-- 流程定义版本快照字段（ADR-0010：流程定义版本化快照）
--
-- 用途：解决"改了流程/配置/表单影响运行实例"问题
--
-- 业务背景：
--   - fe_wf_process_definition 表已存在但仅有元数据列，无快照列
--   - fe_wf_inst_info 已有 bpmn_xml_snapshot（仅快照 BPMN XML），
--     但 step_settings / form_config / 按钮配置 / 人员规则 / 定时规则 / 引导配置 等
--     多个独立配置表都没快照
--   - 一旦用户改了流程或被引用 model 被删除，运行中实例的详情页/审批页全部空白
--
-- 解决方案：
--   - 扩充 fe_wf_process_definition 表，加上完整的 JSON 快照列
--   - 扩充 fe_wf_inst_info 表，加上 instance_count 引用 + 各 JSON 快照列（双保险）
--   - fe_wf_model 表如有 del_flag 列保留；否则新增（已有逻辑删除也兼容）
--
-- 兼容性：
--   - 所有列都允许 NULL，老数据快照为空时由 ConfigQueryApplicationService 三级兜底链
--     自动回退到 step_setting / fe_wf_model 实时查询
--
-- 数据库：PostgreSQL
-- 变更时间：2026-07-24
-- ============================================================

-- ====================== fe_wf_process_definition 表扩展 ======================
ALTER TABLE fe_wf_process_definition
    ADD COLUMN IF NOT EXISTS model_id BIGINT,                       -- 引用 fe_wf_model.id
    ADD COLUMN IF NOT EXISTS model_key VARCHAR(64),                 -- model_key 冗余便于查询
    ADD COLUMN IF NOT EXISTS deployment_id VARCHAR(64),             -- Flowable deployment_id
    ADD COLUMN IF NOT EXISTS bpmn_xml_snapshot TEXT,                -- BPMN XML 完整快照
    ADD COLUMN IF NOT EXISTS step_settings_snapshot TEXT,           -- 全部 step_settings 行 JSON 数组
    ADD COLUMN IF NOT EXISTS step_definitions_snapshot TEXT,        -- 全部 step_definition 行 JSON 数组
    ADD COLUMN IF NOT EXISTS form_configs_snapshot TEXT,            -- 表单配置 JSON（含 formList + fields）
    ADD COLUMN IF NOT EXISTS button_configs_snapshot TEXT,          -- 按钮配置 JSON
    ADD COLUMN IF NOT EXISTS participant_rules_snapshot TEXT,       -- 人员规则 JSON（fe_wf_process_authority）
    ADD COLUMN IF NOT EXISTS timing_rules_snapshot TEXT,            -- 定时规则 JSON
    ADD COLUMN IF NOT EXISTS guide_config_snapshot TEXT,            -- 引导配置 JSON（fe_wf_guide_*）
    ADD COLUMN IF NOT EXISTS snapshot_hash VARCHAR(64),             -- 全量快照 SHA-256
    ADD COLUMN IF NOT EXISTS published_time TIMESTAMP,
    ADD COLUMN IF NOT EXISTS published_by VARCHAR(64),
    ADD COLUMN IF NOT EXISTS instance_count INT DEFAULT 0,          -- 当前引用此 version 的实例数（缓存）
    ADD COLUMN IF NOT EXISTS create_time TIMESTAMP DEFAULT NOW(),
    ADD COLUMN IF NOT EXISTS update_time TIMESTAMP DEFAULT NOW();

-- 注释
COMMENT ON COLUMN fe_wf_process_definition.model_id IS '引用 fe_wf_model.id；保留可追溯性';
COMMENT ON COLUMN fe_wf_process_definition.model_key IS '冗余 model_key，便于按 key 反查最新 version';
COMMENT ON COLUMN fe_wf_process_definition.deployment_id IS 'Flowable deployment_id，关联 act_re_deployment 表';
COMMENT ON COLUMN fe_wf_process_definition.bpmn_xml_snapshot IS 'BPMN XML 完整快照；删除 model 也不影响';
COMMENT ON COLUMN fe_wf_process_definition.step_settings_snapshot IS '启动前全部 step_settings JSON 数组（关键快照）';
COMMENT ON COLUMN fe_wf_process_definition.step_definitions_snapshot IS '全部 step_definition 行 JSON 数组';
COMMENT ON COLUMN fe_wf_process_definition.form_configs_snapshot IS '全部表单定义 JSON（formList + fields）';
COMMENT ON COLUMN fe_wf_process_definition.button_configs_snapshot IS '全部按钮配置 JSON';
COMMENT ON COLUMN fe_wf_process_definition.participant_rules_snapshot IS 'fe_wf_process_authority 全部行 JSON';
COMMENT ON COLUMN fe_wf_process_definition.timing_rules_snapshot IS 'fe_wf_timing_submit_rule 全部行 JSON';
COMMENT ON COLUMN fe_wf_process_definition.guide_config_snapshot IS 'fe_wf_guide_config + fe_wf_guide_step JSON';
COMMENT ON COLUMN fe_wf_process_definition.snapshot_hash IS '全量快照 SHA-256；用于快速比对是否变更';
COMMENT ON COLUMN fe_wf_process_definition.instance_count IS '当前运行中引用此 version 的实例数（缓存，加速删除校验）';
COMMENT ON COLUMN fe_wf_process_definition.published_time IS '流程版本发布时间';
COMMENT ON COLUMN fe_wf_process_definition.published_by IS '流程版本发布操作人';

-- 唯一约束：同 model_key 下 version 不可重复（仅未删除时）
CREATE UNIQUE INDEX IF NOT EXISTS uk_process_def_key_version
    ON fe_wf_process_definition(model_key, version)
    WHERE del_flag = 0;

-- 索引：按 model_key 查最新 version
CREATE INDEX IF NOT EXISTS idx_process_def_key_version_desc
    ON fe_wf_process_definition(model_key, version DESC)
    WHERE del_flag = 0;

-- 索引：按 model_id 反查
CREATE INDEX IF NOT EXISTS idx_process_def_model_id
    ON fe_wf_process_definition(model_id);

-- 索引：按 deployment_id 反查
CREATE INDEX IF NOT EXISTS idx_process_def_deployment_id
    ON fe_wf_process_definition(deployment_id);

-- ====================== fe_wf_inst_info 表扩展 ======================
ALTER TABLE fe_wf_inst_info
    ADD COLUMN IF NOT EXISTS proc_version INT,                          -- 启动时引用的 version（从 proc_def_id 解析）
    ADD COLUMN IF NOT EXISTS proc_definition_db_id BIGINT,              -- 启动时引用的 fe_wf_process_definition.id
    ADD COLUMN IF NOT EXISTS snapshot_step_settings TEXT,               -- 启动时复制一份 step_settings JSON
    ADD COLUMN IF NOT EXISTS snapshot_form_config TEXT,                 -- 启动时复制一份 form JSON
    ADD COLUMN IF NOT EXISTS snapshot_button_config TEXT,               -- 启动时复制一份 button JSON
    ADD COLUMN IF NOT EXISTS snapshot_participant_rules TEXT,           -- 启动时复制一份人员规则 JSON
    ADD COLUMN IF NOT EXISTS snapshot_timing_rules TEXT,                -- 启动时复制一份定时规则 JSON
    ADD COLUMN IF NOT EXISTS snapshot_guide_config TEXT,                -- 启动时复制一份引导配置 JSON
    ADD COLUMN IF NOT EXISTS snapshot_hash VARCHAR(64);                 -- 本实例启动时的快照哈希

COMMENT ON COLUMN fe_wf_inst_info.proc_version IS '启动时引用的流程版本号（从 proc_def_id 解析或 version 表查）';
COMMENT ON COLUMN fe_wf_inst_info.proc_definition_db_id IS '启动时引用的 fe_wf_process_definition.id';
COMMENT ON COLUMN fe_wf_inst_info.snapshot_step_settings IS '启动那一刻 step_settings 的 JSON 快照（双保险 1）';
COMMENT ON COLUMN fe_wf_inst_info.snapshot_form_config IS '启动那一刻 form_config 的 JSON 快照';
COMMENT ON COLUMN fe_wf_inst_info.snapshot_button_config IS '启动那一刻 button_config 的 JSON 快照';
COMMENT ON COLUMN fe_wf_inst_info.snapshot_participant_rules IS '启动那一刻 人员规则的 JSON 快照';
COMMENT ON COLUMN fe_wf_inst_info.snapshot_timing_rules IS '启动那一刻 定时规则的 JSON 快照';
COMMENT ON COLUMN fe_wf_inst_info.snapshot_guide_config IS '启动那一刻 引导配置的 JSON 快照';
COMMENT ON COLUMN fe_wf_inst_info.snapshot_hash IS '本实例启动时的快照 SHA-256；用于审计追溯';

CREATE INDEX IF NOT EXISTS idx_inst_info_proc_version
    ON fe_wf_inst_info(proc_key, proc_version);

CREATE INDEX IF NOT EXISTS idx_inst_info_proc_def_db_id
    ON fe_wf_inst_info(proc_definition_db_id);

-- ====================== fe_wf_model 表（仅校验 del_flag 是否存在）======================
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'fe_wf_model' AND column_name = 'del_flag'
    ) THEN
        ALTER TABLE fe_wf_model ADD COLUMN del_flag SMALLINT DEFAULT 0;
        CREATE INDEX idx_model_del_flag ON fe_wf_model(del_flag) WHERE del_flag = 0;
    END IF;
END $$;
