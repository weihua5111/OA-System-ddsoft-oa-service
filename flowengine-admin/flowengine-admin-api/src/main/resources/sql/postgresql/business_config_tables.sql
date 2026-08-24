-- =====================================================
-- 业务配置表 SQL脚本 (PostgreSQL)
-- 生成日期: 2026-04-01
-- =====================================================

-- =====================================================
-- 支付配置表
-- =====================================================
DROP TABLE IF EXISTS sys_payment_config CASCADE;
CREATE TABLE sys_payment_config (
    id BIGINT PRIMARY KEY,
    config_type VARCHAR(50) DEFAULT ''::VARCHAR,
    enabled VARCHAR(2) DEFAULT '0'::VARCHAR,
    app_id VARCHAR(255) DEFAULT ''::VARCHAR,
    merchant_id VARCHAR(255) DEFAULT ''::VARCHAR,
    private_key TEXT DEFAULT ''::TEXT,
    alipay_public_key TEXT DEFAULT ''::TEXT,
    sign_type VARCHAR(50) DEFAULT 'RSA2'::VARCHAR,
    charset VARCHAR(20) DEFAULT 'UTF-8'::VARCHAR,
    gateway_url VARCHAR(500) DEFAULT ''::VARCHAR,
    notify_url VARCHAR(500) DEFAULT ''::VARCHAR,
    refund_notify_url VARCHAR(500) DEFAULT ''::VARCHAR,
    api_key TEXT DEFAULT ''::TEXT,
    api_key_serial_no VARCHAR(255) DEFAULT ''::VARCHAR,
    bank_account VARCHAR(100) DEFAULT ''::VARCHAR,
    bank_name VARCHAR(255) DEFAULT ''::VARCHAR,
    account_name VARCHAR(100) DEFAULT ''::VARCHAR,
    remark TEXT DEFAULT ''::TEXT,
    sort INTEGER DEFAULT 0,
    tenant_id BIGINT DEFAULT 1,
    create_by VARCHAR(64) DEFAULT ''::VARCHAR,
    create_time TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64) DEFAULT ''::VARCHAR,
    update_time TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    del_flag VARCHAR(2) DEFAULT '0'::VARCHAR,
    version INTEGER DEFAULT 0
);

COMMENT ON TABLE sys_payment_config IS '支付配置表';
COMMENT ON COLUMN sys_payment_config.id IS '主键ID';
COMMENT ON COLUMN sys_payment_config.config_type IS '配置类型：alipay-支付宝，wechat-微信，bank-银行转账';
COMMENT ON COLUMN sys_payment_config.enabled IS '是否启用：0-禁用，1-启用';
COMMENT ON COLUMN sys_payment_config.app_id IS 'APPID';
COMMENT ON COLUMN sys_payment_config.merchant_id IS '商户号';
COMMENT ON COLUMN sys_payment_config.private_key IS '应用私钥';
COMMENT ON COLUMN sys_payment_config.alipay_public_key IS '支付宝公钥';
COMMENT ON COLUMN sys_payment_config.api_key IS 'API密钥（微信使用）';
COMMENT ON COLUMN sys_payment_config.bank_account IS '银行账号';
COMMENT ON COLUMN sys_payment_config.bank_name IS '银行名称';
COMMENT ON COLUMN sys_payment_config.account_name IS '开户名';

CREATE SEQUENCE IF NOT EXISTS seq_sys_payment_config START WITH 1 INCREMENT BY 1;
ALTER TABLE sys_payment_config ALTER COLUMN id SET DEFAULT nextval('seq_sys_payment_config'::regclass);

CREATE INDEX IF NOT EXISTS idx_payment_type ON sys_payment_config(config_type);
CREATE INDEX IF NOT EXISTS idx_payment_enabled ON sys_payment_config(enabled);
CREATE INDEX IF NOT EXISTS idx_payment_tenant ON sys_payment_config(tenant_id);

-- =====================================================
-- 公司配置表
-- =====================================================
DROP TABLE IF EXISTS sys_company_config CASCADE;
CREATE TABLE sys_company_config (
    id BIGINT PRIMARY KEY,
    company_name VARCHAR(255) DEFAULT ''::VARCHAR,
    short_name VARCHAR(100) DEFAULT ''::VARCHAR,
    credit_code VARCHAR(50) DEFAULT ''::VARCHAR,
    legal_person VARCHAR(100) DEFAULT ''::VARCHAR,
    contact_phone VARCHAR(20) DEFAULT ''::VARCHAR,
    address VARCHAR(500) DEFAULT ''::VARCHAR,
    logo VARCHAR(500) DEFAULT ''::VARCHAR,
    description TEXT DEFAULT ''::TEXT,
    sync_enabled VARCHAR(2) DEFAULT '0'::VARCHAR,
    third_party_id VARCHAR(255) DEFAULT ''::VARCHAR,
    third_party_key VARCHAR(255) DEFAULT ''::VARCHAR,
    third_party_secret VARCHAR(255) DEFAULT ''::VARCHAR,
    third_party_url VARCHAR(500) DEFAULT ''::VARCHAR,
    remark TEXT DEFAULT ''::TEXT,
    sort INTEGER DEFAULT 0,
    status VARCHAR(2) DEFAULT '1'::VARCHAR,
    tenant_id BIGINT DEFAULT 1,
    create_by VARCHAR(64) DEFAULT ''::VARCHAR,
    create_time TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64) DEFAULT ''::VARCHAR,
    update_time TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    del_flag VARCHAR(2) DEFAULT '0'::VARCHAR,
    version INTEGER DEFAULT 0
);

COMMENT ON TABLE sys_company_config IS '公司配置表';
COMMENT ON COLUMN sys_company_config.id IS '主键ID';
COMMENT ON COLUMN sys_company_config.company_name IS '公司名称';
COMMENT ON COLUMN sys_company_config.short_name IS '公司简称';
COMMENT ON COLUMN sys_company_config.credit_code IS '统一社会信用代码';
COMMENT ON COLUMN sys_company_config.legal_person IS '法人代表';
COMMENT ON COLUMN sys_company_config.sync_enabled IS '是否启用同步：0-禁用，1-启用';
COMMENT ON COLUMN sys_company_config.third_party_id IS '第三方ID';
COMMENT ON COLUMN sys_company_config.third_party_key IS '第三方KEY';
COMMENT ON COLUMN sys_company_config.third_party_secret IS '第三方Secret';

CREATE SEQUENCE IF NOT EXISTS seq_sys_company_config START WITH 1 INCREMENT BY 1;
ALTER TABLE sys_company_config ALTER COLUMN id SET DEFAULT nextval('seq_sys_company_config'::regclass);

CREATE INDEX IF NOT EXISTS idx_company_status ON sys_company_config(status);
CREATE INDEX IF NOT EXISTS idx_company_tenant ON sys_company_config(tenant_id);

-- =====================================================
-- 订单设置表
-- =====================================================
DROP TABLE IF EXISTS sys_order_setting CASCADE;
CREATE TABLE sys_order_setting (
    id BIGINT PRIMARY KEY,
    carousel_upper VARCHAR(500) DEFAULT ''::VARCHAR,
    carousel_below VARCHAR(500) DEFAULT ''::VARCHAR,
    application_list TEXT DEFAULT ''::TEXT,
    application_name VARCHAR(500) DEFAULT ''::VARCHAR,
    dynamic_data TEXT DEFAULT ''::TEXT,
    order_tips VARCHAR(500) DEFAULT ''::VARCHAR,
    service_phone VARCHAR(20) DEFAULT ''::VARCHAR,
    show_service VARCHAR(2) DEFAULT '1'::VARCHAR,
    remark TEXT DEFAULT ''::TEXT,
    tenant_id BIGINT DEFAULT 1,
    create_by VARCHAR(64) DEFAULT ''::VARCHAR,
    create_time TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64) DEFAULT ''::VARCHAR,
    update_time TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    del_flag VARCHAR(2) DEFAULT '0'::VARCHAR,
    version INTEGER DEFAULT 0
);

COMMENT ON TABLE sys_order_setting IS '订单设置表';
COMMENT ON COLUMN sys_order_setting.id IS '主键ID';
COMMENT ON COLUMN sys_order_setting.carousel_upper IS '上轮播图URL';
COMMENT ON COLUMN sys_order_setting.carousel_below IS '下轮播图URL';
COMMENT ON COLUMN sys_order_setting.application_list IS '选择的应用列表（JSON）';
COMMENT ON COLUMN sys_order_setting.application_name IS '选择的应用名称';
COMMENT ON COLUMN sys_order_setting.dynamic_data IS '动态数据配置（JSON）';

CREATE SEQUENCE IF NOT EXISTS seq_sys_order_setting START WITH 1 INCREMENT BY 1;
ALTER TABLE sys_order_setting ALTER COLUMN id SET DEFAULT nextval('seq_sys_order_setting'::regclass);

CREATE INDEX IF NOT EXISTS idx_order_tenant ON sys_order_setting(tenant_id);

-- =====================================================
-- 微博配置表
-- =====================================================
DROP TABLE IF EXISTS sys_weibo_config CASCADE;
CREATE TABLE sys_weibo_config (
    id BIGINT PRIMARY KEY,
    config_type VARCHAR(50) DEFAULT ''::VARCHAR,
    weibo_user_id VARCHAR(100) DEFAULT ''::VARCHAR,
    weibo_user_name VARCHAR(100) DEFAULT ''::VARCHAR,
    weibo_avatar VARCHAR(500) DEFAULT ''::VARCHAR,
    permission_type VARCHAR(20) DEFAULT 'public'::VARCHAR,
    enabled VARCHAR(2) DEFAULT '1'::VARCHAR,
    remark TEXT DEFAULT ''::TEXT,
    sort INTEGER DEFAULT 0,
    status VARCHAR(2) DEFAULT '1'::VARCHAR,
    tenant_id BIGINT DEFAULT 1,
    create_by VARCHAR(64) DEFAULT ''::VARCHAR,
    create_time TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64) DEFAULT ''::VARCHAR,
    update_time TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    del_flag VARCHAR(2) DEFAULT '0'::VARCHAR,
    version INTEGER DEFAULT 0
);

COMMENT ON TABLE sys_weibo_config IS '微博配置表';
COMMENT ON COLUMN sys_weibo_config.id IS '主键ID';
COMMENT ON COLUMN sys_weibo_config.config_type IS '配置类型：follow-默认关注，fans-默认粉丝';
COMMENT ON COLUMN sys_weibo_config.weibo_user_id IS '微博用户ID';
COMMENT ON COLUMN sys_weibo_config.weibo_user_name IS '微博用户名';
COMMENT ON COLUMN sys_weibo_config.weibo_avatar IS '微博头像';
COMMENT ON COLUMN sys_weibo_config.permission_type IS '权限类型：public-公开，private-私密';

CREATE SEQUENCE IF NOT EXISTS seq_sys_weibo_config START WITH 1 INCREMENT BY 1;
ALTER TABLE sys_weibo_config ALTER COLUMN id SET DEFAULT nextval('seq_sys_weibo_config'::regclass);

CREATE INDEX IF NOT EXISTS idx_weibo_type ON sys_weibo_config(config_type);
CREATE INDEX IF NOT EXISTS idx_weibo_status ON sys_weibo_config(status);
CREATE INDEX IF NOT EXISTS idx_weibo_tenant ON sys_weibo_config(tenant_id);
