-- ================================================
-- FlowEngine 报表设计器模块 SQL 建表脚本
-- 版本: 6.0.0
-- 作者: chenweihua
-- 日期: 2026-04-17
-- 描述: FlowEngine 报表设计器模块数据库初始化脚本
-- ================================================

-- ----------------------------
-- 1. 报表分类表
-- ----------------------------
DROP TABLE IF EXISTS fe_report_category CASCADE;
CREATE TABLE fe_report_category (
    category_id          BIGINT PRIMARY KEY DEFAULT NEXTVAL('fe_report_category_seq'),
    category_name        VARCHAR(100) NOT NULL COMMENT '分类名称',
    category_code       VARCHAR(50) COMMENT '分类编码',
    parent_id           BIGINT DEFAULT 0 COMMENT '父分类ID',
    icon                VARCHAR(255) COMMENT '分类图标',
    description         VARCHAR(500) COMMENT '分类描述',
    sort_order          INT DEFAULT 0 COMMENT '排序号',
    level               INT DEFAULT 1 COMMENT '分类层级',
    tree_path           VARCHAR(500) DEFAULT '/' COMMENT '分类路径',
    is_leaf             BOOLEAN DEFAULT TRUE COMMENT '是否叶子节点',
    status              VARCHAR(10) DEFAULT '0' COMMENT '状态：0-正常 1-禁用',
    report_count        INT DEFAULT 0 COMMENT '报表数量',
    create_by           BIGINT COMMENT '创建者ID',
    create_time         TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by           BIGINT COMMENT '更新者ID',
    update_time         TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag            BOOLEAN DEFAULT FALSE COMMENT '删除标记：0-正常 1-已删除',
    tenant_id           BIGINT DEFAULT 1 COMMENT '租户ID',
    CONSTRAINT uk_report_category_name_parent UNIQUE (category_name, parent_id, tenant_id)
);

COMMENT ON TABLE fe_report_category IS '报表分类表';
COMMENT ON COLUMN fe_report_category.category_id IS '分类ID';
COMMENT ON COLUMN fe_report_category.category_name IS '分类名称';
COMMENT ON COLUMN fe_report_category.category_code IS '分类编码';
COMMENT ON COLUMN fe_report_category.parent_id IS '父分类ID';
COMMENT ON COLUMN fe_report_category.icon IS '分类图标';
COMMENT ON COLUMN fe_report_category.description IS '分类描述';
COMMENT ON COLUMN fe_report_category.sort_order IS '排序号';
COMMENT ON COLUMN fe_report_category.level IS '分类层级';
COMMENT ON COLUMN fe_report_category.tree_path IS '分类路径';
COMMENT ON COLUMN fe_report_category.is_leaf IS '是否叶子节点';
COMMENT ON COLUMN fe_report_category.status IS '状态';
COMMENT ON COLUMN fe_report_category.report_count IS '报表数量';

-- 序列
CREATE SEQUENCE IF NOT EXISTS fe_report_category_seq START WITH 1000 INCREMENT BY 1;

-- 索引
CREATE INDEX idx_report_category_parent ON fe_report_category(parent_id);
CREATE INDEX idx_report_category_tree_path ON fe_report_category(tree_path);
CREATE INDEX idx_report_category_tenant ON fe_report_category(tenant_id);
CREATE INDEX idx_report_category_del ON fe_report_category(del_flag);

-- ----------------------------
-- 2. 报表设计表
-- ----------------------------
DROP TABLE IF EXISTS fe_report_design CASCADE;
CREATE TABLE fe_report_design (
    report_id           BIGINT PRIMARY KEY DEFAULT NEXTVAL('fe_report_design_seq'),
    report_name         VARCHAR(200) NOT NULL COMMENT '报表名称',
    report_code         VARCHAR(100) NOT NULL COMMENT '报表编码（用于URL访问）',
    category_id         BIGINT NOT NULL COMMENT '报表分类ID',
    report_type         VARCHAR(20) DEFAULT 'TABLE' COMMENT '报表类型：TABLE-表格报表 CHART-图表报表 MIXED-混合报表',
    description         VARCHAR(1000) COMMENT '报表描述',
    content             TEXT COMMENT '报表内容（JSON格式，存储设计器配置）',
    template_path       VARCHAR(500) COMMENT '报表模板文件路径',
    datasource_id       BIGINT COMMENT '数据源ID',
    datasource_type     VARCHAR(20) COMMENT '数据源类型：DATABASE-API接口 FILE-文件',
    datasource_config   TEXT COMMENT '数据源配置（JSON格式）',
    cover_image         VARCHAR(500) COMMENT '封面图片URL',
    status              VARCHAR(20) DEFAULT 'DRAFT' COMMENT '报表状态：DRAFT-草稿 PUBLISHED-已发布 ARCHIVED-已归档',
    is_public           BOOLEAN DEFAULT FALSE COMMENT '是否公开访问',
    permission_config   TEXT COMMENT '访问权限配置（JSON格式）',
    view_count          BIGINT DEFAULT 0 COMMENT '访问次数',
    last_view_time     TIMESTAMP COMMENT '最后访问时间',
    designer_version    VARCHAR(20) DEFAULT '1.0' COMMENT '设计器版本',
    extend_config      TEXT COMMENT '扩展配置（JSON格式）',
    sort_order          INT DEFAULT 0 COMMENT '排序号',
    create_by          BIGINT COMMENT '创建者ID',
    create_time        TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by          BIGINT COMMENT '更新者ID',
    update_time        TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag           BOOLEAN DEFAULT FALSE COMMENT '删除标记：0-正常 1-已删除',
    tenant_id          BIGINT DEFAULT 1 COMMENT '租户ID',
    CONSTRAINT uk_report_design_code UNIQUE (report_code, tenant_id),
    CONSTRAINT uk_report_design_name_category UNIQUE (report_name, category_id, tenant_id)
);

COMMENT ON TABLE fe_report_design IS '报表设计表';
COMMENT ON COLUMN fe_report_design.report_id IS '报表ID';
COMMENT ON COLUMN fe_report_design.report_name IS '报表名称';
COMMENT ON COLUMN fe_report_design.report_code IS '报表编码';
COMMENT ON COLUMN fe_report_design.report_type IS '报表类型';
COMMENT ON COLUMN fe_report_design.content IS '报表内容';
COMMENT ON COLUMN fe_report_design.datasource_config IS '数据源配置';
COMMENT ON COLUMN fe_report_design.status IS '报表状态';
COMMENT ON COLUMN fe_report_design.is_public IS '是否公开';

-- 序列
CREATE SEQUENCE IF NOT EXISTS fe_report_design_seq START WITH 1000 INCREMENT BY 1;

-- 索引
CREATE INDEX idx_report_design_category ON fe_report_design(category_id);
CREATE INDEX idx_report_design_datasource ON fe_report_design(datasource_id);
CREATE INDEX idx_report_design_status ON fe_report_design(status);
CREATE INDEX idx_report_design_create_by ON fe_report_design(create_by);
CREATE INDEX idx_report_design_public ON fe_report_design(is_public);
CREATE INDEX idx_report_design_tenant ON fe_report_design(tenant_id);
CREATE INDEX idx_report_design_del ON fe_report_design(del_flag);

-- ----------------------------
-- 3. 报表数据源表
-- ----------------------------
DROP TABLE IF EXISTS fe_report_datasource CASCADE;
CREATE TABLE fe_report_datasource (
    datasource_id       BIGINT PRIMARY KEY DEFAULT NEXTVAL('fe_report_datasource_seq'),
    datasource_name     VARCHAR(100) NOT NULL COMMENT '数据源名称',
    datasource_code     VARCHAR(50) COMMENT '数据源编码',
    datasource_type     VARCHAR(20) NOT NULL COMMENT '数据源类型：MYSQL POSTGRESQL ORACLE SQLSERVER MONGODB API FILE',
    connection_config   TEXT NOT NULL COMMENT '数据库连接配置（JSON格式）',
    pool_config         TEXT COMMENT '连接池配置',
    enabled             BOOLEAN DEFAULT TRUE COMMENT '是否启用',
    test_result         VARCHAR(20) DEFAULT 'NOT_TESTED' COMMENT '连接测试结果：NOT_TESTED-未测试 SUCCESS-成功 FAILED-失败',
    last_test_time     TIMESTAMP COMMENT '最后测试时间',
    description         VARCHAR(500) COMMENT '数据源描述',
    report_count        INT DEFAULT 0 COMMENT '使用该数据源的报表数量',
    create_by          BIGINT COMMENT '创建者ID',
    create_time        TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by          BIGINT COMMENT '更新者ID',
    update_time        TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag           BOOLEAN DEFAULT FALSE COMMENT '删除标记：0-正常 1-已删除',
    tenant_id          BIGINT DEFAULT 1 COMMENT '租户ID',
    CONSTRAINT uk_report_datasource_code UNIQUE (datasource_code, tenant_id)
);

COMMENT ON TABLE fe_report_datasource IS '报表数据源表';
COMMENT ON COLUMN fe_report_datasource.datasource_id IS '数据源ID';
COMMENT ON COLUMN fe_report_datasource.datasource_name IS '数据源名称';
COMMENT ON COLUMN fe_report_datasource.datasource_type IS '数据源类型';
COMMENT ON COLUMN fe_report_datasource.connection_config IS '连接配置';
COMMENT ON COLUMN fe_report_datasource.enabled IS '是否启用';
COMMENT ON COLUMN fe_report_datasource.test_result IS '测试结果';

-- 序列
CREATE SEQUENCE IF NOT EXISTS fe_report_datasource_seq START WITH 1000 INCREMENT BY 1;

-- 索引
CREATE INDEX idx_report_datasource_type ON fe_report_datasource(datasource_type);
CREATE INDEX idx_report_datasource_enabled ON fe_report_datasource(enabled);
CREATE INDEX idx_report_datasource_tenant ON fe_report_datasource(tenant_id);
CREATE INDEX idx_report_datasource_del ON fe_report_datasource(del_flag);

-- ----------------------------
-- 4. 报表导出记录表
-- ----------------------------
DROP TABLE IF EXISTS fe_report_export_record CASCADE;
CREATE TABLE fe_report_export_record (
    export_id           BIGINT PRIMARY KEY DEFAULT NEXTVAL('fe_report_export_record_seq'),
    report_id           BIGINT NOT NULL COMMENT '报表ID',
    report_name         VARCHAR(200) COMMENT '报表名称',
    export_format       VARCHAR(20) NOT NULL COMMENT '导出格式：PDF EXCEL WORD HTML',
    file_path           VARCHAR(500) COMMENT '导出文件路径',
    file_name           VARCHAR(200) COMMENT '导出文件名称',
    file_size           BIGINT COMMENT '导出文件大小（字节）',
    export_params       TEXT COMMENT '导出参数（JSON格式）',
    export_status       VARCHAR(20) DEFAULT 'PENDING' COMMENT '导出状态：PENDING-等待 PROCESSING-处理中 SUCCESS-成功 FAILED-失败',
    error_message       VARCHAR(1000) COMMENT '错误信息',
    duration            BIGINT COMMENT '导出耗时（毫秒）',
    user_id            BIGINT COMMENT '导出用户ID',
    user_name          VARCHAR(100) COMMENT '导出用户名',
    ip_address         VARCHAR(50) COMMENT 'IP地址',
    user_agent         VARCHAR(500) COMMENT '浏览器UA',
    create_time        TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    finish_time        TIMESTAMP COMMENT '完成时间',
    del_flag           BOOLEAN DEFAULT FALSE COMMENT '删除标记：0-正常 1-已删除'
);

COMMENT ON TABLE fe_report_export_record IS '报表导出记录表';
COMMENT ON COLUMN fe_report_export_record.export_id IS '导出记录ID';
COMMENT ON COLUMN fe_report_export_record.export_format IS '导出格式';
COMMENT ON COLUMN fe_report_export_record.export_status IS '导出状态';
COMMENT ON COLUMN fe_report_export_record.duration IS '导出耗时';

-- 序列
CREATE SEQUENCE IF NOT EXISTS fe_report_export_record_seq START WITH 1000 INCREMENT BY 1;

-- 索引
CREATE INDEX idx_report_export_report ON fe_report_export_record(report_id);
CREATE INDEX idx_report_export_status ON fe_report_export_record(export_status);
CREATE INDEX idx_report_export_user ON fe_report_export_record(user_id);
CREATE INDEX idx_report_export_create_time ON fe_report_export_record(create_time);
CREATE INDEX idx_report_export_del ON fe_report_export_record(del_flag);

-- ----------------------------
-- 5. 报表数据缓存表（可选，用于存储查询结果）
-- ----------------------------
DROP TABLE IF EXISTS fe_report_data_cache CASCADE;
CREATE TABLE fe_report_data_cache (
    cache_id            BIGINT PRIMARY KEY DEFAULT NEXTVAL('fe_report_data_cache_seq'),
    report_id           BIGINT NOT NULL COMMENT '报表ID',
    cache_key           VARCHAR(200) NOT NULL COMMENT '缓存键',
    cache_data          TEXT COMMENT '缓存数据（JSON格式）',
    params_hash         VARCHAR(64) COMMENT '参数哈希值',
    expired_time        TIMESTAMP COMMENT '过期时间',
    create_time        TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
);

COMMENT ON TABLE fe_report_data_cache IS '报表数据缓存表';

-- 序列
CREATE SEQUENCE IF NOT EXISTS fe_report_data_cache_seq START WITH 1000 INCREMENT BY 1;

-- 索引
CREATE INDEX idx_report_cache_report ON fe_report_data_cache(report_id);
CREATE INDEX idx_report_cache_key ON fe_report_data_cache(cache_key);
CREATE INDEX idx_report_cache_expired ON fe_report_data_cache(expired_time);

-- ----------------------------
-- 6. 初始化默认分类数据
-- ----------------------------
INSERT INTO fe_report_category (category_id, category_name, category_code, parent_id, icon, description, sort_order, level, tree_path, is_leaf, status, report_count, tenant_id)
VALUES 
    (1, '我的报表', 'MY_REPORTS', 0, 'folder', '用户个人创建的报表', 1, 1, '/', TRUE, '0', 0, 1),
    (2, '公共报表', 'PUBLIC_REPORTS', 0, 'folder-open', '所有用户可访问的报表', 2, 1, '/', TRUE, '0', 0, 1),
    (3, '模板报表', 'TEMPLATE_REPORTS', 0, 'document', '系统预置的报表模板', 3, 1, '/', TRUE, '0', 0, 1),
    (4, '财务统计', 'FINANCE', 0, 'money', '财务相关统计报表', 4, 1, '/', TRUE, '0', 0, 1),
    (5, '业务分析', 'BUSINESS', 0, 'chart', '业务数据分析报表', 5, 1, '/', TRUE, '0', 0, 1);

-- ----------------------------
-- 7. 外键约束（可选，PostgreSQL延迟检查）
-- ----------------------------
-- ALTER TABLE fe_report_design ADD CONSTRAINT fk_report_design_category 
--     FOREIGN KEY (category_id) REFERENCES fe_report_category(category_id) DEFERRABLE INITIALLY DEFERRED;
-- 
-- ALTER TABLE fe_report_design ADD CONSTRAINT fk_report_design_datasource 
--     FOREIGN KEY (datasource_id) REFERENCES fe_report_datasource(datasource_id) DEFERRABLE INITIALLY DEFERRED;
-- 
-- ALTER TABLE fe_report_export_record ADD CONSTRAINT fk_report_export_report 
--     FOREIGN KEY (report_id) REFERENCES fe_report_design(report_id) DEFERRABLE INITIALLY DEFERRED;

-- ----------------------------
-- 8. 报表类型枚举值说明
-- ----------------------------
COMMENT ON TABLE fe_report_category IS '报表分类表';
-- report_type: TABLE-表格报表, CHART-图表报表, MIXED-混合报表
-- datasource_type: MYSQL, POSTGRESQL, ORACLE, SQLSERVER, MONGODB, API, FILE
-- status: DRAFT-草稿, PUBLISHED-已发布, ARCHIVED-已归档
-- export_format: PDF, EXCEL, WORD, HTML
-- export_status: PENDING-等待, PROCESSING-处理中, SUCCESS-成功, FAILED-失败
-- test_result: NOT_TESTED-未测试, SUCCESS-成功, FAILED-失败
