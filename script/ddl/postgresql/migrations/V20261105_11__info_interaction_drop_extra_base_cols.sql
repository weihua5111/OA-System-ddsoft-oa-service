-- =============================================================================
-- 信息平台 · 迁移：还原互动表的多余基础列（20261105-chenweihua）
--
-- 背景
--   info_article_like / _collection / _read 这三张表本来只有
--   id / article_id / user_id / (user_name) / create_time 或 read_time / tenant_code / tenant_id，
--   没有 create_by、update_by、update_time、del_flag（_read 连 create_time 也没有）。
--   此前为了迁就 CommunityBasePO 的自动填充与 @TableLogic，把这几列补了上去——
--   正确做法是反过来：表里没有的列就不该出现在 PO 里，
--   三个 PO 已改为不继承 CommunityBasePO，这里把补上去的列一并撤掉。
--
--   取消点赞/收藏随之回到物理删除（无 del_flag 即无软删），
--   所以唯一索引要退回不带 WHERE 的全表唯一索引；
--   部分索引若留着，DROP COLUMN 会因索引依赖而失败，故先换索引再删列。
--
-- 这三张表当前均为 0 行，撤列不丢任何数据。
-- 幂等：DROP ... IF EXISTS / ADD COLUMN IF NOT EXISTS 全语句重放安全。
-- =============================================================================

-- ---------------------------------------------------------- 一、唯一索引还原
DROP INDEX IF EXISTS uk_info_article_like;
DROP INDEX IF EXISTS uk_info_article_collection;
DROP INDEX IF EXISTS uk_info_article_read;

CREATE UNIQUE INDEX IF NOT EXISTS uk_info_article_like
    ON info_article_like (article_id, user_id);

CREATE UNIQUE INDEX IF NOT EXISTS uk_info_article_collection
    ON info_article_collection (article_id, user_id);

CREATE UNIQUE INDEX IF NOT EXISTS uk_info_article_read
    ON info_article_read (article_id, user_id);

-- ------------------------------------------------------ 二、撤掉补上去的基础列
ALTER TABLE info_article_like
    DROP COLUMN IF EXISTS create_by,
    DROP COLUMN IF EXISTS update_by,
    DROP COLUMN IF EXISTS update_time,
    DROP COLUMN IF EXISTS del_flag;

ALTER TABLE info_article_collection
    DROP COLUMN IF EXISTS create_by,
    DROP COLUMN IF EXISTS update_by,
    DROP COLUMN IF EXISTS update_time,
    DROP COLUMN IF EXISTS del_flag;

ALTER TABLE info_article_read
    DROP COLUMN IF EXISTS create_by,
    DROP COLUMN IF EXISTS create_time,
    DROP COLUMN IF EXISTS update_by,
    DROP COLUMN IF EXISTS update_time,
    DROP COLUMN IF EXISTS del_flag;
