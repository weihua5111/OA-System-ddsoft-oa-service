-- 20261227-chenweihua IM 消息事务 Outbox（im_message_outbox）
-- 说明：消息 INSERT 与 outbox 事件同事务落库，提交后由 ImMessageOutboxDispatcher 批量领取派发；
--       审计写入、三通道推送、群成员未读落库全部在事务提交后执行，回滚不产生幽灵审计。
-- 领取：单条原子 UPDATE ... WHERE id IN (SELECT ... FOR UPDATE SKIP LOCKED) RETURNING，跨实例无重复派发。
-- 幂等：建表 IF NOT EXISTS；事件写入按 (tenant_id, client_msg_id, event_type) 唯一键 ON CONFLICT DO NOTHING。

CREATE TABLE IF NOT EXISTS im_message_outbox (
    id                varchar(32)  PRIMARY KEY,
    tenant_id         varchar(20)  NOT NULL DEFAULT '000000',
    msg_id            varchar(64)  NOT NULL,
    client_msg_id     varchar(64)  NOT NULL,
    event_type        varchar(32)  NOT NULL,
    recipient_user_id varchar(64),
    payload           jsonb        NOT NULL DEFAULT '{}',
    status            varchar(16)  NOT NULL DEFAULT 'PENDING',
    attempt_count     integer      NOT NULL DEFAULT 0,
    next_retry_at     timestamp    NOT NULL DEFAULT now(),
    create_time       timestamp    NOT NULL DEFAULT now(),
    locked_by         varchar(64),
    locked_at         timestamp,
    acked_at          timestamp,
    last_error        varchar(500),
    UNIQUE (tenant_id, client_msg_id, event_type)
);

-- claimDue 扫描路径：status = 'PENDING' AND next_retry_at <= now ORDER BY next_retry_at, create_time
CREATE INDEX IF NOT EXISTS idx_im_message_outbox_due
    ON im_message_outbox (status, next_retry_at, create_time);

COMMENT ON TABLE im_message_outbox IS 'IM 消息事务 Outbox：与消息同事务写入，提交后派发审计/推送/群未读';