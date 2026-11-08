-- ============================================================================
-- 20261107-chenweihua：个人日历「协同人 + 工作情况回复」+ 日程扩展字段
--
-- 背景：
--   前端 rili-calendar 新增四类能力，fe_oa_calendar_event 现有列均无法承载：
--   1) 协同人（日程参与人，可查看日程并在详情回复工作情况）；
--   2) 工作情况回复（内容 + 进行中/已完成状态 + 附件 + @人员，时间轴展示）；
--   3) 日程内容（富文本 HTML）与日程附件；
--   4) 重复明细（每周选星期 / 每月按日或第几周周几 / 每年按月日、月第几周周几、季度日）。
--
-- 设计取舍（与 V20261107_01__okr_objective_collaborator_reply.sql 同一套口径）：
--   1. 协同人用独立关联表而不是 CSV 列：需要按 user_id 反查「我参与的日程」
--      （协同人可见性过滤），CSV 走不了索引；
--   2. 回复附件与 @ 名单存 JSON 文本列：不可变、无反查需求，不建独立表；
--      日程附件同理存 event 表 attach_json；
--   3. 重复明细存 recurrence_detail JSON 文本列而不是拆 RRULE 字符串列：
--      联动项多且成组（byType 决定哪组字段有效），JSON 与前端结构一一对应，
--      展开逻辑读取一次解析即可；
--   4. 回复归属用 event_id（序列主记录 id）：重复事件编辑作用于整个序列，
--      协同人与评论同样按序列共享。
--
-- 约定：id 雪花 bigint；主键显式命名；索引 IF NOT EXISTS 幂等；关键列带 COMMENT；
--       del_flag 逻辑删除；协同人唯一索引带 del_flag 条件，移除后可重新添加。
-- ============================================================================

BEGIN;

-- ----------------------------------------------------------------------------
-- 日程扩展列（fe_oa_calendar_event）
-- ----------------------------------------------------------------------------
ALTER TABLE fe_oa_calendar_event ADD COLUMN IF NOT EXISTS rich_content      TEXT;
ALTER TABLE fe_oa_calendar_event ADD COLUMN IF NOT EXISTS attach_json       TEXT;
ALTER TABLE fe_oa_calendar_event ADD COLUMN IF NOT EXISTS recurrence_detail TEXT;

COMMENT ON COLUMN fe_oa_calendar_event.rich_content      IS '日程内容（富文本HTML，展示前需净化）';
COMMENT ON COLUMN fe_oa_calendar_event.attach_json       IS '日程附件 JSON 数组：[{"ossId":"..","name":"文件名","url":"访问路径"}]';
COMMENT ON COLUMN fe_oa_calendar_event.recurrence_detail IS '重复明细 JSON：{"weekdays":[..],"byType":"monthDay|weekDay|quarterDay","dayOfMonth":n,"weekOfMonth":n,"month":n,"weekOrdinal":n,"weekday":n,"quarter":n,"dayOfQuarter":n}';

-- ----------------------------------------------------------------------------
-- 日程协同人
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_oa_calendar_collaborator (
    id         BIGINT      NOT NULL,
    event_id   BIGINT      NOT NULL,
    user_id    BIGINT      NOT NULL,
    user_name  VARCHAR(60),
    avatar     VARCHAR(255),
    del_flag   VARCHAR(1)  NOT NULL DEFAULT '0',
    tenant_code VARCHAR(32),
    remark     VARCHAR(500),
    create_by  VARCHAR(64),
    create_time TIMESTAMP,
    update_by  VARCHAR(64),
    update_time TIMESTAMP,
    CONSTRAINT pk_fe_oa_calendar_collaborator PRIMARY KEY (id)
);
COMMENT ON TABLE fe_oa_calendar_collaborator IS 'OA日程协同人（参与人，可查看该日程）';
COMMENT ON COLUMN fe_oa_calendar_collaborator.event_id IS '日程序列主记录 id，对齐 fe_oa_calendar_event.id';
COMMENT ON COLUMN fe_oa_calendar_collaborator.user_id IS '协同人用户 id，对齐 sys_user.user_id';
COMMENT ON COLUMN fe_oa_calendar_collaborator.user_name IS '协同人姓名快照（列表展示不再回查用户表）';

-- 日程 → 协同人（详情回填、编辑表单回显）
CREATE INDEX IF NOT EXISTS idx_oa_cal_collab_event ON fe_oa_calendar_collaborator (event_id);
-- 用户 → 日程（协同人可见性过滤：我参与的日程集合）
CREATE INDEX IF NOT EXISTS idx_oa_cal_collab_user ON fe_oa_calendar_collaborator (user_id);
-- 同一日程同一用户不重复；del_flag 参与条件保证移除后可重新添加
CREATE UNIQUE INDEX IF NOT EXISTS uk_oa_cal_collab_event_user
    ON fe_oa_calendar_collaborator (event_id, user_id) WHERE del_flag = '0';

-- ----------------------------------------------------------------------------
-- 工作情况回复（时间轴评论）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_oa_calendar_reply (
    id              BIGINT      NOT NULL,
    event_id        BIGINT      NOT NULL,
    content         TEXT        NOT NULL,
    work_status     VARCHAR(20) NOT NULL DEFAULT 'ongoing',
    attach_json     TEXT,
    mention_json    TEXT,
    create_by_name  VARCHAR(60),
    del_flag        VARCHAR(1)  NOT NULL DEFAULT '0',
    tenant_code     VARCHAR(32),
    remark          VARCHAR(500),
    create_by       VARCHAR(64),
    create_time     TIMESTAMP,
    update_by       VARCHAR(64),
    update_time     TIMESTAMP,
    CONSTRAINT pk_fe_oa_calendar_reply PRIMARY KEY (id)
);
COMMENT ON TABLE fe_oa_calendar_reply IS 'OA日程工作情况回复（内容/状态/附件/@人员，详情页时间轴）';
COMMENT ON COLUMN fe_oa_calendar_reply.event_id IS '日程序列主记录 id，对齐 fe_oa_calendar_event.id';
COMMENT ON COLUMN fe_oa_calendar_reply.work_status IS 'notStarted 未开始 / ongoing 进行中 / overdue 已超期 / done 已完成';
COMMENT ON COLUMN fe_oa_calendar_reply.attach_json IS '附件 JSON 数组：[{"ossId":"..","name":"文件名","url":"访问路径"}]';
COMMENT ON COLUMN fe_oa_calendar_reply.mention_json IS '被@人员 JSON 数组：[{"id":"用户id","name":"姓名"}]，等同时分享';

-- 某日程的回复列表（时间轴正序）
CREATE INDEX IF NOT EXISTS idx_oa_cal_reply_event ON fe_oa_calendar_reply (event_id, create_time);

COMMIT;
