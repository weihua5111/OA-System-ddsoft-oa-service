-- 20260912：IM 库结构落地（PostgreSQL）
-- 1) conversation_seq 列（B5 原子取号依赖）
-- 2) 强化 client_msg_id 部分唯一索引（忽略空串 + 已删）
-- 3) 读游标表（若不存在）

BEGIN;

-- ---- conversation_seq ----
ALTER TABLE im_message
  ADD COLUMN IF NOT EXISTS conversation_seq BIGINT;

COMMENT ON COLUMN im_message.conversation_seq IS '会话内递增序号（Redis INCR + DB 种子）';

CREATE INDEX IF NOT EXISTS idx_im_message_session_seq
  ON im_message (session_id, conversation_seq)
  WHERE del_flag = '0' AND conversation_seq IS NOT NULL;

-- 历史行补种子：按会话内 send_time/create_time 顺序编号（仅填空）
WITH ordered AS (
  SELECT id,
         ROW_NUMBER() OVER (
           PARTITION BY session_id
           ORDER BY send_time ASC NULLS LAST, create_time ASC NULLS LAST, id ASC
         ) AS seq
  FROM im_message
  WHERE del_flag = '0'
    AND conversation_seq IS NULL
)
UPDATE im_message m
SET conversation_seq = o.seq,
    update_time = NOW()
FROM ordered o
WHERE m.id = o.id;

-- ---- client_msg_id 唯一（比仅 IS NOT NULL 更严：排除空串与软删）----
DROP INDEX IF EXISTS uk_im_message_client_msg_id;
DROP INDEX IF EXISTS uk_client_msg_id;
CREATE UNIQUE INDEX uk_im_message_client_msg_id
  ON im_message (client_msg_id)
  WHERE client_msg_id IS NOT NULL
    AND btrim(client_msg_id) <> ''
    AND del_flag = '0';

-- ---- 读游标表 ----
CREATE TABLE IF NOT EXISTS im_conversation_read_cursor (
  id              VARCHAR(64) PRIMARY KEY,
  user_id         BIGINT NOT NULL,
  session_id      VARCHAR(64) NOT NULL,
  conversation_seq BIGINT NOT NULL DEFAULT 0,
  msg_id          VARCHAR(64),
  last_read_time  TIMESTAMP(6) WITHOUT TIME ZONE,
  create_time     TIMESTAMP(6) WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
  update_time     TIMESTAMP(6) WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uk_im_read_cursor_user_session UNIQUE (user_id, session_id)
);

CREATE INDEX IF NOT EXISTS idx_im_read_cursor_session
  ON im_conversation_read_cursor (session_id);

COMMIT;
