-- =============================================
-- 业务配置模块数据库表结构
-- 对应模块: fe_business
-- =============================================

-- 1. 业务配置分类表
CREATE TABLE IF NOT EXISTS fe_business_config_category (
    id              BIGINT PRIMARY KEY DEFAULT nextval('seq_fe_business'::regclass),
    category_code   VARCHAR(50) NOT NULL COMMENT '分类编码',
    category_name   VARCHAR(100) NOT NULL COMMENT '分类名称',
    parent_id       BIGINT DEFAULT 0 COMMENT '父分类ID',
    icon            VARCHAR(255) DEFAULT NULL COMMENT '分类图标',
    sort            INTEGER DEFAULT 0 COMMENT '排序',
    status          INTEGER DEFAULT 1 COMMENT '状态（0-禁用 1-启用）',
    create_dept     VARCHAR(50) DEFAULT NULL COMMENT '创建部门',
    create_by       VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by       VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag        CHAR(1) DEFAULT '0' COMMENT '删除标志（0-存在 1-删除）',
    remark          VARCHAR(500) DEFAULT NULL COMMENT '备注',
    CONSTRAINT uk_category_code UNIQUE (category_code)
);

COMMENT ON TABLE fe_business_config_category IS '业务配置分类表';
CREATE INDEX idx_category_parent ON fe_business_config_category(parent_id);
CREATE INDEX idx_category_status ON fe_business_config_category(status);
CREATE INDEX idx_category_del ON fe_business_config_category(del_flag);

-- 2. 业务配置表
CREATE TABLE IF NOT EXISTS fe_business_config (
    id              BIGINT PRIMARY KEY DEFAULT nextval('seq_fe_business'::regclass),
    config_code     VARCHAR(50) NOT NULL COMMENT '配置编码',
    config_name     VARCHAR(100) NOT NULL COMMENT '配置名称',
    category_id     BIGINT DEFAULT NULL COMMENT '配置分类ID',
    portfolio_id    BIGINT DEFAULT NULL COMMENT '业务组合ID',
    config_type     VARCHAR(20) DEFAULT 'KEY-VALUE' COMMENT '配置类型(JSON/KEY-VALUE/XML)',
    config_value    TEXT DEFAULT NULL COMMENT '配置值/配置内容',
    description     VARCHAR(500) DEFAULT NULL COMMENT '配置描述',
    status          INTEGER DEFAULT 1 COMMENT '状态（0-禁用 1-启用）',
    sort            INTEGER DEFAULT 0 COMMENT '排序',
    version         INTEGER DEFAULT 1 COMMENT '版本号',
    exportable      INTEGER DEFAULT 1 COMMENT '是否可导出',
    create_dept     VARCHAR(50) DEFAULT NULL COMMENT '创建部门',
    create_by       VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by       VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag        CHAR(1) DEFAULT '0' COMMENT '删除标志（0-存在 1-删除）',
    remark          VARCHAR(500) DEFAULT NULL COMMENT '备注',
    CONSTRAINT uk_config_code UNIQUE (config_code)
);

COMMENT ON TABLE fe_business_config IS '业务配置表';
CREATE INDEX idx_config_category ON fe_business_config(category_id);
CREATE INDEX idx_config_portfolio ON fe_business_config(portfolio_id);
CREATE INDEX idx_config_type ON fe_business_config(config_type);
CREATE INDEX idx_config_status ON fe_business_config(status);
CREATE INDEX idx_config_del ON fe_business_config(del_flag);

-- 3. 业务专题表
CREATE TABLE IF NOT EXISTS fe_business_special (
    id              BIGINT PRIMARY KEY DEFAULT nextval('seq_fe_business'::regclass),
    special_code    VARCHAR(50) NOT NULL COMMENT '专题编码',
    special_name    VARCHAR(100) NOT NULL COMMENT '专题名称',
    icon            VARCHAR(255) DEFAULT NULL COMMENT '专题图标',
    description     VARCHAR(500) DEFAULT NULL COMMENT '专题描述',
    sort            INTEGER DEFAULT 0 COMMENT '排序',
    status          INTEGER DEFAULT 1 COMMENT '状态（0-禁用 1-启用）',
    require_login   INTEGER DEFAULT 1 COMMENT '是否需要登录',
    create_dept     VARCHAR(50) DEFAULT NULL COMMENT '创建部门',
    create_by       VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by       VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag        CHAR(1) DEFAULT '0' COMMENT '删除标志（0-存在 1-删除）',
    remark          VARCHAR(500) DEFAULT NULL COMMENT '备注',
    CONSTRAINT uk_special_code UNIQUE (special_code)
);

COMMENT ON TABLE fe_business_special IS '业务专题表';
CREATE INDEX idx_special_status ON fe_business_special(status);
CREATE INDEX idx_special_del ON fe_business_special(del_flag);

-- 4. 业务组合表
CREATE TABLE IF NOT EXISTS fe_business_portfolio (
    id              BIGINT PRIMARY KEY DEFAULT nextval('seq_fe_business'::regclass),
    portfolio_code  VARCHAR(50) NOT NULL COMMENT '组合编码',
    portfolio_name  VARCHAR(100) NOT NULL COMMENT '组合名称',
    icon            VARCHAR(255) DEFAULT NULL COMMENT '组合图标',
    special_id      BIGINT DEFAULT NULL COMMENT '业务专题ID',
    description     VARCHAR(500) DEFAULT NULL COMMENT '组合描述',
    sort            INTEGER DEFAULT 0 COMMENT '排序',
    status          INTEGER DEFAULT 1 COMMENT '状态（0-禁用 1-启用）',
    create_dept     VARCHAR(50) DEFAULT NULL COMMENT '创建部门',
    create_by       VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by       VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag        CHAR(1) DEFAULT '0' COMMENT '删除标志（0-存在 1-删除）',
    remark          VARCHAR(500) DEFAULT NULL COMMENT '备注',
    CONSTRAINT uk_portfolio_code UNIQUE (portfolio_code)
);

COMMENT ON TABLE fe_business_portfolio IS '业务组合表';
CREATE INDEX idx_portfolio_special ON fe_business_portfolio(special_id);
CREATE INDEX idx_portfolio_status ON fe_business_portfolio(status);
CREATE INDEX idx_portfolio_del ON fe_business_portfolio(del_flag);

-- 5. 业务审核配置表
CREATE TABLE IF NOT EXISTS fe_business_audit_config (
    id              BIGINT PRIMARY KEY DEFAULT nextval('seq_fe_business'::regclass),
    business_id     BIGINT NOT NULL COMMENT '业务ID',
    business_type   VARCHAR(50) NOT NULL COMMENT '业务类型',
    flow_id         BIGINT DEFAULT NULL COMMENT '审核流程ID',
    flow_name       VARCHAR(100) DEFAULT NULL COMMENT '审核流程名称',
    audit_type      INTEGER DEFAULT 2 COMMENT '审核类型（1-自动审核 2-人工审核 3-混合审核）',
    status          INTEGER DEFAULT 1 COMMENT '状态（0-禁用 1-启用）',
    create_dept     VARCHAR(50) DEFAULT NULL COMMENT '创建部门',
    create_by       VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by       VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag        CHAR(1) DEFAULT '0' COMMENT '删除标志（0-存在 1-删除）',
    remark          VARCHAR(500) DEFAULT NULL COMMENT '备注'
);

COMMENT ON TABLE fe_business_audit_config IS '业务审核配置表';
CREATE INDEX idx_audit_config_business ON fe_business_audit_config(business_id, business_type);
CREATE INDEX idx_audit_config_status ON fe_business_audit_config(status);
CREATE INDEX idx_audit_config_del ON fe_business_audit_config(del_flag);

-- 6. 业务审核流程表
CREATE TABLE IF NOT EXISTS fe_business_audit_flow (
    id              BIGINT PRIMARY KEY DEFAULT nextval('seq_fe_business'::regclass),
    business_id     BIGINT NOT NULL COMMENT '业务ID',
    business_type   VARCHAR(50) NOT NULL COMMENT '业务类型',
    process_key     VARCHAR(100) DEFAULT NULL COMMENT '流程定义KEY',
    process_name    VARCHAR(100) DEFAULT NULL COMMENT '流程定义名称',
    process_version INTEGER DEFAULT 1 COMMENT '流程版本',
    node_config     TEXT DEFAULT NULL COMMENT '流程节点配置(JSON)',
    status          INTEGER DEFAULT 1 COMMENT '状态（0-禁用 1-启用）',
    create_dept     VARCHAR(50) DEFAULT NULL COMMENT '创建部门',
    create_by       VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by       VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag        CHAR(1) DEFAULT '0' COMMENT '删除标志（0-存在 1-删除）',
    remark          VARCHAR(500) DEFAULT NULL COMMENT '备注'
);

COMMENT ON TABLE fe_business_audit_flow IS '业务审核流程表';
CREATE INDEX idx_audit_flow_business ON fe_business_audit_flow(business_id, business_type);
CREATE INDEX idx_audit_flow_status ON fe_business_audit_flow(status);
CREATE INDEX idx_audit_flow_del ON fe_business_audit_flow(del_flag);

-- 7. 序列创建（如果不存在）
CREATE SEQUENCE IF NOT EXISTS seq_fe_business START WITH 1000 INCREMENT BY 1;

-- 8. 初始化数据示例
-- 插入配置分类
INSERT INTO fe_business_config_category (id, category_code, category_name, parent_id, icon, sort, status, create_by, create_time) 
VALUES (1, 'SYS_CONFIG', '系统配置', 0, 'setting', 1, 1, 'admin', CURRENT_TIMESTAMP);

INSERT INTO fe_business_config_category (id, category_code, category_name, parent_id, icon, sort, status, create_by, create_time) 
VALUES (2, 'BIZ_CONFIG', '业务配置', 0, 'folder', 2, 1, 'admin', CURRENT_TIMESTAMP);

-- 插入业务专题
INSERT INTO fe_business_special (id, special_code, special_name, icon, description, sort, status, require_login, create_by, create_time)
VALUES (1, 'DEFAULT', '默认专题', 'app', '系统默认业务专题', 1, 1, 1, 'admin', CURRENT_TIMESTAMP);

-- 插入业务组合
INSERT INTO fe_business_portfolio (id, portfolio_code, portfolio_name, icon, special_id, description, sort, status, create_by, create_time)
VALUES (1, 'DEFAULT_PF', '默认组合', 'folder', 1, '系统默认业务组合', 1, 1, 'admin', CURRENT_TIMESTAMP);

-- 插入业务配置
INSERT INTO fe_business_config (id, config_code, config_name, category_id, portfolio_id, config_type, config_value, description, status, sort, create_by, create_time)
VALUES (1, 'SYS001', '系统名称', 1, 1, 'KEY-VALUE', 'FlowEngine', '系统名称配置', 1, 1, 'admin', CURRENT_TIMESTAMP);
