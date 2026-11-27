-- 20261127-chenweihua：问答列表补索引（P1 性能收口）
-- 1) 广场默认/latest/bounty/unanswered 排序为 is_top DESC, create_time DESC，
--    现有 idx_qa_question_status_time(status, create_time) 只在带状态筛选时可用，
--    默认首页仍走排序 + 过滤，补 (is_top, create_time) 部分索引。
-- 2) 「我的提问」按 author_id 过滤后按 create_time 排序，原单列 author 索引需回表再排序，
--    升级为 (author_id, create_time DESC)，并移除被完全覆盖的旧单列索引。
-- 均使用 IF [NOT] EXISTS，可重复执行；已应用的旧迁移保持冻结，仅新增本文件。

CREATE INDEX IF NOT EXISTS idx_qa_question_top_time
    ON qa_question (is_top DESC, create_time DESC) WHERE del_flag = '0';

CREATE INDEX IF NOT EXISTS idx_qa_question_author_time
    ON qa_question (author_id, create_time DESC) WHERE del_flag = '0';

DROP INDEX IF EXISTS idx_qa_question_author;