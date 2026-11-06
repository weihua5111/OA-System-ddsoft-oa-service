-- =============================================================================
-- 信息平台 · 全员公告按人已读（20261106-chenweihua）
--
-- 背景
--   info_notice 一行代表一条消息：target_user_id 有值 = 只发给这个人；
--   target_user_id = '' = 全员公告（一行同时服务所有能看到它的用户）。
--   已读状态原先只有 info_notice.is_read 一列，于是全员公告的「已读」变成全局唯一开关：
--   任意一人点开，所有人的铃铛红点同时消失；首页未读数（unreadNoticeCount 把
--   target_user_id='' 一起计入）也跟着失真。
--
-- 方案
--   新建 info_notice_read 明细表，一人一条，只在「一行服务多人」的全员公告上生效：
--     · 个人消息本来就是一人一行，info_notice.is_read 直接可用，不再冗余一份明细，
--       同一事实只存一处；
--     · 全员公告改判「当前用户有没有明细行」，读取与计数都走明细表。
--   因此本表只对 target_user_id = '' 的公告有行，个人消息不写入。
--
--   不撤 info_notice.is_read / read_time：正在跑的实例仍按旧 PO 做全列 SELECT，
--   撤列会让它的下一次公告查询直接报「列不存在」；等该实例换代后再由后续迁移清理。
--
-- 数据：现存 19 条消息全是个人消息、0 条已读、全员公告 0 条，无需回填。
-- 幂等：CREATE ... IF NOT EXISTS 全语句重放安全。
-- =============================================================================

CREATE TABLE IF NOT EXISTS info_notice_read (
    id          bigint       PRIMARY KEY,
    notice_id   bigint       NOT NULL,
    user_id     varchar(64)  NOT NULL,
    read_time   timestamp(6),
    tenant_code varchar(20)           DEFAULT ''::character varying,
    tenant_id   varchar(20)  NOT NULL DEFAULT '000000'::character varying
);

COMMENT ON TABLE info_notice_read IS '全员公告已读明细（一人一条，驱动个人红点与公告已读人数）';
COMMENT ON COLUMN info_notice_read.notice_id IS '公告ID，对应 info_notice.id；仅全员公告（target_user_id 为空）写入本表';
COMMENT ON COLUMN info_notice_read.user_id IS '阅读用户ID（sys_user.user_id 的字符串形式）';

CREATE UNIQUE INDEX IF NOT EXISTS uk_info_notice_read_notice_user
    ON info_notice_read (notice_id, user_id);

CREATE INDEX IF NOT EXISTS idx_info_notice_read_user
    ON info_notice_read (user_id, read_time DESC);

CREATE INDEX IF NOT EXISTS idx_info_notice_read_tenant_id
    ON info_notice_read (tenant_id);
