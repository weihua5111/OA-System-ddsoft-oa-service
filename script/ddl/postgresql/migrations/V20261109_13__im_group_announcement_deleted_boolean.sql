-- 20261109-chenweihua：修正群公告逻辑删除列类型
-- 背景：V20261109_06 把 deleted 建成 SMALLINT，但 ImGroupAnnouncement.deleted 是 Boolean，
--       MyBatis-Plus 生成的 SQL 为 "deleted = ?" 且参数为 boolean，PostgreSQL 报
--       "operator does not exist: smallint = boolean"，公告列表/详情整体不可用。
-- 处理：改成 boolean（与实体、与仓库查询的 false 语义一致）；先删部分索引再改类型，最后按新类型重建。

DROP INDEX IF EXISTS idx_im_group_announcement_group;

ALTER TABLE im_group_announcement
    ALTER COLUMN deleted DROP DEFAULT;

ALTER TABLE im_group_announcement
    ALTER COLUMN deleted TYPE boolean USING (deleted <> 0);

ALTER TABLE im_group_announcement
    ALTER COLUMN deleted SET DEFAULT false;

CREATE INDEX IF NOT EXISTS idx_im_group_announcement_group
    ON im_group_announcement (tenant_id, group_id, publish_time DESC)
    WHERE deleted = false;
