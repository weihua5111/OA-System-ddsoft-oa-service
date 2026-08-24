-- =============================================
-- 应用市场模块数据库表结构
-- 数据库: PostgreSQL 15+
-- =============================================

-- 应用市场-应用分类表
CREATE TABLE IF NOT EXISTS fe_market_app_classify (
    id BIGSERIAL PRIMARY KEY,
    parent_id BIGINT NOT NULL DEFAULT 0 COMMENT '父分类ID，0表示顶级分类',
    name VARCHAR(100) NOT NULL COMMENT '分类名称',
    code VARCHAR(50) NOT NULL COMMENT '分类编码',
    icon VARCHAR(500) COMMENT '分类图标URL',
    sort INT DEFAULT 0 COMMENT '排序',
    status VARCHAR(1) DEFAULT '1' COMMENT '状态：0-禁用，1-启用',
    remark VARCHAR(500) COMMENT '备注',
    tenant_id BIGINT DEFAULT 1 COMMENT '租户ID',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag CHAR(1) DEFAULT '0' COMMENT '删除标志：0-存在，1-删除'
);

-- 应用市场-应用表
CREATE TABLE IF NOT EXISTS fe_market_app (
    id BIGSERIAL PRIMARY KEY,
    app_name VARCHAR(200) NOT NULL COMMENT '应用名称',
    app_group VARCHAR(50) COMMENT '应用分组编码',
    app_group_name VARCHAR(100) COMMENT '应用分组名称',
    app_noun VARCHAR(200) COMMENT '应用名词/副标题',
    web_icon VARCHAR(500) COMMENT '网页图标URL',
    price DECIMAL(10, 2) DEFAULT 0 COMMENT '价格',
    trial_version VARCHAR(50) COMMENT '试用版本',
    two_level_app VARCHAR(1) DEFAULT '0' COMMENT '是否二级应用：0-否，1-是',
    recommend VARCHAR(1) DEFAULT '0' COMMENT '是否推荐：0-否，1-是',
    boutique VARCHAR(1) DEFAULT '0' COMMENT '是否精品：0-否，1-是',
    selected VARCHAR(1) DEFAULT '0' COMMENT '是否精选：0-否，1-是',
    description VARCHAR(500) COMMENT '应用描述',
    detail_description TEXT COMMENT '详细描述/功能介绍',
    screenshots TEXT COMMENT '应用截图(JSON数组)',
    version VARCHAR(50) COMMENT '版本号',
    min_version VARCHAR(50) COMMENT '最低版本要求',
    developer VARCHAR(100) COMMENT '开发者名称',
    contact VARCHAR(200) COMMENT '联系方式',
    website VARCHAR(500) COMMENT '官网URL',
    install_count INT DEFAULT 0 COMMENT '安装次数',
    sort INT DEFAULT 0 COMMENT '排序',
    status VARCHAR(1) DEFAULT '1' COMMENT '状态：0-禁用，1-启用',
    tenant_id BIGINT DEFAULT 1 COMMENT '租户ID',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag CHAR(1) DEFAULT '0' COMMENT '删除标志：0-存在，1-删除'
);

-- 应用市场-应用安装记录表
CREATE TABLE IF NOT EXISTS fe_market_app_install (
    id BIGSERIAL PRIMARY KEY,
    app_id BIGINT NOT NULL COMMENT '应用ID',
    tenant_id BIGINT NOT NULL COMMENT '租户ID',
    version VARCHAR(50) COMMENT '安装版本',
    status VARCHAR(20) DEFAULT 'installed' COMMENT '状态：installing-安装中，installed-已安装，uninstalling-卸载中，uninstalled-已卸载',
    install_time TIMESTAMP COMMENT '开始安装时间',
    complete_time TIMESTAMP COMMENT '完成安装时间',
    uninstall_time TIMESTAMP COMMENT '卸载时间',
    remark VARCHAR(500) COMMENT '安装备注',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag CHAR(1) DEFAULT '0' COMMENT '删除标志：0-存在，1-删除'
);

-- =============================================
-- 索引
-- =============================================

-- fe_market_app_classify 表索引
CREATE INDEX IF NOT EXISTS idx_classify_parent_id ON fe_market_app_classify(parent_id);
CREATE INDEX IF NOT EXISTS idx_classify_code ON fe_market_app_classify(code);
CREATE INDEX IF NOT EXISTS idx_classify_status ON fe_market_app_classify(status);
CREATE INDEX IF NOT EXISTS idx_classify_del_flag ON fe_market_app_classify(del_flag);

-- fe_market_app 表索引
CREATE INDEX IF NOT EXISTS idx_app_group ON fe_market_app(app_group);
CREATE INDEX IF NOT EXISTS idx_app_boutique ON fe_market_app(boutique);
CREATE INDEX IF NOT EXISTS idx_app_recommend ON fe_market_app(recommend);
CREATE INDEX IF NOT EXISTS idx_app_status ON fe_market_app(status);
CREATE INDEX IF NOT EXISTS idx_app_del_flag ON fe_market_app(del_flag);

-- fe_market_app_install 表索引
CREATE INDEX IF NOT EXISTS idx_install_app_tenant ON fe_market_app_install(app_id, tenant_id);
CREATE INDEX IF NOT EXISTS idx_install_tenant ON fe_market_app_install(tenant_id);
CREATE INDEX IF NOT EXISTS idx_install_status ON fe_market_app_install(status);

-- =============================================
-- 初始化数据
-- =============================================

-- 插入默认分类
INSERT INTO fe_market_app_classify (parent_id, name, code, icon, sort, status, tenant_id, create_by)
SELECT 0, '全部应用', 'all', 'icon-all', 1, '1', 1, 'system'
WHERE NOT EXISTS (SELECT 1 FROM fe_market_app_classify WHERE code = 'all');

INSERT INTO fe_market_app_classify (parent_id, name, code, icon, sort, status, tenant_id, create_by)
SELECT 0, '工作流', 'workflow', 'icon-workflow', 2, '1', 1, 'system'
WHERE NOT EXISTS (SELECT 1 FROM fe_market_app_classify WHERE code = 'workflow');

INSERT INTO fe_market_app_classify (parent_id, name, code, icon, sort, status, tenant_id, create_by)
SELECT 0, '表单', 'form', 'icon-form', 3, '1', 1, 'system'
WHERE NOT EXISTS (SELECT 1 FROM fe_market_app_classify WHERE code = 'form');

INSERT INTO fe_market_app_classify (parent_id, name, code, icon, sort, status, tenant_id, create_by)
SELECT 0, '报表', 'report', 'icon-report', 4, '1', 1, 'system'
WHERE NOT EXISTS (SELECT 1 FROM fe_market_app_classify WHERE code = 'report');

INSERT INTO fe_market_app_classify (parent_id, name, code, icon, sort, status, tenant_id, create_by)
SELECT 0, '工具', 'tool', 'icon-tool', 5, '1', 1, 'system'
WHERE NOT EXISTS (SELECT 1 FROM fe_market_app_classify WHERE code = 'tool');
