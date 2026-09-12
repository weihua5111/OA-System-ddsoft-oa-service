-- P1-10 幂等性优化：添加 client_msg_id 字段和唯一约束
-- 用于防止重复消息提交
-- 执行前请备份数据库
-- 数据库类型: PostgreSQL

-- 1. 添加 client_msg_id 字段
ALTER TABLE im_message ADD COLUMN IF NOT EXISTS client_msg_id VARCHAR(128);

-- 2. 添加字段注释
COMMENT ON COLUMN im_message.client_msg_id IS '客户端消息ID，用于幂等性校验';

-- 3. 添加唯一索引（允许NULL，但非NULL值必须唯一）
-- PostgreSQL部分索引语法
CREATE UNIQUE INDEX IF NOT EXISTS uk_client_msg_id ON im_message(client_msg_id) WHERE client_msg_id IS NOT NULL;

-- 注意：如果表中已有数据，可能需要先清理重复的client_msg_id
-- 可选的清理脚本（根据实际情况调整）：
-- DELETE FROM im_message m1
-- USING im_message m2
-- WHERE m1.client_msg_id = m2.client_msg_id
-- AND m1.client_msg_id IS NOT NULL
-- AND m1.id > m2.id;
