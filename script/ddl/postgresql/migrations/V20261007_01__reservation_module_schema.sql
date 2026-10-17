-- ============================================================================
-- V20261007_01 预约模块 schema 正式收编进 flyway（20261007-chenweihua）
-- 背景：预约 52 表此前以 db/migration/*.sql 手工脚本形式存在，未走 flyway，
--       环境重建只能靠人肉执行。本迁移把已验证过的四个 DDL 脚本按依赖顺序合并：
--       1) reservation_schema（基础 52 表）  2) reservation_runtime_schema（运行域表/索引）
--       3) p3_apply_form_snapshot（fe_rsv_order 表单快照列）  4) p3_runtime_fix（trace 时间列）
-- 幂等性：全部语句均为 CREATE ... IF NOT EXISTS / ADD COLUMN IF NOT EXISTS / 同类型 ALTER，
--       在已手工执行过的库上重放安全（各语句全部跳过或空转）；
--       联调种子数据（scene 990001 / service 990002 等）不入迁移，仍由 db/migration 种子脚本按需执行。
-- ============================================================================

-- ============================================================================
-- 20261007-chenweihua：综合预约服务系统 · 全量建表脚本（52 张）
--
-- 依据文档：docs/20261007-综合预约服务系统功能方案.md §8 数据库设计
-- 目标库  ：PostgreSQL 18.6 @ localhost:5432 / db=postgres
-- 域划分  ：配置域 27 张（8.1）+ 运行域 23 张（8.2）+ BI 域 2 张（8.3）
--
-- 统一约定：
--   1. 主键统一 bigint，由应用层雪花算法生成（不建 identity，避开批量插入分片性能问题）
--   2. 审计四字段 create_by/create_time/update_by/update_time 由 MyBatis-Plus 自动填充，
--      故实体不再单独声明；del_flag 为软删标记，0 未删 1 已删
--   3. 字符集与排序规则沿用库默认，不逐表重复声明
--   4. 防超卖靠 fe_rsv_slot 的条件更新 + version 乐观锁，唯一约束兜底，不靠先查后写
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 8.1 配置域（27 张）
-- ----------------------------------------------------------------------------

-- 8.1.1 场景分类 / 服务类型
CREATE TABLE IF NOT EXISTS fe_rsv_scene (
    id            bigint       NOT NULL,
    parent_id     bigint       NOT NULL DEFAULT 0,
    code          varchar(64)  NOT NULL,
    name          varchar(128) NOT NULL,
    icon          varchar(128),
    cover         bigint,
    intro         varchar(512),
    feature_flags jsonb,
    sort          int          NOT NULL DEFAULT 0,
    status        char(1)      NOT NULL DEFAULT '0',
    del_flag      char(1)      NOT NULL DEFAULT '0',
    create_by     bigint,
    create_time   timestamp,
    update_by     bigint,
    update_time   timestamp,
    CONSTRAINT pk_fe_rsv_scene PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_scene IS '预约服务场景分类/服务类型';
COMMENT ON COLUMN fe_rsv_scene.feature_flags IS '服务类型级差异配置：apply_remark/service_form/result_fields/checkin_mode/eval_enabled/period_booking/deposit';
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_scene_code ON fe_rsv_scene (code) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_rsv_scene_parent ON fe_rsv_scene (parent_id, sort);

-- 8.1.2 预约服务（核心配置表）
CREATE TABLE IF NOT EXISTS fe_rsv_service (
    id                    bigint       NOT NULL,
    scene_id              bigint       NOT NULL,
    code                  varchar(64)  NOT NULL,
    name                  varchar(128) NOT NULL,
    sub_title             varchar(256),
    service_type          varchar(16)  NOT NULL DEFAULT 'person',
    cover                 bigint,
    summary               varchar(512),
    content               text,
    slot_model            varchar(20)  NOT NULL DEFAULT 'fixed_session',
    duration_min          int          NOT NULL DEFAULT 30,
    buffer_min            int          NOT NULL DEFAULT 10,
    slot_interval_min     int          NOT NULL DEFAULT 30,
    capacity              int          NOT NULL DEFAULT 1,
    place_type            varchar(16)  NOT NULL DEFAULT 'offline',
    address               varchar(256),
    form_apply_id         bigint,
    form_service_id       bigint,
    form_review_id        bigint,
    need_accept           char(1)      NOT NULL DEFAULT '1',
    need_dispatch         char(1)      NOT NULL DEFAULT '1',
    need_provider_confirm char(1)      NOT NULL DEFAULT '1',
    need_applicant_confirm char(1)     NOT NULL DEFAULT '1',
    need_service_form     char(1)      NOT NULL DEFAULT '0',
    need_start            char(1)      NOT NULL DEFAULT '1',
    need_finish           char(1)      NOT NULL DEFAULT '1',
    need_result_confirm   char(1)      NOT NULL DEFAULT '1',
    need_review           char(1)      NOT NULL DEFAULT '1',
    dispatch_mode         varchar(16)  NOT NULL DEFAULT 'none',
    flow_template_id      bigint,
    visible_scope         jsonb,
    need_approval         char(1)      NOT NULL DEFAULT '0',
    biz_form              varchar(16)  NOT NULL DEFAULT 'booking',
    portal_id             bigint,
    data_scope            varchar(16)  NOT NULL DEFAULT 'SERVICE',
    host_can_modify       char(1)      NOT NULL DEFAULT '0',
    refund_rule           varchar(16)  NOT NULL DEFAULT 'full',
    pay_amount            numeric(12,2) NOT NULL DEFAULT 0,
    credential_type       varchar(16)  NOT NULL DEFAULT 'service_voucher',
    status                varchar(16)  NOT NULL DEFAULT 'draft',
    version               int          NOT NULL DEFAULT 0,
    sort                  int          NOT NULL DEFAULT 0,
    del_flag              char(1)      NOT NULL DEFAULT '0',
    create_by             bigint,
    create_time           timestamp,
    update_by             bigint,
    update_time           timestamp,
    CONSTRAINT pk_fe_rsv_service PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_service IS '预约服务配置（核心表，九项环节开关决定状态机走哪几步）';
COMMENT ON COLUMN fe_rsv_service.service_type IS '库存语义：person/asset/virtual';
COMMENT ON COLUMN fe_rsv_service.slot_model IS '时段模型：fixed_session 场次 / rolling 滚动 / date_only 号源（只计总量）';
COMMENT ON COLUMN fe_rsv_service.biz_form IS '业务形态 booking/signup/workorder/repair/onsite（§4.7 五形态合一）';
COMMENT ON COLUMN fe_rsv_service.data_scope IS '数据权限：ALL 全公司 / DEPT 本部门及下级 / SERVICE 仅本服务相关';
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_service_code ON fe_rsv_service (code) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_rsv_service_scene_status ON fe_rsv_service (scene_id, status, del_flag);

-- 8.1.3 预约规则
CREATE TABLE IF NOT EXISTS fe_rsv_service_rule (
    id                        bigint      NOT NULL,
    service_id                bigint      NOT NULL,
    resource_id               bigint,
    lead_time_min             int         NOT NULL DEFAULT 0,
    book_window_days          int         NOT NULL DEFAULT 30,
    cancel_before_minutes     int         NOT NULL DEFAULT 60,
    allow_cancel_after_start  char(1)     NOT NULL DEFAULT '0',
    allow_reschedule          char(1)     NOT NULL DEFAULT '1',
    reschedule_fields         varchar(64) NOT NULL DEFAULT 'time,resource',
    reschedule_deadline_min   int         NOT NULL DEFAULT 120,
    reschedule_limit          int         NOT NULL DEFAULT 1,
    repeat_limit_type         varchar(20) NOT NULL DEFAULT 'same_slot',
    max_per_user_day          int         NOT NULL DEFAULT 0,
    max_per_user_week         int         NOT NULL DEFAULT 0,
    max_pending_per_user      int         NOT NULL DEFAULT 5,
    quantity_max              int         NOT NULL DEFAULT 1,
    waitlist_enabled          char(1)     NOT NULL DEFAULT '1',
    waitlist_confirm_min      int         NOT NULL DEFAULT 15,
    overbook_count            int         NOT NULL DEFAULT 0,
    hold_minutes              int         NOT NULL DEFAULT 15,
    checkin_enabled           char(1)     NOT NULL DEFAULT '1',
    checkin_mode              varchar(16) NOT NULL DEFAULT 'qrcode',
    checkin_before_min        int         NOT NULL DEFAULT 30,
    checkin_after_min         int         NOT NULL DEFAULT 15,
    noshow_limit              int         NOT NULL DEFAULT 3,
    noshow_period_days        int         NOT NULL DEFAULT 90,
    blacklist_days            int         NOT NULL DEFAULT 180,
    is_blacklist_enabled      char(1)     NOT NULL DEFAULT '1',
    passed_policy             varchar(16) NOT NULL DEFAULT 'requeue',
    gen_ahead_days            int         NOT NULL DEFAULT 30,
    reminder_config           jsonb,
    del_flag                  char(1)     NOT NULL DEFAULT '0',
    create_by                 bigint,
    create_time               timestamp,
    update_by                 bigint,
    update_time               timestamp,
    CONSTRAINT pk_fe_rsv_service_rule PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_service_rule IS '预约规则（提前期/取消改约/签到/爽约/候补/库存生成天数）';
COMMENT ON COLUMN fe_rsv_service_rule.resource_id IS '为空表示服务级默认规则；有值则为该资源的覆盖规则';
COMMENT ON COLUMN fe_rsv_service_rule.gen_ahead_days IS '时段库存提前生成天数，与服务级 book_window_days 区分：本字段按规则粒度生效';
COMMENT ON COLUMN fe_rsv_service_rule.passed_policy IS '过号处理：requeue 重排末位 / void 作废 / reschedule 改约';
CREATE INDEX IF NOT EXISTS idx_rsv_rule_service ON fe_rsv_service_rule (service_id, resource_id) WHERE del_flag = '0';

-- 8.1.4 受约资源
CREATE TABLE IF NOT EXISTS fe_rsv_resource (
    id            bigint       NOT NULL,
    service_id    bigint       NOT NULL,
    resource_type varchar(16)  NOT NULL DEFAULT 'person',
    resource_kind varchar(16)  NOT NULL DEFAULT 'person',
    ref_type      varchar(16)  NOT NULL DEFAULT 'sys_user',
    ref_id        bigint,
    user_id       bigint,
    name          varchar(128) NOT NULL,
    code          varchar(64),
    title         varchar(128),
    avatar        bigint,
    intro         varchar(1024),
    dept_id       bigint,
    location      varchar(256),
    capacity      int,
    daily_quota   int          NOT NULL DEFAULT 0,
    tags          jsonb,
    status        varchar(16)  NOT NULL DEFAULT 'enabled',
    sort          int          NOT NULL DEFAULT 0,
    del_flag      char(1)      NOT NULL DEFAULT '0',
    create_by     bigint,
    create_time   timestamp,
    update_by     bigint,
    update_time   timestamp,
    CONSTRAINT pk_fe_rsv_resource PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_resource IS '受约资源（人/空间/物品/名额池，库存与展示两个维度分离）';
COMMENT ON COLUMN fe_rsv_resource.resource_type IS '库存语义 person/asset/virtual';
COMMENT ON COLUMN fe_rsv_resource.resource_kind IS '展示语义 person/room/vehicle/equipment/site/quota';
CREATE INDEX IF NOT EXISTS idx_rsv_resource_service_status ON fe_rsv_resource (service_id, status, del_flag);
CREATE INDEX IF NOT EXISTS idx_rsv_resource_user ON fe_rsv_resource (user_id) WHERE user_id IS NOT NULL;

-- 8.1.5 资源标签（能力匹配用）
CREATE TABLE IF NOT EXISTS fe_rsv_resource_tag (
    id          bigint      NOT NULL,
    resource_id bigint      NOT NULL,
    tag_type    varchar(32) NOT NULL,
    tag_value   varchar(64) NOT NULL,
    CONSTRAINT pk_fe_rsv_resource_tag PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_resource_tag IS '资源标签（skill 技能/region 区域/level 等级），派单能力匹配的主数据';
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_resource_tag ON fe_rsv_resource_tag (resource_id, tag_type, tag_value);
CREATE INDEX IF NOT EXISTS idx_rsv_resource_tag_pair ON fe_rsv_resource_tag (tag_type, tag_value);

-- 8.1.6 时段规则（排班模板）
CREATE TABLE IF NOT EXISTS fe_rsv_slot_rule (
    id             bigint       NOT NULL,
    service_id     bigint       NOT NULL,
    resource_id    bigint,
    rule_name      varchar(128) NOT NULL,
    week_day       int          NOT NULL DEFAULT 0,
    weekdays       varchar(32),
    date_from      date,
    date_to        date,
    time_from      time,
    time_to        time,
    slot_minutes   int          NOT NULL DEFAULT 30,
    slot_length_min int,
    interval_min   int,
    sessions       jsonb,
    capacity       int          NOT NULL DEFAULT 1,
    repeat_when    jsonb,
    priority       int          NOT NULL DEFAULT 0,
    status         char(1)      NOT NULL DEFAULT '0',
    del_flag       char(1)      NOT NULL DEFAULT '0',
    create_by      bigint,
    create_time    timestamp,
    update_by      bigint,
    update_time    timestamp,
    CONSTRAINT pk_fe_rsv_slot_rule PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_slot_rule IS '时段规则（排班模板，展开后生成 fe_rsv_slot 库存）';
COMMENT ON COLUMN fe_rsv_slot_rule.weekdays IS '生效星期集合如 1,2,3,4,5，与 week_day 二选一，集合优先';
CREATE INDEX IF NOT EXISTS idx_rsv_slot_rule_service ON fe_rsv_slot_rule (service_id, status) WHERE del_flag = '0';

-- 8.1.7 排班例外（停诊/加场/节假日）
CREATE TABLE IF NOT EXISTS fe_rsv_slot_exception (
    id             bigint      NOT NULL,
    service_id     bigint      NOT NULL,
    resource_id    bigint,
    exception_date date        NOT NULL,
    exception_type varchar(16) NOT NULL,
    time_from      time,
    time_to        time,
    capacity       int,
    reason         varchar(256),
    del_flag       char(1)     NOT NULL DEFAULT '0',
    create_by      bigint,
    create_time    timestamp,
    update_by      bigint,
    update_time    timestamp,
    CONSTRAINT pk_fe_rsv_slot_exception PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_slot_exception IS '排班例外（holiday 节假日/workday 补班/closed 暂停/extend 加场）';
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_slot_exception ON fe_rsv_slot_exception (service_id, resource_id, exception_date);

-- 8.1.8 时段库存（核心，防超卖主战场）
CREATE TABLE IF NOT EXISTS fe_rsv_slot (
    id            bigint      NOT NULL,
    service_id    bigint      NOT NULL,
    resource_id   bigint,
    slot_date     date        NOT NULL,
    start_time    time        NOT NULL,
    end_time      time        NOT NULL,
    session_name  varchar(64),
    capacity      int         NOT NULL DEFAULT 0,
    booked_count  int         NOT NULL DEFAULT 0,
-- 20261007-chenweihua：remain 是 capacity/booked_count 的派生值，按手册 P2-16「remain 在 Java 侧算、
-- 不落库」删除该列。落库会产生两个真相来源：扣减只改 booked_count 不改 remain 时，
-- 两者必然漂移，且漂移后无法判断哪个是真值。查询时在 Java 侧算 capacity - booked_count - locked_count。
    locked_count  int         NOT NULL DEFAULT 0,
    waitlist_count int        NOT NULL DEFAULT 0,
    status        varchar(16) NOT NULL DEFAULT 'open',
    version       int         NOT NULL DEFAULT 0,
    gen_source    varchar(16) NOT NULL DEFAULT 'rule',
    del_flag      char(1)     NOT NULL DEFAULT '0',
    create_by     bigint,
    create_time   timestamp,
    update_by     bigint,
    update_time   timestamp,
    CONSTRAINT pk_fe_rsv_slot PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_slot IS '时段库存。并发扣减必须走单条条件更新（SET booked_count=booked_count+n, version=version+1 WHERE id=? AND booked_count+n<=capacity AND version=?），影响行数 0 即抢位失败，严禁先查后写；remain 不落库，查询时在 Java 侧算';
COMMENT ON COLUMN fe_rsv_slot.gen_source IS '生成来源 rule 规则展开 / manual 手工 / exception 例外加场';
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_slot ON fe_rsv_slot (service_id, resource_id, slot_date, start_time, end_time) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_rsv_slot_query ON fe_rsv_slot (service_id, slot_date, status);
CREATE INDEX IF NOT EXISTS idx_rsv_slot_resource_date ON fe_rsv_slot (resource_id, slot_date);

-- 8.1.9 资源排休
CREATE TABLE IF NOT EXISTS fe_rsv_resource_leave (
    id           bigint      NOT NULL,
    resource_id  bigint      NOT NULL,
    leave_type   varchar(16) NOT NULL,
    start_time   timestamp  NOT NULL,
    end_time     timestamp  NOT NULL,
    reason       varchar(256),
    status       varchar(16) NOT NULL DEFAULT 'pending',
    approve_by   bigint,
    approve_time timestamp,
    del_flag     char(1)     NOT NULL DEFAULT '0',
    create_by    bigint,
    create_time  timestamp,
    update_by    bigint,
    update_time  timestamp,
    CONSTRAINT pk_fe_rsv_resource_leave PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_resource_leave IS '资源排休。审批通过时覆盖时段置 closed，但已有预约的时段不得静默关闭，须推工作台改派';
CREATE INDEX IF NOT EXISTS idx_rsv_leave_resource ON fe_rsv_resource_leave (resource_id, status);

-- 8.1.10 表单定义
CREATE TABLE IF NOT EXISTS fe_rsv_form_def (
    id           bigint       NOT NULL,
    service_id   bigint       NOT NULL,
    form_type    varchar(16)  NOT NULL,
    form_name    varchar(128) NOT NULL,
    form_content jsonb,
    form_option  jsonb,
    version      int          NOT NULL DEFAULT 1,
    status       char(1)      NOT NULL DEFAULT '0',
    del_flag     char(1)      NOT NULL DEFAULT '0',
    create_by    bigint,
    create_time  timestamp,
    update_by    bigint,
    update_time  timestamp,
    CONSTRAINT pk_fe_rsv_form_def PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_form_def IS '表单定义（form-create rule JSON）。订单保存完整内容快照，此表改版不影响存量单';
CREATE INDEX IF NOT EXISTS idx_rsv_form_service ON fe_rsv_form_def (service_id, form_type, status) WHERE del_flag = '0';

-- 8.1.11 派单规则
CREATE TABLE IF NOT EXISTS fe_rsv_dispatch_rule (
    id                     bigint       NOT NULL,
    service_id             bigint       NOT NULL,
    name                   varchar(128) NOT NULL,
    mode                   varchar(16)  NOT NULL DEFAULT 'manual',
    strategy               varchar(20)  NOT NULL DEFAULT 'round_robin',
    match_tags             jsonb,
    fixed_resource_id      bigint,
    rule_chain             jsonb,
    max_daily_per_resource int          NOT NULL DEFAULT 0,
    timeout_min            int          NOT NULL DEFAULT 30,
    defer_times            int          NOT NULL DEFAULT 2,
    claim_pool_enabled     char(1)      NOT NULL DEFAULT '0',
    claim_qualify_rule     varchar(20)  NOT NULL DEFAULT 'service',
    claim_minutes          int          NOT NULL DEFAULT 5,
    claim_max_per_person   int          NOT NULL DEFAULT 0,
    claim_release_mode     varchar(16)  NOT NULL DEFAULT 'expire',
    fallback_mode          varchar(16)  NOT NULL DEFAULT 'to_manual',
    cursor_value           bigint,
    enabled                char(1)      NOT NULL DEFAULT '0',
    del_flag               char(1)      NOT NULL DEFAULT '0',
    create_by              bigint,
    create_time            timestamp,
    update_by              bigint,
    update_time            timestamp,
    CONSTRAINT pk_fe_rsv_dispatch_rule PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_dispatch_rule IS '派单规则（手动/自动 + 规则链 + 抢单池规则）';
COMMENT ON COLUMN fe_rsv_dispatch_rule.strategy IS '派单策略 round_robin 轮询/least_load 最闲/skill_match 能力匹配/fixed 指定/pool_claim 抢单池';
COMMENT ON COLUMN fe_rsv_dispatch_rule.claim_qualify_rule IS '抢单资格 service 仅本服务/dept 本部门/tag 具备标签';

-- 8.1.12 通知模板 / 通知规则
CREATE TABLE IF NOT EXISTS fe_rsv_notify_tpl (
    id           bigint       NOT NULL,
    service_id   bigint,
    event_key    varchar(64)  NOT NULL,
    channel      varchar(16)  NOT NULL DEFAULT 'site',
    title_tpl    varchar(256),
    content_tpl  text,
    offset_min   int          NOT NULL DEFAULT 0,
    enabled      char(1)      NOT NULL DEFAULT '0',
    del_flag     char(1)      NOT NULL DEFAULT '0',
    create_by    bigint,
    create_time  timestamp,
    update_by    bigint,
    update_time  timestamp,
    CONSTRAINT pk_fe_rsv_notify_tpl PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_notify_tpl IS '通知模板（复用系统既有通道，只落发送记录，不新建通道体系）';
COMMENT ON COLUMN fe_rsv_notify_tpl.offset_min IS '相对服务开始时间的偏移分钟，负数表示提前提醒';

-- 8.1.13 流程模板（P2）
CREATE TABLE IF NOT EXISTS fe_rsv_flow_template (
    id         bigint      NOT NULL,
    name       varchar(128) NOT NULL,
    code       varchar(64) NOT NULL,
    version    int         NOT NULL DEFAULT 1,
    status     char(1)     NOT NULL DEFAULT '0',
    del_flag   char(1)     NOT NULL DEFAULT '0',
    create_by  bigint,
    create_time timestamp,
    update_by  bigint,
    update_time timestamp,
    CONSTRAINT pk_fe_rsv_flow_template PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_flow_template IS '流程模板（步骤级超时/执行人配置，服务未绑定时回落九项 need_* 开关）';

-- 8.1.14 流程步骤（P2）
CREATE TABLE IF NOT EXISTS fe_rsv_flow_step (
    id              bigint      NOT NULL,
    template_id     bigint      NOT NULL,
    step_no         int         NOT NULL,
    step_key        varchar(32) NOT NULL,
    enabled         char(1)     NOT NULL DEFAULT '1',
    auto_skip       char(1)     NOT NULL DEFAULT '0',
    executor_type   varchar(16) NOT NULL,
    timeout_minutes int         NOT NULL DEFAULT 0,
    sort            int         NOT NULL DEFAULT 0,
    CONSTRAINT pk_fe_rsv_flow_step PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_flow_step IS '流程步骤（step_key 决定对应 need_* 开关；auto_skip=1 时该步骤自动跳过）';
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_flow_step ON fe_rsv_flow_step (template_id, step_no);

-- 8.1.15 场景配置包
CREATE TABLE IF NOT EXISTS fe_rsv_catalog (
    id          bigint       NOT NULL,
    name        varchar(128) NOT NULL,
    code        varchar(64)  NOT NULL,
    pack        jsonb,
    version     int          NOT NULL DEFAULT 1,
    apply_count int          NOT NULL DEFAULT 0,
    status      char(1)      NOT NULL DEFAULT '0',
    del_flag    char(1)      NOT NULL DEFAULT '0',
    create_by   bigint,
    create_time timestamp,
    update_by   bigint,
    update_time timestamp,
    CONSTRAINT pk_fe_rsv_catalog PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_catalog IS '场景配置包（整包序列化，导入即可复现一个完整场景）';

-- 8.1.16 业务形态与门户品牌（§4.7）
CREATE TABLE IF NOT EXISTS fe_rsv_portal (
    id                 bigint       NOT NULL,
    code               varchar(64)  NOT NULL,
    name               varchar(128) NOT NULL,
    biz_form           varchar(16)  NOT NULL,
    parent_id          bigint,
    portal_key         varchar(64)  NOT NULL,
    site_name          varchar(128),
    site_subtitle      varchar(256),
    logo_url           varchar(512),
    logo_dark_url      varchar(512),
    favicon_url        varchar(512),
    brand_color        varchar(16),
    accent_color       varchar(16),
    color_tokens       jsonb,
    theme_mode         varchar(16)  NOT NULL DEFAULT 'light',
    font_family        varchar(256),
    radius_style       varchar(16)  NOT NULL DEFAULT 'rounded',
    density            varchar(16)  NOT NULL DEFAULT 'compact',
    login_bg_url       varchar(512),
    login_display_mode varchar(16)  NOT NULL DEFAULT 'cover',
    welcome_text       varchar(512),
    terms_text         text,
    show_power_by      char(1)      NOT NULL DEFAULT '1',
    hero_title         varchar(128),
    hero_subtitle      varchar(256),
    banner_urls        jsonb,
    notice_text        varchar(1024),
    nav_labels         jsonb,
    action_labels      jsonb,
    status_labels      jsonb,
    quick_entries      jsonb,
    layout_blocks      jsonb,
    notify_sender_name varchar(64),
    notify_footer      varchar(512),
    sms_sign           varchar(32),
    feature_flags      jsonb,
    default_config     jsonb,
    status             char(1)      NOT NULL DEFAULT '0',
    remark             varchar(512),
    del_flag           char(1)      NOT NULL DEFAULT '0',
    create_by          bigint,
    create_time        timestamp,
    update_by          bigint,
    update_time        timestamp,
    CONSTRAINT pk_fe_rsv_portal PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_portal IS '业务形态与门户品牌（白标配置）。前端只读 CSS 变量，不硬编码颜色与文案';
COMMENT ON COLUMN fe_rsv_portal.parent_id IS '上级门户，用于品牌级联继承：本级未配的项向上回落，再回落 biz_form 默认档';
COMMENT ON COLUMN fe_rsv_portal.default_config IS '该形态默认配置档（环节开关/编号前缀 noPrefix/SLA 口径/术语），服务级未配时读此值';
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_portal_key ON fe_rsv_portal (portal_key) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_rsv_portal_form ON fe_rsv_portal (biz_form, status);

-- 8.1.17 门户文案多语言
CREATE TABLE IF NOT EXISTS fe_rsv_portal_i18n (
    id          bigint       NOT NULL,
    portal_id   bigint       NOT NULL,
    lang        varchar(16)  NOT NULL,
    label_group varchar(32)  NOT NULL,
    label_key   varchar(64)  NOT NULL,
    label_value varchar(512),
    status      char(1)      NOT NULL DEFAULT '0',
    del_flag    char(1)      NOT NULL DEFAULT '0',
    create_by   bigint,
    create_time timestamp,
    update_by   bigint,
    update_time timestamp,
    CONSTRAINT pk_fe_rsv_portal_i18n PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_portal_i18n IS '门户文案多语言（nav/action/status/field 四组）';
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_portal_i18n ON fe_rsv_portal_i18n (portal_id, lang, label_group, label_key) WHERE del_flag = '0';

-- 8.1.18 SLA 策略（ITIL 双时钟）
CREATE TABLE IF NOT EXISTS fe_rsv_sla_policy (
    id                 bigint      NOT NULL,
    name               varchar(128) NOT NULL,
    code               varchar(64) NOT NULL,
    service_id         bigint,
    priority           varchar(8),
    first_response_min int         NOT NULL DEFAULT 0,
    resolve_min        int         NOT NULL DEFAULT 0,
    clock_type         varchar(16) NOT NULL DEFAULT 'dual',
    business_hour_only char(1)     NOT NULL DEFAULT '0',
    warn_ratio         int         NOT NULL DEFAULT 80,
    warn_to            jsonb,
    escalate_to        jsonb,
    suspend_on_wait    char(1)     NOT NULL DEFAULT '1',
    status             char(1)     NOT NULL DEFAULT '0',
    remark             varchar(512),
    del_flag           char(1)     NOT NULL DEFAULT '0',
    create_by          bigint,
    create_time        timestamp,
    update_by          bigint,
    update_time        timestamp,
    CONSTRAINT pk_fe_rsv_sla_policy PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_sla_policy IS 'SLA 策略。ITIL 双时钟：首次响应 + 解决，两个截止时间独立计算与预警';
COMMENT ON COLUMN fe_rsv_sla_policy.warn_ratio IS '预警阈值百分比，达到时剩余时间比例即告警；80 表示过了 80% 时长就预警';
CREATE INDEX IF NOT EXISTS idx_rsv_sla_service ON fe_rsv_sla_policy (service_id, priority) WHERE del_flag = '0';

-- 8.1.19 工单优先级自动判定规则
CREATE TABLE IF NOT EXISTS fe_rsv_ticket_prio_rule (
    id         bigint      NOT NULL,
    name       varchar(128) NOT NULL,
    service_id bigint,
    field_code varchar(32) NOT NULL,
    operator   varchar(16) NOT NULL,
    value      varchar(256),
    target_prio varchar(8) NOT NULL,
    sort       int         NOT NULL DEFAULT 0,
    enabled    char(1)     NOT NULL DEFAULT '0',
    del_flag   char(1)     NOT NULL DEFAULT '0',
    create_by  bigint,
    create_time timestamp,
    update_by  bigint,
    update_time timestamp,
    CONSTRAINT pk_fe_rsv_ticket_prio_rule PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_ticket_prio_rule IS '工单优先级自动判定规则。多规则命中时取最高优先级（P 值最小者）';
COMMENT ON COLUMN fe_rsv_ticket_prio_rule.operator IS '比较符 gt/ge/eq/in/contains';

-- 8.1.20 资产 / 设备（轻量 CMDB）
CREATE TABLE IF NOT EXISTS fe_rsv_asset (
    id            bigint       NOT NULL,
    asset_no      varchar(64)  NOT NULL,
    asset_name    varchar(128) NOT NULL,
    category_path varchar(256),
    model         varchar(128),
    brand         varchar(64),
    location      varchar(256),
    dept_id       bigint,
    owner_user_id bigint,
    warranty_end  timestamp,
    maint_cycle   varchar(16)  NOT NULL DEFAULT 'none',
    status        char(1)      NOT NULL DEFAULT '0',
    del_flag      char(1)      NOT NULL DEFAULT '0',
    create_by     bigint,
    create_time   timestamp,
    update_by     bigint,
    update_time   timestamp,
    CONSTRAINT pk_fe_rsv_asset PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_asset IS '资产/设备（报修维修场景关联，兼作轻量 CMDB）';
COMMENT ON COLUMN fe_rsv_asset.status IS '0 在用 1 停用 2 报废';
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_asset_no ON fe_rsv_asset (asset_no) WHERE del_flag = '0';

-- 8.1.21 巡检 / 预防性维护计划
CREATE TABLE IF NOT EXISTS fe_rsv_maint_plan (
    id                  bigint      NOT NULL,
    name                varchar(128) NOT NULL,
    service_id          bigint      NOT NULL,
    asset_id            bigint,
    freq                varchar(16) NOT NULL DEFAULT 'daily',
    week_days           jsonb,
    month_days          jsonb,
    generate_ahead_days int         NOT NULL DEFAULT 1,
    assignee_rule       varchar(16) NOT NULL DEFAULT 'auto',
    assignee_user_id    bigint,
    skip_if_exist       char(1)     NOT NULL DEFAULT '1',
    last_generate_time  timestamp,
    next_generate_time  timestamp,
    status              char(1)     NOT NULL DEFAULT '0',
    del_flag            char(1)     NOT NULL DEFAULT '0',
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_rsv_maint_plan PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_maint_plan IS '巡检/预防性维护计划。skip_if_exist=1 时同周期已存在工单则跳过，防重复生成';
CREATE INDEX IF NOT EXISTS idx_rsv_maint_status ON fe_rsv_maint_plan (status, next_generate_time) WHERE del_flag = '0';

-- 8.1.22 故障分类树
CREATE TABLE IF NOT EXISTS fe_rsv_fault_code (
    id           bigint       NOT NULL,
    parent_id    bigint,
    code         varchar(64)  NOT NULL,
    name         varchar(128) NOT NULL,
    default_sla_id bigint,
    hint         varchar(512),
    sort         int          NOT NULL DEFAULT 0,
    status       char(1)      NOT NULL DEFAULT '0',
    del_flag     char(1)      NOT NULL DEFAULT '0',
    create_by    bigint,
    create_time  timestamp,
    update_by    bigint,
    update_time  timestamp,
    CONSTRAINT pk_fe_rsv_fault_code PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_fault_code IS '故障分类树（default_sla_id 可覆盖服务级 SLA）';
CREATE INDEX IF NOT EXISTS idx_rsv_fault_parent ON fe_rsv_fault_code (parent_id, sort);

-- 8.1.23 知识库条目
CREATE TABLE IF NOT EXISTS fe_rsv_kb (
    id             bigint       NOT NULL,
    title          varchar(256) NOT NULL,
    fault_code_id  bigint,
    content        text,
    tags           jsonb,
    view_count     int          NOT NULL DEFAULT 0,
    helpful_count  int          NOT NULL DEFAULT 0,
    status         char(1)      NOT NULL DEFAULT '0',
    remark         varchar(512),
    del_flag       char(1)      NOT NULL DEFAULT '0',
    create_by      bigint,
    create_time    timestamp,
    update_by      bigint,
    update_time    timestamp,
    CONSTRAINT pk_fe_rsv_kb PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_kb IS '知识库条目（工单/报修处理时可关联查看）';
CREATE INDEX IF NOT EXISTS idx_rsv_kb_fault ON fe_rsv_kb (fault_code_id, status) WHERE del_flag = '0';

-- 8.1.24 配件 / 耗材
CREATE TABLE IF NOT EXISTS fe_rsv_part (
    id         bigint        NOT NULL,
    code       varchar(64)   NOT NULL,
    name       varchar(128)  NOT NULL,
    spec       varchar(128),
    unit       varchar(16),
    price      numeric(12,2) NOT NULL DEFAULT 0,
    stock      int           NOT NULL DEFAULT -1,
    source     varchar(16)   NOT NULL DEFAULT 'stock',
    status     char(1)       NOT NULL DEFAULT '0',
    del_flag   char(1)       NOT NULL DEFAULT '0',
    create_by  bigint,
    create_time timestamp,
    update_by  bigint,
    update_time timestamp,
    CONSTRAINT pk_fe_rsv_part PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_part IS '配件/耗材（维修结果录入时计费）';
COMMENT ON COLUMN fe_rsv_part.stock IS '-1 表示不管理库存';
COMMENT ON COLUMN fe_rsv_part.source IS 'stock 库存/purchase 采购/customer 自带';
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_part_code ON fe_rsv_part (code) WHERE del_flag = '0';

-- 8.1.25 服务范围（上门/报修地理围栏）
CREATE TABLE IF NOT EXISTS fe_rsv_service_area (
    id              bigint       NOT NULL,
    name            varchar(128) NOT NULL,
    area_type       varchar(16)  NOT NULL DEFAULT 'none',
    center_lng      numeric(10,7),
    center_lat      numeric(10,7),
    radius_km       int,
    district_codes  jsonb,
    polygon_geojson jsonb,
    remark          varchar(512),
    status          char(1)      NOT NULL DEFAULT '0',
    del_flag        char(1)      NOT NULL DEFAULT '0',
    create_by       bigint,
    create_time     timestamp,
    update_by       bigint,
    update_time     timestamp,
    CONSTRAINT pk_fe_rsv_service_area PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_service_area IS '服务范围地理围栏（上门/报修派单时筛候选并按距离排序）';
COMMENT ON COLUMN fe_rsv_service_area.area_type IS 'radius 半径/district 行政区/polygon 多边形/none 不限';

-- 8.1.26 周期性预约模板
CREATE TABLE IF NOT EXISTS fe_rsv_recurring_template (
    id                bigint      NOT NULL,
    name              varchar(128) NOT NULL,
    service_id        bigint      NOT NULL,
    resource_id       bigint,
    freq              varchar(16) NOT NULL DEFAULT 'weekly',
    week_days         jsonb,
    month_days        jsonb,
    repeat_count      int         NOT NULL DEFAULT 0,
    start_date        timestamp   NOT NULL,
    end_date          timestamp,
    base_slot_rule_id bigint,
    applicant_type    varchar(16) NOT NULL DEFAULT 'employee',
    applicant_user_id bigint,
    external_id       bigint,
    skip_conflict     char(1)     NOT NULL DEFAULT '1',
    last_generate_date date,
    status            char(1)     NOT NULL DEFAULT '0',
    remark            varchar(512),
    del_flag          char(1)     NOT NULL DEFAULT '0',
    create_by         bigint,
    create_time       timestamp,
    update_by         bigint,
    update_time       timestamp,
    CONSTRAINT pk_fe_rsv_recurring_template PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_recurring_template IS '周期预约模板（每日补齐任务按 last_generate_date 幂等生成子单）';
COMMENT ON COLUMN fe_rsv_recurring_template.skip_conflict IS '子单时段冲突时 1 跳过继续，0 整体失败；默认跳过更符合“能约几期算几期”体验';
CREATE INDEX IF NOT EXISTS idx_rsv_recurring_service ON fe_rsv_recurring_template (service_id);
CREATE INDEX IF NOT EXISTS idx_rsv_recurring_status ON fe_rsv_recurring_template (status, last_generate_date) WHERE del_flag = '0';

-- 8.1.27 支付渠道配置
CREATE TABLE IF NOT EXISTS fe_rsv_pay_channel (
    id            bigint        NOT NULL,
    name          varchar(128)  NOT NULL,
    channel       varchar(16)   NOT NULL,
    merchant_no   varchar(64),
    app_id        varchar(64),
    cert_path     varchar(256),
    private_key_path varchar(256),
    api_url       varchar(256),
    notify_url    varchar(256),
    min_amount    numeric(12,2) NOT NULL DEFAULT 0,
    fee_rate      numeric(6,4)  NOT NULL DEFAULT 0,
    settle_account varchar(128),
    refund_support char(1)      NOT NULL DEFAULT '0',
    priority      int           NOT NULL DEFAULT 0,
    sandbox       char(1)      NOT NULL DEFAULT '1',
    enabled       char(1)      NOT NULL DEFAULT '0',
    remark        varchar(512),
    del_flag      char(1)      NOT NULL DEFAULT '0',
    create_by     bigint,
    create_time   timestamp,
    update_by     bigint,
    update_time   timestamp,
    CONSTRAINT pk_fe_rsv_pay_channel PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_pay_channel IS '支付渠道配置。cert_path/private_key_path 为敏感项，加密存储且任何 VO 不得回传原值';
COMMENT ON COLUMN fe_rsv_pay_channel.refund_support IS '0 不支持原路退（只能线下退）/ 1 支持原路退';
CREATE INDEX IF NOT EXISTS idx_rsv_pay_channel ON fe_rsv_pay_channel (channel, enabled, priority) WHERE del_flag = '0';
-- ============ 以下为运行域 schema（fe_rsv_order 等） ============

-- ============================================================================
-- 20261007-chenweihua：综合预约服务系统 · 运行域（23 张）与 BI 域（2 张）
--
-- 配套文件：20261007_reservation_schema.sql（配置域 27 张）
-- 拆两个文件的原因：单文件过长时部分工具链的 heredoc 写入会被中文引号截断，
-- 拆开后各自可独立重放，执行顺序为先 config 后 runtime。
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 8.2 运行域（23 张）
-- ----------------------------------------------------------------------------

-- 8.2.16 预约单（主表）
CREATE TABLE IF NOT EXISTS fe_rsv_order (
    id                     bigint        NOT NULL,
    order_no               varchar(32)   NOT NULL,
    service_id             bigint        NOT NULL,
    scene_id               bigint,
    biz_form               varchar(16)   NOT NULL DEFAULT 'booking',
    portal_id              bigint,
    asset_id               bigint,
    parent_order_id        bigint,
    external_applicant_id  bigint,
    service_name_snapshot  varchar(128),
    service_type           varchar(16),
    applicant_user_id      bigint,
    applicant_name         varchar(64),
    applicant_dept_id      bigint,
    applicant_phone        varchar(32),
    applicant_type         varchar(16)   NOT NULL DEFAULT 'employee',
    resource_id            bigint,
    assignee_user_id       bigint,
    provider_name_snapshot varchar(64),
    provider_dept_id       bigint,
    slot_id                bigint,
    slot_date              date,
    start_time             timestamp,
    end_time               timestamp,
    quantity               int           NOT NULL DEFAULT 1,
    status                 varchar(32)   NOT NULL,
    current_step           int           NOT NULL DEFAULT 1,
    priority               varchar(8)    NOT NULL DEFAULT 'P3',
    approval_status        varchar(16),
    approval_opinion       varchar(512),
    apply_form_id          bigint,
    apply_form_version     int,
    apply_data             jsonb,
    dispatch_mode          varchar(16),
    dispatch_source        varchar(16),
    dispatch_status        varchar(16),
    pay_status             varchar(16)   NOT NULL DEFAULT 'none',
    pay_amount             numeric(12,2) NOT NULL DEFAULT 0,
    checkin_code           varchar(16),
    checkin_time           timestamp,
    actual_start_time      timestamp,
    actual_end_time        timestamp,
    noshow_flag            char(1)       NOT NULL DEFAULT '0',
    cancel_type            varchar(16),
    cancel_reason          varchar(512),
    reject_reason          varchar(512),
    cancel_time            timestamp,
    cancel_by              bigint,
    sla_first_response_due timestamp,
    sla_resolve_due        timestamp,
    sla_warned             char(1)       NOT NULL DEFAULT '0',
    source                 varchar(16)   NOT NULL DEFAULT 'portal',
    version                int           NOT NULL DEFAULT 0,
    del_flag               char(1)       NOT NULL DEFAULT '0',
    create_by              bigint,
    create_time            timestamp,
    update_by              bigint,
    update_time            timestamp,
    CONSTRAINT pk_fe_rsv_order PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_order IS '预约单主表。业务形态/服务名/申请人等一律快照，后台改配置不影响存量单';
COMMENT ON COLUMN fe_rsv_order.status IS '状态机 18 态码：draft/submitted/accepted/assigned/provider_confirmed/confirmed/pending_service_form/ready/servicing/finished/result_confirmed/completed/pending_payment/cancelled/rejected/noshow/expired/passed';
COMMENT ON COLUMN fe_rsv_order.biz_form IS '业务形态快照，分流与台账术语的依据';
COMMENT ON COLUMN fe_rsv_order.dispatch_source IS '派单来源 auto 自动/manual 人工/claim 抢单';
COMMENT ON COLUMN fe_rsv_order.version IS '乐观锁。流转动作用条件更新（status + version 双谓词）防并发重复推进';
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_order_no ON fe_rsv_order (order_no);
CREATE INDEX IF NOT EXISTS idx_rsv_order_applicant ON fe_rsv_order (applicant_user_id, create_time DESC);
CREATE INDEX IF NOT EXISTS idx_rsv_order_provider ON fe_rsv_order (assignee_user_id, slot_date);
CREATE INDEX IF NOT EXISTS idx_rsv_order_service_date ON fe_rsv_order (service_id, slot_date);
CREATE INDEX IF NOT EXISTS idx_rsv_order_dept_date ON fe_rsv_order (applicant_dept_id, slot_date);
CREATE INDEX IF NOT EXISTS idx_rsv_order_status ON fe_rsv_order (status, create_time DESC);
CREATE INDEX IF NOT EXISTS idx_rsv_order_form ON fe_rsv_order (biz_form, status);

-- 8.2.17 预约单占用时段
CREATE TABLE IF NOT EXISTS fe_rsv_order_slot (
    id          bigint      NOT NULL,
    order_id    bigint      NOT NULL,
    slot_id     bigint      NOT NULL,
    resource_id bigint,
    slot_date   date,
    start_time  timestamp,
    end_time    timestamp,
    quantity    int         NOT NULL DEFAULT 1,
    CONSTRAINT pk_fe_rsv_order_slot PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_order_slot IS '预约单占用时段（一单可占多时段，周期预约与团体场景需要）';
CREATE INDEX IF NOT EXISTS idx_rsv_order_slot_order ON fe_rsv_order_slot (order_id);
CREATE INDEX IF NOT EXISTS idx_rsv_order_slot_slot ON fe_rsv_order_slot (slot_id);

-- 8.2.18 预约单资源关联
CREATE TABLE IF NOT EXISTS fe_rsv_order_resource (
    id            bigint      NOT NULL,
    order_id      bigint      NOT NULL,
    resource_id   bigint      NOT NULL,
    resource_role varchar(16) NOT NULL DEFAULT 'main',
    user_id       bigint,
    role_desc     varchar(64),
    status        varchar(16) NOT NULL DEFAULT 'pending',
    CONSTRAINT pk_fe_rsv_order_resource PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_order_resource IS '预约单资源关联（主受约人 / 助手，主受约人同步在 order.assignee_user_id）';
CREATE INDEX IF NOT EXISTS idx_rsv_order_resource_order ON fe_rsv_order_resource (order_id);

-- 8.2.19 派单记录
CREATE TABLE IF NOT EXISTS fe_rsv_order_dispatch (
    id             bigint       NOT NULL,
    order_id       bigint       NOT NULL,
    seq            int          NOT NULL DEFAULT 1,
    rule_id        bigint,
    from_user_id   bigint,
    dispatch_mode  varchar(16)  NOT NULL,
    strategy       varchar(20),
    to_resource_id bigint,
    to_user_id     bigint,
    hit_trace      jsonb,
    reason         varchar(512),
    dispatch_time  timestamp,
    accept_status  varchar(16)  NOT NULL DEFAULT 'pending',
    accept_time    timestamp,
    reject_reason  varchar(512),
    CONSTRAINT pk_fe_rsv_order_dispatch PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_order_dispatch IS '派单记录。hit_trace 存命中链路，供规则沙盒预览复用同一套计算';
COMMENT ON COLUMN fe_rsv_order_dispatch.accept_status IS 'pending/accepted/rejected/transferred/timeout';
CREATE INDEX IF NOT EXISTS idx_rsv_dispatch_order ON fe_rsv_order_dispatch (order_id, seq);

-- 8.2.20 确认记录（双确认 + 结果确认留痕）
CREATE TABLE IF NOT EXISTS fe_rsv_order_confirm (
    id             bigint        NOT NULL,
    order_id       bigint        NOT NULL,
    confirm_type   varchar(16)   NOT NULL,
    confirm_result varchar(16)   NOT NULL,
    operator_id    bigint,
    opinion        varchar(1024),
    confirm_time   timestamp,
    CONSTRAINT pk_fe_rsv_order_confirm PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_order_confirm IS '确认记录（provider 受约人/applicant 申请人/result 结果确认）';
CREATE INDEX IF NOT EXISTS idx_rsv_confirm_order ON fe_rsv_order_confirm (order_id, confirm_type);

-- 8.2.21 服务任务（受约人待办）
CREATE TABLE IF NOT EXISTS fe_rsv_order_task (
    id            bigint        NOT NULL,
    order_id      bigint        NOT NULL,
    task_type     varchar(16)   NOT NULL,
    assignee_id   bigint,
    assignee_name varchar(64),
    status        varchar(16)   NOT NULL DEFAULT 'pending',
    due_time      timestamp,
    handle_time   timestamp,
    handle_result varchar(16),
    opinion       varchar(1024),
    urge_count    int           NOT NULL DEFAULT 0,
    del_flag      char(1)       NOT NULL DEFAULT '0',
    create_by     bigint,
    create_time   timestamp,
    update_by     bigint,
    update_time   timestamp,
    CONSTRAINT pk_fe_rsv_order_task PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_order_task IS '服务任务（受约人待办）。due_time 即 SLA 截止，定时任务按它扫超时';
CREATE INDEX IF NOT EXISTS idx_rsv_task_assignee_status ON fe_rsv_order_task (assignee_id, status) WHERE del_flag = '0';

-- 8.2.22 服务记录
CREATE TABLE IF NOT EXISTS fe_rsv_service_record (
    id                   bigint      NOT NULL,
    order_id             bigint      NOT NULL,
    record_no            varchar(32),
    service_form_id      bigint,
    service_form_version int,
    service_data         jsonb,
    actual_start_time    timestamp,
    actual_end_time      timestamp,
    duration_minutes     int,
    place                varchar(256),
    participants         varchar(512),
    process_note         text,
    checkin_type         varchar(16),
    checkin_time         timestamp,
    checkin_location     jsonb,
    abnormal_flag        char(1)     NOT NULL DEFAULT '0',
    abnormal_reason      varchar(512),
    operator_id          bigint,
    status               varchar(16) NOT NULL DEFAULT 'draft',
    del_flag             char(1)     NOT NULL DEFAULT '0',
    create_by            bigint,
    create_time          timestamp,
    update_by            bigint,
    update_time          timestamp,
    CONSTRAINT pk_fe_rsv_service_record PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_service_record IS '服务记录（一单一记录）。表单内容存快照，duration_minutes 由起止时间自动算，不信前端传值';
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_service_record_order ON fe_rsv_service_record (order_id) WHERE del_flag = '0';

-- 8.2.23 服务结果
CREATE TABLE IF NOT EXISTS fe_rsv_service_result (
    id               bigint        NOT NULL,
    order_id         bigint        NOT NULL,
    result_type      varchar(32)   NOT NULL DEFAULT 'completed',
    result_summary   text,
    result_detail    jsonb,
    cost_amount      numeric(12,2) NOT NULL DEFAULT 0,
    duration_minutes int,
    attachment_count int           NOT NULL DEFAULT 0,
    sign_required    char(1)       NOT NULL DEFAULT '0',
    sign_name        varchar(64),
    sign_time        timestamp,
    confirm_by       bigint,
    confirm_time     timestamp,
    confirm_status   varchar(16)   NOT NULL DEFAULT 'pending',
    reject_reason    varchar(512),
    del_flag         char(1)       NOT NULL DEFAULT '0',
    create_by        bigint,
    create_time      timestamp,
    update_by        bigint,
    update_time      timestamp,
    CONSTRAINT pk_fe_rsv_service_result PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_service_result IS '服务结果（一单一结果）。result_detail 结构随服务类型定义（配件清单/费用/处方/巡检项）';
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_service_result_order ON fe_rsv_service_result (order_id) WHERE del_flag = '0';

-- 8.2.24 服务附件
CREATE TABLE IF NOT EXISTS fe_rsv_service_attachment (
    id          bigint      NOT NULL,
    order_id    bigint      NOT NULL,
    biz_type    varchar(16) NOT NULL,
    biz_id      bigint,
    oss_id      bigint,
    file_name   varchar(256),
    file_url    varchar(512),
    file_type   varchar(32),
    file_size   bigint,
    upload_by   bigint,
    del_flag    char(1)     NOT NULL DEFAULT '0',
    create_by   bigint,
    create_time timestamp,
    update_by   bigint,
    update_time timestamp,
    CONSTRAINT pk_fe_rsv_service_attachment PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_service_attachment IS '服务附件（申请/服务/结果/评价四类，物理文件落 sys_oss）';
CREATE INDEX IF NOT EXISTS idx_rsv_attachment_order ON fe_rsv_service_attachment (order_id, biz_type);

-- 8.2.25 服务评价
CREATE TABLE IF NOT EXISTS fe_rsv_order_review (
    id            bigint      NOT NULL,
    order_id      bigint      NOT NULL,
    evaluator_id  bigint,
    target_type   varchar(16) NOT NULL DEFAULT 'service',
    target_id     bigint,
    overall_score int         NOT NULL,
    scores        jsonb,
    tags          jsonb,
    content       text,
    is_anonymous  char(1)     NOT NULL DEFAULT '0',
    reply_content text,
    reply_by      bigint,
    reply_time    timestamp,
    status        varchar(16) NOT NULL DEFAULT 'visible',
    del_flag      char(1)     NOT NULL DEFAULT '0',
    create_by     bigint,
    create_time   timestamp,
    update_by     bigint,
    update_time   timestamp,
    CONSTRAINT pk_fe_rsv_order_review PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_order_review IS '服务评价。可同时评价服务与受约人，用 target_type+target_id 区分';
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_review_order_target ON fe_rsv_order_review (order_id, target_type, target_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_rsv_review_target ON fe_rsv_order_review (target_type, target_id);

-- 8.2.26 流转轨迹（审计）
CREATE TABLE IF NOT EXISTS fe_rsv_order_trace (
    id            bigint        NOT NULL,
    order_id      bigint        NOT NULL,
    step_no       int,
    action        varchar(32)   NOT NULL,
    from_status   varchar(32),
    to_status     varchar(32),
    operator_id   bigint,
    operator_name varchar(64),
    operator_role varchar(32),
    reason        varchar(1024),
    extra         jsonb,
    ip_addr       varchar(64),
    CONSTRAINT pk_fe_rsv_order_trace PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_order_trace IS '流转轨迹（只追加不修改）。任何状态变更必须留一条，含管理员代操作的来源';
CREATE INDEX IF NOT EXISTS idx_rsv_trace_order_seq ON fe_rsv_order_trace (order_id, id);

-- 8.2.27 变更记录（改约/取消/改派/重开）
CREATE TABLE IF NOT EXISTS fe_rsv_order_change (
    id              bigint      NOT NULL,
    order_id        bigint      NOT NULL,
    change_type     varchar(16) NOT NULL,
    old_start_time  timestamp,
    old_end_time    timestamp,
    new_start_time  timestamp,
    new_end_time    timestamp,
    old_provider_id bigint,
    new_provider_id bigint,
    reason          varchar(512),
    operator_id     bigint,
    operator_role   varchar(32),
    CONSTRAINT pk_fe_rsv_order_change PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_order_change IS '变更记录（改约/取消/改派/重开），是库存释放与重占的审计依据';
CREATE INDEX IF NOT EXISTS idx_rsv_change_order ON fe_rsv_order_change (order_id, change_type);

-- 8.2.28 候补队列
CREATE TABLE IF NOT EXISTS fe_rsv_waiting (
    id                bigint      NOT NULL,
    service_id        bigint      NOT NULL,
    resource_id       bigint,
    slot_id           bigint      NOT NULL,
    user_id           bigint,
    dept_id           bigint,
    seq               int         NOT NULL,
    status            varchar(16) NOT NULL DEFAULT 'waiting',
    offer_time        timestamp,
    offer_expire_time timestamp,
    notify_count      int         NOT NULL DEFAULT 0,
    order_id          bigint,
    del_flag          char(1)     NOT NULL DEFAULT '0',
    create_by         bigint,
    create_time       timestamp,
    update_by         bigint,
    update_time       timestamp,
    CONSTRAINT pk_fe_rsv_waiting PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_waiting IS '候补队列。递补任务按 seq 升序通知首位，offer_expire_time 超时顺延下一位';
CREATE INDEX IF NOT EXISTS idx_rsv_waiting_slot_seq ON fe_rsv_waiting (slot_id, status, seq) WHERE del_flag = '0';
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_waiting_user_slot ON fe_rsv_waiting (slot_id, user_id) WHERE del_flag = '0';

-- 8.2.29 签到记录
CREATE TABLE IF NOT EXISTS fe_rsv_checkin (
    id           bigint      NOT NULL,
    order_id     bigint      NOT NULL,
    checkin_type varchar(16) NOT NULL,
    checkin_time timestamp   NOT NULL,
    location     jsonb,
    device_info  varchar(256),
    photo_oss_id bigint,
    operator_id  bigint,
    result       varchar(16) NOT NULL DEFAULT 'success',
    del_flag     char(1)     NOT NULL DEFAULT '0',
    create_by    bigint,
    create_time  timestamp,
    update_by    bigint,
    update_time  timestamp,
    CONSTRAINT pk_fe_rsv_checkin PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_checkin IS '签到记录。result=late 表示迟到但在容忍分钟内，仍算签到成功';
CREATE INDEX IF NOT EXISTS idx_rsv_checkin_order ON fe_rsv_checkin (order_id);

-- 8.2.30 限制名单
CREATE TABLE IF NOT EXISTS fe_rsv_blacklist (
    id            bigint      NOT NULL,
    user_id       bigint,
    external_key  varchar(64),
    service_id    bigint,
    source        varchar(16) NOT NULL DEFAULT 'system',
    reason_type   varchar(16) NOT NULL,
    noshow_count  int         NOT NULL DEFAULT 0,
    cancel_count  int         NOT NULL DEFAULT 0,
    punish_start  timestamp,
    punish_end    timestamp,
    status        varchar(16) NOT NULL DEFAULT 'active',
    unlock_by     bigint,
    unlock_time   timestamp,
    remark        varchar(512),
    del_flag      char(1)     NOT NULL DEFAULT '0',
    create_by     bigint,
    create_time   timestamp,
    update_by     bigint,
    update_time   timestamp,
    CONSTRAINT pk_fe_rsv_blacklist PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_blacklist IS '限制名单。外部人员按 mobile 归集到 external_key，员工用 user_id';
CREATE INDEX IF NOT EXISTS idx_rsv_blacklist_user ON fe_rsv_blacklist (user_id, status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_rsv_blacklist_ext ON fe_rsv_blacklist (external_key, status) WHERE del_flag = '0';

-- 8.2.31 通知发送记录
CREATE TABLE IF NOT EXISTS fe_rsv_notification (
    id               bigint        NOT NULL,
    order_id         bigint,
    rule_id          bigint,
    channel          varchar(16)   NOT NULL,
    receiver         varchar(128),
    content_rendered text,
    send_status      varchar(16)   NOT NULL DEFAULT 'pending',
    send_time        timestamp,
    fail_reason      varchar(512),
    retry_count      int           NOT NULL DEFAULT 0,
    del_flag         char(1)       NOT NULL DEFAULT '0',
    create_by        bigint,
    create_time      timestamp,
    update_by        bigint,
    update_time      timestamp,
    CONSTRAINT pk_fe_rsv_notification PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_notification IS '通知发送记录。失败留 fail_reason 便于审计补发，不静默丢弃';
CREATE INDEX IF NOT EXISTS idx_rsv_notify_order ON fe_rsv_notification (order_id);
CREATE INDEX IF NOT EXISTS idx_rsv_notify_status ON fe_rsv_notification (send_status, create_time) WHERE del_flag = '0';

-- 8.2.32 统计快照（BI 数据源 + 部门日统计）
CREATE TABLE IF NOT EXISTS fe_rsv_stat_snapshot (
    id            bigint      NOT NULL,
    snapshot_date date        NOT NULL,
    period        varchar(16) NOT NULL,
    dept_id       bigint      NOT NULL DEFAULT 0,
    scene_id      bigint      NOT NULL DEFAULT 0,
    service_id    bigint      NOT NULL DEFAULT 0,
    biz_form      varchar(16) NOT NULL DEFAULT '',
    metric_key    varchar(64) NOT NULL,
    metric_value  jsonb,
    refresh_time  timestamp,
    CONSTRAINT pk_fe_rsv_stat_snapshot PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_stat_snapshot IS '统计快照。BI 大屏与部门日统计导出共用本表，保证两处口径一致，不做两套算法';
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_stat_snapshot ON fe_rsv_stat_snapshot
    (snapshot_date, period, dept_id, scene_id, service_id, metric_key);
CREATE INDEX IF NOT EXISTS idx_rsv_stat_period_date ON fe_rsv_stat_snapshot (period, snapshot_date);
CREATE INDEX IF NOT EXISTS idx_rsv_stat_service_date ON fe_rsv_stat_snapshot (service_id, snapshot_date);
CREATE INDEX IF NOT EXISTS idx_rsv_stat_dept_date ON fe_rsv_stat_snapshot (dept_id, snapshot_date);

-- 8.2.33 外部申请人（非员工）
CREATE TABLE IF NOT EXISTS fe_rsv_external_applicant (
    id          bigint      NOT NULL,
    name        varchar(64) NOT NULL,
    mobile      varchar(32) NOT NULL,
    id_type     varchar(16) NOT NULL DEFAULT 'id_card',
    id_no       varchar(64),
    company     varchar(128),
    source      varchar(16) NOT NULL DEFAULT 'portal',
    status      char(1)     NOT NULL DEFAULT '0',
    del_flag    char(1)     NOT NULL DEFAULT '0',
    create_by   bigint,
    create_time timestamp,
    update_by   bigint,
    update_time timestamp,
    CONSTRAINT pk_fe_rsv_external_applicant PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_external_applicant IS '外部申请人。独立建模不写 sys_user；id_no 加密存储，接口返回一律脱敏';
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_external_mobile ON fe_rsv_external_applicant (mobile) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_rsv_external_idno ON fe_rsv_external_applicant (id_no) WHERE id_no IS NOT NULL;

-- 8.2.34 数字凭证 / 通行码（访客通行码 / 报名电子票 / 服务核销码统一）
CREATE TABLE IF NOT EXISTS fe_rsv_credential (
    id                  bigint      NOT NULL,
    order_id            bigint      NOT NULL,
    credential_type     varchar(16) NOT NULL DEFAULT 'service_voucher',
    token               varchar(64) NOT NULL,
    dynamic_token       varchar(64),
    qr_url              varchar(512),
    qr_mode             varchar(16) NOT NULL DEFAULT 'dynamic',
    qr_payload          text,
    qr_image_url        varchar(512),
    dynamic_refresh_sec int         NOT NULL DEFAULT 60,
    qr_expire_at        timestamp,
    valid_from          timestamp,
    valid_to            timestamp,
    zones               jsonb,
    bind_gate_id        bigint,
    consume_mode        varchar(16) NOT NULL DEFAULT 'once',
    single_use          char(1)     NOT NULL DEFAULT '1',
    status              varchar(16) NOT NULL DEFAULT 'issued',
    issuer_id           bigint,
    used_time           timestamp,
    used_gate_id        bigint,
    revoke_reason       varchar(32),
    ext_ref             varchar(64),
    version             int         NOT NULL DEFAULT 0,
    del_flag            char(1)     NOT NULL DEFAULT '0',
    create_by           bigint,
    create_time         timestamp,
    update_by           bigint,
    update_time         timestamp,
    CONSTRAINT pk_fe_rsv_credential PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_credential IS '数字凭证统一表（访客码/电子票/核销码靠 credential_type 区分）。明文姓名与证件号绝不进 token 与 payload';
COMMENT ON COLUMN fe_rsv_credential.qr_mode IS 'dynamic 动态 URL（防截屏，默认）/ static_inline 静态内联图（离线可扫，核销仍实时查状态）';
COMMENT ON COLUMN fe_rsv_credential.dynamic_refresh_sec IS '动态码刷新周期（秒），默认 60；qr_expire_at 与之配套做短时效';
COMMENT ON COLUMN fe_rsv_credential.zones IS '可通行区域（最小权限：访客证不自动获得全域权限）';
COMMENT ON COLUMN fe_rsv_credential.version IS '乐观锁。换码与核销并发时靠它防重复核销';
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_credential_token ON fe_rsv_credential (token);
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_credential_dynamic ON fe_rsv_credential (dynamic_token) WHERE dynamic_token IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_rsv_credential_order ON fe_rsv_credential (order_id, status);

-- 8.2.35 门禁 / 道口核验记录
CREATE TABLE IF NOT EXISTS fe_rsv_access_log (
    id             bigint      NOT NULL,
    credential_id  bigint,
    order_id       bigint,
    verify_mode    varchar(16) NOT NULL,
    gate_id        bigint,
    applicant_id   bigint,
    applicant_type varchar(16),
    result         varchar(16) NOT NULL,
    reason         varchar(64),
    verify_time    timestamp   NOT NULL,
    device_ip      varchar(64),
    CONSTRAINT pk_fe_rsv_access_log PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_access_log IS '门禁/道口核验记录，放行与拒绝全量留痕。reason 必填可读中文，核验端直接显示';
COMMENT ON COLUMN fe_rsv_access_log.reason IS '拒绝原因：expired/revoked/blacklist/wrong_gate/reused，核验端据此显示人话';
CREATE INDEX IF NOT EXISTS idx_rsv_access_order ON fe_rsv_access_log (order_id);
CREATE INDEX IF NOT EXISTS idx_rsv_access_credential ON fe_rsv_access_log (credential_id);
CREATE INDEX IF NOT EXISTS idx_rsv_access_time ON fe_rsv_access_log (verify_time);

-- 8.2.36 抢单池
CREATE TABLE IF NOT EXISTS fe_rsv_grab_pool (
    id              bigint      NOT NULL,
    order_id        bigint      NOT NULL,
    service_id      bigint,
    biz_form        varchar(16),
    enter_pool_time timestamp   NOT NULL,
    grab_deadline   timestamp,
    claimed_by      bigint,
    claimed_time    timestamp,
    max_per_person  int         NOT NULL DEFAULT 0,
    status          varchar(16) NOT NULL DEFAULT 'in_pool',
    version         int         NOT NULL DEFAULT 0,
    del_flag        char(1)     NOT NULL DEFAULT '0',
    create_by       bigint,
    create_time     timestamp,
    update_by       bigint,
    update_time     timestamp,
    CONSTRAINT pk_fe_rsv_grab_pool PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_grab_pool IS '抢单池（一单一条）。抢单用条件更新 status=in_pool AND version=?，影响行数 0 即已被他人抢走';
COMMENT ON COLUMN fe_rsv_grab_pool.status IS 'in_pool 在池 / claimed 已抢 / expired 超时 / converted 转人工';
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_grab_pool_order ON fe_rsv_grab_pool (order_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_rsv_grab_status_deadline ON fe_rsv_grab_pool (status, grab_deadline) WHERE del_flag = '0';

-- 8.2.37 排队叫号票
CREATE TABLE IF NOT EXISTS fe_rsv_queue_ticket (
    id                     bigint      NOT NULL,
    ticket_no              varchar(32) NOT NULL,
    biz_form               varchar(16),
    order_id               bigint      NOT NULL,
    resource_id            bigint,
    queue_type             varchar(32),
    window_id              bigint,
    call_count             int         NOT NULL DEFAULT 0,
    called_time            timestamp,
    status                 varchar(16) NOT NULL DEFAULT 'waiting',
    passed_policy          varchar(16),
    status_labels_snapshot jsonb,
    del_flag               char(1)     NOT NULL DEFAULT '0',
    create_by              bigint,
    create_time            timestamp,
    update_by              bigint,
    update_time            timestamp,
    CONSTRAINT pk_fe_rsv_queue_ticket PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_queue_ticket IS '排队叫号票（一单一票）。status_labels_snapshot 存叫号大屏显示名，避免大屏联查门户配置';
COMMENT ON COLUMN fe_rsv_queue_ticket.status IS 'waiting 等待 / calling 呼叫中 / passed 已过号 / done 已完成';
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_queue_order ON fe_rsv_queue_ticket (order_id) WHERE del_flag = '0';
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_queue_no ON fe_rsv_queue_ticket (ticket_no);
CREATE INDEX IF NOT EXISTS idx_rsv_queue_status ON fe_rsv_queue_ticket (status, queue_type) WHERE del_flag = '0';

-- 8.2.38 支付 / 退费流水
CREATE TABLE IF NOT EXISTS fe_rsv_order_pay (
    id               bigint        NOT NULL,
    order_id         bigint        NOT NULL,
    order_no         varchar(32),
    amount           numeric(12,2) NOT NULL,
    direction        varchar(8)    NOT NULL,
    pay_channel      varchar(16)   NOT NULL,
    trade_no         varchar(64)   NOT NULL,
    refund_rule      varchar(16),
    refund_fee       numeric(12,2) NOT NULL DEFAULT 0,
    status           varchar(16)   NOT NULL DEFAULT 'pending',
    operator_user_id bigint,
    paid_time        timestamp,
    refund_time      timestamp,
    remark           varchar(512),
    del_flag         char(1)       NOT NULL DEFAULT '0',
    create_by        bigint,
    create_time      timestamp,
    update_by        bigint,
    update_time      timestamp,
    CONSTRAINT pk_fe_rsv_order_pay PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_order_pay IS '支付/退费流水。amount 恒为正，方向由 direction 决定；uk_trade 天然防重复回调';
COMMENT ON COLUMN fe_rsv_order_pay.direction IS 'pay 支付 / refund 退费';
COMMENT ON COLUMN fe_rsv_order_pay.refund_rule IS 'full 全额退 / ratio 扣手续费 / none 不退';
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_pay_trade ON fe_rsv_order_pay (order_id, direction, trade_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_rsv_pay_order ON fe_rsv_order_pay (order_id);

-- ----------------------------------------------------------------------------
-- 8.3 BI 域（2 张）
-- ----------------------------------------------------------------------------

-- 8.3.33 大屏面板配置
CREATE TABLE IF NOT EXISTS fe_rsv_bi_panel (
    id              bigint       NOT NULL,
    name            varchar(128) NOT NULL,
    code            varchar(64)  NOT NULL,
    layout          jsonb,
    refresh_seconds int          NOT NULL DEFAULT 15,
    scope           varchar(16)  NOT NULL DEFAULT 'ALL',
    theme           varchar(16)  NOT NULL DEFAULT 'dark',
    status          char(1)      NOT NULL DEFAULT '0',
    remark          varchar(512),
    del_flag        char(1)      NOT NULL DEFAULT '0',
    create_by       bigint,
    create_time     timestamp,
    update_by       bigint,
    update_time     timestamp,
    CONSTRAINT pk_fe_rsv_bi_panel PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_bi_panel IS 'BI 大屏面板配置（布局/刷新频率/数据范围/主题）';
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_bi_panel_code ON fe_rsv_bi_panel (code) WHERE del_flag = '0';

-- 8.3.34 大屏指标 / 图表配置
CREATE TABLE IF NOT EXISTS fe_rsv_bi_metric (
    id          bigint       NOT NULL,
    panel_id    bigint       NOT NULL,
    metric_key  varchar(64)  NOT NULL,
    metric_type varchar(16)  NOT NULL,
    title       varchar(128),
    params      jsonb,
    sort        int          NOT NULL DEFAULT 0,
    status      char(1)      NOT NULL DEFAULT '0',
    del_flag    char(1)      NOT NULL DEFAULT '0',
    create_by   bigint,
    create_time timestamp,
    update_by   bigint,
    update_time timestamp,
    CONSTRAINT pk_fe_rsv_bi_metric PRIMARY KEY (id)
);
COMMENT ON TABLE fe_rsv_bi_metric IS '大屏指标配置。metric_key 由代码侧 registry 注册，新增指标只加配置不改表结构';
CREATE INDEX IF NOT EXISTS idx_rsv_bi_metric_panel ON fe_rsv_bi_metric (panel_id, sort) WHERE del_flag = '0';
-- ============ 以下为 P3 表单快照列 ============

-- 20261007 P3 深审修复：判据 6「快照隔离」。
-- apply_data 只存用户填写的表单值，表单定义（form-create rules）此前按 serviceId 现查，
-- 后台改模板会让历史单展示跟着变。增加 apply_form_content 列把表单定义一并落快照。
-- 用 text 而非 jsonb：快照是 form-create rules 的 JSON 原文，只存不改，不需要 jsonb 的索引能力，
-- 且实体直接用 String 映射，避免 jsonb 与 varchar 的类型转换（联调发现的写入报错）。
ALTER TABLE fe_rsv_order ADD COLUMN IF NOT EXISTS apply_form_content text;

COMMENT ON COLUMN fe_rsv_order.apply_form_content IS '申请表单定义快照（form-create rules JSON 原文），下单时落库，后台改模板不影响存量单';

-- 20261007 联调修复：apply_data 为 jsonb 而实体是 String，MyBatis-Plus 直接写入报
-- 「类型为 jsonb, 但表达式的类型为 character varying」（单测全 mock 未暴露）。
-- 表单快照只需存取原文，统一为 text，与 apply_form_content 口径一致。
ALTER TABLE fe_rsv_order ALTER COLUMN apply_data TYPE text USING apply_data::text;

-- ============ 以下为 P3 运行时补丁（trace 时间列） ============

-- ============================================================================
-- 20261007-chenweihua：P3 运行域补充脚本
--
-- 背景：P0 的 20261007_reservation_runtime_schema.sql 里 fe_rsv_order_trace 只设计了
--       「谁、做了什么、从什么状态到什么状态」，漏了「什么时候」。
--       订单详情页的时间轴与审计都依赖时间戳，靠雪花 ID 反推时间属于把实现细节当业务字段用，
--       故此处补一列。ADD COLUMN IF NOT EXISTS 保证脚本可重复执行。
--
-- 影响面：纯新增列，不改变任何既有语义；历史行 create_time 为 NULL，
--        前端时间轴对 NULL 显示为空即可，不做回填（回填只能靠 ID 反推，不可靠）。
-- ============================================================================

ALTER TABLE fe_rsv_order_trace ADD COLUMN IF NOT EXISTS create_time timestamp;
COMMENT ON COLUMN fe_rsv_order_trace.create_time IS '轨迹发生时间，P3 补充：原设计遗漏，审计与时间轴必需';

-- ============ 维保计划 code 列（20261007-chenweihua 补齐 P3 原始设计） ============
-- 计划编码：供运营念/抄/检索（uk 部分索引兼底，历史行 NULL 不参与唯一判定）
ALTER TABLE fe_rsv_maint_plan ADD COLUMN IF NOT EXISTS code varchar(64);
COMMENT ON COLUMN fe_rsv_maint_plan.code IS '计划编码，可人工编码，唯一性由 uk_rsv_maint_plan_code 兼底（NULL 不参与）';
CREATE UNIQUE INDEX IF NOT EXISTS uk_rsv_maint_plan_code ON fe_rsv_maint_plan (code) WHERE del_flag = '0' AND code IS NOT NULL;
