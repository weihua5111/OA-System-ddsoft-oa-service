-- =============================================================================
-- 20261023-chenweihua：任务「参与人完成情况汇报」+「负责人结项汇报」+「定时检查事项」
--
-- 背景（需求）：
--   1) 参与人要能在任务详情里逐次填写结构化完成情况：完成了什么工作事项、
--      富文本说明、是否完成任务、未完成时完成了多少、本次实际投入工时、
--      遇到什么问题、如何解决、需要什么支持、下一步做什么。
--      原 collab_task_report 只有 content 一个自由文本列，装不下这些结构化字段，
--      前端只能把它们拼进 content，既无法统计也无法评价，故补列。
--   2) 负责人结项时要对每一条参与人汇报表态「认可 / 不认可 + 理由」，
--      且「没评价过的必须先评价才允许结项」。原 review_status 只有 0/1 两态，
--      区分不了「未评价」与「评价为不认可」，故补三态列 review_approved
--      （NULL=未评价 / 1=认可 / 0=不认可）。
--   3) 检查事项要能「定时」执行（每日/每周/每两周/每月 + 下次检查日），
--      到期填检查结果并形成多次检查记录；同时必须挂在一个直接子任务上
--      （没有子任务就不允许新建检查事项）。原 collab_task_checklist 只有
--      title/checked 一个勾选语义，既没有关联对象也没有周期，故补列 + 新建
--      collab_task_check_record 承载多次检查结果。
--
-- 设计取舍：
--   · 「汇报次数 / 是否有汇报 / 是否超时」不新增列，由 collab_task_report
--     按 create_by 聚合 + collab_task.plan_end/due_date 推导，避免冗余列与
--     任务改期后不同步；
--   · 检查结果单独建表而不是在 checklist 上记 last_check_*，因为一个检查事项
--     会产生多条历史记录，冗余列只能存最后一条且与历史表不同步；
--   · submitter_name / assignee_name 是刻意的反范式（与本表 reviewer_name、
--     collab_task_review_action 同口径），汇报/检查列表展示不必再联表查用户。
--
-- 幂等：ADD COLUMN IF NOT EXISTS / CREATE TABLE IF NOT EXISTS；不改动既有数据。
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. collab_task_report：结构化汇报字段 + 三态评价
-- -----------------------------------------------------------------------------
ALTER TABLE collab_task_report
    ADD COLUMN IF NOT EXISTS report_category  varchar(16)  NOT NULL DEFAULT 'MEMBER',
    ADD COLUMN IF NOT EXISTS work_items       text,
    ADD COLUMN IF NOT EXISTS finished         smallint,
    ADD COLUMN IF NOT EXISTS finish_progress  integer,
    ADD COLUMN IF NOT EXISTS actual_hours     integer,
    ADD COLUMN IF NOT EXISTS problems         text,
    ADD COLUMN IF NOT EXISTS solutions        text,
    ADD COLUMN IF NOT EXISTS supports         text,
    ADD COLUMN IF NOT EXISTS next_plan        text,
    ADD COLUMN IF NOT EXISTS review_approved  smallint,
    ADD COLUMN IF NOT EXISTS submitter_name   varchar(100);

COMMENT ON COLUMN collab_task_report.report_category IS '汇报归属：MEMBER=参与人完成情况汇报 / OWNER=负责人结项汇报';
COMMENT ON COLUMN collab_task_report.work_items      IS '本次完成的工作事项';
COMMENT ON COLUMN collab_task_report.finished        IS '本人是否完成任务：NULL未表态 0未完成 1已完成';
COMMENT ON COLUMN collab_task_report.finish_progress IS '未完成时的完成百分比 0-100（已完成按100计）';
COMMENT ON COLUMN collab_task_report.actual_hours    IS '本次实际投入工时（小时）';
COMMENT ON COLUMN collab_task_report.problems        IS '遇到的问题';
COMMENT ON COLUMN collab_task_report.solutions       IS '如何解决';
COMMENT ON COLUMN collab_task_report.supports        IS '需要什么支持';
COMMENT ON COLUMN collab_task_report.next_plan       IS '下一步的工作';
COMMENT ON COLUMN collab_task_report.review_approved IS '负责人评价：NULL未评价 1认可 0不认可（结项汇报自身恒为NULL）';
COMMENT ON COLUMN collab_task_report.submitter_name  IS '汇报人姓名（反范式，展示用，与 reviewer_name 同口径）';

-- 结项门槛校验要按 (task_id, report_category) 数未评价条数，加复合索引避免全表扫
CREATE INDEX IF NOT EXISTS idx_collab_task_report_task_category
    ON collab_task_report (task_id, report_category);

-- -----------------------------------------------------------------------------
-- 2. collab_task_checklist：关联子任务 + 检查周期
-- -----------------------------------------------------------------------------
ALTER TABLE collab_task_checklist
    ADD COLUMN IF NOT EXISTS sub_task_id     bigint,
    ADD COLUMN IF NOT EXISTS check_cycle     varchar(16) NOT NULL DEFAULT 'WEEKLY',
    ADD COLUMN IF NOT EXISTS next_check_date date,
    ADD COLUMN IF NOT EXISTS due_date        date,
    ADD COLUMN IF NOT EXISTS assignee_id     bigint;

COMMENT ON COLUMN collab_task_checklist.sub_task_id     IS '关联的直接子任务ID（collab_task.parent_id = 本事项 task_id），必填';
COMMENT ON COLUMN collab_task_checklist.check_cycle     IS '检查周期：ONCE一次性 / DAILY每日 / WEEKLY每周 / BIWEEKLY每两周 / MONTHLY每月';
COMMENT ON COLUMN collab_task_checklist.next_check_date IS '下次检查日期；填一次检查结果后按 check_cycle 自动顺延';
COMMENT ON COLUMN collab_task_checklist.due_date        IS '检查事项截止日期';
COMMENT ON COLUMN collab_task_checklist.assignee_id     IS '检查事项负责人ID';

CREATE INDEX IF NOT EXISTS idx_collab_task_checklist_sub_task
    ON collab_task_checklist (sub_task_id);

-- -----------------------------------------------------------------------------
-- 3. collab_task_check_record：定时检查结果记录（一个检查事项多条）
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS collab_task_check_record (
    id            BIGSERIAL PRIMARY KEY,
    check_item_id bigint        NOT NULL,
    task_id       bigint        NOT NULL,
    sub_task_id   bigint,
    check_date    date          NOT NULL,
    result        text,
    finished      smallint      NOT NULL DEFAULT 0,
    check_by      bigint,
    check_by_name varchar(100),
    create_time   timestamp(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    del_flag      integer       NOT NULL DEFAULT 0,
    tenant_id     varchar(20)   NOT NULL DEFAULT '000000'
);

COMMENT ON TABLE  collab_task_check_record IS '任务检查事项定时检查记录（每次到期填写一条，多次累积）';
COMMENT ON COLUMN collab_task_check_record.check_item_id IS '所属检查事项ID（collab_task_checklist.id）';
COMMENT ON COLUMN collab_task_check_record.sub_task_id   IS '冗余记录关联子任务ID，便于按子任务汇总';
COMMENT ON COLUMN collab_task_check_record.check_date    IS '本次检查日期';
COMMENT ON COLUMN collab_task_check_record.result        IS '检查结果说明';
COMMENT ON COLUMN collab_task_check_record.finished      IS '本次检查是否完成：0未完成 1已完成';
COMMENT ON COLUMN collab_task_check_record.check_by      IS '检查人ID';
COMMENT ON COLUMN collab_task_check_record.check_by_name IS '检查人姓名（反范式，展示用）';

CREATE INDEX IF NOT EXISTS idx_collab_task_check_record_item
    ON collab_task_check_record (check_item_id);
CREATE INDEX IF NOT EXISTS idx_collab_task_check_record_task
    ON collab_task_check_record (task_id);
