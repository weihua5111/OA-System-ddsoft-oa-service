-- 20261225-chenweihua：多端点加权负载均衡，同优先级端点按权重平滑轮转
ALTER TABLE sys_model_endpoint ADD COLUMN IF NOT EXISTS weight int NOT NULL DEFAULT 100;
