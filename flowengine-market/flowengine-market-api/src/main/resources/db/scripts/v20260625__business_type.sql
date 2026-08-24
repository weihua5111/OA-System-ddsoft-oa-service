-- 创建业务类型表
CREATE TABLE IF NOT EXISTS market_business_type (
    id              BIGSERIAL PRIMARY KEY,
    name            VARCHAR(50) NOT NULL,
    code            VARCHAR(50) NOT NULL UNIQUE,
    icon            VARCHAR(255) DEFAULT '',
    color           VARCHAR(20) DEFAULT '#667eea',
    sort            INTEGER DEFAULT 0,
    status          SMALLINT DEFAULT 1,
    create_by       VARCHAR(64) DEFAULT '',
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by       VARCHAR(64) DEFAULT '',
    update_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    del_flag        SMALLINT DEFAULT 0,
    remark          VARCHAR(500) DEFAULT ''
);

COMMENT ON TABLE market_business_type IS '业务类型表';
COMMENT ON COLUMN market_business_type.name IS '业务类型名称';
COMMENT ON COLUMN market_business_type.code IS '业务类型编码';
COMMENT ON COLUMN market_business_type.icon IS '图标';
COMMENT ON COLUMN market_business_type.color IS '颜色';
COMMENT ON COLUMN market_business_type.sort IS '排序';
COMMENT ON COLUMN market_business_type.status IS '状态: 0-禁用, 1-启用';
COMMENT ON COLUMN market_business_type.remark IS '备注';

-- 初始化默认数据
INSERT INTO market_business_type (name, code, icon, color, sort, status) VALUES
    ('表单', 'form', 'material-symbols:description', '#f59e0b', 1, 1),
    ('流程', 'process', 'material-symbols:account-tree', '#10b981', 2, 1),
    ('信息', 'info', 'material-symbols:info', '#3b82f6', 3, 1),
    ('表单市场', 'form_market', 'material-symbols:store', '#8b5cf6', 4, 1),
    ('流程市场', 'process_market', 'material-symbols:inventory', '#ec4899', 5, 1),
    ('应用市场', 'app_market', 'material-symbols:apps', '#667eea', 6, 1),
    ('社区', 'community', 'material-symbols:forum', '#f97316', 7, 1)
ON CONFLICT (code) DO NOTHING;
