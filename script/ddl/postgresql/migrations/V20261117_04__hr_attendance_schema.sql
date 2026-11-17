-- ============================================================================
-- V20261117_04 人事管理 · 考勤假期域 schema（20261117-chenweihua）
--
-- 依据文档：D:\dev\oa-service\.superpowers\sdd\20261117-人事管理模块-后端实施计划\b1-t1-brief.md
--   字段真源：D:\dev\oa-web\src\types\api\hr\attendance.ts（10 接口逐字段，契约冻结不得增删改名）
--   + 种子 D:\dev\oa-web\src\views\hr\demo\seed-attendance.ts（枚举/单位/边界口径）。
-- 目标库  ：PostgreSQL @ localhost:5432 / db=postgres
--
-- 幂等性：全部 CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，重放安全。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动为每个 migration 包事务。
-- DROP  ：本脚本不含任何 DROP TABLE / DROP COLUMN。无外键（照 B0/partner 口径）。
--
-- 口径（照 V20261117_01__hr_core_schema.sql）：
--   1. JSON 整块读写一律 text 列（member_ids/dept_ids/attachments），不是 jsonb；
--   2. create_by / update_by 是 varchar(64) 登录账号字符串；
--   3. boolean 字段（paid/need_attachment/annual_quota/overtime_enabled/compensatory/locked）
--      用 PG boolean，MyBatis 直接映射 Boolean；
--   4. 唯一索引一律部分索引 WHERE del_flag='0'（逻辑删后可复用）；查询索引同样收敛 del_flag='0'
--      （只写不改的账本表照 B0 log 口径不加部分条件）；
--   5. 乐观锁列名 revision；公共列 id int8 雪花 / del_flag char(1) '0' / revision int4 0 /
--      tenant_id varchar(20) '000000' / create_by / create_time / update_by / update_time / remark。
--
-- 单位与类型（种子口径）：
--   余额/账本统一「天」（调休 8 小时折算 1 天，半天 0.5）→ numeric(8,2)；
--   小时数 hours/work_hours/leave_hours/overtime_hours → numeric(8,2)；
--   pay_ratio 0~1（病假 0.6）→ numeric(5,2)；overtime_rate 1.5/2/3 → numeric(4,2)；
--   班次上下班/休息时刻 DTO 为 'HH:mm' 无秒字符串 → varchar(8) 原样存取
--   （PG time 出参会带秒破坏契约，故不用 time 类型，COMMENT 注明）；
--   打卡/账本时刻 'yyyy-MM-dd HH:mm:ss' → timestamp；日期 date；月报月份 'yyyy-MM' → varchar(7)。
--
-- 保留字/类型名规避（照 B0 COMMENT 注明契约映射）：
--   date → work_date（hr_schedule / hr_attendance_daily）；
--   time → punch_time（hr_punch_record）/ log_time（hr_leave_balance_log）；
--   month 非保留字，保留原名（照 B0 year/count 先例）。
--   HrDocBase.status → approval_status（照 B0 六单据口径）；createBy/createTime 落公共列。
--   简报索引清单中 group_id 在 10 个 DTO 接口均不存在（HrSchedule 无 groupId），
--   按「不臆造字段」纪律不建该列，组-班次关联以 hr_attendance_group(shift_id) 索引承接。
--
-- 本脚本 10 表：hr_shift / hr_attendance_group / hr_schedule / hr_punch_record /
--   hr_leave_type / hr_leave_balance / hr_leave_balance_log / hr_att_request /
--   hr_attendance_daily / hr_attendance_monthly。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 一、班次
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_shift (
    id                  bigint        NOT NULL,
    name                varchar(64)   NOT NULL,
    work_start          varchar(8)    NOT NULL,
    work_end            varchar(8)    NOT NULL,
    flex_minutes        integer       NOT NULL DEFAULT 0,
    break_start         varchar(8),
    break_end           varchar(8),
    late_threshold      integer       NOT NULL DEFAULT 0,
    early_threshold     integer       NOT NULL DEFAULT 0,
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_shift PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_shift IS '考勤班次';
COMMENT ON COLUMN hr_shift.id IS '雪花 ID（应用层生成，字符串出参）';
COMMENT ON COLUMN hr_shift.name IS '班次名称（标准班/早班/晚班等）';
COMMENT ON COLUMN hr_shift.work_start IS '上班时间 HH:mm（契约 workStart，无秒字符串原样存取，故 varchar 不用 time 类型）';
COMMENT ON COLUMN hr_shift.work_end IS '下班时间 HH:mm（契约 workEnd）';
COMMENT ON COLUMN hr_shift.flex_minutes IS '弹性分钟数（标准班 30，早晚班 0）';
COMMENT ON COLUMN hr_shift.break_start IS '休息开始 HH:mm（契约 breakStart）';
COMMENT ON COLUMN hr_shift.break_end IS '休息结束 HH:mm（契约 breakEnd）';
COMMENT ON COLUMN hr_shift.late_threshold IS '迟到判定阈值分钟（TC-ATT-02 边界：30 阈值下 29 不算迟到 / 31 算）';
COMMENT ON COLUMN hr_shift.early_threshold IS '早退判定阈值分钟';
COMMENT ON COLUMN hr_shift.revision IS '乐观锁版本号（@Version 拦截器自动 +1）';
COMMENT ON COLUMN hr_shift.create_by IS '创建人登录账号（varchar，照 B0 口径）';
COMMENT ON COLUMN hr_shift.update_by IS '更新人登录账号';


-- ----------------------------------------------------------------------------
-- 二、考勤组
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_attendance_group (
    id                  bigint        NOT NULL,
    name                varchar(64)   NOT NULL,
    kind                varchar(16)   NOT NULL DEFAULT 'fixed',
    member_ids          text          NOT NULL DEFAULT '[]',
    dept_ids            text          NOT NULL DEFAULT '[]',
    shift_id            bigint,
    overtime_enabled    boolean       NOT NULL DEFAULT false,
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_attendance_group PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_attendance_group IS '考勤组';
COMMENT ON COLUMN hr_attendance_group.name IS '考勤组名称';
COMMENT ON COLUMN hr_attendance_group.kind IS '考勤制度：fixed 固定班 / scheduled 排班 / free 自由工时';
COMMENT ON COLUMN hr_attendance_group.member_ids IS '组内成员 sys_user.user_id 数组 JSON 文本（契约 memberIds），整块读写';
COMMENT ON COLUMN hr_attendance_group.dept_ids IS '覆盖部门 sys_dept.dept_id 数组 JSON 文本（契约 deptIds），整块读写';
COMMENT ON COLUMN hr_attendance_group.shift_id IS '默认班次 hr_shift.id（契约 shiftId；排班组逐日班次见 hr_schedule）';
COMMENT ON COLUMN hr_attendance_group.overtime_enabled IS '是否允许加班（自由工时组 false）';

CREATE INDEX IF NOT EXISTS idx_hr_attendance_group_shift ON hr_attendance_group (shift_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_attendance_group_kind  ON hr_attendance_group (kind) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 三、排班（date 为类型名，落 work_date，COMMENT 注明契约映射）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_schedule (
    id                  bigint        NOT NULL,
    user_id             bigint        NOT NULL,
    work_date           date          NOT NULL,
    shift_id            bigint        NOT NULL,
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_schedule PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_schedule IS '排班（排班组成员逐日班次；周末无排班行=休）';
COMMENT ON COLUMN hr_schedule.user_id IS '员工 sys_user.user_id';
COMMENT ON COLUMN hr_schedule.work_date IS '排班日期 yyyy-MM-dd（契约 date 字段映射此列，date 为 SQL 类型名）';
COMMENT ON COLUMN hr_schedule.shift_id IS '当日班次 hr_shift.id';

CREATE INDEX IF NOT EXISTS idx_hr_schedule_user_date ON hr_schedule (user_id, work_date) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_schedule_shift     ON hr_schedule (shift_id) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 四、打卡记录（time 为类型名/保留字，落 punch_time）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_punch_record (
    id                  bigint        NOT NULL,
    user_id             bigint        NOT NULL,
    punch_time          timestamp     NOT NULL,
    source              varchar(16)   NOT NULL DEFAULT 'device',
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_punch_record PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_punch_record IS '打卡记录';
COMMENT ON COLUMN hr_punch_record.user_id IS '员工 sys_user.user_id';
COMMENT ON COLUMN hr_punch_record.punch_time IS '打卡时刻 yyyy-MM-dd HH:mm:ss（契约 time 字段映射此列，time 为 SQL 类型名）';
COMMENT ON COLUMN hr_punch_record.source IS '打卡来源：manual 手工补登 / import 导入 / device 设备';
COMMENT ON COLUMN hr_punch_record.remark IS '备注（如：外勤补登）';

CREATE INDEX IF NOT EXISTS idx_hr_punch_user_time ON hr_punch_record (user_id, punch_time) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_punch_source    ON hr_punch_record (source) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 五、假期类型
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_leave_type (
    id                  bigint        NOT NULL,
    name                varchar(64)   NOT NULL,
    paid                boolean       NOT NULL DEFAULT true,
    pay_ratio           numeric(5,2)  NOT NULL DEFAULT 1,
    min_unit            varchar(16)   NOT NULL DEFAULT 'halfDay',
    need_attachment     boolean       NOT NULL DEFAULT false,
    annual_quota        boolean       NOT NULL DEFAULT false,
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_leave_type PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_leave_type IS '假期类型（年假/事假/病假/婚假/产假/陪产假/丧假/调休）';
COMMENT ON COLUMN hr_leave_type.name IS '假期名称';
COMMENT ON COLUMN hr_leave_type.paid IS '是否带薪（事假 false）';
COMMENT ON COLUMN hr_leave_type.pay_ratio IS '计薪比例 0~1（病假 0.6 为演示制度值，真实比例以制度配置为准）';
COMMENT ON COLUMN hr_leave_type.min_unit IS '最小请假单位：halfDay 半天 / hour 小时';
COMMENT ON COLUMN hr_leave_type.need_attachment IS '是否需证明材料（病假/婚假/产假/陪产假 true）';
COMMENT ON COLUMN hr_leave_type.annual_quota IS '是否走年度额度账本（仅年假 true；调休额度由加班折算写入）';

CREATE INDEX IF NOT EXISTS idx_hr_leave_type_quota ON hr_leave_type (annual_quota) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 六、假期余额（单位统一「天」，调休 8 小时折算 1 天）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_leave_balance (
    id                  bigint        NOT NULL,
    user_id             bigint        NOT NULL,
    leave_type_id       bigint        NOT NULL,
    year                integer       NOT NULL,
    quota               numeric(8,2)  NOT NULL DEFAULT 0,
    used                numeric(8,2)  NOT NULL DEFAULT 0,
    frozen              numeric(8,2)  NOT NULL DEFAULT 0,
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_leave_balance PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_leave_balance IS '假期余额（员工×假期类型×年度，单位天；余额=quota-used-frozen）';
COMMENT ON COLUMN hr_leave_balance.user_id IS '员工 sys_user.user_id';
COMMENT ON COLUMN hr_leave_balance.leave_type_id IS '假期类型 hr_leave_type.id';
COMMENT ON COLUMN hr_leave_balance.year IS '额度年度';
COMMENT ON COLUMN hr_leave_balance.quota IS '年度额度（天；年假法定阶梯 0/5/10/15，调休半天粒度 0.5）';
COMMENT ON COLUMN hr_leave_balance.used IS '已使用（天）';
COMMENT ON COLUMN hr_leave_balance.frozen IS '审批中冻结（天；单据驳回/取消解冻，生效转 used）';

CREATE UNIQUE INDEX IF NOT EXISTS uk_hr_leave_balance ON hr_leave_balance (user_id, leave_type_id, year) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_leave_balance_type_year ON hr_leave_balance (leave_type_id, year) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 七、余额账本（只写不改；time 落 log_time，照 B0 log 口径）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_leave_balance_log (
    id                  bigint        NOT NULL,
    balance_id          bigint        NOT NULL,
    kind                varchar(16)   NOT NULL,
    amount              numeric(8,2)  NOT NULL,
    log_time            timestamp,
    source_doc          varchar(64),
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_leave_balance_log PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_leave_balance_log IS '假期余额账本（只写不改；grant 合计=quota、deduct 合计=used 可对账）';
COMMENT ON COLUMN hr_leave_balance_log.balance_id IS '所属余额 hr_leave_balance.id';
COMMENT ON COLUMN hr_leave_balance_log.kind IS '账目类型：grant 发放 / deduct 扣减 / freeze 冻结 / unfreeze 解冻 / settle 结算';
COMMENT ON COLUMN hr_leave_balance_log.amount IS '发生额（天，正数；方向由 kind 表达）';
COMMENT ON COLUMN hr_leave_balance_log.log_time IS '发生时刻（契约 time 字段映射此列，time 为 SQL 类型名）';
COMMENT ON COLUMN hr_leave_balance_log.source_doc IS '来源单据标识（hr_att_request.id；历史结转无单据可溯则空）';

CREATE INDEX IF NOT EXISTS idx_hr_leave_balance_log_balance ON hr_leave_balance_log (balance_id, log_time);
CREATE INDEX IF NOT EXISTS idx_hr_leave_balance_log_doc     ON hr_leave_balance_log (source_doc);


-- ----------------------------------------------------------------------------
-- 八、考勤单据（请假/出差/外出/加班/补卡；审批五字段照 B0）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_att_request (
    id                  bigint        NOT NULL,
    kind                varchar(16)   NOT NULL,
    user_id             bigint        NOT NULL,
    leave_type_id       bigint,
    start_time          timestamp,
    end_time            timestamp,
    hours               numeric(8,2)  NOT NULL DEFAULT 0,
    reason              varchar(500),
    agent_id            bigint,
    overtime_rate       numeric(4,2)  NOT NULL DEFAULT 0,
    compensatory        boolean       NOT NULL DEFAULT false,
    attachments         text          NOT NULL DEFAULT '[]',
    approval_status     varchar(20)   NOT NULL DEFAULT 'draft',
    process_instance_id varchar(64),
    approved_by         varchar(64),
    approved_time       timestamp,
    approval_comment    varchar(500),
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_att_request PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_att_request IS '考勤单据（请假/出差/外出/加班/补卡五类统一）';
COMMENT ON COLUMN hr_att_request.kind IS '单据类型：leave 请假 / businessTrip 出差 / outing 外出 / overtime 加班 / punchFix 补卡';
COMMENT ON COLUMN hr_att_request.user_id IS '申请人 sys_user.user_id';
COMMENT ON COLUMN hr_att_request.leave_type_id IS '假期类型 hr_leave_type.id（仅请假单据携带，其余为空）';
COMMENT ON COLUMN hr_att_request.start_time IS '开始时刻 yyyy-MM-dd HH:mm:ss（补卡单=补卡时刻）';
COMMENT ON COLUMN hr_att_request.end_time IS '结束时刻（补卡单与 start_time 相同）';
COMMENT ON COLUMN hr_att_request.hours IS '时长小时数（补卡单 0；请假半天 4 / 加班 3 等）';
COMMENT ON COLUMN hr_att_request.reason IS '事由';
COMMENT ON COLUMN hr_att_request.agent_id IS '工作代理人 sys_user.user_id（可空）';
COMMENT ON COLUMN hr_att_request.overtime_rate IS '加班倍率（工作日 1.5 / 休息日 2 / 法定假 3；非加班单 0，生效以 dayKind 实时推导为准）';
COMMENT ON COLUMN hr_att_request.compensatory IS '是否转调休（仅休息日 2 倍可选；法定假 3 倍禁转调休）';
COMMENT ON COLUMN hr_att_request.attachments IS '附件 JSON 文本 [{name, url}]，整块读写';
COMMENT ON COLUMN hr_att_request.approval_status IS '单据状态（契约 HrDocBase.status 字段映射此列）：draft / pending / approved / rejected / cancelled / effected';
COMMENT ON COLUMN hr_att_request.process_instance_id IS '审批流程实例 id（审批预留，对接 Flowable 前恒空）';
COMMENT ON COLUMN hr_att_request.approved_by IS '审批人';
COMMENT ON COLUMN hr_att_request.approved_time IS '审批时间';
COMMENT ON COLUMN hr_att_request.approval_comment IS '审批意见';

CREATE INDEX IF NOT EXISTS idx_hr_att_request_user   ON hr_att_request (user_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_att_request_status ON hr_att_request (approval_status) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_att_request_kind   ON hr_att_request (kind) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_att_request_type   ON hr_att_request (leave_type_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_att_request_start  ON hr_att_request (start_time) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 九、考勤日汇总（date 落 work_date）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_attendance_daily (
    id                  bigint        NOT NULL,
    user_id             bigint        NOT NULL,
    work_date           date          NOT NULL,
    shift_id            bigint,
    status              varchar(16)   NOT NULL DEFAULT 'normal',
    work_hours          numeric(8,2)  NOT NULL DEFAULT 0,
    late_minutes        integer       NOT NULL DEFAULT 0,
    early_minutes       integer       NOT NULL DEFAULT 0,
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_attendance_daily PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_attendance_daily IS '考勤日汇总（每人每日一条，由打卡+排班+单据重算）';
COMMENT ON COLUMN hr_attendance_daily.user_id IS '员工 sys_user.user_id';
COMMENT ON COLUMN hr_attendance_daily.work_date IS '考勤日期 yyyy-MM-dd（契约 date 字段映射此列，date 为 SQL 类型名）';
COMMENT ON COLUMN hr_attendance_daily.shift_id IS '当日班次 hr_shift.id（排班成员取排班表，其余默认班次）';
COMMENT ON COLUMN hr_attendance_daily.status IS '日状态：normal 正常 / late 迟到 / early 早退 / absent 旷工 / missing 缺卡 / leave 请假 / rest 休息';
COMMENT ON COLUMN hr_attendance_daily.work_hours IS '实际工时（小时）';
COMMENT ON COLUMN hr_attendance_daily.late_minutes IS '迟到分钟数';
COMMENT ON COLUMN hr_attendance_daily.early_minutes IS '早退分钟数';

CREATE INDEX IF NOT EXISTS idx_hr_att_daily_user_date ON hr_attendance_daily (user_id, work_date) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_att_daily_status    ON hr_attendance_daily (status) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 十、考勤月报（锁定后禁改，P2 薪酬输入；month 非保留字保留原名）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS hr_attendance_monthly (
    id                  bigint        NOT NULL,
    user_id             bigint        NOT NULL,
    month               varchar(7)    NOT NULL,
    should_days         numeric(8,2)  NOT NULL DEFAULT 0,
    actual_days         numeric(8,2)  NOT NULL DEFAULT 0,
    late_count          integer       NOT NULL DEFAULT 0,
    early_count         integer       NOT NULL DEFAULT 0,
    absent_count        integer       NOT NULL DEFAULT 0,
    leave_hours         numeric(8,2)  NOT NULL DEFAULT 0,
    overtime_hours      numeric(8,2)  NOT NULL DEFAULT 0,
    locked              boolean       NOT NULL DEFAULT false,
    locked_by           varchar(64),
    locked_time         timestamp,
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    revision            integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_hr_attendance_monthly PRIMARY KEY (id)
);
COMMENT ON TABLE  hr_attendance_monthly IS '考勤月报（每人每月一条，锁定后禁改，作为 P2 薪酬输入）';
COMMENT ON COLUMN hr_attendance_monthly.user_id IS '员工 sys_user.user_id';
COMMENT ON COLUMN hr_attendance_monthly.month IS '月份 yyyy-MM（契约 month 字段；未删除内每人每月唯一，部分索引）';
COMMENT ON COLUMN hr_attendance_monthly.should_days IS '应出勤天数（当月只算到今日，未来日不计义务）';
COMMENT ON COLUMN hr_attendance_monthly.actual_days IS '实出勤天数（=应出勤-旷工-请假小时/8，可含 0.5）';
COMMENT ON COLUMN hr_attendance_monthly.late_count IS '迟到次数';
COMMENT ON COLUMN hr_attendance_monthly.early_count IS '早退次数';
COMMENT ON COLUMN hr_attendance_monthly.absent_count IS '旷工次数';
COMMENT ON COLUMN hr_attendance_monthly.leave_hours IS '请假小时数';
COMMENT ON COLUMN hr_attendance_monthly.overtime_hours IS '加班小时数';
COMMENT ON COLUMN hr_attendance_monthly.locked IS '是否锁定（hr:att:lock 权限锁定/解锁；锁定后重算与编辑均拒绝）';
COMMENT ON COLUMN hr_attendance_monthly.locked_by IS '锁定人登录账号';
COMMENT ON COLUMN hr_attendance_monthly.locked_time IS '锁定时刻';

CREATE UNIQUE INDEX IF NOT EXISTS uk_hr_att_monthly ON hr_attendance_monthly (user_id, month) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_hr_att_monthly_month ON hr_attendance_monthly (month) WHERE del_flag = '0';