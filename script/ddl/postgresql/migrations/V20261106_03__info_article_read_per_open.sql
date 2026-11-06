-- =============================================================================
-- 阅读明细改为「每次点开记一条」
--
-- 需求（20261106）：/info/news/list 的「阅读」列与阅读明细要随每次点开累计，
-- 第一次点开同样要留下记录。原实现是 (article_id, user_id) 唯一索引 +
-- Service 侧「已读过就直接 return false」，同一人反复打开只留一条、只加一次数。
--
-- 因此这里撤掉唯一约束，改成普通复合索引：
--   · 明细列表（selectArticleReaders）本来就按行返回，撤约束后自然变成逐次记录；
--   · 未读统计（selectColumnCounts / selectClassCounts）不能再靠 LEFT JOIN 阅读表
--     数行数——一人多次阅读会把文章行数放大——同一批改动里已改成 EXISTS 判断。
--
-- 数据：现有记录每人每篇一条，撤唯一索引不影响任何已有行，无需回填。
-- 幂等：DROP INDEX IF EXISTS / CREATE INDEX IF NOT EXISTS 全语句重放安全。
-- =============================================================================

DROP INDEX IF EXISTS uk_info_article_read;

CREATE INDEX IF NOT EXISTS idx_info_read_article_user
    ON info_article_read (article_id, user_id);
