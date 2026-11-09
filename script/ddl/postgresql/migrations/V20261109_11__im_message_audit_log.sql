-- 20261109-chenweihua：补建 IM 审计日志表
-- 背景：ImMessageAuditLog 实体/Mapper/Service 早已存在并用于消息发送、撤回、删除、已读审计，
--       以及群管理操作审计（GROUP_* 操作），但仓库一直没有建表脚本，写审计会静默失败。
-- 幂等：IF NOT EXISTS；extra_data 使用 TEXT（实体按 String 写入，避免 jsonb 类型绑定问题）。

CREATE TABLE IF NOT EXISTS im_message_audit_log (
    id              BIGSERIAL    NOT NULL,
    operation       VARCHAR(50),
    msg_id          VARCHAR(64),
    client_msg_id   VARCHAR(64),
    session_id      VARCHAR(64),
    from_user_id    VARCHAR(64),
    from_username   VARCHAR(100),
    to_user_id      VARCHAR(64),
    to_username     VARCHAR(100),
    content         TEXT,
    content_type    VARCHAR(20),
    chat_type       VARCHAR(20),
    operation_time  TIMESTAMP    NOT NULL DEFAULT now(),
    ip_address      VARCHAR(64),
    user_agent      VARCHAR(512),
    status          VARCHAR(20),
    error_message   TEXT,
    extra_data      TEXT,
    CONSTRAINT pk_im_message_audit_log PRIMARY KEY (id)
);

COMMENT ON TABLE im_message_audit_log IS 'IM审计日志（消息操作 + 群管理操作）';
COMMENT ON COLUMN im_message_audit_log.operation IS '操作类型：SEND/WITHDRAW/DELETE/READ/GROUP_*';

-- 按时间倒序分页查询是最主要的口径
CREATE INDEX IF NOT EXISTS idx_im_message_audit_log_time
    ON im_message_audit_log (operation_time DESC);
-- 群审计按群（session_id）+ 时间查询
CREATE INDEX IF NOT EXISTS idx_im_message_audit_log_session
    ON im_message_audit_log (session_id, operation_time DESC);
-- 按操作人追溯
CREATE INDEX IF NOT EXISTS idx_im_message_audit_log_from
    ON im_message_audit_log (from_user_id);
