-- 20261106-chenweihua-个人日历事件表
-- 覆盖日历模块（PC 端 rili-calendar / 移动端日历）的日程增删改查。
-- 幂等：IF NOT EXISTS，重跑不改变结果。

CREATE TABLE IF NOT EXISTS fe_oa_calendar_event (
    id              BIGINT       NOT NULL,
    user_id         BIGINT       NOT NULL,
    title           VARCHAR(200) NOT NULL,
    content         TEXT,
    start_time      TIMESTAMP    NOT NULL,
    end_time        TIMESTAMP,
    event_type      VARCHAR(20)  DEFAULT 'personal',
    remind_minutes  INTEGER,
    location        VARCHAR(200),
    color           VARCHAR(20),
    all_day         BOOLEAN      DEFAULT FALSE,
    recurrence_rule VARCHAR(120),
    source_id       BIGINT,
    source_type     VARCHAR(50),
    create_by       VARCHAR(64),
    create_time     TIMESTAMP,
    update_by       VARCHAR(64),
    update_time     TIMESTAMP,
    remark          VARCHAR(500),
    del_flag        VARCHAR(1)   DEFAULT '0',
    tenant_code     VARCHAR(32),
    CONSTRAINT pk_fe_oa_calendar_event PRIMARY KEY (id)
);

COMMENT ON TABLE fe_oa_calendar_event IS 'OA个人日历事件';
COMMENT ON COLUMN fe_oa_calendar_event.user_id IS '归属用户ID';
COMMENT ON COLUMN fe_oa_calendar_event.event_type IS '事件类型: personal/meeting/task/birthday/holiday';
COMMENT ON COLUMN fe_oa_calendar_event.recurrence_rule IS '重复规则: NONE/DAILY/WEEKLY/MONTHLY/YEARLY';
COMMENT ON COLUMN fe_oa_calendar_event.all_day IS '是否全天事件';

-- 区间查询走 (user_id, start_time) 前缀；跨天事件再由 end_time 过滤，单列索引足够
CREATE INDEX IF NOT EXISTS idx_oa_calendar_event_user_start
    ON fe_oa_calendar_event (user_id, start_time);
CREATE INDEX IF NOT EXISTS idx_oa_calendar_event_user_recur
    ON fe_oa_calendar_event (user_id, recurrence_rule)
    WHERE recurrence_rule IS NOT NULL AND recurrence_rule <> 'NONE';
