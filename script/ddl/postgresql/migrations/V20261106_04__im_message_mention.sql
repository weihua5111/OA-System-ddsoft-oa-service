-- 20261106-chenweihua：IM @提及（mention）能力
-- 为什么要独立明细表：@我列表与「有人@我」徽标是按 (user_id, is_read) 的高频条件查询，
-- 放进 im_message.ext_data 的 JSON 里无法走索引，会话一多必然慢查询。
-- im_message 上仍冗余两列，供消息渲染时直接取被@名单，避免每条消息回查明细表。

ALTER TABLE im_message ADD COLUMN IF NOT EXISTS at_user_ids text;
ALTER TABLE im_message ADD COLUMN IF NOT EXISTS at_all smallint NOT NULL DEFAULT 0;
COMMENT ON COLUMN im_message.at_user_ids IS '被提及用户ID，逗号分隔；仅群聊有值';
COMMENT ON COLUMN im_message.at_all IS '1=@所有人（仅群主/管理员可用）';

CREATE TABLE IF NOT EXISTS im_message_mention (
    id             varchar(64) PRIMARY KEY,
    message_id     varchar(64)  NOT NULL,
    session_id     varchar(64)  NOT NULL,
    group_id       varchar(64),
    chat_type      varchar(16)  NOT NULL DEFAULT 'group',
    user_id        bigint       NOT NULL,
    from_user_id   bigint       NOT NULL,
    from_user_name varchar(64),
    mention_type   varchar(16)  NOT NULL,
    is_read        char(1)      NOT NULL DEFAULT '0',
    read_time      timestamp,
    create_time    timestamp    NOT NULL,
    update_time    timestamp,
    del_flag       char(1)      NOT NULL DEFAULT '0',
    tenant_id      varchar(64)
);
COMMENT ON TABLE im_message_mention IS 'IM 消息@提及明细（每人一行，驱动@我列表与提及未读）';
COMMENT ON COLUMN im_message_mention.mention_type IS 'USER=@某人，ALL=@所有人';

CREATE UNIQUE INDEX IF NOT EXISTS uk_im_msg_mention_msg_user ON im_message_mention (message_id, user_id);
CREATE INDEX IF NOT EXISTS idx_im_msg_mention_user_read ON im_message_mention (user_id, is_read, create_time DESC);
CREATE INDEX IF NOT EXISTS idx_im_msg_mention_session ON im_message_mention (user_id, session_id, is_read);

-- 与 unread_count 语义独立：unread_count 是未读条数，mention_unread 是「有人@我」的红点条数
ALTER TABLE im_session ADD COLUMN IF NOT EXISTS mention_unread integer NOT NULL DEFAULT 0;
COMMENT ON COLUMN im_session.mention_unread IS '本会话未读@我条数，与会话未读数独立';
