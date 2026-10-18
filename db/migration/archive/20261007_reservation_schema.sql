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