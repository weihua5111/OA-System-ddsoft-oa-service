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