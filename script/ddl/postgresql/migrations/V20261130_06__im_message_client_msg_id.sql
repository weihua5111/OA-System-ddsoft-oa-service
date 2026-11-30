-- IM 消息幂等列：im_message.client_msg_id（2026-11-30）
--
-- 背景：客户端重发/网络重试会给同一条消息带上相同 client_msg_id，后端用它做幂等去重。
--       列与唯一索引此前只在开发库手工建过：
--         · 列   —— 手工执行 sql/p1_idempotency_migration.sql（写的是 varchar(128)）
--         · 索引 —— V20261020_01 里的 uk_im_message_client_msg_id（该迁移重新建了索引）
--       列本身没有进入 Flyway 链 ⇒ 新环境跑 V20261020_01 时「列不存在」索引建不出来，
--       随后 IM 发消息直接报错。
--
-- 幂等：ADD COLUMN IF NOT EXISTS，重放安全。
-- 事务：不写 BEGIN/COMMIT —— Flyway 自动为每个 migration 包事务。
-- 类型：与线上库一致 varchar(64)。

DO $$
BEGIN
    IF to_regclass('public.im_message') IS NULL THEN
        RAISE NOTICE 'im_message 不存在，跳过 client_msg_id 迁移';
        RETURN;
    END IF;

    ALTER TABLE im_message ADD COLUMN IF NOT EXISTS client_msg_id varchar(64);
    COMMENT ON COLUMN im_message.client_msg_id IS '客户端消息ID，用于幂等性校验';
END $$;
