-- ================================================================
-- 门户图集与表单预警缺失表补齐
-- 生成日期: 2026-12-05
-- 来源：PO（含继承链）+ Mapper 注解 SQL + 现有库同名列类型惯例
-- 范围：前端 oa-web 实际在调的功能所依赖、但库中不存在的表
-- ================================================================

-- fe_market_product（PO: flowengine-domain\src\main\java\org\flowengine\domain\po\oaproject\market\FeMarketProductPO.java）
CREATE TABLE IF NOT EXISTS fe_market_product (
    product_id VARCHAR(64) PRIMARY KEY,
    product_name VARCHAR(200),
    category_id BIGINT,
    price NUMERIC(20,4),
    description TEXT,
    status VARCHAR(16),
    create_by VARCHAR(64),
    create_time TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP,
    del_flag CHAR(1)
);

-- fe_market_product_category（PO: flowengine-domain\src\main\java\org\flowengine\domain\po\oaproject\market\FeMarketProductCategoryPO.java）
CREATE TABLE IF NOT EXISTS fe_market_product_category (
    category_id BIGINT PRIMARY KEY,
    category_name VARCHAR(100),
    parent_id BIGINT,
    sort_order INTEGER,
    create_by VARCHAR(64),
    create_time TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP,
    del_flag CHAR(1)
);

-- fe_market_product_order（PO: flowengine-domain\src\main\java\org\flowengine\domain\po\oaproject\market\FeMarketProductOrderPO.java）
CREATE TABLE IF NOT EXISTS fe_market_product_order (
    order_id BIGINT PRIMARY KEY,
    product_id VARCHAR(64),
    user_id BIGINT,
    amount NUMERIC(20,4),
    order_status VARCHAR(1),
    create_by VARCHAR(64),
    create_time TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP,
    del_flag CHAR(1)
);

-- fe_market_product_price（PO: flowengine-domain\src\main\java\org\flowengine\domain\po\oaproject\market\FeMarketProductPricePO.java）
CREATE TABLE IF NOT EXISTS fe_market_product_price (
    price_id BIGINT PRIMARY KEY,
    product_id VARCHAR(64),
    price NUMERIC(20,4),
    price_type VARCHAR(20),
    create_by VARCHAR(64),
    create_time TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP,
    del_flag CHAR(1),
    status VARCHAR(16)
);
COMMENT ON COLUMN fe_market_product_price.price IS '价格（现价）';
COMMENT ON COLUMN fe_market_product_price.status IS '状态';

-- fe_market_product_price_log（PO: flowengine-domain\src\main\java\org\flowengine\domain\po\oaproject\market\FeMarketProductPriceLogPO.java）
CREATE TABLE IF NOT EXISTS fe_market_product_price_log (
    log_id VARCHAR(64) PRIMARY KEY,
    product_id VARCHAR(64),
    old_price NUMERIC(20,4),
    new_price NUMERIC(20,4),
    operator VARCHAR(64),
    create_by VARCHAR(64),
    create_time TIMESTAMP,
    del_flag CHAR(1)
);
