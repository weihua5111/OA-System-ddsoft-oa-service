-- 20261109-chenweihua：补建群公告表
-- 背景：ImGroupAnnouncement 实体/Repository/Controller 代码早已存在，但仓库里一直没有建表脚本，
--       运行期发布/查询群公告会报 relation "im_group_announcement" does not exist。
-- 幂等：IF NOT EXISTS，重复执行不改变结果。
-- 字段与 ImGroupAnnouncement 实体一一对应；tenant_id 与 TenantColumnBootstrap 的补齐口径一致（默认 '000000'）。

CREATE TABLE IF NOT EXISTS im_group_announcement (
    id             VARCHAR(64)  NOT NULL,
    group_id       VARCHAR(64)  NOT NULL,
    content        TEXT         NOT NULL,
    publisher_id   VARCHAR(64),
    publisher_name VARCHAR(100),
    publish_time   TIMESTAMP    NOT NULL DEFAULT now(),
    deleted        BOOLEAN      NOT NULL DEFAULT FALSE,
    tenant_id      VARCHAR(20)  NOT NULL DEFAULT '000000',
    CONSTRAINT pk_im_group_announcement PRIMARY KEY (id)
);

COMMENT ON TABLE im_group_announcement IS 'IM群公告';
COMMENT ON COLUMN im_group_announcement.group_id IS '群ID（im_group.group_id）';
COMMENT ON COLUMN im_group_announcement.content IS '公告内容';
COMMENT ON COLUMN im_group_announcement.publisher_id IS '发布人用户ID';
COMMENT ON COLUMN im_group_announcement.publisher_name IS '发布人姓名（冗余存储）';
COMMENT ON COLUMN im_group_announcement.publish_time IS '发布时间';
COMMENT ON COLUMN im_group_announcement.deleted IS '逻辑删除标记';
COMMENT ON COLUMN im_group_announcement.tenant_id IS '租户编号';

-- 对应 Repository.findByGroupId 的查询：租户 + 群 + 未删除，按发布时间倒序；部分索引避免把已删除行纳入。
CREATE INDEX IF NOT EXISTS idx_im_group_announcement_group
    ON im_group_announcement (tenant_id, group_id, publish_time DESC)
    WHERE deleted = FALSE;
