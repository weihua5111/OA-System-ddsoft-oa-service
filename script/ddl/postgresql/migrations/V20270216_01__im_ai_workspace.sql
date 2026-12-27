-- 20261227-chenweihua IM AI 工作台：待办落库/转日程、FAQ 与知识库推荐、AI 审计、托管规则、定时摘要
-- 说明：全部表按 tenant_id 隔离，与现有 IM / D2 表同一租户口径；建表 IF NOT EXISTS 保证可重复执行。
-- 安全约束：AI 仅产出候选与人工确认的正向动作，本迁移不新增任何自动外发消息通道。

-- 待办落库（由 AI 待办候选经人工确认后写入；可进一步转日程）
CREATE TABLE IF NOT EXISTS im_ai_todo (
    id                  bigserial    PRIMARY KEY,
    tenant_id           varchar(20)  NOT NULL DEFAULT '000000',
    user_id             bigint       NOT NULL,
    session_id          varchar(64)  NOT NULL,
    session_type        varchar(16)  NOT NULL DEFAULT 'friend',
    session_name        varchar(200),
    content             varchar(1000) NOT NULL,
    status              varchar(16)  NOT NULL DEFAULT 'PENDING',
    calendar_event_id   varchar(64),
    schedule_start_time timestamp,
    schedule_end_time   timestamp,
    created_at          timestamp    NOT NULL DEFAULT now(),
    updated_at          timestamp    NOT NULL DEFAULT now()
);
-- 个人待办列表查询路径：租户 + 用户 + 状态，按创建时间倒序
CREATE INDEX IF NOT EXISTS idx_im_ai_todo_user
    ON im_ai_todo (tenant_id, user_id, status, created_at DESC);

-- FAQ 知识条目（后台可维护，IM AI 推荐回复命中后累加 hit_count）
CREATE TABLE IF NOT EXISTS im_ai_faq (
    id         bigserial    PRIMARY KEY,
    tenant_id  varchar(20)  NOT NULL DEFAULT '000000',
    question   varchar(500) NOT NULL,
    answer     text         NOT NULL,
    keywords   varchar(500),
    category   varchar(64),
    enabled    smallint     NOT NULL DEFAULT 1,
    hit_count  integer      NOT NULL DEFAULT 0,
    created_by bigint,
    created_at timestamp    NOT NULL DEFAULT now(),
    updated_at timestamp    NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_im_ai_faq_tenant
    ON im_ai_faq (tenant_id, enabled, category);

-- AI 操作审计（安全底座：所有 AI 工作台动作留痕，失败不阻断业务）
CREATE TABLE IF NOT EXISTS im_ai_audit_log (
    id          bigserial    PRIMARY KEY,
    tenant_id   varchar(20)  NOT NULL DEFAULT '000000',
    user_id     bigint,
    action      varchar(64)  NOT NULL,
    session_id  varchar(64),
    session_type varchar(16),
    blocked     boolean      NOT NULL DEFAULT false,
    duration_ms integer,
    detail      varchar(1000),
    created_at  timestamp    NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_im_ai_audit_user
    ON im_ai_audit_log (tenant_id, user_id, created_at DESC);

-- 托管规则引擎：关键词规则命中后在未读/我未回复聚合与摘要中给出提醒（仅提醒，不自动发送）
CREATE TABLE IF NOT EXISTS im_ai_takeover_rule (
    id         bigserial   PRIMARY KEY,
    tenant_id  varchar(20) NOT NULL DEFAULT '000000',
    user_id    bigint      NOT NULL,
    keyword    varchar(100) NOT NULL,
    action     varchar(32) NOT NULL DEFAULT 'REMIND',
    enabled    smallint    NOT NULL DEFAULT 1,
    created_at timestamp   NOT NULL DEFAULT now(),
    updated_at timestamp   NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_im_ai_takeover_rule
    ON im_ai_takeover_rule (tenant_id, user_id, keyword);

-- 定时摘要订阅（每人一条；last_run_date 用作跨实例幂等闸门）
CREATE TABLE IF NOT EXISTS im_ai_digest_sub (
    user_id       bigint      PRIMARY KEY,
    tenant_id     varchar(20) NOT NULL DEFAULT '000000',
    enabled       smallint    NOT NULL DEFAULT 1,
    run_hour      integer     NOT NULL DEFAULT 9,
    last_run_date date,
    updated_at    timestamp   NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_im_ai_digest_sub_due
    ON im_ai_digest_sub (enabled, run_hour);

-- 定时摘要产出（按天保留，供前端「定时摘要」查看）
CREATE TABLE IF NOT EXISTS im_ai_digest (
    id          bigserial   PRIMARY KEY,
    tenant_id   varchar(20) NOT NULL DEFAULT '000000',
    user_id     bigint      NOT NULL,
    digest_date date        NOT NULL,
    content     text        NOT NULL,
    created_at  timestamp   NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_im_ai_digest_user
    ON im_ai_digest (tenant_id, user_id, digest_date DESC);
