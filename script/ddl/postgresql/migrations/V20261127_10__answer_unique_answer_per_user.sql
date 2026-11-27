-- 一人一答的库级兜底：应用层计数守卫在并发下可被双写绕过，导致重复回答并重复领 QA_ANSWER 积分。
-- 软删行不占名额（删后可重新回答），故用部分唯一索引。
CREATE UNIQUE INDEX IF NOT EXISTS uq_qa_answer_author
    ON qa_answer (question_id, author_id)
    WHERE del_flag = '0';