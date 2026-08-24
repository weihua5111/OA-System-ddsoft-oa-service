-- =============================================
-- 价格管理表 (fe_price)
-- 对应前端价格管理模块
-- =============================================

-- 删除已存在的表
DROP TABLE IF EXISTS fe_price CASCADE;

-- 创建价格表
CREATE TABLE fe_price (
    -- 主键
    price_id VARCHAR(32) PRIMARY KEY,
    
    -- 基本信息
    name VARCHAR(200) NOT NULL COMMENT '价格名称',
    product_id VARCHAR(32) COMMENT '产品ID',
    selected_product_id VARCHAR(32) COMMENT '选中产品ID',
    selected_version_id VARCHAR(32) COMMENT '选中版本ID',
    selected_version_name VARCHAR(100) COMMENT '选中版本名称',
    product_name VARCHAR(200) COMMENT '产品名称',
    version_name VARCHAR(100) COMMENT '版本名称',
    version_id VARCHAR(32) COMMENT '版本ID',
    
    -- 规格信息
    specifications TEXT COMMENT '规格参数JSON',
    specifications_content VARCHAR(500) COMMENT '规格参数内容',
    selected_version_price DECIMAL(12, 2) DEFAULT 0 COMMENT '版本价格',
    
    -- 状态
    state INTEGER DEFAULT 0 COMMENT '状态: 0-上线, 1-下线',
    
    -- 购买配置
    shopping_cart BOOLEAN DEFAULT TRUE COMMENT '允许购物车购买',
    buy_now BOOLEAN DEFAULT TRUE COMMENT '允许立即购买',
    independent_image BOOLEAN DEFAULT FALSE COMMENT '独立图片',
    
    -- 高级配置
    user_coefficient TEXT COMMENT '用户系数JSON',
    refund_days INTEGER DEFAULT 7 COMMENT '退款天数',
    payment_notification_email VARCHAR(200) COMMENT '支付通知邮箱',
    params TEXT COMMENT '产品规格参数JSON',
    copywriting TEXT COMMENT '文案内容JSON',
    
    -- 图片
    cover_image VARCHAR(500) COMMENT '封面图片',
    preview_images TEXT COMMENT '预览图片JSON数组',
    
    -- 审计字段
    tenant_id BIGINT DEFAULT 1 COMMENT '租户ID',
    create_by VARCHAR(64) COMMENT '创建者',
    create_date TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag INTEGER DEFAULT 0 COMMENT '删除标志: 0-未删除, 1-已删除'
) COMMENT '价格管理表';

-- 创建索引
CREATE INDEX idx_fe_price_product_id ON fe_price(product_id);
CREATE INDEX idx_fe_price_selected_product_id ON fe_price(selected_product_id);
CREATE INDEX idx_fe_price_state ON fe_price(state);
CREATE INDEX idx_fe_price_del_flag ON fe_price(del_flag);
CREATE INDEX idx_fe_price_create_date ON fe_price(create_date DESC);
CREATE INDEX idx_fe_price_create_by ON fe_price(create_by);

-- 添加注释
COMMENT ON TABLE fe_price IS '价格管理表';
COMMENT ON COLUMN fe_price.price_id IS '价格ID';
COMMENT ON COLUMN fe_price.name IS '价格名称';
COMMENT ON COLUMN fe_price.product_id IS '产品ID';
COMMENT ON COLUMN fe_price.selected_product_id IS '选中产品ID';
COMMENT ON COLUMN fe_price.selected_version_id IS '选中版本ID';
COMMENT ON COLUMN fe_price.selected_version_name IS '选中版本名称';
COMMENT ON COLUMN fe_price.product_name IS '产品名称';
COMMENT ON COLUMN fe_price.version_name IS '版本名称';
COMMENT ON COLUMN fe_price.version_id IS '版本ID';
COMMENT ON COLUMN fe_price.specifications IS '规格参数JSON';
COMMENT ON COLUMN fe_price.specifications_content IS '规格参数内容';
COMMENT ON COLUMN fe_price.selected_version_price IS '版本价格';
COMMENT ON COLUMN fe_price.state IS '状态: 0-上线, 1-下线';
COMMENT ON COLUMN fe_price.shopping_cart IS '允许购物车购买';
COMMENT ON COLUMN fe_price.buy_now IS '允许立即购买';
COMMENT ON COLUMN fe_price.independent_image IS '独立图片';
COMMENT ON COLUMN fe_price.user_coefficient IS '用户系数JSON';
COMMENT ON COLUMN fe_price.refund_days IS '退款天数';
COMMENT ON COLUMN fe_price.payment_notification_email IS '支付通知邮箱';
COMMENT ON COLUMN fe_price.params IS '产品规格参数JSON';
COMMENT ON COLUMN fe_price.copywriting IS '文案内容JSON';
COMMENT ON COLUMN fe_price.cover_image IS '封面图片';
COMMENT ON COLUMN fe_price.preview_images IS '预览图片JSON数组';

-- 插入测试数据
INSERT INTO fe_price (price_id, name, product_id, selected_product_id, selected_version_id, selected_version_name, 
                      product_name, version_name, selected_version_price, state, shopping_cart, buy_now, create_by, create_date)
VALUES 
    ('price_001', '基础版-年费', 'prod_001', 'prod_001', 'ver_001', '年费版', 'FlowEngine企业版', '年费版', 1999.00, 0, TRUE, TRUE, 'admin', NOW()),
    ('price_002', '基础版-月费', 'prod_001', 'prod_001', 'ver_002', '月费版', 'FlowEngine企业版', '月费版', 199.00, 0, TRUE, TRUE, 'admin', NOW()),
    ('price_003', '专业版-年费', 'prod_002', 'prod_002', 'ver_001', '年费版', 'FlowEngine专业版', '年费版', 3999.00, 0, TRUE, TRUE, 'admin', NOW()),
    ('price_004', '专业版-月费', 'prod_002', 'prod_002', 'ver_002', '月费版', 'FlowEngine专业版', '月费版', 399.00, 0, TRUE, TRUE, 'admin', NOW()),
    ('price_005', '旗舰版-年费', 'prod_003', 'prod_003', 'ver_001', '年费版', 'FlowEngine旗舰版', '年费版', 9999.00, 0, TRUE, TRUE, 'admin', NOW()),
    ('price_006', '定制版-年费', 'prod_004', 'prod_004', 'ver_001', '年费版', 'FlowEngine定制版', '年费版', 19999.00, 1, TRUE, TRUE, 'admin', NOW());

-- =============================================
-- 价格审核记录表 (fe_price_audit)
-- =============================================

-- 创建价格审核记录表
CREATE TABLE fe_price_audit (
    id VARCHAR(32) PRIMARY KEY,
    price_id VARCHAR(32) NOT NULL COMMENT '价格ID',
    audit_status VARCHAR(20) DEFAULT 'pending' COMMENT '审核状态: pending-待审核, approved-已通过, rejected-已拒绝',
    audit_opinion VARCHAR(500) COMMENT '审核意见',
    auditor VARCHAR(64) COMMENT '审核人',
    audit_time TIMESTAMP COMMENT '审核时间',
    remark VARCHAR(500) COMMENT '备注',
    create_by VARCHAR(64) COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag INTEGER DEFAULT 0 COMMENT '删除标志'
) COMMENT '价格审核记录表';

CREATE INDEX idx_fe_price_audit_price_id ON fe_price_audit(price_id);
CREATE INDEX idx_fe_price_audit_status ON fe_price_audit(audit_status);

-- 查询验证
SELECT * FROM fe_price;
SELECT * FROM fe_price_audit;
