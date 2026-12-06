-- IM 社交能力：用户黑名单 + 消息举报
-- 背景：IM 原先只校验「是否同组织/是否群成员」，缺少拉黑与举报入口，
--       被骚扰的接收方没有拒收手段，违规消息也没有落库的举报记录。
-- 幂等：IF NOT EXISTS；(user_id, blocked_user_id) 与 (msg_id, reporter_id) 唯一约束
--       配合 ON CONFLICT DO NOTHING，重复拉黑/重复举报不会产生第二条记录。

-- ───────────── 用户黑名单 ─────────────
CREATE TABLE IF NOT EXISTS im_user_blacklist (
    id              VARCHAR(64) NOT NULL,
    user_id         VARCHAR(64) NOT NULL,
    blocked_user_id VARCHAR(64) NOT NULL,
    create_time     TIMESTAMP   NOT NULL DEFAULT now(),
    tenant_id       VARCHAR(20) NOT NULL DEFAULT '000000',
    CONSTRAINT pk_im_user_blacklist PRIMARY KEY (id),
    CONSTRAINT uk_im_user_blacklist UNIQUE (user_id, blocked_user_id)
);

COMMENT ON TABLE im_user_blacklist IS 'IM用户黑名单（拉黑关系，单向）';
COMMENT ON COLUMN im_user_blacklist.user_id IS '拉黑发起人用户ID';
COMMENT ON COLUMN im_user_blacklist.blocked_user_id IS '被拉黑用户ID';
COMMENT ON COLUMN im_user_blacklist.create_time IS '拉黑时间';
COMMENT ON COLUMN im_user_blacklist.tenant_id IS '租户编号';

-- 发送消息时按「接收人是否拉黑发送人」做点查，唯一索引 (user_id, blocked_user_id) 已覆盖；
-- 这里再补一条被拉黑方向的反查索引，供后续「我被谁拉黑」类查询使用。
CREATE INDEX IF NOT EXISTS idx_im_user_blacklist_blocked
    ON im_user_blacklist (tenant_id, blocked_user_id, user_id);

-- ───────────── 消息举报 ─────────────
CREATE TABLE IF NOT EXISTS im_message_report (
    id             VARCHAR(64)  NOT NULL,
    msg_id         VARCHAR(64)  NOT NULL,
    session_id     VARCHAR(64),
    reporter_id    VARCHAR(64)  NOT NULL,
    target_user_id VARCHAR(64),
    reason         VARCHAR(50)  NOT NULL,
    description    VARCHAR(500),
    status         SMALLINT     NOT NULL DEFAULT 0,
    create_time    TIMESTAMP    NOT NULL DEFAULT now(),
    tenant_id      VARCHAR(20)  NOT NULL DEFAULT '000000',
    CONSTRAINT pk_im_message_report PRIMARY KEY (id),
    CONSTRAINT uk_im_message_report UNIQUE (msg_id, reporter_id)
);

COMMENT ON TABLE im_message_report IS 'IM消息举报记录（同一用户对同一条消息只记一条）';
COMMENT ON COLUMN im_message_report.msg_id IS '被举报消息ID（im_message.msg_id）';
COMMENT ON COLUMN im_message_report.session_id IS '消息所属会话ID';
COMMENT ON COLUMN im_message_report.reporter_id IS '举报人用户ID';
COMMENT ON COLUMN im_message_report.target_user_id IS '被举报消息的发送人用户ID';
COMMENT ON COLUMN im_message_report.reason IS '举报原因（枚举码，前端负责文案）';
COMMENT ON COLUMN im_message_report.description IS '补充说明';
COMMENT ON COLUMN im_message_report.status IS '处理状态：0-待处理 1-已处理 2-已驳回';
COMMENT ON COLUMN im_message_report.create_time IS '举报时间';
COMMENT ON COLUMN im_message_report.tenant_id IS '租户编号';

-- 后台按状态 + 时间倒序受理举报
CREATE INDEX IF NOT EXISTS idx_im_message_report_status
    ON im_message_report (tenant_id, status, create_time DESC);
-- 按举报人追溯
CREATE INDEX IF NOT EXISTS idx_im_message_report_reporter
    ON im_message_report (tenant_id, reporter_id, create_time DESC);
