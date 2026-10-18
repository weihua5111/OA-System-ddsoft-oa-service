-- 20261003-chenweihua：Avue 表格「数据绑定」与「列数据引用」存储
-- 背景：Avue 配置器只存 optionJson，没有"这张表格的数据来自哪个表单/哪个流程步骤"的元数据，
--       运行时无法把表格列映射到物理表列。此前若把绑定关系塞进 optionJson，
--       数据库侧不可索引、不可校验，且"从来源同步字段"会与人工微调互相覆盖。
-- 约定：与 20261002_sys_icon_permissions.sql 同风格——幂等（IF NOT EXISTS）+ 事务包裹；
--       字段类型与 avue_config 保持一致（id bigint /审计 varchar(64) / del_flag char(1)）；
--       与 fe_wf_*、act_* 无任何外键（本表只描述"数据来源"，不参与流程流转）。

BEGIN;

-- 表格 ↔ 数据来源 的绑定关系（一个 avue_config 最多一条）
CREATE TABLE IF NOT EXISTS fe_avue_binding (
    id               bigint       NOT NULL,
    config_id        varchar(64)  NOT NULL,
    bind_type        varchar(16)  NOT NULL DEFAULT 'none',
    form_id          varchar(64),
    form_key         varchar(64),
    form_version     integer,
    flow_id          varchar(64),
    step_key         varchar(64),
    add_behavior     varchar(16)  NOT NULL DEFAULT 'crud',
    proc_key         varchar(64),
    instance_columns text,
    row_scope        varchar(16)  NOT NULL DEFAULT 'self',
    create_by        varchar(64),
    create_time      timestamp,
    update_by        varchar(64),
    update_time      timestamp,
    del_flag         char(1)      NOT NULL DEFAULT '0',
    CONSTRAINT pk_fe_avue_binding PRIMARY KEY (id)
);

COMMENT ON TABLE fe_avue_binding IS 'Avue 表格与数据来源（表单/流程步骤表单）的绑定关系';
COMMENT ON COLUMN fe_avue_binding.bind_type IS 'none=未绑定 form=常规表单 flow_step=流程步骤表单';
COMMENT ON COLUMN fe_avue_binding.add_behavior IS '新建按钮行为 crud=直接增删改查 freeflow=自由流 process=发起流程';
COMMENT ON COLUMN fe_avue_binding.instance_columns IS 'JSON 数组：需要联查展示的流程实例列';
COMMENT ON COLUMN fe_avue_binding.row_scope IS '数据可见范围 self=本人 dept=本部门 all=全部';

-- 一个配置一条绑定：运行时每次请求都要按 config_id 解析，唯一索引即缓存键
CREATE UNIQUE INDEX IF NOT EXISTS uk_avue_binding_config ON fe_avue_binding (config_id) WHERE del_flag = '0';
-- 旧系统遗留跳转按 formId 找表格配置，反查走此索引
CREATE INDEX IF NOT EXISTS idx_avue_binding_form ON fe_avue_binding (form_id) WHERE del_flag = '0';

-- 列级数据引用（某列的可选值从哪来）
CREATE TABLE IF NOT EXISTS avue_field_ref (
    id          bigint      NOT NULL,
    config_id   varchar(64) NOT NULL,
    field_prop  varchar(64) NOT NULL,
    ref_type    varchar(16) NOT NULL,
    ref_config  text,
    create_by   varchar(64),
    create_time timestamp,
    update_by   varchar(64),
    update_time timestamp,
    del_flag    char(1)     NOT NULL DEFAULT '0',
    CONSTRAINT pk_avue_field_ref PRIMARY KEY (id)
);

COMMENT ON TABLE avue_field_ref IS 'Avue 列的取值来源（字典/物理表/表单），ref_config 为结构化映射，不接受自由 SQL';
COMMENT ON COLUMN avue_field_ref.ref_type IS 'dict=数据字典 table=物理表 form=表单字段';
COMMENT ON COLUMN avue_field_ref.ref_config IS 'JSON：{labelField,valueField,source,filterField,filterValue}';

CREATE UNIQUE INDEX IF NOT EXISTS uk_avue_field_ref ON avue_field_ref (config_id, field_prop) WHERE del_flag = '0';

COMMIT;
