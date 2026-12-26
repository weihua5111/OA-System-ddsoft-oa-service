-- D1-12-01 模型端点自描述上游地址：模型门禁冷启动探测与端点自助配置需要，
-- 避免每个端点强制依赖按 code 命名的环境变量才能解析上游地址。
ALTER TABLE sys_model_endpoint ADD COLUMN IF NOT EXISTS base_url varchar(256);
