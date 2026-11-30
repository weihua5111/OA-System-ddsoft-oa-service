-- 流程实例暂存（草稿）表（2026-11-30）
--
-- 背景：发起页「暂存」把未提交的表单内容落到 fe_wf_instance_draft，按
--       (definition_key, business_key) 唯一，代码见 ProcessInstanceDraftPO / InstStepMapper。
--       该表此前只在开发库手工建过，Flyway 链没有对应迁移 ⇒ 新环境暂存功能直接报
--       「关系 "fe_wf_instance_draft" 不存在」。
--
-- 幂等：CREATE TABLE/INDEX IF NOT EXISTS；重放安全。
-- 事务：不写 BEGIN/COMMIT —— Flyway 自动为每个 migration 包事务。

CREATE TABLE IF NOT EXISTS fe_wf_instance_draft (
    id              bigserial       NOT NULL,
    definition_key  varchar(64)     NOT NULL DEFAULT '',
    business_key    varchar(256),
    form_data       text,
    draft_data      text,
    create_user     varchar(64)     NOT NULL DEFAULT '',
    tenant_id       bigint          DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp(6)    DEFAULT CURRENT_TIMESTAMP,
    update_by       varchar(64),
    update_time     timestamp(6)    DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fe_wf_instance_draft_pkey PRIMARY KEY (id),
    CONSTRAINT uk_draft_def_business UNIQUE (definition_key, business_key)
);

CREATE INDEX IF NOT EXISTS idx_draft_def ON fe_wf_instance_draft (definition_key);
CREATE INDEX IF NOT EXISTS idx_draft_user ON fe_wf_instance_draft (create_user);

COMMENT ON TABLE fe_wf_instance_draft IS '流程发起暂存（草稿）：按定义+业务键唯一，提交后删除';
COMMENT ON COLUMN fe_wf_instance_draft.definition_key IS '流程定义 key（BPMN processId）';
COMMENT ON COLUMN fe_wf_instance_draft.business_key IS '业务主键（同一单据的暂存覆盖同一条）';
COMMENT ON COLUMN fe_wf_instance_draft.form_data IS '表单数据快照 JSON';
COMMENT ON COLUMN fe_wf_instance_draft.draft_data IS '暂存附加数据（附件/草稿标记等）JSON';
COMMENT ON COLUMN fe_wf_instance_draft.create_user IS '发起人用户 ID';
