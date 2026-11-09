-- 20261109-chenweihua：群公告已读记录表
-- 用途：群成员打开群信息面板并看到公告后写入已读，群公告列表据此展示「已读人数」。
-- 幂等：IF NOT EXISTS；唯一约束 (announcement_id, user_id) 保证同一用户同一公告只记一条。

CREATE TABLE IF NOT EXISTS im_group_announcement_read (
    id              VARCHAR(64) NOT NULL,
    announcement_id VARCHAR(64) NOT NULL,
    group_id        VARCHAR(64) NOT NULL,
    user_id         VARCHAR(64) NOT NULL,
    read_time       TIMESTAMP   NOT NULL DEFAULT now(),
    tenant_id       VARCHAR(20) NOT NULL DEFAULT '000000',
    CONSTRAINT pk_im_group_announcement_read PRIMARY KEY (id),
    CONSTRAINT uk_im_group_announcement_read UNIQUE (announcement_id, user_id)
);

COMMENT ON TABLE im_group_announcement_read IS 'IM群公告已读记录';
COMMENT ON COLUMN im_group_announcement_read.announcement_id IS '公告ID（im_group_announcement.id）';
COMMENT ON COLUMN im_group_announcement_read.group_id IS '群ID（im_group.group_id）';
COMMENT ON COLUMN im_group_announcement_read.user_id IS '已读用户ID';
COMMENT ON COLUMN im_group_announcement_read.read_time IS '首次已读时间';
COMMENT ON COLUMN im_group_announcement_read.tenant_id IS '租户编号';

-- 列表页按群一次查出「当前用户已读的公告」与「每个公告的已读人数」，两个查询共用该索引。
CREATE INDEX IF NOT EXISTS idx_im_group_announcement_read_group
    ON im_group_announcement_read (tenant_id, group_id, announcement_id);
