-- =====================================================================
-- 20261002-整改：业务新建入口配置真实落库
-- 前端 add-business-setting.vue 使用 /system/business/entrance* 系列接口，
-- 原为 404 空接口。现建表 sys_business_entrance 承载业务入口配置，杜绝"假保存"。
-- =====================================================================
CREATE TABLE IF NOT EXISTS sys_business_entrance (
    id                         BIGSERIAL PRIMARY KEY,
    title                      VARCHAR(255),
    color                      VARCHAR(64),
    font_size                  VARCHAR(64),
    blurb                      VARCHAR(500),
    blurb_color                VARCHAR(64),
    flow_name                  VARCHAR(255),
    flow_list                  TEXT,                -- JSON 数组
    column_list                TEXT,                -- JSON 数组
    img_list                   TEXT,                -- 逗号分隔图片
    style                      VARCHAR(64),
    rotation_program           VARCHAR(255),
    information_column         TEXT,                -- JSON
    application_classification TEXT,                -- JSON
    sort                       INTEGER DEFAULT 0,
    status                     VARCHAR(16) DEFAULT '1',
    create_by                  VARCHAR(64),
    create_time                TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by                  VARCHAR(64),
    update_time                TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    del_flag                   CHAR(1) DEFAULT '0'
);

COMMENT ON TABLE  sys_business_entrance IS '业务新建入口配置（add-business-setting.vue）20261002整改';
COMMENT ON COLUMN sys_business_entrance.flow_list IS '流程列表 JSON';
COMMENT ON COLUMN sys_business_entrance.column_list IS '栏目列表 JSON';
COMMENT ON COLUMN sys_business_entrance.img_list IS '图片列表（逗号分隔）';
COMMENT ON COLUMN sys_business_entrance.information_column IS '信息栏目 JSON';
COMMENT ON COLUMN sys_business_entrance.application_classification IS '应用分类 JSON';

CREATE INDEX IF NOT EXISTS idx_sys_business_entrance_del ON sys_business_entrance (del_flag);