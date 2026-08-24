-- ===============================================
-- FlowEngine 工具模块 DDL（PostgreSQL）
-- 20260329-陈伟华
-- ===============================================

DROP TABLE IF EXISTS fe_tool_tabs_child CASCADE;
DROP TABLE IF EXISTS fe_tool_tabs CASCADE;
DROP TABLE IF EXISTS fe_tool_qrcode CASCADE;
DROP TABLE IF EXISTS fe_tool_footprint CASCADE;
DROP TABLE IF EXISTS fe_tool_catalogue CASCADE;
DROP TABLE IF EXISTS fe_tool_bouncing_frame CASCADE;
DROP TABLE IF EXISTS fe_tool_suspension CASCADE;

-- 选项卡表
CREATE TABLE fe_tool_tabs (
    id varchar(64) PRIMARY KEY,
    name varchar(100) NOT NULL DEFAULT '',
    layout varchar(32) DEFAULT '',
    classification varchar(32) DEFAULT '',
    type varchar(32) DEFAULT '',
    remark varchar(500) DEFAULT '',
    create_by varchar(64) DEFAULT '',
    create_time timestamp,
    update_by varchar(64) DEFAULT '',
    update_time timestamp,
    del_flag char(1) DEFAULT '0',
    tenant_code varchar(12) DEFAULT ''
);

COMMENT ON TABLE fe_tool_tabs IS '选项卡';
COMMENT ON COLUMN fe_tool_tabs.layout IS '布局类型';
COMMENT ON COLUMN fe_tool_tabs.classification IS '功能分类';

-- 选项卡子表
CREATE TABLE fe_tool_tabs_child (
    id varchar(64) PRIMARY KEY,
    tabs_id varchar(64) NOT NULL DEFAULT '',
    name varchar(100) NOT NULL DEFAULT '',
    url varchar(500) DEFAULT '',
    icon varchar(200) DEFAULT '',
    sort integer DEFAULT 0,
    remark varchar(500) DEFAULT '',
    create_by varchar(64) DEFAULT '',
    create_time timestamp,
    update_by varchar(64) DEFAULT '',
    update_time timestamp,
    del_flag char(1) DEFAULT '0',
    tenant_code varchar(12) DEFAULT ''
);
CREATE INDEX idx_tool_tabs_child_tabs ON fe_tool_tabs_child(tabs_id);

COMMENT ON TABLE fe_tool_tabs_child IS '选项卡子项';

-- 二维码表
CREATE TABLE fe_tool_qrcode (
    id varchar(64) PRIMARY KEY,
    name varchar(100) NOT NULL DEFAULT '',
    content text NOT NULL,
    url varchar(500) DEFAULT '',
    width integer DEFAULT 300,
    height integer DEFAULT 300,
    format varchar(10) DEFAULT 'PNG',
    expire_type char(1) DEFAULT '0',
    expire_time timestamp,
    visit_count integer DEFAULT 0,
    image_url varchar(500) DEFAULT '',
    remark varchar(500) DEFAULT '',
    create_by varchar(64) DEFAULT '',
    create_time timestamp,
    update_by varchar(64) DEFAULT '',
    update_time timestamp,
    del_flag char(1) DEFAULT '0',
    tenant_code varchar(12) DEFAULT ''
);

COMMENT ON TABLE fe_tool_qrcode IS '二维码';
COMMENT ON COLUMN fe_tool_qrcode.expire_type IS '0永久 1临时';

-- 浏览足迹表
CREATE TABLE fe_tool_footprint (
    id varchar(64) PRIMARY KEY,
    user_id varchar(64) NOT NULL DEFAULT '',
    title varchar(200) NOT NULL DEFAULT '',
    content text,
    type varchar(32) DEFAULT '',
    ref_id varchar(64) DEFAULT '',
    ref_type varchar(32) DEFAULT '',
    url varchar(500) DEFAULT '',
    ip varchar(64) DEFAULT '',
    user_agent varchar(500) DEFAULT '',
    create_time timestamp,
    del_flag char(1) DEFAULT '0',
    tenant_code varchar(12) DEFAULT ''
);
CREATE INDEX idx_tool_footprint_user ON fe_tool_footprint(user_id);

COMMENT ON TABLE fe_tool_footprint IS '浏览足迹';
COMMENT ON COLUMN fe_tool_footprint.user_id IS '用户ID';
COMMENT ON COLUMN fe_tool_footprint.ref_id IS '关联ID';
COMMENT ON COLUMN fe_tool_footprint.ref_type IS '关联类型';

-- 目录表
CREATE TABLE fe_tool_catalogue (
    id varchar(64) PRIMARY KEY,
    parent_id varchar(64) DEFAULT '',
    name varchar(100) NOT NULL DEFAULT '',
    code varchar(64) DEFAULT '',
    icon varchar(200) DEFAULT '',
    url varchar(500) DEFAULT '',
    sort integer DEFAULT 0,
    type varchar(32) DEFAULT '',
    level integer DEFAULT 0,
    path varchar(500) DEFAULT '',
    remark varchar(500) DEFAULT '',
    create_by varchar(64) DEFAULT '',
    create_time timestamp,
    update_by varchar(64) DEFAULT '',
    update_time timestamp,
    del_flag char(1) DEFAULT '0',
    tenant_code varchar(12) DEFAULT ''
);
CREATE INDEX idx_tool_catalogue_parent ON fe_tool_catalogue(parent_id);

COMMENT ON TABLE fe_tool_catalogue IS '目录';

-- 弹窗表
CREATE TABLE fe_tool_bouncing_frame (
    id varchar(64) PRIMARY KEY,
    name varchar(100) NOT NULL DEFAULT '',
    title varchar(200) DEFAULT '',
    content text,
    content_type char(1) DEFAULT '0',
    show_rule char(1) DEFAULT '0',
    show_time varchar(50) DEFAULT '',
    bg_color varchar(50) DEFAULT '',
    width integer DEFAULT 500,
    height integer DEFAULT 400,
    status char(1) DEFAULT '1',
    position varchar(50) DEFAULT 'center',
    interval integer DEFAULT 0,
    start_time timestamp,
    end_time timestamp,
    remark varchar(500) DEFAULT '',
    create_by varchar(64) DEFAULT '',
    create_time timestamp,
    update_by varchar(64) DEFAULT '',
    update_time timestamp,
    del_flag char(1) DEFAULT '0',
    tenant_code varchar(12) DEFAULT ''
);

COMMENT ON TABLE fe_tool_bouncing_frame IS '弹窗';
COMMENT ON COLUMN fe_tool_bouncing_frame.content_type IS '0文本 1HTML 2URL';
COMMENT ON COLUMN fe_tool_bouncing_frame.show_rule IS '0每天 1每周 2每月 3每季度';

-- 悬浮框表
CREATE TABLE fe_tool_suspension (
    id varchar(64) PRIMARY KEY,
    name varchar(100) NOT NULL DEFAULT '',
    type varchar(32) DEFAULT '',
    icon varchar(200) DEFAULT '',
    color varchar(50) DEFAULT '',
    text varchar(100) DEFAULT '',
    url varchar(500) DEFAULT '',
    position varchar(10) DEFAULT 'right',
    top integer DEFAULT 200,
    bottom integer DEFAULT 0,
    side integer DEFAULT 20,
    show_condition varchar(200) DEFAULT '',
    status char(1) DEFAULT '1',
    sort integer DEFAULT 0,
    remark varchar(500) DEFAULT '',
    create_by varchar(64) DEFAULT '',
    create_time timestamp,
    update_by varchar(64) DEFAULT '',
    update_time timestamp,
    del_flag char(1) DEFAULT '0',
    tenant_code varchar(12) DEFAULT ''
);

COMMENT ON TABLE fe_tool_suspension IS '悬浮框';
