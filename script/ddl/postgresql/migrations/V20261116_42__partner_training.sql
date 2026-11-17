-- ============================================================================
-- V20261116_42 伙伴关系管理 · 05 卷机会服务与治理域：专项族 training 2 表
--
-- 依据文档：D:\dev\oa-web\docs\partner-backend-contract\ v1.1（唯一契约真源）
--   05 卷 §5.5（培训与考试）+ 附录 A.100.12（TrainingPlan / ExamRecord）。
-- 真源：oa-web src/views/partner/demo/training.ts（trdb.plans / trdb.exams）。
-- 口径与 V20261116_41 完全一致（varchar 审计 / 幂等 DDL）。
--
-- 幂等性：全部 CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，重放安全。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动包事务。不含任何 DROP。
--
-- 本脚本 2 新表：
--   fe_partner_training_plan  培训计划（创建 → 启动 → 完成/取消；完成须对应报名已结业）
--   fe_partner_exam_record    考试记录（结业才可考；通过线 80；最多 3 次；通过后不可重考）
--
-- 关键裁决（详见 05 卷实现状态节 §5.13）：
--   * 与桥接 fe_partner_training（迁移 37，文本快照形状）是两套形状，不复用、不同名。
--   * 计划/考试是运行期交易数据（createPlan/recordExam 产生），不补业务种子（同 enrollment）。
--   * target_date/created_at/completed_at/exam_at 是 date 列（demo 日期粒度 yyyy-MM-dd），
--     实体对外 yyyy-MM-dd 文本，PO LocalDate 落库。
--   * planNo = TP-{年}-{雪花 id}（demo seq 尾 4 位仅演示态，后端雪花保唯一）。
--   * 闸门阈值（EXAM_PASS_SCORE=80 / EXAM_MAX_ATTEMPTS=3 / GOLD_REQUIRED_COMPLETIONS=2 /
--     合规课 CMP-401 按 code 识别 / 合规适用 certified+）只在应用层 TrainingCalc 定义。
--   * score 是 0–100 整数（integer 列）；attempt 同伙伴同课程累加。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 一、培训计划 fe_partner_training_plan（training.ts TrainingPlan）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_training_plan (
    id              bigint        NOT NULL,
    plan_no         varchar(64)   NOT NULL,
    partner_id      bigint        NOT NULL,
    course_id       bigint        NOT NULL,
    owner           varchar(128)  NOT NULL,
    target_date     date          NOT NULL,
    status          varchar(16)   NOT NULL DEFAULT 'planned',
    created_at      date          NOT NULL,
    completed_at    date,
    note            varchar(500),
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_training_plan PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_training_plan IS '培训计划（05 卷 §5.5 专项族 training，training.ts TrainingPlan；状态机 planned→in_progress→completed/cancelled）';
COMMENT ON COLUMN fe_partner_training_plan.plan_no IS '计划编号 TP-{年}-{雪花 id}';
COMMENT ON COLUMN fe_partner_training_plan.partner_id IS '伙伴主档 id';
COMMENT ON COLUMN fe_partner_training_plan.course_id IS '课程目录 id（完成计划须对应报名已结业，跨域门禁）';
COMMENT ON COLUMN fe_partner_training_plan.owner IS '负责人（demo 渠道部·孙涛 等文本，后端落用户填写值）';
COMMENT ON COLUMN fe_partner_training_plan.target_date IS '目标完成日期 yyyy-MM-dd（早于今天拦截；逾期判定起点）';
COMMENT ON COLUMN fe_partner_training_plan.status IS 'training_plan_status：planned 待启动 / in_progress 进行中 / completed 已完成 / cancelled 已取消';
COMMENT ON COLUMN fe_partner_training_plan.created_at IS '创建日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_training_plan.completed_at IS '完成日期 yyyy-MM-dd（completePlan 填充）';
COMMENT ON COLUMN fe_partner_training_plan.note IS '备注（取消时落「取消原因：{reason}」）';
CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_partner_training_plan_no ON fe_partner_training_plan (plan_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_training_plan_partner ON fe_partner_training_plan (del_flag, partner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_training_plan_course ON fe_partner_training_plan (del_flag, course_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_training_plan_status ON fe_partner_training_plan (del_flag, status);


-- ----------------------------------------------------------------------------
-- 二、考试记录 fe_partner_exam_record（training.ts ExamRecord）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_exam_record (
    id              bigint        NOT NULL,
    partner_id      bigint        NOT NULL,
    course_id       bigint        NOT NULL,
    enrollment_id   bigint        NOT NULL,
    score           integer       NOT NULL,
    attempt         integer       NOT NULL DEFAULT 1,
    exam_at         date          NOT NULL,
    examiner        varchar(128)  NOT NULL,
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_exam_record PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_exam_record IS '考试记录（05 卷 §5.5 专项族 training，training.ts ExamRecord；结业才可考，通过线 80，最多 3 次）';
COMMENT ON COLUMN fe_partner_exam_record.partner_id IS '伙伴主档 id（取自报名记录）';
COMMENT ON COLUMN fe_partner_exam_record.course_id IS '课程目录 id（取自报名记录）';
COMMENT ON COLUMN fe_partner_exam_record.enrollment_id IS '报名记录 id（考试入参，须已结业）';
COMMENT ON COLUMN fe_partner_exam_record.score IS '考试分数 0–100 整数（≥80 通过）';
COMMENT ON COLUMN fe_partner_exam_record.attempt IS '第几次考试（同伙伴同课程累加，含首考，上限 3）';
COMMENT ON COLUMN fe_partner_exam_record.exam_at IS '考试日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_exam_record.examiner IS '考官';
CREATE INDEX IF NOT EXISTS idx_fe_partner_exam_record_partner ON fe_partner_exam_record (del_flag, partner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_exam_record_course ON fe_partner_exam_record (del_flag, course_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_exam_record_enrollment ON fe_partner_exam_record (del_flag, enrollment_id);