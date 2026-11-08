-- 20261108-chenweihua：超级表单实例表 + 实例业务记录关联表 + 超级表格定义表
-- 超级表单配置（super_form_config）只描述"由什么组成"，实例表描述"实际造出来的这一份"。
--
-- 存储边界（20261108 用户明确约束）：
--   · 超级表格实例的行数据不写入任何现有表（fe_avue_* / fe_frm_* 一律不碰），
--     每个绑定的 avue 表格在超级表单域内拥有自己的物理表 fe_sf_tbl_<configId>，
--     该表由应用层在实例首次使用时按列定义快照动态创建，见 super_form_table_def。
--   · 任务/目标/日程/信息文章仍是各域的真实业务记录（写入 collab_task 等原表），
--     实例归属由关联表 super_form_instance_record 表达。
--   · 主表表单数据复用 formDesign 既有物理表（fe_frm_*），实例只持有其 biz_key。
CREATE TABLE IF NOT EXISTS super_form_instance (
    id          BIGINT        NOT NULL,
    config_id   BIGINT        NOT NULL,
    biz_key     VARCHAR(128),
    title       VARCHAR(200),
    status      CHAR(1)       DEFAULT '0',
    create_by   VARCHAR(64)   DEFAULT '',
    create_time TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    update_by   VARCHAR(64)   DEFAULT '',
    update_time TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    del_flag    CHAR(1)       DEFAULT '0',
    tenant_id   VARCHAR(20)   DEFAULT '000000',
    CONSTRAINT pk_super_form_instance PRIMARY KEY (id)
);

COMMENT ON TABLE super_form_instance IS '超级表单实例表（配置 + 主表表单数据 + 各业务 tab 的聚合根）';
COMMENT ON COLUMN super_form_instance.id IS '主键ID（雪花ID）';
COMMENT ON COLUMN super_form_instance.config_id IS '所属超级表单配置ID（super_form_config.id）';
COMMENT ON COLUMN super_form_instance.biz_key IS '主表表单数据在 fe_frm_* 物理表中的业务键';
COMMENT ON COLUMN super_form_instance.title IS '实例标题（取配置中的标题字段值，无值时回落为配置名称）';
COMMENT ON COLUMN super_form_instance.status IS '状态（0正常 1停用）';
COMMENT ON COLUMN super_form_instance.del_flag IS '逻辑删除标志（0存在 1删除）';

CREATE INDEX IF NOT EXISTS idx_super_form_instance_config ON super_form_instance (config_id);
CREATE INDEX IF NOT EXISTS idx_super_form_instance_tenant ON super_form_instance (tenant_id);
CREATE INDEX IF NOT EXISTS idx_super_form_instance_biz_key ON super_form_instance (biz_key);

CREATE TABLE IF NOT EXISTS super_form_instance_record (
    id          BIGINT        NOT NULL,
    instance_id BIGINT        NOT NULL,
    biz_type    VARCHAR(20)   NOT NULL,
    biz_id      VARCHAR(64)   NOT NULL,
    create_by   VARCHAR(64)   DEFAULT '',
    create_time TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    del_flag    CHAR(1)       DEFAULT '0',
    tenant_id   VARCHAR(20)   DEFAULT '000000',
    CONSTRAINT pk_super_form_instance_record PRIMARY KEY (id),
    CONSTRAINT uk_super_form_instance_record UNIQUE (instance_id, biz_type, biz_id)
);

COMMENT ON TABLE super_form_instance_record IS '超级表单实例与业务记录的关联表（task/schedule/goal/info）';
COMMENT ON COLUMN super_form_instance_record.id IS '主键ID（雪花ID）';
COMMENT ON COLUMN super_form_instance_record.instance_id IS '超级表单实例ID（super_form_instance.id）';
COMMENT ON COLUMN super_form_instance_record.biz_type IS '业务类型（task=任务 schedule=日程 goal=目标 info=信息文章）';
COMMENT ON COLUMN super_form_instance_record.biz_id IS '业务记录ID（collab_task.id / fe_oa_calendar_event.id / fe_okr_objective.id / info_article.id）';
COMMENT ON COLUMN super_form_instance_record.del_flag IS '逻辑删除标志（0存在 1删除）';

CREATE INDEX IF NOT EXISTS idx_super_form_instance_record_inst ON super_form_instance_record (instance_id, biz_type);
CREATE INDEX IF NOT EXISTS idx_super_form_instance_record_tenant ON super_form_instance_record (tenant_id);

-- 超级表格定义：把绑定 avue 表格的列结构快照固化到超级表单域，
-- 使行物理表（fe_sf_tbl_<configId>）的建表与读写不依赖 avue 运行时解析，
-- 同时保证 avue 配置后续调整不影响已建实例的历史数据。
CREATE TABLE IF NOT EXISTS super_form_table_def (
    id           BIGINT        NOT NULL,
    config_id    BIGINT        NOT NULL,
    table_name   VARCHAR(64)   NOT NULL,
    column_json  TEXT          NOT NULL,
    status       CHAR(1)       DEFAULT '0',
    create_by    VARCHAR(64)   DEFAULT '',
    create_time  TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    update_by    VARCHAR(64)   DEFAULT '',
    update_time  TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    del_flag     CHAR(1)       DEFAULT '0',
    tenant_id    VARCHAR(20)   DEFAULT '000000',
    CONSTRAINT pk_super_form_table_def PRIMARY KEY (id),
    CONSTRAINT uk_super_form_table_def_config UNIQUE (config_id)
);

COMMENT ON TABLE super_form_table_def IS '超级表格定义表（绑定 avue 表格的列结构快照 + 专属物理表名）';
COMMENT ON COLUMN super_form_table_def.id IS '主键ID（雪花ID）';
COMMENT ON COLUMN super_form_table_def.config_id IS '绑定的 avue 表格配置ID（avue_config.id）';
COMMENT ON COLUMN super_form_table_def.table_name IS '该表格在超级表单域内的专属物理表名（fe_sf_tbl_<configId>）';
COMMENT ON COLUMN super_form_table_def.column_json IS '列定义快照 JSON 数组：[{prop,label,type,dbType}]';
COMMENT ON COLUMN super_form_table_def.status IS '状态（0正常 1停用）';
COMMENT ON COLUMN super_form_table_def.del_flag IS '逻辑删除标志（0存在 1删除）';

CREATE INDEX IF NOT EXISTS idx_super_form_table_def_tenant ON super_form_table_def (tenant_id);
