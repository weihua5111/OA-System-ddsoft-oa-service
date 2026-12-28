-- 20261227-chenweihua 会话级序列号表（im_session_seq）
-- 说明：ImMessageRepositoryImpl.getNextConversationSeq 自 20261227 起改走 DB 事务内原子取号：
--   ImMessageMapper.nextSessionSeq 执行
--   INSERT INTO im_session_seq (session_id, seq) VALUES (?, 1)
--   ON CONFLICT (session_id) DO UPDATE SET seq = im_session_seq.seq + 1
--   RETURNING seq
-- 同事务提交/回滚即序列提交/回滚，不再依赖 Redis INCR，回滚不再产生序列空洞。
-- 幂等：建表 IF NOT EXISTS，可重放。

CREATE TABLE IF NOT EXISTS im_session_seq (
    session_id  varchar(64) NOT NULL PRIMARY KEY,
    seq         bigint      NOT NULL DEFAULT 0,
    tenant_id   varchar(20) NOT NULL DEFAULT '000000',
    update_time timestamp   NOT NULL DEFAULT now()
);

COMMENT ON TABLE im_session_seq IS 'IM 会话级消息序列号（事务内原子取号，按 session_id 唯一）';

-- 存量回填：已存在的会话从 im_message 当前最大 conversation_seq 续号，
-- 避免老会话新消息从 1 重新开始导致序列重复/乱序；空表首次建表时回填，可重放（ON CONFLICT DO NOTHING）。
INSERT INTO im_session_seq (session_id, seq, tenant_id)
SELECT session_id, COALESCE(MAX(conversation_seq), 0), COALESCE(MAX(tenant_id), '000000')
FROM im_message
WHERE del_flag = '0'
GROUP BY session_id
ON CONFLICT (session_id) DO NOTHING;