-- 补建消息已读回执表（20261206-chenweihua）
-- 背景：ImReadRecordServiceImpl 早已把「谁在什么时候读了哪条消息」同时写 Redis 与数据库，
--       代码注释里引用的 db/migration/20261020_im_message_read_receipt.sql 在仓库中并不存在。
--       运行期每次 recordRead 的落库都会报 relation "im_message_read_receipt" does not exist，
--       异常被捕获后只留一条 ERROR 日志 —— 回执实际只存在 Redis（30 天 TTL），
--       Redis 淘汰或实例重启后「已读明细」就查不到了。
-- 幂等：IF NOT EXISTS / 唯一约束 IF 不存在才建，重复执行不改变结果。
-- 字段与 ImMessageReadReceiptPO 一一对应；msg_id 对应 im_message.id（varchar(64)）。

CREATE TABLE IF NOT EXISTS im_message_read_receipt (
    id          BIGSERIAL    NOT NULL,
    msg_id      VARCHAR(64)  NOT NULL,
    user_id     BIGINT       NOT NULL,
    user_name   VARCHAR(100),
    user_avatar VARCHAR(500),
    read_time   TIMESTAMP    NOT NULL DEFAULT now(),
    create_time TIMESTAMP    NOT NULL DEFAULT now(),
    CONSTRAINT pk_im_message_read_receipt PRIMARY KEY (id)
);

COMMENT ON TABLE im_message_read_receipt IS 'IM消息已读回执 - 每条消息每个读者的已读明细';
COMMENT ON COLUMN im_message_read_receipt.msg_id IS '消息ID（im_message.id）';
COMMENT ON COLUMN im_message_read_receipt.user_id IS '读者用户ID（sys_user.user_id）';
COMMENT ON COLUMN im_message_read_receipt.user_name IS '读者昵称快照';
COMMENT ON COLUMN im_message_read_receipt.user_avatar IS '读者头像快照';
COMMENT ON COLUMN im_message_read_receipt.read_time IS '阅读时间';
COMMENT ON COLUMN im_message_read_receipt.create_time IS '记录创建时间';

-- 唯一约束：同一 (消息, 读者) 只保留一行，并发重复上报由数据库兜底。
-- 该索引的最左前缀是 msg_id，selectByMsgId / selectByMsgIds 的 msg_id 等值查询同样命中它，
-- 因此不再额外建单列索引，避免重复索引带来的写放大。
CREATE UNIQUE INDEX IF NOT EXISTS uk_im_message_read_receipt
    ON im_message_read_receipt (msg_id, user_id);
