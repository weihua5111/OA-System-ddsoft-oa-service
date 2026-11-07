-- 20261107-chenweihua：超级表单配置表
-- 把「主表表单(formDesign) + 选择表格(avue_config)」两个既有模块按业务语义组合成可复用的超级表单实例。
-- 配置项仅落库引用 ID 与字段名，展示层名称由前端用各自下拉数据源反查，避免跨域仓储耦合。
CREATE TABLE IF NOT EXISTS super_form_config (
    id            BIGINT        NOT NULL,
    config_name   VARCHAR(100)  NOT NULL,
    main_form_id  INTEGER,
    title_field   VARCHAR(100),
    collapse_field VARCHAR(100),
    table_id      BIGINT,
    status        CHAR(1)       DEFAULT '0',
    create_by     VARCHAR(64)   DEFAULT '',
    create_time   TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    update_by     VARCHAR(64)   DEFAULT '',
    update_time   TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    del_flag      CHAR(1)       DEFAULT '0',
    tenant_id     VARCHAR(20)   DEFAULT '000000',
    CONSTRAINT pk_super_form_config PRIMARY KEY (id)
);

COMMENT ON TABLE super_form_config IS '超级表单配置表（主表表单 + 选择表格组合）';
COMMENT ON COLUMN super_form_config.id IS '主键ID（雪花ID）';
COMMENT ON COLUMN super_form_config.config_name IS '配置名称';
COMMENT ON COLUMN super_form_config.main_form_id IS '主表表单：绑定的 formDesign 表单 ID';
COMMENT ON COLUMN super_form_config.title_field IS '标题字段：取自主表表单的字段名';
COMMENT ON COLUMN super_form_config.collapse_field IS '折叠字段：取自主表表单的字段名';
COMMENT ON COLUMN super_form_config.table_id IS '选择表格：绑定的 avue_config 配置 ID';
COMMENT ON COLUMN super_form_config.status IS '状态（0正常 1停用）';
COMMENT ON COLUMN super_form_config.del_flag IS '逻辑删除标志（0存在 1删除）';

CREATE INDEX IF NOT EXISTS idx_super_form_config_name ON super_form_config (config_name);
CREATE INDEX IF NOT EXISTS idx_super_form_config_main_form ON super_form_config (main_form_id);
CREATE INDEX IF NOT EXISTS idx_super_form_config_table ON super_form_config (table_id);
CREATE INDEX IF NOT EXISTS idx_super_form_config_tenant ON super_form_config (tenant_id);
